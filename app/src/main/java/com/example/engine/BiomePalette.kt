package com.example.engine

import com.example.domain.CourseBiome

data class BiomeVisuals(
    val skyTop: FloatArray,
    val skyHorizon: FloatArray,
    val fogColor: FloatArray,
    val trailBase: FloatArray,
    val grassSide: FloatArray,
    val treeColor: FloatArray,
    val rockColor: FloatArray,
    val buildingColors: List<FloatArray>,
    val sunDir: FloatArray,
    val sunColor: FloatArray,
    val sunShaftIntensity: Float,
    val ambientSky: FloatArray,
    val ambientGround: FloatArray,
    val emissiveAccent: FloatArray,
    val wetness: Float,
    val gradeLift: FloatArray,
    val gradeGain: FloatArray,
    val saturation: Float,
    val contrast: Float,
    val exposure: Float
)

object BiomePalette {
    fun forBiome(biome: CourseBiome): BiomeVisuals = when (biome) {
        CourseBiome.ALPINE_RIDGE -> BiomeVisuals(
            skyTop = rgb(0.16f, 0.36f, 0.66f),
            skyHorizon = rgb(0.76f, 0.82f, 0.89f),
            fogColor = rgb(0.64f, 0.74f, 0.84f),
            trailBase = rgb(0.56f, 0.45f, 0.33f),
            grassSide = rgb(0.24f, 0.42f, 0.19f),
            treeColor = rgb(0.12f, 0.28f, 0.15f),
            rockColor = rgb(0.46f, 0.46f, 0.48f),
            buildingColors = listOf(rgb(0.66f, 0.60f, 0.52f)),
            sunDir = norm(0.42f, 0.34f, 0.84f),
            sunColor = rgb(1.0f, 0.90f, 0.72f),
            sunShaftIntensity = 0.48f,
            ambientSky = rgb(0.32f, 0.46f, 0.66f),
            ambientGround = rgb(0.20f, 0.18f, 0.14f),
            emissiveAccent = rgb(1.0f, 0.36f, 0.12f),
            wetness = 0.26f,
            gradeLift = rgb(-0.01f, 0.00f, 0.025f),
            gradeGain = rgb(1.05f, 1.01f, 0.95f),
            saturation = 1.14f,
            contrast = 1.08f,
            exposure = 1.08f
        )
        CourseBiome.PINE_FOREST -> BiomeVisuals(
            skyTop = rgb(0.13f, 0.28f, 0.34f),
            skyHorizon = rgb(0.54f, 0.66f, 0.56f),
            fogColor = rgb(0.42f, 0.52f, 0.44f),
            trailBase = rgb(0.40f, 0.29f, 0.19f),
            grassSide = rgb(0.15f, 0.29f, 0.12f),
            treeColor = rgb(0.08f, 0.20f, 0.11f),
            rockColor = rgb(0.34f, 0.36f, 0.34f),
            buildingColors = listOf(rgb(0.42f, 0.34f, 0.24f)),
            sunDir = norm(-0.36f, 0.38f, 0.85f),
            sunColor = rgb(0.95f, 0.92f, 0.68f),
            sunShaftIntensity = 0.62f,
            ambientSky = rgb(0.24f, 0.38f, 0.34f),
            ambientGround = rgb(0.14f, 0.16f, 0.10f),
            emissiveAccent = rgb(1.0f, 0.72f, 0.18f),
            wetness = 0.42f,
            gradeLift = rgb(-0.015f, 0.01f, 0.015f),
            gradeGain = rgb(1.02f, 1.05f, 0.93f),
            saturation = 1.18f,
            contrast = 1.10f,
            exposure = 1.12f
        )
        CourseBiome.MUD_CHUTE -> BiomeVisuals(
            skyTop = rgb(0.16f, 0.21f, 0.28f),
            skyHorizon = rgb(0.46f, 0.50f, 0.54f),
            fogColor = rgb(0.38f, 0.42f, 0.45f),
            trailBase = rgb(0.28f, 0.19f, 0.13f),
            grassSide = rgb(0.18f, 0.26f, 0.14f),
            treeColor = rgb(0.10f, 0.19f, 0.12f),
            rockColor = rgb(0.28f, 0.29f, 0.31f),
            buildingColors = listOf(rgb(0.36f, 0.33f, 0.30f)),
            sunDir = norm(0.28f, 0.46f, 0.84f),
            sunColor = rgb(0.86f, 0.90f, 0.98f),
            sunShaftIntensity = 0.36f,
            ambientSky = rgb(0.26f, 0.32f, 0.40f),
            ambientGround = rgb(0.14f, 0.11f, 0.09f),
            emissiveAccent = rgb(1.0f, 0.42f, 0.14f),
            wetness = 0.78f,
            gradeLift = rgb(-0.01f, 0.005f, 0.03f),
            gradeGain = rgb(0.97f, 1.00f, 1.05f),
            saturation = 1.06f,
            contrast = 1.14f,
            exposure = 1.18f
        )
        CourseBiome.URBAN_COASTAL, CourseBiome.OLD_TOWN_URBAN -> BiomeVisuals(
            skyTop = rgb(0.18f, 0.44f, 0.78f),
            skyHorizon = rgb(0.92f, 0.78f, 0.62f),
            fogColor = rgb(0.78f, 0.72f, 0.66f),
            trailBase = rgb(0.46f, 0.44f, 0.42f),
            grassSide = rgb(0.28f, 0.35f, 0.22f),
            treeColor = rgb(0.19f, 0.34f, 0.16f),
            rockColor = rgb(0.52f, 0.48f, 0.44f),
            buildingColors = listOf(
                rgb(0.82f, 0.70f, 0.54f),
                rgb(0.78f, 0.42f, 0.30f),
                rgb(0.54f, 0.64f, 0.72f),
                rgb(0.86f, 0.80f, 0.68f)
            ),
            sunDir = norm(0.48f, 0.26f, 0.84f),
            sunColor = rgb(1.0f, 0.82f, 0.56f),
            sunShaftIntensity = 0.58f,
            ambientSky = rgb(0.34f, 0.46f, 0.64f),
            ambientGround = rgb(0.26f, 0.20f, 0.16f),
            emissiveAccent = rgb(1.0f, 0.78f, 0.32f),
            wetness = 0.52f,
            gradeLift = rgb(0.01f, 0.00f, 0.02f),
            gradeGain = rgb(1.08f, 1.01f, 0.92f),
            saturation = 1.20f,
            contrast = 1.12f,
            exposure = 1.08f
        )
        CourseBiome.COASTAL_RIDGE -> BiomeVisuals(
            skyTop = rgb(0.20f, 0.40f, 0.68f),
            skyHorizon = rgb(0.88f, 0.76f, 0.62f),
            fogColor = rgb(0.76f, 0.68f, 0.58f),
            trailBase = rgb(0.62f, 0.48f, 0.32f),
            grassSide = rgb(0.36f, 0.39f, 0.20f),
            treeColor = rgb(0.18f, 0.29f, 0.14f),
            rockColor = rgb(0.52f, 0.45f, 0.37f),
            buildingColors = listOf(rgb(0.76f, 0.66f, 0.54f)),
            sunDir = norm(-0.46f, 0.28f, 0.84f),
            sunColor = rgb(1.0f, 0.84f, 0.58f),
            sunShaftIntensity = 0.55f,
            ambientSky = rgb(0.34f, 0.44f, 0.60f),
            ambientGround = rgb(0.26f, 0.20f, 0.14f),
            emissiveAccent = rgb(1.0f, 0.44f, 0.14f),
            wetness = 0.22f,
            gradeLift = rgb(0.015f, 0.005f, 0.015f),
            gradeGain = rgb(1.07f, 1.01f, 0.92f),
            saturation = 1.16f,
            contrast = 1.08f,
            exposure = 1.06f
        )
        CourseBiome.ALPINE_SLATE -> BiomeVisuals(
            skyTop = rgb(0.18f, 0.31f, 0.48f),
            skyHorizon = rgb(0.66f, 0.74f, 0.82f),
            fogColor = rgb(0.54f, 0.62f, 0.70f),
            trailBase = rgb(0.38f, 0.36f, 0.36f),
            grassSide = rgb(0.24f, 0.33f, 0.18f),
            treeColor = rgb(0.12f, 0.24f, 0.15f),
            rockColor = rgb(0.34f, 0.37f, 0.42f),
            buildingColors = listOf(rgb(0.50f, 0.52f, 0.54f)),
            sunDir = norm(0.30f, 0.38f, 0.87f),
            sunColor = rgb(0.92f, 0.95f, 1.0f),
            sunShaftIntensity = 0.44f,
            ambientSky = rgb(0.28f, 0.38f, 0.52f),
            ambientGround = rgb(0.16f, 0.16f, 0.18f),
            emissiveAccent = rgb(1.0f, 0.32f, 0.10f),
            wetness = 0.46f,
            gradeLift = rgb(-0.015f, 0.00f, 0.03f),
            gradeGain = rgb(0.98f, 1.01f, 1.06f),
            saturation = 1.08f,
            contrast = 1.12f,
            exposure = 1.12f
        )
        CourseBiome.DESERT_CANYON, CourseBiome.KNIFE_EDGE -> BiomeVisuals(
            skyTop = rgb(0.26f, 0.42f, 0.68f),
            skyHorizon = rgb(0.94f, 0.68f, 0.46f),
            fogColor = rgb(0.84f, 0.62f, 0.44f),
            trailBase = rgb(0.72f, 0.50f, 0.32f),
            grassSide = rgb(0.58f, 0.36f, 0.21f),
            treeColor = rgb(0.34f, 0.36f, 0.20f),
            rockColor = rgb(0.60f, 0.33f, 0.20f),
            buildingColors = listOf(rgb(0.74f, 0.56f, 0.40f)),
            sunDir = norm(0.50f, 0.24f, 0.83f),
            sunColor = rgb(1.0f, 0.78f, 0.48f),
            sunShaftIntensity = 0.64f,
            ambientSky = rgb(0.36f, 0.40f, 0.54f),
            ambientGround = rgb(0.32f, 0.18f, 0.11f),
            emissiveAccent = rgb(1.0f, 0.52f, 0.12f),
            wetness = 0.14f,
            gradeLift = rgb(0.02f, 0.005f, -0.01f),
            gradeGain = rgb(1.10f, 1.00f, 0.88f),
            saturation = 1.24f,
            contrast = 1.14f,
            exposure = 1.06f
        )
        CourseBiome.ROOT_TECHNICAL -> BiomeVisuals(
            skyTop = rgb(0.14f, 0.26f, 0.22f),
            skyHorizon = rgb(0.52f, 0.62f, 0.46f),
            fogColor = rgb(0.38f, 0.46f, 0.36f),
            trailBase = rgb(0.34f, 0.25f, 0.16f),
            grassSide = rgb(0.17f, 0.28f, 0.11f),
            treeColor = rgb(0.08f, 0.20f, 0.09f),
            rockColor = rgb(0.38f, 0.37f, 0.33f),
            buildingColors = listOf(rgb(0.45f, 0.38f, 0.30f)),
            sunDir = norm(-0.32f, 0.36f, 0.87f),
            sunColor = rgb(0.94f, 0.90f, 0.64f),
            sunShaftIntensity = 0.60f,
            ambientSky = rgb(0.22f, 0.34f, 0.28f),
            ambientGround = rgb(0.12f, 0.14f, 0.09f),
            emissiveAccent = rgb(1.0f, 0.66f, 0.16f),
            wetness = 0.54f,
            gradeLift = rgb(-0.015f, 0.015f, 0.01f),
            gradeGain = rgb(1.02f, 1.06f, 0.90f),
            saturation = 1.16f,
            contrast = 1.12f,
            exposure = 1.14f
        )
        CourseBiome.DOLOMITE_CRAG -> BiomeVisuals(
            skyTop = rgb(0.16f, 0.36f, 0.68f),
            skyHorizon = rgb(0.80f, 0.82f, 0.88f),
            fogColor = rgb(0.68f, 0.74f, 0.82f),
            trailBase = rgb(0.60f, 0.56f, 0.48f),
            grassSide = rgb(0.30f, 0.42f, 0.22f),
            treeColor = rgb(0.14f, 0.26f, 0.16f),
            rockColor = rgb(0.66f, 0.64f, 0.60f),
            buildingColors = listOf(rgb(0.70f, 0.66f, 0.60f)),
            sunDir = norm(0.36f, 0.36f, 0.86f),
            sunColor = rgb(1.0f, 0.94f, 0.84f),
            sunShaftIntensity = 0.50f,
            ambientSky = rgb(0.32f, 0.44f, 0.64f),
            ambientGround = rgb(0.22f, 0.21f, 0.18f),
            emissiveAccent = rgb(1.0f, 0.34f, 0.12f),
            wetness = 0.28f,
            gradeLift = rgb(0.00f, 0.005f, 0.025f),
            gradeGain = rgb(1.04f, 1.02f, 0.98f),
            saturation = 1.12f,
            contrast = 1.10f,
            exposure = 1.06f
        )
    }

    private fun rgb(r: Float, g: Float, b: Float) = floatArrayOf(r, g, b)

    private fun norm(x: Float, y: Float, z: Float): FloatArray {
        val l = kotlin.math.sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f)
        return floatArrayOf(x / l, y / l, z / l)
    }
}
