package com.example.engine

import android.opengl.GLES20
import android.util.Log

/**
 * GLSL shader library for Apex Descent:
 *  - Atmospheric sky dome with Rayleigh/Mie horizon glow, sun disc, and drifting cloud bands
 *  - Cook-Torrance PBR world shader (GGX, Smith, Schlick) with normal mapping, clear coat,
 *    wet-surface planar reflections (Fresnel-blended), emissive glow, and atmospheric fog
 *  - Hardware-instanced GLES 3.0 PBR shader (glDrawArraysInstanced) for dense foliage/props
 *  - True 3D bike cockpit PBR shader with clear-coat paint, Kashima gold reflections, and emissive LEDs
 *  - Volumetric 3D spotlight cone shader for start/sector/finish gates
 *  - Post-processing: bright-pass + radial volumetric god-rays, separable Gaussian blur,
 *    and ACES filmic composite with bloom, biome color grading, vignette, and speed chromatic aberration
 */
object PBRShaders {
    private const val TAG = "PBRShaders"

    fun createProgram(vs: String, fs: String, label: String): Int {
        val vsh = compileShader(GLES20.GL_VERTEX_SHADER, vs, "$label:VS")
        if (vsh == 0) return 0
        val fsh = compileShader(GLES20.GL_FRAGMENT_SHADER, fs, "$label:FS")
        if (fsh == 0) {
            GLES20.glDeleteShader(vsh)
            return 0
        }
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vsh)
        GLES20.glAttachShader(prog, fsh)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vsh)
        GLES20.glDeleteShader(fsh)
        if (status[0] == 0) {
            Log.e(TAG, "Program link failed ($label): ${GLES20.glGetProgramInfoLog(prog)}")
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, src: String, label: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val status = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile failed ($label): ${GLES20.glGetShaderInfoLog(s)}")
            GLES20.glDeleteShader(s)
            return 0
        }
        return s
    }

    // =========================================================================
    // 1. Atmospheric Sky + Sun Disc + Cloud Bands
    // =========================================================================
    const val SKY_VS = """
        attribute vec2 aPos;
        varying vec2 vNdc;
        void main() {
            vNdc = aPos;
            gl_Position = vec4(aPos, 0.9999, 1.0);
        }
    """

    const val SKY_FS = """
        precision highp float;
        uniform mat4 uInvViewProj;
        uniform vec3 uSkyTop;
        uniform vec3 uSkyHorizon;
        uniform vec3 uFogColor;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform float uTime;
        varying vec2 vNdc;

        float hash21(vec2 p) {
            p = fract(p * vec2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        float noise2(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + vec2(1.0, 0.0));
            float c = hash21(i + vec2(0.0, 1.0));
            float d = hash21(i + vec2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        void main() {
            vec4 farPt = uInvViewProj * vec4(vNdc, 1.0, 1.0);
            vec3 dir = normalize(farPt.xyz / max(farPt.w, 1e-4));

            float elev = clamp(dir.y * 0.5 + 0.5, 0.0, 1.0);
            float upT = smoothstep(-0.08, 0.62, dir.y);
            vec3 sky = mix(uSkyHorizon, uSkyTop, pow(upT, 0.72));

            // Below horizon haze
            float downT = smoothstep(0.0, -0.25, dir.y);
            sky = mix(sky, uFogColor * 0.62, downT);

            // Soft layered clouds above horizon
            if (dir.y > 0.02) {
                vec2 cloudUv = dir.xz / (dir.y + 0.22) * 1.65 + vec2(uTime * 0.012, uTime * 0.004);
                float c = noise2(cloudUv) * 0.6 + noise2(cloudUv * 2.3 + 4.1) * 0.4;
                float cloudMask = smoothstep(0.52, 0.84, c) * smoothstep(0.02, 0.22, dir.y) * smoothstep(0.95, 0.35, dir.y);
                vec3 cloudLit = mix(uSkyHorizon * 1.05, uSunColor * 1.12, 0.45);
                sky = mix(sky, cloudLit, cloudMask * 0.48);
            }

            // Mie scattering halo + crisp HDR-like sun disc
            float sunDot = max(dot(dir, normalize(uSunDir)), 0.0);
            float halo = pow(sunDot, 10.0) * 0.42 + pow(sunDot, 64.0) * 0.58;
            float disc = smoothstep(0.9965, 0.9990, sunDot);
            sky += uSunColor * (halo * (0.45 + 0.55 * (1.0 - upT)) + disc * 1.45);

            // Subtle atmospheric rim tint
            sky += uFogColor * 0.04 * (1.0 - elev);
            gl_FragColor = vec4(clamp(sky, 0.0, 1.0), 1.0);
        }
    """

    // =========================================================================
    // 2. GLES 2.0 World PBR + Clear Coat + Planar Reflections + Emissive
    //    Vertex layout (12 floats): pos(3), normal(3), color(3), uv(2), matMeta(1)
    //    matMeta packed fraction: 0..0.99 terrain/matte, 1.0+ clearcoat puddle,
    //    2.0+ emissive hazard/gate, 3.0+ reflective asphalt/wood
    // =========================================================================
    const val WORLD_VS = """
        uniform mat4 uMvp;
        uniform vec3 uCamPos;
        attribute vec3 aPos;
        attribute vec3 aNormal;
        attribute vec3 aColor;
        attribute vec2 aUv;
        attribute float aMat;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec2 vUv;
        varying float vDist;
        varying float vMat;
        varying vec4 vClipPos;
        void main() {
            vWorldPos = aPos;
            vNormal = aNormal;
            vColor = aColor;
            vUv = aUv;
            vMat = aMat;
            vDist = length(aPos - uCamPos);
            vec4 cp = uMvp * vec4(aPos, 1.0);
            vClipPos = cp;
            gl_Position = cp;
        }
    """

    const val WORLD_FS = """
        precision highp float;
        uniform sampler2D uAlbedoTex;
        uniform sampler2D uNormalTex;
        uniform sampler2D uOrmTex;
        uniform sampler2D uReflectTex;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbientSky;
        uniform vec3 uAmbientGround;
        uniform vec3 uFogColor;
        uniform float uFogNear;
        uniform float uFogFar;
        uniform float uWetness;
        uniform float uReflectEnabled;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec2 vUv;
        varying float vDist;
        varying float vMat;
        varying vec4 vClipPos;

        const float PI = 3.14159265;

        float distGGX(float NdotH, float rough) {
            float a = rough * rough;
            float a2 = a * a;
            float d = NdotH * NdotH * (a2 - 1.0) + 1.0;
            return a2 / max(PI * d * d, 1e-4);
        }

        float geomSmith(float NdotV, float NdotL, float rough) {
            float r = rough + 1.0;
            float k = (r * r) * 0.125;
            float gv = NdotV / max(NdotV * (1.0 - k) + k, 1e-4);
            float gl = NdotL / max(NdotL * (1.0 - k) + k, 1e-4);
            return gv * gl;
        }

        vec3 fresnelSchlick(float cosTheta, vec3 F0) {
            return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
        }

        void main() {
            vec3 baseTex = texture2D(uAlbedoTex, vUv).rgb;
            vec3 nMap = texture2D(uNormalTex, vUv).rgb * 2.0 - 1.0;
            vec3 orm = texture2D(uOrmTex, vUv).rgb;

            vec3 N0 = normalize(vNormal);
            vec3 upRef = abs(N0.y) > 0.92 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);
            vec3 T = normalize(cross(upRef, N0));
            vec3 B = normalize(cross(N0, T));
            float normalStrength = (vMat > 1.5 && vMat < 2.5) ? 0.15 : 0.72;
            vec3 N = normalize(N0 + T * (nMap.x * normalStrength) + B * (nMap.y * normalStrength));

            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);
            vec3 H = normalize(V + L);

            float isEmissive = step(1.7, vMat) * step(vMat, 2.5);
            float isClearSurface = step(2.6, vMat);
            float isWetPatch = clamp(smoothstep(0.38, 0.76, sin(vWorldPos.z * 0.065 + vWorldPos.x * 0.09) * 0.5 + 0.5) * uWetness * step(vMat, 0.9), 0.0, 1.0);
            float wetMix = max(isWetPatch, isClearSurface * (0.45 + 0.45 * uWetness));

            vec3 albedo = vColor * baseTex;
            // Darken wet dirt/asphalt naturally for realistic moisture response
            albedo *= mix(1.0, 0.74, wetMix * (1.0 - isEmissive));

            float roughness = clamp(mix(orm.r, 0.14, wetMix), 0.08, 0.96);
            float metallic = clamp(mix(orm.g, 0.04, wetMix), 0.0, 0.9);
            float ao = clamp(orm.b, 0.35, 1.0);

            float NdotL = max(dot(N, L), 0.0);
            float NdotV = max(dot(N, V), 0.001);
            float NdotH = max(dot(N, H), 0.0);

            // Base Cook-Torrance BRDF
            vec3 F0 = mix(vec3(0.04), albedo, metallic);
            float D = distGGX(NdotH, roughness);
            float G = geomSmith(NdotV, NdotL, roughness);
            vec3 F = fresnelSchlick(max(dot(H, V), 0.0), F0);
            vec3 spec = (D * G * F) / max(4.0 * NdotV * NdotL, 0.001);
            vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);
            vec3 diffuse = kD * albedo / PI;

            // Clear coat dielectric lobe on wet puddles, ramps, and gloss surfaces
            float coatStrength = clamp(wetMix * 0.95 + isClearSurface * 0.65, 0.0, 1.0);
            float coatD = distGGX(NdotH, 0.09);
            float coatF = 0.04 + 0.96 * pow(1.0 - max(dot(H, V), 0.0), 5.0);
            float coatSpec = coatD * coatF * 0.22 * coatStrength;

            // Hemisphere ambient IBL
            float hemi = N.y * 0.5 + 0.5;
            vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi) * albedo * ao * 0.85;

            vec3 color = ambient + (diffuse + spec * 1.15) * uSunColor * NdotL * 1.65 + uSunColor * coatSpec * NdotL;

            // Planar reflection pass sampling for wet trail puddles & glossy asphalt
            if (uReflectEnabled > 0.5 && wetMix > 0.04 && isEmissive < 0.5) {
                vec2 ndc = vClipPos.xy / max(vClipPos.w, 1e-4);
                vec2 reflUv = vec2(ndc.x * 0.5 + 0.5, 0.5 - ndc.y * 0.5);
                reflUv += N.xz * 0.032;
                reflUv = clamp(reflUv, 0.004, 0.996);
                vec3 reflCol = texture2D(uReflectTex, reflUv).rgb;
                float fresnelRefl = 0.14 + 0.86 * pow(1.0 - NdotV, 4.0);
                float reflMask = wetMix * fresnelRefl * smoothstep(0.35, 0.92, N0.y) * 0.72;
                color = mix(color, reflCol, reflMask);
            }

            // Emissive boost for jump hazard strips & gate light bars (drives bloom)
            if (isEmissive > 0.5) {
                color = max(color, vColor * 1.18);
            }

            float f = clamp((vDist - uFogNear) / max(1.0, (uFogFar - uFogNear)), 0.0, 1.0);
            color = mix(color, uFogColor, f * f);
            gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
        }
    """

    // =========================================================================
    // 3. GLES 3.0 Hardware-Instanced PBR Props Shader
    //    Per-vertex: aPos(3), aNormal(3), aUv(2), aPartMask(1)
    //    Per-instance: aInstPosScale(4: xyz + uniformXZ), aInstRotTint(4: yaw, scaleY, tint, flag)
    // =========================================================================
    const val INSTANCED_ES3_VS = """#version 300 es
        precision highp float;
        uniform mat4 uMvp;
        uniform vec3 uCamPos;
        uniform float uTime;

        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        layout(location = 3) in float aPartMask;

        layout(location = 4) in vec4 aInstPosScale;
        layout(location = 5) in vec4 aInstRotTint;

        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vUv;
        out float vDist;
        out float vPartMask;
        out float vTint;
        out float vFlag;

        void main() {
            float yaw = aInstRotTint.x;
            float sy = aInstRotTint.y;
            float sxz = aInstPosScale.w;

            // Subtle wind sway for foliage & grass blades (aPartMask > 0.45 and flag < 1.5)
            vec3 lp = aPos;
            float swayMask = smoothstep(0.35, 1.0, lp.y) * step(0.45, aPartMask) * step(aInstRotTint.w, 1.5);
            lp.x += sin(uTime * 1.9 + aInstPosScale.x * 0.4 + aInstPosScale.z * 0.25) * 0.06 * swayMask;

            vec3 scaled = vec3(lp.x * sxz, lp.y * sy, lp.z * sxz);
            float cy = cos(yaw);
            float syaw = sin(yaw);
            vec3 rotPos = vec3(
                scaled.x * cy + scaled.z * syaw,
                scaled.y,
                -scaled.x * syaw + scaled.z * cy
            );
            vec3 worldPos = rotPos + aInstPosScale.xyz;

            vec3 rotNorm = normalize(vec3(
                aNormal.x * cy + aNormal.z * syaw,
                aNormal.y,
                -aNormal.x * syaw + aNormal.z * cy
            ));

            vWorldPos = worldPos;
            vNormal = rotNorm;
            vUv = aUv;
            vDist = length(worldPos - uCamPos);
            vPartMask = aPartMask;
            vTint = aInstRotTint.z;
            vFlag = aInstRotTint.w;
            gl_Position = uMvp * vec4(worldPos, 1.0);
        }
    """

    const val INSTANCED_ES3_FS = """#version 300 es
        precision highp float;
        uniform sampler2D uAlbedoTex;
        uniform sampler2D uNormalTex;
        uniform vec3 uBaseColorA;
        uniform vec3 uBaseColorB;
        uniform vec3 uEmissiveColor;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbientSky;
        uniform vec3 uAmbientGround;
        uniform vec3 uFogColor;
        uniform float uFogNear;
        uniform float uFogFar;
        uniform float uUseWindows;

        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;
        in float vDist;
        in float vPartMask;
        in float vTint;
        in float vFlag;

        out vec4 fragColor;

        void main() {
            vec4 texSample = texture(uAlbedoTex, vUv);
            vec3 nMap = texture(uNormalTex, vUv).rgb * 2.0 - 1.0;

            vec3 N0 = normalize(vNormal);
            vec3 upRef = abs(N0.y) > 0.92 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);
            vec3 T = normalize(cross(upRef, N0));
            vec3 B = normalize(cross(N0, T));
            vec3 N = normalize(N0 + T * nMap.x * 0.45 + B * nMap.y * 0.45);

            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);
            vec3 H = normalize(V + L);

            float isPartB = step(0.5, vPartMask);
            vec3 matColor = mix(uBaseColorA, uBaseColorB, isPartB);
            matColor *= (0.82 + 0.34 * vTint);

            // Urban buildings mix textured plaster with crisp lit emissive windows
            float isLitWindow = uUseWindows * step(vPartMask, 0.5) * step(texSample.a, 0.997) * step(0.995, texSample.a);
            vec3 albedo = mix(matColor * texSample.rgb, texSample.rgb, uUseWindows * step(0.55, texSample.r) * step(vPartMask, 0.5));

            float NdotL = max(dot(N, L), 0.0);
            float NdotH = max(dot(N, H), 0.0);
            float rough = mix(0.72, 0.24, uUseWindows * (1.0 - texSample.r));
            float spec = pow(NdotH, mix(10.0, 42.0, 1.0 - rough)) * mix(0.18, 0.45, 1.0 - rough);

            float hemi = N.y * 0.5 + 0.5;
            vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi) * albedo * 0.86;
            // Subtle foliage rim backlight
            float backLit = pow(max(dot(-V, L), 0.0), 3.0) * 0.26 * step(0.5, vPartMask) * (1.0 - uUseWindows);

            vec3 color = ambient + (albedo * 1.15 + vec3(spec)) * uSunColor * NdotL + uSunColor * matColor * backLit;

            // Emissive stake reflectors or lit building windows
            float stakeEmissive = step(1.8, vFlag) * step(0.5, vPartMask);
            if (stakeEmissive > 0.5) {
                color = mix(color, uEmissiveColor * 1.32, 0.92);
            }
            if (isLitWindow > 0.5) {
                color = max(color, uEmissiveColor * 1.18 + vec3(0.15, 0.12, 0.06));
            }

            float f = clamp((vDist - uFogNear) / max(1.0, (uFogFar - uFogNear)), 0.0, 1.0);
            color = mix(color, uFogColor, f * f);
            fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
        }
    """

    // =========================================================================
    // 4. True 3D First-Person Bike Cockpit PBR + Clear Coat + Emissive LEDs
    //    Per-vertex: pos(3), normal(3), uv(2), matId(1)
    //    matId: 0=carbon/anodized dark, 1=frame paint (clear coat!), 2=fork stanchion (Kashima/gold),
    //           3=rubber/grip/tire, 4=brushed CNC metal/rotor/lever, 5=gloves, 6=jersey,
    //           7=emissive headlamp/cockpit LED strip
    // =========================================================================
    const val BIKE_VS = """
        uniform mat4 uProj;
        uniform mat4 uModelView;
        attribute vec3 aPos;
        attribute vec3 aNormal;
        attribute vec2 aUv;
        attribute float aMatId;
        varying vec3 vViewPos;
        varying vec3 vViewNormal;
        varying vec2 vUv;
        varying float vMatId;
        void main() {
            vec4 vp = uModelView * vec4(aPos, 1.0);
            vViewPos = vp.xyz;
            vViewNormal = normalize(uModelView[0].xyz * aNormal.x + uModelView[1].xyz * aNormal.y + uModelView[2].xyz * aNormal.z);
            vUv = aUv;
            vMatId = aMatId;
            gl_Position = uProj * vp;
        }
    """

    const val BIKE_FS = """
        precision highp float;
        uniform sampler2D uBikeAlbedo;
        uniform sampler2D uBikeNormal;
        uniform sampler2D uReflectTex;
        uniform vec3 uSunDirView;
        uniform vec3 uSunColor;
        uniform vec3 uAmbientSky;
        uniform vec3 uAmbientGround;
        uniform vec3 uFrameColor;
        uniform vec3 uStanchionColor;
        uniform vec3 uGloveColor;
        uniform vec3 uJerseyColor;
        uniform vec3 uEmissiveAccent;
        uniform float uBrakeHeat;
        uniform float uReflectEnabled;
        varying vec3 vViewPos;
        varying vec3 vViewNormal;
        varying vec2 vUv;
        varying float vMatId;

        const float PI = 3.14159265;

        float distGGX(float NdotH, float rough) {
            float a = rough * rough;
            float a2 = a * a;
            float d = NdotH * NdotH * (a2 - 1.0) + 1.0;
            return a2 / max(PI * d * d, 1e-4);
        }

        float geomSmith(float NdotV, float NdotL, float rough) {
            float r = rough + 1.0;
            float k = (r * r) * 0.125;
            return (NdotV / max(NdotV * (1.0 - k) + k, 1e-4)) * (NdotL / max(NdotL * (1.0 - k) + k, 1e-4));
        }

        vec3 fresnelSchlick(float cosT, vec3 F0) {
            return F0 + (1.0 - F0) * pow(clamp(1.0 - cosT, 0.0, 1.0), 5.0);
        }

        void main() {
            vec3 baseTex = texture2D(uBikeAlbedo, vUv).rgb;
            vec3 nMap = texture2D(uBikeNormal, vUv).rgb * 2.0 - 1.0;

            vec3 N0 = normalize(vViewNormal);
            vec3 ref = abs(N0.y) > 0.9 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);
            vec3 T = normalize(cross(ref, N0));
            vec3 B = normalize(cross(N0, T));

            int m = int(floor(vMatId + 0.5));
            vec3 albedo = vec3(0.12);
            float roughness = 0.45;
            float metallic = 0.25;
            float clearCoat = 0.0;
            float normalStr = 0.35;
            vec3 emissive = vec3(0.0);

            if (m == 0) {
                // Twill carbon handlebar / lower fork / stem body
                albedo = vec3(0.10, 0.10, 0.11) * baseTex;
                roughness = 0.34;
                metallic = 0.28;
                clearCoat = 0.72;
                normalStr = 0.48;
            } else if (m == 1) {
                // Gloss clear-coated frame paint & mudguard fender
                albedo = uFrameColor;
                roughness = 0.22;
                metallic = 0.38;
                clearCoat = 1.0;
                normalStr = 0.12;
            } else if (m == 2) {
                // Dual-crown fork stanchions (anodized gold Kashima at level 3+)
                albedo = uStanchionColor;
                roughness = 0.16;
                metallic = 0.92;
                clearCoat = 0.90;
                normalStr = 0.08;
            } else if (m == 3) {
                // Knobby tire & handlebar rubber grips
                albedo = vec3(0.075, 0.072, 0.070) * (0.78 + 0.28 * baseTex);
                roughness = 0.84;
                metallic = 0.0;
                clearCoat = 0.08;
                normalStr = 0.65;
            } else if (m == 4) {
                // CNC brushed alloy stem bolts, brake levers, spokes & disc rotor
                albedo = vec3(0.72, 0.73, 0.76);
                roughness = 0.24;
                metallic = 0.94;
                clearCoat = 0.35;
                normalStr = 0.22;
                emissive = vec3(1.0, 0.28, 0.04) * uBrakeHeat * 0.45;
            } else if (m == 5) {
                // Rider gloves
                albedo = uGloveColor * (0.85 + 0.2 * baseTex);
                roughness = 0.78;
                metallic = 0.0;
                clearCoat = 0.0;
                normalStr = 0.42;
            } else if (m == 6) {
                // Rider jersey forearms
                albedo = uJerseyColor * (0.86 + 0.18 * baseTex);
                roughness = 0.86;
                metallic = 0.0;
                clearCoat = 0.0;
                normalStr = 0.35;
            } else {
                // Emissive cockpit headlamp & HUD telemetry LED bars
                albedo = uEmissiveAccent;
                roughness = 0.1;
                metallic = 0.1;
                clearCoat = 1.0;
                normalStr = 0.0;
                emissive = mix(uEmissiveAccent, vec3(1.0, 0.95, 0.86), 0.45) * 1.45;
            }

            vec3 N = normalize(N0 + T * (nMap.x * normalStr) + B * (nMap.y * normalStr));
            vec3 V = normalize(-vViewPos);
            vec3 L = normalize(uSunDirView);
            vec3 H = normalize(V + L);

            float NdotL = max(dot(N, L), 0.0);
            float NdotV = max(dot(N, V), 0.001);
            float NdotH = max(dot(N, H), 0.0);

            vec3 F0 = mix(vec3(0.04), albedo, metallic);
            float D = distGGX(NdotH, roughness);
            float G = geomSmith(NdotV, NdotL, roughness);
            vec3 F = fresnelSchlick(max(dot(H, V), 0.0), F0);
            vec3 spec = (D * G * F) / max(4.0 * NdotV * NdotL, 0.001);
            vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);
            vec3 diffuse = kD * albedo / PI;

            // Secondary key rim light from upper-left to sculpt 3D cockpit silhouette
            vec3 L2 = normalize(vec3(-0.65, 0.55, 0.52));
            vec3 H2 = normalize(V + L2);
            float NdotL2 = max(dot(N, L2), 0.0);
            float spec2 = distGGX(max(dot(N, H2), 0.0), max(roughness, 0.18)) * 0.25;

            // Clear coat dielectric sheen (sharp secondary specular highlight)
            float coatD = distGGX(NdotH, 0.065);
            float coatF = 0.04 + 0.96 * pow(1.0 - max(dot(H, V), 0.0), 5.0);
            vec3 coatHighlight = uSunColor * (coatD * coatF * clearCoat * 0.34 * NdotL);

            float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
            vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi) * albedo * (1.0 - metallic * 0.42) * 1.12;

            vec3 color = ambient
                + (diffuse + spec) * uSunColor * NdotL * 1.75
                + (diffuse * 0.55 + vec3(spec2)) * uAmbientSky * NdotL2 * 1.25
                + coatHighlight;

            // Fake Fresnel environment reflection / real planar reflection sample on glossy parts
            float fresnelEnv = 0.08 + 0.92 * pow(1.0 - NdotV, 4.0);
            if (uReflectEnabled > 0.5 && (clearCoat > 0.35 || metallic > 0.6)) {
                vec3 R = reflect(-V, N);
                vec2 envUv = clamp(vec2(R.x * 0.45 + 0.5, 0.5 - R.y * 0.45), 0.02, 0.98);
                vec3 envCol = texture2D(uReflectTex, envUv).rgb;
                float envStrength = fresnelEnv * max(clearCoat * 0.52, metallic * 0.60);
                color = mix(color, envCol * mix(vec3(1.0), albedo * 1.25, metallic), envStrength);
            } else {
                // Smooth analytic sky-horizon reflection fallback
                vec3 R = reflect(-V, N);
                vec3 envCol = mix(uAmbientGround * 1.1, uAmbientSky * 1.45, smoothstep(-0.2, 0.6, R.y));
                color += envCol * fresnelEnv * (clearCoat * 0.35 + metallic * 0.45);
            }

            color += emissive;
            gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
        }
    """

    // =========================================================================
    // 5. Additive 3D Volumetric Gate Spotlight Cones
    // =========================================================================
    const val VOL_CONE_VS = """
        uniform mat4 uMvp;
        attribute vec3 aPos;
        attribute float aAlpha;
        varying float vAlpha;
        void main() {
            vAlpha = aAlpha;
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    const val VOL_CONE_FS = """
        precision mediump float;
        uniform vec3 uColor;
        varying float vAlpha;
        void main() {
            gl_FragColor = vec4(uColor * vAlpha, vAlpha);
        }
    """

    // =========================================================================
    // 6. Post-Process: Fullscreen Quad Vertex Shader
    // =========================================================================
    const val FULLSCREEN_VS = """
        attribute vec2 aPos;
        varying vec2 vUv;
        void main() {
            vUv = aPos * 0.5 + 0.5;
            gl_Position = vec4(aPos, 0.0, 1.0);
        }
    """

    // Bright-pass extract + radial volumetric light scattering (god-rays)
    const val BRIGHT_VOL_FS = """
        precision highp float;
        uniform sampler2D uSceneTex;
        uniform vec2 uSunScreenPos;
        uniform float uShaftIntensity;
        uniform vec3 uSunColor;
        varying vec2 vUv;

        void main() {
            vec3 scene = texture2D(uSceneTex, vUv).rgb;
            float luma = dot(scene, vec3(0.2126, 0.7152, 0.0722));
            vec3 bloom = scene * smoothstep(0.68, 0.98, luma) * 1.15;

            // Radial volumetric god-rays marching toward projected sun position
            vec2 delta = (uSunScreenPos - vUv) * (0.82 / 14.0);
            vec2 coord = vUv;
            float weight = 0.42;
            vec3 rays = vec3(0.0);
            for (int i = 0; i < 14; i++) {
                coord += delta;
                vec2 clamped = clamp(coord, 0.002, 0.998);
                vec3 s = texture2D(uSceneTex, clamped).rgb;
                float sl = dot(s, vec3(0.2126, 0.7152, 0.0722));
                rays += s * smoothstep(0.76, 0.99, sl) * weight;
                weight *= 0.89;
            }
            float sunInView = 1.0 - smoothstep(0.95, 1.9, length(uSunScreenPos - vec2(0.5)));
            vec3 outCol = bloom + rays * uSunColor * uShaftIntensity * sunInView * 0.24;
            gl_FragColor = vec4(clamp(outCol, 0.0, 1.0), 1.0);
        }
    """

    // Separable Gaussian Blur (5-tap weighted = smooth wide bloom halo)
    const val BLUR_FS = """
        precision highp float;
        uniform sampler2D uTex;
        uniform vec2 uDir;
        varying vec2 vUv;
        void main() {
            vec3 sum = texture2D(uTex, vUv).rgb * 0.227027;
            sum += texture2D(uTex, clamp(vUv + uDir * 1.3846, 0.002, 0.998)).rgb * 0.316216;
            sum += texture2D(uTex, clamp(vUv - uDir * 1.3846, 0.002, 0.998)).rgb * 0.316216;
            sum += texture2D(uTex, clamp(vUv + uDir * 3.2307, 0.002, 0.998)).rgb * 0.070270;
            sum += texture2D(uTex, clamp(vUv - uDir * 3.2307, 0.002, 0.998)).rgb * 0.070270;
            gl_FragColor = vec4(sum, 1.0);
        }
    """

    // Final Composite: Bloom + Volumetric + ACES Filmic Tone Mapping + Color Grading + Speed CA + Vignette
    const val COMPOSITE_FS = """
        precision highp float;
        uniform sampler2D uSceneTex;
        uniform sampler2D uBloomTex;
        uniform vec3 uGradeLift;
        uniform vec3 uGradeGain;
        uniform float uSaturation;
        uniform float uContrast;
        uniform float uExposure;
        uniform float uBloomStrength;
        uniform float uSpeedNorm;
        varying vec2 vUv;

        vec3 acesFilm(vec3 x) {
            float a = 2.51;
            float b = 0.03;
            float c = 2.43;
            float d = 0.59;
            float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        void main() {
            vec2 centered = vUv - 0.5;
            float edge = dot(centered, centered);

            // Subtle radial chromatic aberration at high downhill speed
            float ca = uSpeedNorm * 0.0042 * edge;
            vec3 scene;
            scene.r = texture2D(uSceneTex, clamp(vUv + centered * ca, 0.001, 0.999)).r;
            scene.g = texture2D(uSceneTex, vUv).g;
            scene.b = texture2D(uSceneTex, clamp(vUv - centered * ca, 0.001, 0.999)).b;

            vec3 bloom = texture2D(uBloomTex, vUv).rgb;
            vec3 hdr = (scene + bloom * uBloomStrength) * uExposure;

            // ACES Filmic tone mapping
            vec3 col = acesFilm(hdr);

            // Biome color grading: lift (shadows) / gain (highlights) / contrast / saturation
            col = clamp(col + uGradeLift * (1.0 - col), 0.0, 1.0);
            col = clamp(col * uGradeGain, 0.0, 1.0);
            col = clamp((col - 0.5) * uContrast + 0.5, 0.0, 1.0);
            float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
            col = clamp(mix(vec3(luma), col, uSaturation), 0.0, 1.0);

            // Subtle lens vignette
            float vig = 1.0 - smoothstep(0.26, 0.85, edge * 1.45) * 0.30;
            col *= vig;

            gl_FragColor = vec4(col, 1.0);
        }
    """
}
