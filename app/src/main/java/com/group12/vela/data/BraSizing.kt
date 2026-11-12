package com.group12.vela.data

import kotlin.math.roundToInt

/**
 * Bra-size estimate for the "My information" screen, and the imaging depth it suggests.
 *
 * As the screen itself says: sizing varies by brand, and this is an estimate used only to give
 * the scan a sensible starting depth. It is not a clinical measurement.
 */
object BraSizing {
    /** Cup letters by the difference (inches) between full bust and underbust: 0, 1, 2 ... */
    val CUPS = listOf("AA", "A", "B", "C", "D", "DD", "DDD", "G", "H")

    fun cmToInches(cm: Double): Double = cm / 2.54

    /**
     * US sizing: band = underbust rounded to a whole inch, plus 2 (or plus 3 if odd) so the band
     * is even; cup from bust minus underbust. Example from the Figma screen: 32 / 35 -> 34C.
     *
     * @return null when the measurements do not make sense.
     */
    fun suggest(underbustInches: Double, bustInches: Double): String? {
        if (underbustInches.isNaN() || bustInches.isNaN()) return null
        if (underbustInches < 20.0 || underbustInches > 60.0) return null
        if (bustInches < underbustInches || bustInches > underbustInches + 15.0) return null
        val under = underbustInches.roundToInt()
        val band = if (under % 2 == 0) under + 2 else under + 3
        val difference = (bustInches - underbustInches).roundToInt()
        val cup = CUPS[difference.coerceIn(0, CUPS.size - 1)]
        return "$band$cup"
    }

    /** Position of the cup letter in [CUPS] for a size such as "34C", or null if unreadable. */
    fun cupIndex(size: String): Int? {
        val match = Regex("^\\s*(\\d{2})\\s*([A-Za-z]{1,3})\\s*$").find(size) ?: return null
        val letters = match.groupValues[2].uppercase()
        val normalized = when (letters) {
            "E" -> "DD"
            "F" -> "DDD"
            else -> letters
        }
        val index = CUPS.indexOf(normalized)
        return if (index >= 0) index else null
    }

    /**
     * Starting imaging depth in millimetres. Automated breast ultrasound uses about 3.5 cm for
     * the smallest size setting up to 6 cm for the largest (reference 2 in the Nov 11 deck);
     * this spreads the cup sizes across that range. Unknown size -> the middle, 45 mm.
     */
    fun suggestedDepthMm(size: String?): Int {
        val index = if (size == null) null else cupIndex(size)
        return when {
            index == null -> 45
            index <= 1 -> 35
            index == 2 -> 40
            index == 3 -> 45
            index == 4 -> 50
            index == 5 -> 55
            else -> 60
        }
    }
}
