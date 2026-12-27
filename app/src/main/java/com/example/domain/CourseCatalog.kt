package com.example.domain

import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.MutedStone
import com.example.ui.theme.NewsprintCream
import com.example.ui.theme.PaintAlpineCream
import com.example.ui.theme.PaintCobaltSteel
import com.example.ui.theme.PaintGlossRed
import com.example.ui.theme.PaintHazardVolt
import com.example.ui.theme.PaintRawCarbon
import com.example.ui.theme.PaintStealthOlive
import com.example.ui.theme.RaceVermilion
import com.example.ui.theme.TrailAmber
import com.example.ui.theme.TurfGreen

object CourseCatalog {

    val framePaints: List<SwatchOption> = listOf(
        SwatchOption("gloss_red", "GLOSS RED", PaintGlossRed),
        SwatchOption("raw_carbon", "RAW CARBON", PaintRawCarbon),
        SwatchOption("alpine_cream", "ALPINE CREAM", PaintAlpineCream),
        SwatchOption("hazard_volt", "HAZARD VOLT", PaintHazardVolt),
        SwatchOption("stealth_olive", "STEALTH OLIVE", PaintStealthOlive),
        SwatchOption("cobalt_steel", "COBALT STEEL", PaintCobaltSteel)
    )

    val helmetColors: List<SwatchOption> = listOf(
        SwatchOption("ink_black", "CARBON INK", InkCharcoal),
        SwatchOption("vermilion", "RACE RED", RaceVermilion),
        SwatchOption("cream", "BONE CREAM", NewsprintCream),
        SwatchOption("volt", "SIGNAL VOLT", PaintHazardVolt),
        SwatchOption("olive", "TRAIL OLIVE", PaintStealthOlive)
    )

    val gogglesColors: List<SwatchOption> = listOf(
        SwatchOption("amber_iridium", "AMBER GOLD", TrailAmber),
        SwatchOption("ruby_mirror", "RUBY LENS", RaceVermilion),
        SwatchOption("clear_smoke", "SMOKE CLEAR", MutedStone),
        SwatchOption("cobalt_ice", "COBALT ICE", PaintCobaltSteel),
        SwatchOption("volt_tint", "VOLT TINT", PaintHazardVolt)
    )

    val jerseyColors: List<SwatchOption> = listOf(
        SwatchOption("vermilion", "TEAM VERMILION", RaceVermilion),
        SwatchOption("ink_black", "STEALTH BLACK", InkCharcoal),
        SwatchOption("cream", "DUST CREAM", NewsprintCream),
        SwatchOption("alpine_green", "PINE GREEN", TurfGreen),
        SwatchOption("cobalt", "SLATE BLUE", PaintCobaltSteel)
    )

    val glovesColors: List<SwatchOption> = listOf(
        SwatchOption("cream_tan", "LEATHER TAN", NewsprintCream),
        SwatchOption("vermilion", "RACE RED", RaceVermilion),
        SwatchOption("ink_black", "CARBON GRIP", InkCharcoal),
        SwatchOption("amber", "HI-VIS AMBER", TrailAmber),
        SwatchOption("volt", "HAZARD VOLT", PaintHazardVolt)
    )

    fun paintById(id: String): SwatchOption = framePaints.firstOrNull { it.id == id } ?: framePaints.first()
    fun helmetById(id: String): SwatchOption = helmetColors.firstOrNull { it.id == id } ?: helmetColors.first()
    fun gogglesById(id: String): SwatchOption = gogglesColors.firstOrNull { it.id == id } ?: gogglesColors.first()
    fun jerseyById(id: String): SwatchOption = jerseyColors.firstOrNull { it.id == id } ?: jerseyColors.first()
    fun glovesById(id: String): SwatchOption = glovesColors.firstOrNull { it.id == id } ?: glovesColors.first()

    fun upgradeCost(currentLevel: Int): Int = when (currentLevel) {
        1 -> 250
        2 -> 500
        3 -> 900
        4 -> 1450
        else -> 0
    }

