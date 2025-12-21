package com.samnote.app

import androidx.compose.ui.geometry.Offset

/**
 * Very simple serialization format for strokes:
 *
 * One stroke  = list of points: "x1,y1;x2,y2;..."
 * Many strokes = join strokes with "|"
 *
 * Example:
 *   stroke1: 0.0,0.0;10.0,10.0
 *   stroke2: 20.0,20.0;30.0,30.0
 *   stored: "0.0,0.0;10.0,10.0|20.0,20.0;30.0,30.0"
 */

fun strokesToString(strokes: List<List<Offset>>): String {
    return strokes.joinToString("|") { stroke ->
        stroke.joinToString(";") { point ->
            "${point.x},${point.y}"
        }
    }
}

fun strokesFromString(data: String?): List<List<Offset>> {
    if (data.isNullOrBlank()) return emptyList()

    return data.split("|").mapNotNull { strokePart ->
        if (strokePart.isBlank()) return@mapNotNull null

        val points = strokePart.split(";").mapNotNull { pointPart ->
            if (pointPart.isBlank()) return@mapNotNull null
            val parts = pointPart.split(",")
            if (parts.size != 2) return@mapNotNull null
            val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
            val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
            Offset(x, y)
        }

        if (points.isEmpty()) null else points
    }
}
