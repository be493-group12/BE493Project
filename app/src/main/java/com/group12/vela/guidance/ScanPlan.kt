package com.group12.vela.guidance

enum class BreastSide(val label: String) {
    LEFT("Left breast"),
    RIGHT("Right breast"),
}

enum class RegionKind { RADIAL, RETROAREOLAR, AXILLARY_TAIL }

/** One thing the patient is asked to scan. */
data class ScanRegion(
    val id: String,
    val kind: RegionKind,
    /** 1..12 for the clock-face sweeps, 0 for the two extra regions. */
    val clockHour: Int,
    val title: String,
    /** Where this is on the body in everyday words ("upper outer"), shown next to the title. */
    val place: String,
    val instruction: String,
    val tip: String,
    /** How long the probe must spend on this region with good contact and speed. */
    val requiredMs: Long,
)

/**
 * The scanning protocol, taken from the team's ultrasound-technique research (Oct 28 deck):
 * radial "clock" sweeps from the outer edge to the nipple, then the area behind the nipple
 * (which needs an angled probe because the nipple casts a shadow), then the axillary tail
 * (armpit down to the upper outer quadrant, where about half of breast cancers start).
 */
object ScanPlan {
    const val RADIAL_MS = 5000L
    const val RETROAREOLAR_MS = 4000L
    const val AXILLARY_TAIL_MS = 6000L

    /** Clock positions in the order they are scanned: 12, 1, 2 ... 11. */
    val HOURS = listOf(12, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)

    /**
     * Angle of a clock hour on screen, in degrees, with 0 = pointing right and positive =
     * clockwise (the convention Compose's Canvas uses). 12 o'clock is straight up (-90).
     */
    fun angleDegrees(hour: Int): Float = (hour % 12) * 30f - 90f

    /**
     * The clock face is drawn as if you were facing the patient, so 3 o'clock is on the
     * patient's left. The upper OUTER quadrant is therefore 12-3 on the left breast and
     * 9-12 on the right breast.
     */
    fun isUpperOuter(side: BreastSide, hour: Int): Boolean = when (side) {
        BreastSide.LEFT -> hour == 12 || hour in 1..3
        BreastSide.RIGHT -> hour in 9..12
    }

    /** Clock hour that points straight out toward the arm on this side. */
    fun outerHour(side: BreastSide): Int = if (side == BreastSide.LEFT) 3 else 9

    /** Direction (clock hour) the armpit lies in for this breast. */
    fun axillaHour(side: BreastSide): Int = if (side == BreastSide.LEFT) 2 else 10

    /**
     * Where a clock hour is on the body, in everyday words. Clock numbers alone are easy to
     * get backwards when you are looking down at yourself; "outer side, toward your arm" is not.
     */
    fun placeWords(side: BreastSide, hour: Int): String {
        val outer = outerHour(side)
        val inner = if (outer == 3) 9 else 3
        return when (hour) {
            12 -> "top"
            6 -> "bottom"
            outer -> "outer side, toward your arm"
            inner -> "inner side, toward your breastbone"
            else -> {
                val upper = hour == 1 || hour == 2 || hour == 10 || hour == 11
                val onThreeSide = hour in 1..5
                val isOuter = (outer == 3) == onThreeSide
                (if (upper) "upper " else "lower ") + (if (isOuter) "outer" else "inner")
            }
        }
    }

    fun regions(side: BreastSide): List<ScanRegion> {
        val list = ArrayList<ScanRegion>()
        for (hour in HOURS) {
            val upper = hour >= 10 || hour <= 2
            val lower = hour in 4..8
            val tip = when {
                isUpperOuter(side, hour) && upper ->
                    "Raise this arm above your head so the tissue lies flat. This is the upper outer area, so take your time here."
                upper -> "Raise this arm above your head so the tissue lies flat."
                lower -> "Lift the breast gently with your free hand and sweep underneath."
                else -> "Keep each pass slow and straight, and slightly overlap the sweep before it."
            }
            val place = placeWords(side, hour)
            list += ScanRegion(
                id = "clock-$hour",
                kind = RegionKind.RADIAL,
                clockHour = hour,
                title = "$hour o'clock",
                place = place,
                instruction = "Place the probe at the outer edge at $hour o'clock ($place) and glide in a straight line to the nipple.",
                tip = tip,
                requiredMs = RADIAL_MS,
            )
        }
        list += ScanRegion(
            id = "retroareolar",
            kind = RegionKind.RETROAREOLAR,
            clockHour = 0,
            title = "Behind the nipple",
            place = "centre",
            instruction = "Rest the probe right beside the nipple and tilt it so it points underneath. Rock it slowly from side to side.",
            tip = "The nipple casts a shadow straight below it. Angling the probe is what lets it see behind.",
            requiredMs = RETROAREOLAR_MS,
        )
        list += ScanRegion(
            id = "axillary-tail",
            kind = RegionKind.AXILLARY_TAIL,
            clockHour = 0,
            title = "Armpit to upper breast",
            place = "armpit side",
            instruction = "Start in the armpit and glide slowly down to the upper outer part of the breast.",
            tip = "Keep your arm raised. Breast tissue reaches up toward the armpit, so this pass matters.",
            requiredMs = AXILLARY_TAIL_MS,
        )
        return list
    }
}
