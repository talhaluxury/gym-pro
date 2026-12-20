package com.gympro.app.domain.logic

/**
 * Original vector anatomy illustration (drawn for Gym Pro; no third-party artwork, nothing to license).
 *
 * Coordinate space: a [WIDTH] x [HEIGHT] box, centre line x = 100. Paths use ONLY absolute M, L, C and Z commands.
 * A shape with `mirrored = true` describes the right half of the picture and is reflected across x = 100 for the other half.
 * The same figure outline is used for the front and back views; only the muscle regions differ.
 * It is a simplified learning diagram, not a medical image.
 */
object AnatomyArt {
    const val WIDTH = 200f
    const val HEIGHT = 420f

    /** Right half of the body outline (arm, torso and leg); mirror it for the left half. */
    const val SILHOUETTE_HALF =
        "M100 48 L108 48 C108 54 108 58 112 61 C122 64 134 64 142 70 C152 74 158 86 158 100 C158 120 157 136 156 150 C156 168 157 182 158 198 C158 210 160 220 158 228 C154 234 148 234 146 226 C146 214 146 200 146 186 C145 170 144 154 142 140 C141 126 140 112 138 98 C134 112 132 130 129 150 C127 164 128 178 132 192 C136 204 138 214 138 226 C140 250 140 275 138 300 C137 320 136 340 136 360 C136 380 137 395 138 405 L140 412 C140 417 128 417 120 414 L118 405 C117 390 115 370 114 350 C112 330 111 315 109 300 C106 275 104 250 102 232 L100 226 Z"
    /** Right half of the head. */
    const val HEAD_HALF = "M100 10 C109 10 115 19 115 30 C115 41 108 49 100 49 Z"

    /** Decorative, non-selectable strokes drawn on the front view (linea alba and ab segments). */
    val FRONT_DETAIL_LINES = listOf("M100 112 L100 176", "M88 128 L112 128", "M88 144 L112 144", "M89 160 L111 160")

    class Shape(val muscle: BodyMuscle, val front: Boolean, val back: Boolean, val mirrored: Boolean, val d: String) {
        fun visibleOn(side: BodySide) = if (side == BodySide.FRONT) front else back
    }