    val allCourses: List<CourseSpec> = listOf(
        // ALPINE SERIES
        CourseSpec(
            id = "vesper_pass",
            number = 1,
            name = "VESPER PASS",
            countryCode = "CHE",
            series = CourseSeries.ALPINE,
            difficulty = "SPORT",
            lengthMeters = 1030,
            dropMeters = 229,
            jumpCount = 8,
            latitude = 46.54,
            longitude = 7.98,
            biome = CourseBiome.ALPINE_RIDGE,
            seed = 101L,
            baseWidthMeters = 5.4f,
            averageSlopeDeg = 12.6f,
            technicality = 0.42f,
            unlockCost = 0,
            courseNotes = listOf(
                "Fast opening ridgeline rewards early pedaling.",
                "Carry speed through high-banked grass berms.",
                "Feather rear brake before the final scree drop."
            ),
            elevationProfile = listOf(1.0f, 0.92f, 0.85f, 0.76f, 0.69f, 0.56f, 0.45f, 0.34f, 0.22f, 0.08f, 0.0f)
        ),
        CourseSpec(
            id = "cedar_park",
            number = 2,
            name = "CEDAR PARK",
            countryCode = "CAN",
            series = CourseSeries.ALPINE,
            difficulty = "EXPERT",
            lengthMeters = 1040,
            dropMeters = 159,
            jumpCount = 10,
            latitude = 50.11,
            longitude = -122.95,
            biome = CourseBiome.PINE_FOREST,
            seed = 202L,
            baseWidthMeters = 5.0f,
            averageSlopeDeg = 9.4f,
            technicality = 0.58f,
            unlockCost = 350,
            courseNotes = listOf(
                "Rhythmic tabletop flow tucked under old-growth cedar.",
                "Watch root sections in Sector 2 for fork deflection.",
                "Skid cleanly to snap tight timber switchbacks."
            ),
            elevationProfile = listOf(1.0f, 0.94f, 0.86f, 0.79f, 0.65f, 0.55f, 0.47f, 0.30f, 0.18f, 0.08f, 0.0f)
        ),
        CourseSpec(
            id = "fault_line",
            number = 3,
            name = "FAULT LINE",
            countryCode = "JPN",
            series = CourseSeries.ALPINE,
            difficulty = "DOUBLE BLACK",
            lengthMeters = 1080,
            dropMeters = 276,
            jumpCount = 9,
            latitude = 36.65,
            longitude = 138.18,
            biome = CourseBiome.MUD_CHUTE,
            seed = 303L,
            baseWidthMeters = 4.6f,
            averageSlopeDeg = 14.3f,
            technicality = 0.74f,
            unlockCost = 550,
            courseNotes = listOf(
                "Heavy wet loam reduces lateral tire bite dramatically.",
                "Stay off the brakes across slick volcanic slab drops.",
                "Upgrade wheels & fork to tame the lower mud chute."
            ),
            elevationProfile = listOf(1.0f, 0.88f, 0.79f, 0.62f, 0.53f, 0.44f, 0.31f, 0.21f, 0.14f, 0.05f, 0.0f)
        ),
        CourseSpec(
            id = "la_scheggia",
            number = 11,
            name = "LA SCHEGGIA",
            countryCode = "ITA",
            series = CourseSeries.ALPINE,
            difficulty = "DOUBLE BLACK",
            lengthMeters = 770,
            dropMeters = 151,
            jumpCount = 7,
            latitude = 46.54,
            longitude = 12.13,
            biome = CourseBiome.DOLOMITE_CRAG,
            seed = 1111L,
            baseWidthMeters = 4.3f,
            averageSlopeDeg = 11.4f,
            technicality = 0.78f,
            unlockCost = 800,
            courseNotes = listOf(
                "Exposed Dolomite rock ledges punish sloppy lines.",
                "High-speed sprint exits into blind off-camber turns.",
                "Hold tight inside line through Sector 3 gates."
            ),
            elevationProfile = listOf(1.0f, 0.89f, 0.81f, 0.70f, 0.58f, 0.42f, 0.31f, 0.19f, 0.09f, 0.0f)
        ),

        // URBAN SERIES
        CourseSpec(
            id = "porto_sol",
            number = 4,
            name = "PORTO SOL",
            countryCode = "CHL",
            series = CourseSeries.URBAN,
            difficulty = "URBAN DH",
            lengthMeters = 1640,
            dropMeters = 230,
            jumpCount = 12,
            latitude = -33.05,
            longitude = -71.62,
            biome = CourseBiome.URBAN_COASTAL,
            seed = 404L,
            baseWidthMeters = 5.2f,
            averageSlopeDeg = 10.6f,
            technicality = 0.62f,
            unlockCost = 0,
            courseNotes = listOf(
                "Fast wooden drop ramps link rooftop alleyways.",
                "Cobblestone stair sets spike fork compression quickly.",
                "Keep momentum flowing out of the courtyard switchback."
            ),
            elevationProfile = listOf(1.0f, 0.90f, 0.83f, 0.75f, 0.67f, 0.58f, 0.49f, 0.38f, 0.28f, 0.15f, 0.0f)
        ),
        CourseSpec(
            id = "sierra_alta",
            number = 5,
            name = "SIERRA ALTA",
            countryCode = "CHL",
            series = CourseSeries.URBAN,
            difficulty = "PRO DH",
            lengthMeters = 1050,
            dropMeters = 252,
            jumpCount = 11,
            latitude = -33.45,
            longitude = -70.66,
            biome = CourseBiome.COASTAL_RIDGE,
            seed = 505L,
            baseWidthMeters = 4.9f,
            averageSlopeDeg = 13.5f,
            technicality = 0.68f,
            unlockCost = 450,
            courseNotes = listOf(
                "Dry sandy dust slides wide under heavy braking.",
                "Chain the ridge rollers to clear the canyon double.",
                "Modulate skid on the steep final harbor descent."
            ),
            elevationProfile = listOf(1.0f, 0.91f, 0.80f, 0.68f, 0.59f, 0.46f, 0.35f, 0.23f, 0.12f, 0.0f)
        ),
        CourseSpec(
            id = "scalavento",
            number = 10,
            name = "SCALAVENTO",
            countryCode = "ITA",
            series = CourseSeries.URBAN,
            difficulty = "PRO URBAN",
            lengthMeters = 860,
            dropMeters = 208,
            jumpCount = 9,
            latitude = 40.63,
            longitude = 14.60,
            biome = CourseBiome.OLD_TOWN_URBAN,
            seed = 1010L,
            baseWidthMeters = 4.5f,
            averageSlopeDeg = 13.7f,
            technicality = 0.76f,
            unlockCost = 700,
            courseNotes = listOf(
                "Steep stone ramps launch straight over narrow plazas.",
                "Tight walls leave zero room for drifting wide.",
                "Upgrade braking power to nail the piazza hairpins."
            ),
            elevationProfile = listOf(1.0f, 0.87f, 0.74f, 0.62f, 0.51f, 0.39f, 0.28f, 0.16f, 0.07f, 0.0f)
        ),

        // PRO SERIES
        CourseSpec(
            id = "slate_rift",
            number = 6,
            name = "SLATE RIFT",
            countryCode = "NZL",
            series = CourseSeries.PRO,
            difficulty = "PRO DH",
            lengthMeters = 1850,
            dropMeters = 457,
            jumpCount = 14,
            latitude = -45.03,
            longitude = 168.66,
            biome = CourseBiome.ALPINE_SLATE,
            seed = 606L,
            baseWidthMeters = 4.8f,
            averageSlopeDeg = 14.2f,
            technicality = 0.80f,
            unlockCost = 650,
            courseNotes = listOf(
                "Long endurance plunge with massive speed potential.",
                "Wet slate gullies demand smooth steering transitions.",
                "Commit early to the big valley booters."
            ),
            elevationProfile = listOf(1.0f, 0.90f, 0.82f, 0.71f, 0.60f, 0.48f, 0.36f, 0.25f, 0.14f, 0.06f, 0.0f)
        ),
        CourseSpec(
            id = "alto_seco",
            number = 7,
            name = "ALTO SECO",
            countryCode = "ZAF",
            series = CourseSeries.PRO,
            difficulty = "PRO DH",
            lengthMeters = 2150,
            dropMeters = 459,
            jumpCount = 15,
            latitude = -33.92,
            longitude = 18.42,
            biome = CourseBiome.DESERT_CANYON,
            seed = 707L,
            baseWidthMeters = 5.0f,
            averageSlopeDeg = 12.8f,
            technicality = 0.82f,
            unlockCost = 850,
            courseNotes = listOf(
                "Longest trail on the circuit — sun-baked scree & dust.",
                "Sustain high cadence across fast plateau connectors.",
                "Protect your shock on towering desert drop-offs."
            ),
            elevationProfile = listOf(1.0f, 0.93f, 0.85f, 0.77f, 0.64f, 0.54f, 0.41f, 0.30f, 0.19f, 0.09f, 0.0f)
        ),
        CourseSpec(
            id = "struggle",
            number = 8,
            name = "STRUGGLE",
            countryCode = "CZE",
            series = CourseSeries.PRO,
            difficulty = "DOUBLE BLACK",
            lengthMeters = 420,
            dropMeters = 96,
            jumpCount = 5,
            latitude = 50.07,
            longitude = 14.43,
            biome = CourseBiome.ROOT_TECHNICAL,
            seed = 808L,
            baseWidthMeters = 4.1f,
            averageSlopeDeg = 13.0f,
            technicality = 0.90f,
            unlockCost = 950,
            courseNotes = listOf(
                "Relentless sprint through exposed boulders and roots.",
                "Every half-second counts on this brutal short track.",
                "Precision skids win the rock-bowl switchbacks."
            ),
            elevationProfile = listOf(1.0f, 0.85f, 0.70f, 0.55f, 0.41f, 0.25f, 0.10f, 0.0f)
        ),
        CourseSpec(
            id = "knife_edge",
            number = 9,
            name = "KNIFE EDGE",
            countryCode = "USA",
            series = CourseSeries.PRO,
            difficulty = "FREERIDE",
            lengthMeters = 580,
            dropMeters = 195,
            jumpCount = 6,
            latitude = 37.20,
            longitude = -112.98,
            biome = CourseBiome.KNIFE_EDGE,
            seed = 909L,
            baseWidthMeters = 4.0f,
            averageSlopeDeg = 18.6f,
            technicality = 0.94f,
            unlockCost = 1150,
            courseNotes = listOf(
                "Vertiginous sandstone spine with extreme drop angle.",
                "Zero margin for error — stay centered on cliff lips.",
                "Huge air time off the final red-rock canyon gap."
            ),
            elevationProfile = listOf(1.0f, 0.86f, 0.69f, 0.52f, 0.37f, 0.22f, 0.11f, 0.0f)
        )
    )

    val indexSortedCourses: List<CourseSpec> = allCourses.sortedBy { it.number }

    fun coursesForSeries(series: CourseSeries): List<CourseSpec> =
        allCourses.filter { it.series == series }.sortedBy { it.number }

    fun courseById(id: String): CourseSpec =
        allCourses.firstOrNull { it.id == id } ?: allCourses.first()

    fun nextCourseToUnlock(completedCourseId: String, currentUnlocked: Set<String>): CourseSpec? {
        val completed = courseById(completedCourseId)
        val sameSeries = coursesForSeries(completed.series)
        val nextInSeries = sameSeries.firstOrNull { it.id !in currentUnlocked }
        if (nextInSeries != null) return nextInSeries
        return allCourses.sortedBy { it.number }.firstOrNull { it.id !in currentUnlocked }
    }
}
