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
    val buildingColors: List<FloatArray>
)

object BiomePalette {
    fun forBiome(biome: CourseBiome): BiomeVisuals = when (biome) {
        CourseBiome.ALPINE_RIDGE -> BiomeVisuals(
            skyTop = rgb(0.24f, 0.44f, 0.68f),
            skyHorizon = rgb(0.70f, 0.78f, 0.86f),
            fogColor = rgb(0.64f, 0.73f, 0.81f),
            trailBase = rgb(0.56f, 0.46f, 0.34f),
            grassSide = rgb(0.28f, 0.44f, 0.21f),
            treeColor = rgb(0.14f, 0.29f, 0.16f),
            rockColor = rgb(0.46f, 0.45f, 0.44f),
            buildingColors = listOf(rgb(0.62f, 0.56f, 0.48f))
        )
        CourseBiome.PINE_FOREST -> BiomeVisuals(
            skyTop = rgb(0.20f, 0.36f, 0.42f),
            skyHorizon = rgb(0.56f, 0.66f, 0.58f),
            fogColor = rgb(0.46f, 0.54f, 0.46f),
            trailBase = rgb(0.42f, 0.31f, 0.21f),
            grassSide = rgb(0.19f, 0.32f, 0.14f),
            treeColor = rgb(0.09f, 0.22f, 0.12f),
            rockColor = rgb(0.35f, 0.36f, 0.33f),
            buildingColors = listOf(rgb(0.42f, 0.34f, 0.24f))
        )
        CourseBiome.MUD_CHUTE -> BiomeVisuals(
            skyTop = rgb(0.22f, 0.26f, 0.31f),
            skyHorizon = rgb(0.48f, 0.52f, 0.54f),
            fogColor = rgb(0.42f, 0.46f, 0.47f),
            trailBase = rgb(0.31f, 0.22f, 0.16f),
            grassSide = rgb(0.20f, 0.28f, 0.16f),
            treeColor = rgb(0.11f, 0.20f, 0.13f),
            rockColor = rgb(0.29f, 0.29f, 0.30f),
            buildingColors = listOf(rgb(0.36f, 0.33f, 0.30f))
        )
        CourseBiome.URBAN_COASTAL, CourseBiome.OLD_TOWN_URBAN -> BiomeVisuals(
            skyTop = rgb(0.26f, 0.52f, 0.80f),
            skyHorizon = rgb(0.84f, 0.80f, 0.72f),
            fogColor = rgb(0.76f, 0.76f, 0.72f),
            trailBase = rgb(0.48f, 0.46f, 0.43f),
            grassSide = rgb(0.32f, 0.38f, 0.24f),
            treeColor = rgb(0.22f, 0.36f, 0.18f),
            rockColor = rgb(0.54f, 0.50f, 0.46f),
            buildingColors = listOf(
                rgb(0.82f, 0.72f, 0.56f),
                rgb(0.78f, 0.46f, 0.34f),
                rgb(0.58f, 0.66f, 0.72f),
                rgb(0.86f, 0.81f, 0.70f)
            )
        )
        CourseBiome.COASTAL_RIDGE -> BiomeVisuals(
            skyTop = rgb(0.30f, 0.48f, 0.70f),
            skyHorizon = rgb(0.82f, 0.76f, 0.66f),
            fogColor = rgb(0.74f, 0.70f, 0.62f),
            trailBase = rgb(0.62f, 0.49f, 0.33f),
            grassSide = rgb(0.38f, 0.40f, 0.21f),
            treeColor = rgb(0.20f, 0.30f, 0.15f),
            rockColor = rgb(0.52f, 0.46f, 0.38f),
            buildingColors = listOf(rgb(0.76f, 0.66f, 0.54f))
        )
        CourseBiome.ALPINE_SLATE -> BiomeVisuals(
            skyTop = rgb(0.26f, 0.38f, 0.54f),
            skyHorizon = rgb(0.66f, 0.72f, 0.78f),
            fogColor = rgb(0.58f, 0.64f, 0.70f),
            trailBase = rgb(0.39f, 0.37f, 0.36f),
            grassSide = rgb(0.28f, 0.36f, 0.20f),
            treeColor = rgb(0.14f, 0.25f, 0.16f),
            rockColor = rgb(0.34f, 0.36f, 0.40f),
            buildingColors = listOf(rgb(0.50f, 0.52f, 0.54f))
        )
        CourseBiome.DESERT_CANYON, CourseBiome.KNIFE_EDGE -> BiomeVisuals(
            skyTop = rgb(0.38f, 0.52f, 0.74f),
            skyHorizon = rgb(0.89f, 0.71f, 0.54f),
            fogColor = rgb(0.82f, 0.66f, 0.50f),
            trailBase = rgb(0.71f, 0.52f, 0.35f),
            grassSide = rgb(0.60f, 0.39f, 0.24f),
            treeColor = rgb(0.36f, 0.38f, 0.22f),
            rockColor = rgb(0.58f, 0.34f, 0.22f),
            buildingColors = listOf(rgb(0.74f, 0.56f, 0.40f))
        )
        CourseBiome.ROOT_TECHNICAL -> BiomeVisuals(
            skyTop = rgb(0.22f, 0.34f, 0.28f),
            skyHorizon = rgb(0.52f, 0.60f, 0.48f),
            fogColor = rgb(0.42f, 0.49f, 0.39f),
            trailBase = rgb(0.36f, 0.27f, 0.18f),
            grassSide = rgb(0.20f, 0.31f, 0.13f),
            treeColor = rgb(0.10f, 0.22f, 0.10f),
            rockColor = rgb(0.40f, 0.38f, 0.34f),
            buildingColors = listOf(rgb(0.45f, 0.38f, 0.30f))
        )
        CourseBiome.DOLOMITE_CRAG -> BiomeVisuals(
            skyTop = rgb(0.22f, 0.42f, 0.72f),
            skyHorizon = rgb(0.76f, 0.80f, 0.88f),
            fogColor = rgb(0.68f, 0.74f, 0.82f),
            trailBase = rgb(0.60f, 0.56f, 0.48f),
            grassSide = rgb(0.34f, 0.44f, 0.24f),
            treeColor = rgb(0.16f, 0.28f, 0.18f),
            rockColor = rgb(0.66f, 0.64f, 0.60f),
            buildingColors = listOf(rgb(0.70f, 0.66f, 0.60f))
        )
    }

    private fun rgb(r: Float, g: Float, b: Float) = floatArrayOf(r, g, b)
}
