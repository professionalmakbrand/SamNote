package com.samnote.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

data class ColoredStroke(
    val color: Color,
    val width: Float,
    val points: List<Offset>,
    val penType: String = "pen"
)

fun strokesToString(strokes: List<ColoredStroke>): String {
    return strokes.joinToString("|") { stroke ->
        val colorHex = String.format("#%08X", stroke.color.toArgb())
        val width = stroke.width
        val pointsStr = stroke.points.joinToString(";") { "${it.x},${it.y}" }
        val type = stroke.penType
        "$colorHex:$width:$pointsStr:$type"
    }
}

fun strokesFromString(data: String?): List<ColoredStroke> {
    if (data.isNullOrBlank()) return emptyList()

    return data.split("|").mapNotNull { strokePart ->
        if (strokePart.isBlank()) return@mapNotNull null
        val parts = strokePart.split(":")
        if (parts.size >= 3) {
            val colorHex = parts[0]
            val width = parts[1].toFloatOrNull() ?: 4f
            val pointsStr = parts[2]
            val penType = parts.getOrNull(3) ?: "pen"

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

            if (points.isEmpty()) null else ColoredStroke(color, width, points, penType)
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
            if (points.isEmpty()) null else ColoredStroke(Color.Black, 4f, points, "pen")
        }
    }
}

data class PageMetadata(
    val pdfPath: String? = null,
    val pdfPageIndex: Int = -1,
    val bgImagePath: String? = null
)

fun serializePageMetadata(pages: List<PageMetadata>): String {
    return "page_meta:" + pages.joinToString("|") { page ->
        val pdf = page.pdfPath ?: "null"
        val index = page.pdfPageIndex
        val img = page.bgImagePath ?: "null"
        "$pdf^$index^$img"
    }
}

fun deserializePageMetadata(content: String?, pageCount: Int, defaultPdfPath: String?): List<PageMetadata> {
    if (content != null) {
        if (content.startsWith("v2_content:")) {
            try {
                val contentBody = content.removePrefix("v2_content:")
                val parts = contentBody.split(";;")
                for (part in parts) {
                    if (part.startsWith("pages:")) {
                        val pagesBody = part.removePrefix("pages:")
                        if (pagesBody.isNotEmpty()) {
                            val pageParts = pagesBody.split("|")
                            val list = pageParts.mapNotNull { pagePart ->
                                val fields = pagePart.split("^")
                                if (fields.size == 3) {
                                    val pdf = if (fields[0] == "null") null else fields[0]
                                    val index = fields[1].toIntOrNull() ?: -1
                                    val img = if (fields[2] == "null") null else fields[2]
                                    PageMetadata(pdf, index, img)
                                } else null
                            }
                            if (list.isNotEmpty()) {
                                var res = list
                                if (res.size < pageCount) {
                                    res = res + List(pageCount - res.size) { PageMetadata(pdfPath = defaultPdfPath, pdfPageIndex = res.size + it) }
                                }
                                return res.take(pageCount)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else if (content.startsWith("page_meta:")) {
            try {
                val parts = content.removePrefix("page_meta:").split("|")
                val list = parts.mapNotNull { part ->
                    val fields = part.split("^")
                    if (fields.size == 3) {
                        val pdf = if (fields[0] == "null") null else fields[0]
                        val index = fields[1].toIntOrNull() ?: -1
                        val img = if (fields[2] == "null") null else fields[2]
                        PageMetadata(pdf, index, img)
                    } else null
                }
                if (list.isNotEmpty()) {
                    var res = list
                    if (res.size < pageCount) {
                        res = res + List(pageCount - res.size) { PageMetadata(pdfPath = defaultPdfPath, pdfPageIndex = res.size + it) }
                    }
                    return res.take(pageCount)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    return List(pageCount) { PageMetadata(pdfPath = defaultPdfPath, pdfPageIndex = it) }
}

fun serializeNoteContent(pageMetadata: List<PageMetadata>, textBlocks: List<TextBlock>): String {
    val pagesStr = pageMetadata.joinToString("|") { page ->
        val pdf = page.pdfPath ?: "null"
        val index = page.pdfPageIndex
        val img = page.bgImagePath ?: "null"
        "$pdf^$index^$img"
    }

    val blocksStr = textBlocks.joinToString("|") { block ->
        val textEscaped = block.text.replace("\n", "\\n").replace(":", "\\colon").replace("|", "\\pipe")
        "${block.id}^${block.x}^${block.y}^${block.rotation}^$textEscaped^${block.isBold}^${block.isItalic}^${block.isUnderline}^${block.alignment}"
    }

    return "v2_content:pages:$pagesStr;;blocks:$blocksStr"
}

fun deserializeNoteContent(serialized: String?, pageCount: Int, defaultPdfPath: String?): Pair<List<PageMetadata>, List<TextBlock>> {
    var pageMetadata = List(pageCount) { PageMetadata(pdfPath = defaultPdfPath, pdfPageIndex = it) }
    var textBlocks = emptyList<TextBlock>()

    if (serialized != null && serialized.startsWith("v2_content:")) {
        try {
            val contentBody = serialized.removePrefix("v2_content:")
            val parts = contentBody.split(";;")
            for (part in parts) {
                if (part.startsWith("pages:")) {
                    val pagesBody = part.removePrefix("pages:")
                    if (pagesBody.isNotEmpty()) {
                        val pageParts = pagesBody.split("|")
                        val list = pageParts.mapNotNull { pagePart ->
                            val fields = pagePart.split("^")
                            if (fields.size == 3) {
                                val pdf = if (fields[0] == "null") null else fields[0]
                                val index = fields[1].toIntOrNull() ?: -1
                                val img = if (fields[2] == "null") null else fields[2]
                                PageMetadata(pdf, index, img)
                            } else null
                        }
                        if (list.isNotEmpty()) {
                            pageMetadata = list
                        }
                    }
                } else if (part.startsWith("blocks:")) {
                    val blocksBody = part.removePrefix("blocks:")
                    if (blocksBody.isNotEmpty()) {
                        val blockParts = blocksBody.split("|")
                        textBlocks = blockParts.mapNotNull { blockPart ->
                            val fields = blockPart.split("^")
                            if (fields.size == 9) {
                                val id = fields[0].toLongOrNull() ?: return@mapNotNull null
                                val x = fields[1].toFloatOrNull() ?: return@mapNotNull null
                                val y = fields[2].toFloatOrNull() ?: return@mapNotNull null
                                val rot = fields[3].toFloatOrNull() ?: return@mapNotNull null
                                val text = fields[4].replace("\\n", "\n").replace("\\colon", ":").replace("\\pipe", "|")
                                val bold = fields[5].toBoolean()
                                val italic = fields[6].toBoolean()
                                val underline = fields[7].toBoolean()
                                val align = fields[8]
                                TextBlock(id, x, y, rot, text, bold, italic, underline, align)
                            } else null
                        }
                    }
                }
            }
            if (pageMetadata.size < pageCount) {
                pageMetadata = pageMetadata + List(pageCount - pageMetadata.size) { PageMetadata(pdfPath = defaultPdfPath, pdfPageIndex = pageMetadata.size + it) }
            } else if (pageMetadata.size > pageCount) {
                pageMetadata = pageMetadata.take(pageCount)
            }
            return Pair(pageMetadata, textBlocks)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    val initialText = serialized ?: ""
    val blocks = if (initialText.isBlank()) {
        emptyList()
    } else {
        listOf(
            TextBlock(
                id = 1L,
                x = 80f,
                y = 120f,
                rotation = 0f,
                text = initialText
            )
        )
    }
    return Pair(pageMetadata, blocks)
}


