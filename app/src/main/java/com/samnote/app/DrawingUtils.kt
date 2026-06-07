package com.samnote.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

data class ColoredStroke(
    val color: Color,
    val width: Float,
    val points: List<Offset>
)

fun strokesToString(strokes: List<ColoredStroke>): String {
    return strokes.joinToString("|") { stroke ->
        val colorHex = String.format("#%08X", stroke.color.toArgb())
        val width = stroke.width
        val pointsStr = stroke.points.joinToString(";") { "${it.x},${it.y}" }
        "$colorHex:$width:$pointsStr"
    }
}

fun strokesFromString(data: String?): List<ColoredStroke> {
    if (data.isNullOrBlank()) return emptyList()

    return data.split("|").mapNotNull { strokePart ->
        if (strokePart.isBlank()) return@mapNotNull null
        val parts = strokePart.split(":")
        if (parts.size == 3) {
            val colorHex = parts[0]
            val width = parts[1].toFloatOrNull() ?: 4f
            val pointsStr = parts[2]

            val color = try {
                Color(android.graphics.Color.parseColor(colorHex))
            } catch (e: Exception) {
                Color.Black
            }

            val points = pointsStr.split(";").mapNotNull { pointPart ->
                if (pointPart.isBlank()) return@mapNotNull null
                val coords = pointPart.split(",")
                if (coords.size != 2) return@mapNotNull null
                val x = coords[0].toFloatOrNull() ?: return@mapNotNull null
                val y = coords[1].toFloatOrNull() ?: return@mapNotNull null
                Offset(x, y)
            }

            if (points.isEmpty()) null else ColoredStroke(color, width, points)
        } else {
            // Backward compatibility for old format: "x1,y1;x2,y2;..."
            val points = strokePart.split(";").mapNotNull { pointPart ->
                if (pointPart.isBlank()) return@mapNotNull null
                val coords = pointPart.split(",")
                if (coords.size != 2) return@mapNotNull null
                val x = coords[0].toFloatOrNull() ?: return@mapNotNull null
                val y = coords[1].toFloatOrNull() ?: return@mapNotNull null
                Offset(x, y)
            }
            if (points.isEmpty()) null else ColoredStroke(Color.Black, 4f, points)
        }
    }
}