    /** Back-to-front draw order; hit-testing walks it in reverse so the shape drawn last wins an overlap. */
    val shapes: List<Shape> = listOf(
        Shape(BodyMuscle.TRAPS, front = false, back = true, mirrored = true,
            d = "M100 52 L108 54 C112 60 124 64 138 70 C132 82 120 92 110 98 L100 118 Z"),
        Shape(BodyMuscle.LATS, front = false, back = true, mirrored = true,
            d = "M111 102 C120 96 130 94 135 100 C134 120 131 140 127 160 L113 162 C109 142 109 122 111 102 Z"),
        Shape(BodyMuscle.LOWER_BACK, front = false, back = true, mirrored = false,
            d = "M91 124 C96 120 104 120 109 124 L113 178 C106 184 94 184 87 178 Z"),
        Shape(BodyMuscle.GLUTES, front = false, back = true, mirrored = true,
            d = "M102 186 C112 182 128 184 136 194 C140 208 136 222 126 229 C114 233 104 229 102 219 Z"),
        Shape(BodyMuscle.HAMSTRINGS, front = false, back = true, mirrored = true,
            d = "M104 238 C112 234 130 234 136 240 C138 262 137 284 134 298 C126 302 118 302 111 298 C108 278 105 258 104 238 Z"),
        Shape(BodyMuscle.TRICEPS, front = false, back = true, mirrored = true,
            d = "M142 104 C148 105 154 107 155 113 C156 124 154 134 152 142 C148 145 144 143 142 139 C141 127 141 116 142 104 Z"),
        Shape(BodyMuscle.REAR_DELTS, front = false, back = true, mirrored = true,
            d = "M137 71 C142 70 147 72 148 76 C148 86 148 94 146 100 C142 100 139 98 137 94 C135 86 135 76 137 71 Z"),
        Shape(BodyMuscle.CHEST, front = true, back = false, mirrored = true,
            d = "M102 73 C114 69 128 71 136 78 C138 88 134 97 128 101 C116 105 106 101 102 95 Z"),
        Shape(BodyMuscle.ABS, front = true, back = false, mirrored = false,
            d = "M100 108 C108 108 114 110 114 114 L114 160 C114 172 108 180 100 180 C92 180 86 172 86 160 L86 114 C86 110 92 108 100 108 Z"),
        Shape(BodyMuscle.OBLIQUES, front = true, back = false, mirrored = true,
            d = "M117 112 C122 110 127 111 129 116 C128 132 128 150 129 166 C124 170 119 168 117 162 Z"),
        Shape(BodyMuscle.QUADS, front = true, back = false, mirrored = true,
            d = "M104 234 C112 226 130 226 137 234 C139 258 138 282 135 298 C128 302 118 302 111 298 C108 278 105 256 104 234 Z"),
        Shape(BodyMuscle.BICEPS, front = true, back = false, mirrored = true,
            d = "M142 104 C148 105 154 107 155 113 C156 124 154 134 152 142 C148 145 144 143 142 139 C141 127 141 116 142 104 Z"),
        Shape(BodyMuscle.FRONT_DELTS, front = true, back = false, mirrored = true,
            d = "M137 71 C142 70 147 72 148 76 C148 86 148 94 146 100 C142 100 139 98 137 94 C135 86 135 76 137 71 Z"),
        Shape(BodyMuscle.SIDE_DELTS, front = true, back = true, mirrored = true,
            d = "M148 76 C153 76 157 82 157 92 C157 96 157 99 156 102 C152 102 148 101 146 100 C148 94 148 86 148 76 Z"),
        Shape(BodyMuscle.FOREARMS, front = true, back = true, mirrored = true,
            d = "M144 152 C150 151 155 153 156 159 C157 172 157 186 157 198 C153 203 149 203 147 198 C146 182 144 166 144 152 Z"),
        Shape(BodyMuscle.CALVES, front = true, back = true, mirrored = true,
            d = "M114 312 C122 308 132 308 135 313 C136 332 134 354 131 372 C126 376 121 376 118 372 C115 354 114 334 114 312 Z"),
    )

    /** Mirrors absolute M/L/C path data across the centre line (x -> 200 - x). Pure string work so it is unit-testable. */
    fun mirror(d: String): String {
        val out = StringBuilder()
        val token = Regex("[MLCZ]|-?\\d+(?:\\.\\d+)?")
        var coordIndex = 0
        for (m in token.findAll(d)) {
            val t = m.value
            if (t[0].isLetter()) { if (out.isNotEmpty()) out.append(' '); out.append(t); coordIndex = 0 }
            else {
                val v = t.toFloat()
                val shown = if (coordIndex % 2 == 0) WIDTH - v else v
                out.append(' ').append(if (shown % 1f == 0f) shown.toInt().toString() else shown.toString())
                coordIndex++
            }
        }
        return out.toString()
    }

    /** True when [d] contains only M/L/C/Z commands with complete coordinate groups (used by the unit tests). */
    fun isWellFormed(d: String): Boolean {
        val tokens = Regex("[A-Za-z]|-?\\d+(?:\\.\\d+)?").findAll(d).map { it.value }.toList()
        if (tokens.isEmpty() || tokens.first() != "M") return false
        var i = 0
        while (i < tokens.size) {
            val per = when (tokens[i]) { "M", "L" -> 2; "C" -> 6; "Z" -> 0; else -> return false }
            var n = 0
            var j = i + 1
            while (j < tokens.size && !tokens[j][0].isLetter()) { n++; j++ }
            if (per == 0) { if (n != 0) return false } else if (n == 0 || n % per != 0) return false
            i = j
        }
        return true
    }
}
