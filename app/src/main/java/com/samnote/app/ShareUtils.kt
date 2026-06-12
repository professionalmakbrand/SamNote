package com.samnote.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.max

object ShareUtils {

    private fun getPaperColor(colorName: String?): Int {
        return when (colorName) {
            "Ivory" -> 0xFFFCF9F2.toInt()
            "Soft Yellow" -> 0xFFFFFDE7.toInt()
            "Soft Blue" -> 0xFFE3F2FD.toInt()
            "Soft Pink" -> 0xFFFCE4EC.toInt()
            "Charcoal" -> 0xFF212121.toInt()
            else -> 0xFFFFFFFF.toInt()
        }
    }

    private fun renderPdfPage(context: Context, pdfPath: String?, pageIndex: Int, scale: Float = 1.0f): Bitmap? {
        if (pdfPath == null) return null
        try {
            val file = File(pdfPath)
            if (file.exists()) {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                if (pageIndex >= 0 && pageIndex < renderer.pageCount) {
                    val pageRenderer = renderer.openPage(pageIndex)
                    val w = (pageRenderer.width * scale).toInt()
                    val h = (pageRenderer.height * scale).toInt()
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    if (scale != 1.0f) {
                        val matrix = android.graphics.Matrix()
                        matrix.postScale(scale, scale)
                        pageRenderer.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    } else {
                        pageRenderer.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                    pageRenderer.close()
                    renderer.close()
                    pfd.close()
                    return bitmap
                }
                renderer.close()
                pfd.close()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    private fun drawColoredStrokeOnCanvas(canvas: Canvas, stroke: ColoredStroke, paint: Paint) {
        if (stroke.points.isEmpty()) return

        when (stroke.penType) {
            "pencil" -> {
                if (stroke.points.size >= 2) {
                    paint.style = Paint.Style.STROKE
                    paint.color = stroke.color.toArgb()
                    paint.strokeWidth = stroke.width
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeJoin = Paint.Join.ROUND
                    paint.alpha = (stroke.color.alpha * 0.45f * 255).toInt()
                    
                    val path = android.graphics.Path()
                    path.moveTo(stroke.points.first().x, stroke.points.first().y)
                    for (i in 1 until stroke.points.size) {
                        path.lineTo(stroke.points[i].x, stroke.points[i].y)
                    }
                    canvas.drawPath(path, paint)
                }
            }
            "calligraphy" -> {
                val angleRad = Math.toRadians(-45.0)
                val cosAngle = kotlin.math.cos(angleRad).toFloat()
                val sinAngle = kotlin.math.sin(angleRad).toFloat()
                val halfW = stroke.width / 2f
                val dx = cosAngle * halfW
                val dy = sinAngle * halfW

                paint.color = stroke.color.toArgb()
                paint.alpha = (stroke.color.alpha * 255).toInt()
                if (stroke.points.size == 1) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2f
                    val p = stroke.points[0]
                    canvas.drawLine(p.x - dx, p.y - dy, p.x + dx, p.y + dy, paint)
                } else {
                    paint.style = Paint.Style.FILL
                    val path = android.graphics.Path()
                    val n = stroke.points.size
                    val topPoints = ArrayList<Offset>(n)
                    val bottomPoints = ArrayList<Offset>(n)
                    for (p in stroke.points) {
                        topPoints.add(Offset(p.x + dx, p.y + dy))
                        bottomPoints.add(Offset(p.x - dx, p.y - dy))
                    }
                    path.moveTo(topPoints[0].x, topPoints[0].y)
                    for (i in 1 until n) {
                        path.lineTo(topPoints[i].x, topPoints[i].y)
                    }
                    path.lineTo(bottomPoints[n-1].x, bottomPoints[n-1].y)
                    for (i in n - 2 downTo 0) {
                        path.lineTo(bottomPoints[i].x, bottomPoints[i].y)
                    }
                    path.close()
                    canvas.drawPath(path, paint)
                }
            }
            "fountain" -> {
                paint.color = stroke.color.toArgb()
                paint.alpha = (stroke.color.alpha * 255).toInt()
                if (stroke.points.size == 1) {
                    paint.style = Paint.Style.FILL
                    val p = stroke.points[0]
                    canvas.drawCircle(p.x, p.y, stroke.width / 2f, paint)
                } else {
                    paint.style = Paint.Style.STROKE
                    paint.strokeCap = Paint.Cap.ROUND
                    for (i in 0 until stroke.points.size - 1) {
                        val p1 = stroke.points[i]
                        val p2 = stroke.points[i+1]
                        val dx = p2.x - p1.x
                        val dy = p2.y - p1.y
                        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                        val factor = (1.4f - (dist / 12f)).coerceIn(0.25f, 1.6f)
                        paint.strokeWidth = stroke.width * factor
                        canvas.drawLine(p1.x, p1.y, p2.x, p2.y, paint)
                    }
                }
            }
            else -> { // "pen" or "highlighter"
                if (stroke.points.size >= 2) {
                    paint.style = Paint.Style.STROKE
                    paint.color = stroke.color.toArgb()
                    paint.alpha = (stroke.color.alpha * 255).toInt()
                    paint.strokeWidth = stroke.width
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeJoin = Paint.Join.ROUND

                    val path = android.graphics.Path()
                    path.moveTo(stroke.points.first().x, stroke.points.first().y)
                    for (i in 1 until stroke.points.size) {
                        path.lineTo(stroke.points[i].x, stroke.points[i].y)
                    }
                    canvas.drawPath(path, paint)
                }
            }
        }
    }

    private fun drawNotePageToCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        editorPageHeight: Float,
        pageIndex: Int,
        title: String,
        textBlocks: List<TextBlock>,
        strokes: List<ColoredStroke>,
        pageColorName: String?,
        pageTemplate: String?,
        bgImageBitmap: Bitmap?,
        bgPdfBitmap: Bitmap?
    ) {
        // 1. Clear with paper color
        val bgColor = getPaperColor(pageColorName)
        canvas.drawColor(bgColor)

        val isDark = pageColorName == "Charcoal"
        val textPaintColor = if (isDark) 0xFFFFFFFF.toInt() else 0xFF212121.toInt()
        val templateLineColor = if (isDark) 0x22FFFFFF else 0x110000FF

        // 2. Draw template (ruled / grid / dotted)
        val templatePaint = Paint().apply {
            color = templateLineColor
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        val step = 64f
        if (pageTemplate == "Ruled") {
            var y = step
            while (y < height) {
                canvas.drawLine(0f, y, width, y, templatePaint)
                y += step
            }
        } else if (pageTemplate == "Grid") {
            var x = step
            while (x < width) {
                canvas.drawLine(x, 0f, x, height, templatePaint)
                x += step
            }
            var y = step
            while (y < height) {
                canvas.drawLine(0f, y, width, y, templatePaint)
                y += step
            }
        } else if (pageTemplate == "Dotted") {
            val dotPaint = Paint().apply {
                color = templateLineColor
                style = Paint.Style.FILL
            }
            var x = step
            while (x < width) {
                var y = step
                while (y < height) {
                    canvas.drawCircle(x, y, 4f, dotPaint)
                    y += step
                }
                x += step
            }
        }

        // 3. Draw background PDF/Image if exists (drawn inside page bounds)
        val bgPaint = Paint().apply { alpha = 200 }
        bgPdfBitmap?.let {
            val dstRect = android.graphics.Rect(0, 0, width.toInt(), height.toInt())
            canvas.drawBitmap(it, null, dstRect, bgPaint)
        }
        bgImageBitmap?.let {
            val dstRect = android.graphics.Rect(0, 0, width.toInt(), height.toInt())
            canvas.drawBitmap(it, null, dstRect, bgPaint)
        }


        // 5. Draw Strokes and Text Blocks (translated vertically by -pageIndex * editorPageHeight)
        canvas.save()
        canvas.translate(0f, -pageIndex * editorPageHeight)

        val paint = Paint().apply {
            isAntiAlias = true
        }

        val highlighterStrokes = strokes.filter {
            it.penType == "highlighter" || (it.penType == "pen" && it.color.alpha < 1.0f)
        }
        val penStrokes = strokes.filter {
            it.penType != "highlighter" && !(it.penType == "pen" && it.color.alpha < 1.0f)
        }

        // Draw Highlighters
        for (stroke in highlighterStrokes) {
            drawColoredStrokeOnCanvas(canvas, stroke, paint)
        }

        // Draw Pens
        for (stroke in penStrokes) {
            drawColoredStrokeOnCanvas(canvas, stroke, paint)
        }

        // Draw Text Blocks
        val textPaint = Paint().apply {
            color = textPaintColor
            textSize = 32f
            isAntiAlias = true
        }

        for (block in textBlocks) {
            if (block.text.isNotBlank()) {
                canvas.save()
                canvas.translate(block.x, block.y)
                canvas.rotate(block.rotation)

                val lines = block.text.split("\n")
                var currentY = 0f
                for (line in lines) {
                    canvas.drawText(line, 0f, currentY, textPaint)
                    currentY += textPaint.fontSpacing
                }

                canvas.restore()
            }
        }

        canvas.restore()
    }

    fun generateNoteBitmap(
        context: Context,
        title: String,
        textBlocks: List<TextBlock>,
        strokes: List<ColoredStroke>,
        pageColorName: String?,
        pageTemplate: String?,
        imagePath: String?,
        pdfPath: String?,
        pageCount: Int,
        pageMetadataStr: String? = null
    ): Bitmap {
        val pageMetadata = deserializePageMetadata(pageMetadataStr, pageCount, pdfPath)
        
        // Determine page size from PDF or image or default (representing Editor Page 0 size)
        var pageWidth = 792
        var pageHeight = 1120
        val mainPdfPath = pdfPath ?: pageMetadata.firstOrNull { it.pdfPath != null }?.pdfPath
        if (mainPdfPath != null) {
            try {
                val file = File(mainPdfPath)
                if (file.exists()) {
                    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(pfd)
                    if (renderer.pageCount > 0) {
                        val firstPdfPage = pageMetadata.firstOrNull { it.pdfPath != null }
                        val pdfPageIndex = firstPdfPage?.pdfPageIndex?.coerceIn(0, renderer.pageCount - 1) ?: 0
                        val pageRenderer = renderer.openPage(pdfPageIndex)
                        pageWidth = pageRenderer.width
                        pageHeight = pageRenderer.height
                        pageRenderer.close()
                    }
                    renderer.close()
                    pfd.close()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else if (imagePath != null && pageCount > 0) {
            try {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(imagePath, options)
                if (options.outWidth > 0 && options.outHeight > 0) {
                    pageWidth = options.outWidth
                    pageHeight = options.outHeight
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val editorPageHeight = pageHeight.toFloat()
        val totalHeight = pageHeight * pageCount
        val bitmap = Bitmap.createBitmap(pageWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        for (pageIndex in 0 until pageCount) {
            val meta = pageMetadata.getOrNull(pageIndex) ?: PageMetadata(pdfPath = pdfPath, pdfPageIndex = pageIndex)
            
            var actualWidth = pageWidth
            var actualHeight = pageHeight
            if (meta.pdfPath != null) {
                try {
                    val file = File(meta.pdfPath)
                    if (file.exists()) {
                        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                        val renderer = PdfRenderer(pfd)
                        if (meta.pdfPageIndex >= 0 && meta.pdfPageIndex < renderer.pageCount) {
                            val pageRenderer = renderer.openPage(meta.pdfPageIndex)
                            actualWidth = pageRenderer.width
                            actualHeight = pageRenderer.height
                            pageRenderer.close()
                        }
                        renderer.close()
                        pfd.close()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            val bgPdfBitmap = renderPdfPage(context, meta.pdfPath, meta.pdfPageIndex, scale = 3.0f)
            
            val imgPath = meta.bgImagePath ?: (if (pageIndex == 0) imagePath else null)
            val bgImageBitmap = imgPath?.let {
                try { BitmapFactory.decodeFile(it) } catch (e: Exception) { null }
            }

            canvas.save()
            canvas.clipRect(0f, (pageIndex * editorPageHeight), pageWidth.toFloat(), ((pageIndex + 1) * editorPageHeight))
            canvas.translate(0f, (pageIndex * editorPageHeight))

            drawNotePageToCanvas(
                canvas = canvas,
                width = actualWidth.toFloat(),
                height = actualHeight.toFloat(),
                editorPageHeight = editorPageHeight,
                pageIndex = pageIndex,
                title = title,
                textBlocks = textBlocks,
                strokes = strokes,
                pageColorName = pageColorName,
                pageTemplate = pageTemplate,
                bgImageBitmap = bgImageBitmap,
                bgPdfBitmap = bgPdfBitmap
            )

            canvas.restore()
        }

        return bitmap
    }

    fun writeNoteToPdf(
        context: Context,
        title: String,
        textBlocks: List<TextBlock>,
        strokes: List<ColoredStroke>,
        pageColorName: String?,
        pageTemplate: String?,
        imagePath: String?,
        pdfPath: String?,
        pageCount: Int,
        outputStream: OutputStream,
        pageMetadataStr: String? = null
    ) {
        val pdfDocument = PdfDocument()
        val pageMetadata = deserializePageMetadata(pageMetadataStr, pageCount, pdfPath)

        // Determine uniform page dimensions from first page or default, representing Editor Page 0 size
        var pageWidth = 792
        var pageHeight = 1120
        val mainPdfPath = pdfPath ?: pageMetadata.firstOrNull { it.pdfPath != null }?.pdfPath
        if (mainPdfPath != null) {
            try {
                val file = File(mainPdfPath)
                if (file.exists()) {
                    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(pfd)
                    if (renderer.pageCount > 0) {
                        val firstPdfPage = pageMetadata.firstOrNull { it.pdfPath != null }
                        val pdfPageIndex = firstPdfPage?.pdfPageIndex?.coerceIn(0, renderer.pageCount - 1) ?: 0
                        val pageRenderer = renderer.openPage(pdfPageIndex)
                        pageWidth = pageRenderer.width
                        pageHeight = pageRenderer.height
                        pageRenderer.close()
                    }
                    renderer.close()
                    pfd.close()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else if (imagePath != null && pageCount > 0) {
            try {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(imagePath, options)
                if (options.outWidth > 0 && options.outHeight > 0) {
                    pageWidth = options.outWidth
                    pageHeight = options.outHeight
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val editorPageHeight = pageHeight.toFloat()

        for (pageIndex in 0 until pageCount) {
            val meta = pageMetadata.getOrNull(pageIndex) ?: PageMetadata(pdfPath = pdfPath, pdfPageIndex = pageIndex)
            
            var actualWidth = pageWidth
            var actualHeight = pageHeight
            if (meta.pdfPath != null) {
                try {
                    val file = File(meta.pdfPath)
                    if (file.exists()) {
                        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                        val renderer = PdfRenderer(pfd)
                        if (meta.pdfPageIndex >= 0 && meta.pdfPageIndex < renderer.pageCount) {
                            val pageRenderer = renderer.openPage(meta.pdfPageIndex)
                            actualWidth = pageRenderer.width
                            actualHeight = pageRenderer.height
                            pageRenderer.close()
                        }
                        renderer.close()
                        pfd.close()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            val pageInfo = PdfDocument.PageInfo.Builder(actualWidth, actualHeight, pageIndex + 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            val bgPdfBitmap = renderPdfPage(context, meta.pdfPath, meta.pdfPageIndex, scale = 3.0f)
            
            val imgPath = meta.bgImagePath ?: (if (pageIndex == 0) imagePath else null)
            val bgImageBitmap = imgPath?.let {
                try { BitmapFactory.decodeFile(it) } catch (e: Exception) { null }
            }

            drawNotePageToCanvas(
                canvas = canvas,
                width = actualWidth.toFloat(),
                height = actualHeight.toFloat(),
                editorPageHeight = editorPageHeight,
                pageIndex = pageIndex,
                title = title,
                textBlocks = textBlocks,
                strokes = strokes,
                pageColorName = pageColorName,
                pageTemplate = pageTemplate,
                bgImageBitmap = bgImageBitmap,
                bgPdfBitmap = bgPdfBitmap
            )

            pdfDocument.finishPage(page)
        }

        pdfDocument.writeTo(outputStream)
        pdfDocument.close()
    }

    fun shareNoteAsImage(
        context: Context,
        title: String,
        textBlocks: List<TextBlock>,
        strokes: List<ColoredStroke>,
        pageColorName: String?,
        pageTemplate: String?,
        imagePath: String?,
        pdfPath: String?,
        pageCount: Int,
        pageMetadataStr: String? = null
    ) {
        try {
            val bitmap = generateNoteBitmap(
                context = context,
                title = title,
                textBlocks = textBlocks,
                strokes = strokes,
                pageColorName = pageColorName,
                pageTemplate = pageTemplate,
                imagePath = imagePath,
                pdfPath = pdfPath,
                pageCount = pageCount,
                pageMetadataStr = pageMetadataStr
            )

            val cacheDir = File(context.cacheDir, "shared_notes")
            if (!cacheDir.exists()) cacheDir.mkdirs()

            val file = File(cacheDir, "${title.replace(" ", "_")}_note.png")
            val outputStream = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            outputStream.flush()
            outputStream.close()

            val uri = FileProvider.getUriForFile(context, "com.samnote.app.provider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "Shared from SamNote")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Note Image"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun shareNoteAsPdf(
        context: Context,
        title: String,
        textBlocks: List<TextBlock>,
        strokes: List<ColoredStroke>,
        pageColorName: String?,
        pageTemplate: String?,
        imagePath: String?,
        pdfPath: String?,
        pageCount: Int,
        pageMetadataStr: String? = null
    ) {
        try {
            val cacheDir = File(context.cacheDir, "shared_notes")
            if (!cacheDir.exists()) cacheDir.mkdirs()

            val file = File(cacheDir, "${title.replace(" ", "_")}_note.pdf")
            val outputStream = FileOutputStream(file)

            writeNoteToPdf(
                context = context,
                title = title,
                textBlocks = textBlocks,
                strokes = strokes,
                pageColorName = pageColorName,
                pageTemplate = pageTemplate,
                imagePath = imagePath,
                pdfPath = pdfPath,
                pageCount = pageCount,
                outputStream = outputStream,
                pageMetadataStr = pageMetadataStr
            )
            outputStream.close()

            val uri = FileProvider.getUriForFile(context, "com.samnote.app.provider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "Shared from SamNote")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Note PDF"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
