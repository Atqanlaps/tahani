package com.tahani.islamia.render

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.provider.MediaStore
import android.os.Build
import android.graphics.Color as AndroidColor
import com.tahani.islamia.data.EditorState
import java.io.File
import java.io.FileOutputStream

object CardRenderer {
    private val palettes: Map<String, List<Pair<Int, Int>>> = mapOf<String, List<Pair<Long, Long>>>(
        "friday" to listOf(0xFF143E33 to 0xFF579276, 0xFF183B38 to 0xFF6A9D88, 0xFF244A50 to 0xFFB9A978, 0xFF102D35 to 0xFF536F71, 0xFF244336 to 0xFF9BB18A),
        "fitr" to listOf(0xFF254A46 to 0xFF80A58A, 0xFF493A54 to 0xFFB18488, 0xFF664532 to 0xFFD6A66C, 0xFF173E48 to 0xFF648C91, 0xFF38594A to 0xFFC0A86D),
        "adha" to listOf(0xFF315847 to 0xFFB2B889, 0xFF426C58 to 0xFFC9AE7D, 0xFF355965 to 0xFF9CC1B0, 0xFF76543F to 0xFFD4B27C, 0xFF315343 to 0xFF9BAC78),
        "ramadan" to listOf(0xFF112844 to 0xFF344D77, 0xFF1B3152 to 0xFF74577D, 0xFF173C50 to 0xFF587B88, 0xFF252546 to 0xFF675B82, 0xFF18384A to 0xFF8B775B),
        "shaban" to listOf(0xFF244B47 to 0xFF7C9F87, 0xFF31555C to 0xFF9CB6A5, 0xFF364D52 to 0xFF9A9B78, 0xFF294743 to 0xFF688F7C, 0xFF3C5044 to 0xFFB2A77C),
        "rajab" to listOf(0xFF304C3B to 0xFF91A777, 0xFF3B5949 to 0xFFB2B68B, 0xFF3E554E to 0xFF77988A, 0xFF34473E to 0xFF7B8C6A, 0xFF4B5639 to 0xFFB5A76B),
        "hijri" to listOf(0xFF203B50 to 0xFF75979A, 0xFF293A53 to 0xFF927B83, 0xFF31504E to 0xFFA7A77A, 0xFF182D49 to 0xFF637F91, 0xFF384B52 to 0xFFB99B6C),
        "mawlid" to listOf(0xFF23483A to 0xFF779B73, 0xFF315247 to 0xFFC2A980, 0xFF334A52 to 0xFF8D9C89, 0xFF254A50 to 0xFF70A09A, 0xFF3C493D to 0xFFB5A777),
        "arafah" to listOf(0xFF1C4445 to 0xFF72958A, 0xFF263F50 to 0xFF9EA88D, 0xFF354D4E to 0xFFB1A174, 0xFF1F3845 to 0xFF6F8790, 0xFF36564A to 0xFFB6B188),
        "qadr" to listOf(0xFF111F43 to 0xFF394A79, 0xFF182C4A to 0xFF62537E, 0xFF142D48 to 0xFF547987, 0xFF242342 to 0xFF79608A, 0xFF1B3447 to 0xFF8C795D),
        "last-ten" to listOf(0xFF152B43 to 0xFF3E6171, 0xFF1B2C48 to 0xFF605D7D, 0xFF163849 to 0xFF62878B, 0xFF242541 to 0xFF665779, 0xFF263F49 to 0xFF9A8966),
        "general" to listOf(0xFF33584A to 0xFF91A67E, 0xFF4B5360 to 0xFFB19791, 0xFF5A483B to 0xFFC5A36F, 0xFF344B55 to 0xFF8EAAAC, 0xFF435342 to 0xFFB5AA7D)
    ).mapValues { (_, colors) -> colors.map { it.first.toInt() to it.second.toInt() } }

    private val backgroundCache = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 16
    }

    private val typefaceCache = mutableMapOf<String, Typeface>()

    private fun getTypeface(context: Context, fontName: String): Typeface {
        return typefaceCache.getOrPut(fontName) {
            if (fontName.startsWith("custom:")) {
                runCatching { Typeface.createFromFile(fontName.removePrefix("custom:")) }
                    .getOrElse { Typeface.create("sans-serif", Typeface.NORMAL) }
            } else {
                val assetPath = when (fontName) {
                    "تجوّل" -> "fonts/tajawal.ttf"
                    "كلايرو" -> "fonts/cairo.ttf"
                    "أميري" -> "fonts/amiri.ttf"
                    "نسخ" -> "fonts/naskh.ttf"
                    "عريض" -> "fonts/bold.ttf"
                    else -> null
                }
                if (assetPath != null) {
                    runCatching { Typeface.createFromAsset(context.assets, assetPath) }
                        .getOrElse {
                            when (fontName) {
                                "أميري" -> Typeface.create("serif", Typeface.NORMAL)
                                "نسخ" -> Typeface.create("serif", Typeface.BOLD)
                                "كلايرو" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
                                "تجوّل" -> Typeface.create("sans-serif", Typeface.NORMAL)
                                "عريض" -> Typeface.create("sans-serif", Typeface.BOLD)
                                else -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
                            }
                        }
                } else {
                    Typeface.create("sans-serif-medium", Typeface.NORMAL)
                }
            }
        }
    }

    private fun loadAssetBackground(context: Context, occasionId: String, index: Int, width: Int, height: Int): Bitmap? {
        val assetPath = "backgrounds/$occasionId/${(index + 1).toString().padStart(2, '0')}.webp"
        val cacheKey = "$assetPath@${width}x$height"
        synchronized(backgroundCache) {
            backgroundCache[cacheKey]?.let { return it.copy(Bitmap.Config.ARGB_8888, true) }
        }
        val source = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull() ?: return null
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val scale = maxOf(width.toFloat() / source.width, height.toFloat() / source.height)
        val cropWidth = (width / scale).toInt().coerceAtMost(source.width)
        val cropHeight = (height / scale).toInt().coerceAtMost(source.height)
        val left = (source.width - cropWidth) / 2
        val top = (source.height - cropHeight) / 2
        Canvas(result).drawBitmap(
            source,
            Rect(left, top, left + cropWidth, top + cropHeight),
            Rect(0, 0, width, height),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        if (source !== result) source.recycle()
        synchronized(backgroundCache) { backgroundCache[cacheKey] = result }
        return result.copy(Bitmap.Config.ARGB_8888, true)
    }

    fun render(context: Context, state: EditorState, width: Int, height: Int): Bitmap {
        val bitmap = renderBackground(context, state.occasionId, state.background, width, height, state.decorations)
        val canvas = Canvas(bitmap)

        val typeface = getTypeface(context, state.font)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = state.textColor
            textSize = width * state.fontSize / 420f
            this.typeface = typeface
            setShadowLayer(width * .008f, 0f, width * .003f, 0x66000000)
        }
        val align = when (state.alignment) { "يمين" -> Layout.Alignment.ALIGN_OPPOSITE; "يسار" -> Layout.Alignment.ALIGN_NORMAL; else -> Layout.Alignment.ALIGN_CENTER }
        val layout = StaticLayout.Builder.obtain(state.fullText(), 0, state.fullText().length, textPaint, (width * .76f).toInt())
            .setAlignment(align).setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
            .setLineSpacing(textPaint.textSize * .1f * (state.lineSpacing - 1f), state.lineSpacing).setIncludePad(true).build()
        canvas.save()
        val textTop = (height * state.textPosition - layout.height / 2f).coerceIn(height * .22f, height * .76f)
        canvas.translate(width * .12f, textTop)
        layout.draw(canvas)
        canvas.restore()
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xBBDCCB9E.toInt(); textAlign = Paint.Align.CENTER; textSize = width * .022f }
        canvas.drawText("بكل المحبة والود", width / 2f, height * .94f, footer)
        return bitmap
    }

    fun renderBackground(context: Context, occasionId: String, variant: Int, width: Int, height: Int, decorations: Boolean = true): Bitmap {
        val index = variant.coerceIn(0, 4)
        loadAssetBackground(context, occasionId, index, width, height)?.let { return it }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = palettes[occasionId]?.get(index) ?: palettes.getValue("general")[index]
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, width.toFloat() * (.45f + index * .08f), height.toFloat(), palette.first, palette.second, Shader.TileMode.CLAMP) }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)
        drawStars(canvas, width, height, index, occasionId)
        if (decorations) {
            when (occasionId) {
                "adha" -> {
                    val positions = listOf(.28f to .70f, .70f to .72f, .34f to .72f, .68f to .70f, .5f to .74f)
                    val (x, y) = positions[index]
                    drawSheep(canvas, width * x, height * y, width * .32f, index)
                    drawCow(canvas, width * (1.03f - x), height * (y + .015f), width * .31f, index)
                    drawHills(canvas, width, height, 0x557AA66F)
                }
                "friday" -> when (index) {
                    0, 3 -> drawMosque(canvas, width, height, index)
                    1 -> drawGeometry(canvas, width, height, 0x55E6D19A)
                    2 -> { drawSun(canvas, width, height, 0x88F3D58A); drawHills(canvas, width, height, 0x557EB78D) }
                    else -> drawArch(canvas, width, height, 0x338BE2B7)
                }
                "fitr" -> when (index) {
                    0, 2 -> { drawLantern(canvas, width * .22f, height * .30f, width * .17f, 0xDDF0C979); drawLantern(canvas, width * .78f, height * .36f, width * .14f, 0xDDF0C979) }
                    1 -> { drawCrescent(canvas, width, height, 0xDDF5D57C); drawStars(canvas, width, height, 3, occasionId) }
                    3 -> drawMosque(canvas, width, height, index)
                    else -> drawGeometry(canvas, width, height, 0x55F1D694)
                }
                "ramadan", "last-ten", "qadr" -> when (index) {
                    0 -> { drawCrescent(canvas, width, height, 0xDDEED27C); drawMosque(canvas, width, height, index) }
                    1, 3 -> { drawLantern(canvas, width * .28f, height * .38f, width * .20f, 0xDDF1CC73); drawLantern(canvas, width * .72f, height * .42f, width * .17f, 0xDDF1CC73) }
                    2 -> drawGeometry(canvas, width, height, 0x4495D6DF)
                    else -> drawMosque(canvas, width, height, index)
                }
                "arafah" -> when (index) {
                    0, 2 -> drawKaaba(canvas, width, height)
                    1 -> { drawHills(canvas, width, height, 0x668CC6A0); drawCrescent(canvas, width, height, 0xBBE9D48B) }
                    3 -> drawMosque(canvas, width, height, index)
                    else -> drawGeometry(canvas, width, height, 0x5578B39A)
                }
                "shaban", "rajab" -> when (index) {
                    0, 3 -> drawCrescent(canvas, width, height, 0xBBE8D18B)
                    1, 4 -> drawGeometry(canvas, width, height, 0x558EC19A)
                    else -> drawMosque(canvas, width, height, index)
                }
                "hijri" -> when (index) {
                    0, 3 -> { drawCrescent(canvas, width, height, 0xDDEBD38A); drawMosque(canvas, width, height, index) }
                    1 -> drawArch(canvas, width, height, 0x558EC3BC)
                    2 -> { drawSun(canvas, width, height, 0x99EBCB83); drawHills(canvas, width, height, 0x668CAF90) }
                    else -> drawGeometry(canvas, width, height, 0x5575B5B2)
                }
                "mawlid" -> when (index) {
                    0, 3 -> drawMosque(canvas, width, height, index)
                    1 -> drawGeometry(canvas, width, height, 0x66EBD29A)
                    2 -> drawArch(canvas, width, height, 0x557CC3A1)
                    else -> drawCrescent(canvas, width, height, 0xDDE9D18A)
                }
                else -> when (index) {
                    0, 3 -> drawMosque(canvas, width, height, index)
                    1, 4 -> drawGeometry(canvas, width, height, 0x55EBD29A)
                    2 -> { drawSun(canvas, width, height, 0x99F3D58A); drawHills(canvas, width, height, 0x5582A981) }
                }
            }
        }
        return bitmap
    }

    private fun drawStars(c: Canvas, w: Int, h: Int, variant: Int, id: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFF0C7 }
        repeat(22) { i ->
            val x = ((i * 67 + variant * 31) % 101) / 100f * w
            val y = ((i * 43 + variant * 19) % 94) / 100f * h
            p.alpha = if (id in listOf("ramadan", "qadr", "last-ten") || variant == 3) 115 else 45
            c.drawCircle(x, y, w * (if (i % 5 == 0) .009f else .004f), p)
        }
    }

    private fun drawMosque(c: Canvas, w: Int, h: Int, variant: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x448DE0BD; style = Paint.Style.FILL }
        val y = h * .75f
        c.drawRect(0f, y, w.toFloat(), h.toFloat(), p)
        val width = w * .50f
        val left = (w - width) / 2f
        c.drawRoundRect(RectF(left, y - h * .20f, left + width, y + h * .02f), w * .03f, w * .03f, p)
        c.drawOval(RectF(w * .34f, y - h * .34f, w * .66f, y - h * .12f), p)
        val minaret = if (variant % 2 == 0) w * .085f else w * .07f
        c.drawRoundRect(RectF(left - minaret, y - h * .30f, left - minaret * .35f, y + h * .04f), minaret * .2f, minaret * .2f, p)
        c.drawRoundRect(RectF(left + width + minaret * .35f, y - h * .30f, left + width + minaret, y + h * .04f), minaret * .2f, minaret * .2f, p)
        c.drawCircle(left - minaret * .68f, y - h * .31f, minaret * .34f, p)
        c.drawCircle(left + width + minaret * .68f, y - h * .31f, minaret * .34f, p)
        repeat(5) { i -> c.drawRoundRect(RectF(w * (.40f + i * .045f), y - h * .12f, w * (.425f + i * .045f), y + h * .02f), w * .02f, w * .02f, Paint(p).apply { color = 0x44553322 }) }
    }

    private fun drawLantern(c: Canvas, x: Float, y: Float, size: Float, color: Long) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt(); style = Paint.Style.STROKE; strokeWidth = size * .035f }
        c.drawLine(x, y - size * .8f, x, y - size * .45f, p)
        c.drawArc(RectF(x - size * .10f, y - size * .53f, x + size * .10f, y - size * .35f), 180f, 180f, false, p)
        c.drawRoundRect(RectF(x - size * .29f, y - size * .38f, x + size * .29f, y + size * .43f), size * .11f, size * .11f, p)
        c.drawLine(x - size * .21f, y - size * .22f, x + size * .21f, y - size * .22f, p)
        c.drawLine(x - size * .21f, y + size * .25f, x + size * .21f, y + size * .25f, p)
        p.style = Paint.Style.FILL; p.alpha = 75
        c.drawOval(RectF(x - size * .14f, y - size * .18f, x + size * .14f, y + size * .22f), p)
    }

    private fun drawCrescent(c: Canvas, w: Int, h: Int, color: Long) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt() }
        val x = w * .77f; val y = h * .24f; val r = w * .105f
        c.drawCircle(x, y, r, p)
        p.color = 0xFF25405A.toInt()
        c.drawCircle(x + r * .39f, y - r * .25f, r * .84f, p)
    }

    private fun drawGeometry(c: Canvas, w: Int, h: Int, color: Long) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt(); style = Paint.Style.STROKE; strokeWidth = w * .006f }
        for (row in 0..4) for (col in 0..3) {
            val x = w * (.12f + col * .26f); val y = h * (.30f + row * .13f); val r = w * .07f
            c.drawRect(x - r, y - r, x + r, y + r, p)
            c.drawRect(x - r * .7f, y - r * .7f, x + r * .7f, y + r * .7f, p)
            c.drawCircle(x, y, r * .22f, p)
        }
    }

    private fun drawArch(c: Canvas, w: Int, h: Int, color: Long) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt(); style = Paint.Style.STROKE; strokeWidth = w * .018f }
        repeat(4) { i ->
            val inset = w * (.12f + i * .065f)
            c.drawArc(RectF(inset, h * .15f + inset, w - inset, h * .93f), 180f, 180f, false, p)
            c.drawLine(inset, h * .54f, inset, h * .91f, p)
            c.drawLine(w - inset, h * .54f, w - inset, h * .91f, p)
        }
    }

    private fun drawHills(c: Canvas, w: Int, h: Int, color: Long) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt() }
        val path = Path().apply { moveTo(0f, h * .76f); cubicTo(w * .23f, h * .59f, w * .34f, h * .86f, w * .55f, h * .72f); cubicTo(w * .77f, h * .58f, w * .86f, h * .70f, w.toFloat(), h * .61f); lineTo(w.toFloat(), h.toFloat()); lineTo(0f, h.toFloat()); close() }
        c.drawPath(path, p)
    }

    private fun drawSun(c: Canvas, w: Int, h: Int, color: Long) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt() }
        c.drawCircle(w * .76f, h * .34f, w * .11f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = w * .008f
        repeat(12) { i ->
            val a = Math.PI * i / 6
            val x1 = w * .76f + kotlin.math.cos(a).toFloat() * w * .14f
            val y1 = h * .34f + kotlin.math.sin(a).toFloat() * w * .14f
            val x2 = w * .76f + kotlin.math.cos(a).toFloat() * w * .19f
            val y2 = h * .34f + kotlin.math.sin(a).toFloat() * w * .19f
            c.drawLine(x1, y1, x2, y2, p)
        }
    }

    private fun drawSheep(c: Canvas, x: Float, y: Float, size: Float, variant: Int) {
        val wool = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (variant % 2 == 0) 0xFFF7F0D9.toInt() else 0xFFE8E0CC.toInt() }
        val face = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD5A58D.toInt() }
        val leg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF73594C.toInt(); strokeWidth = size * .045f; strokeCap = Paint.Cap.ROUND }
        val r = size * .115f
        c.drawOval(RectF(x - size * .40f, y - size * .29f, x + size * .36f, y + size * .22f), wool)
        for (i in 0..5) c.drawCircle(x - size * .32f + i * size * .125f, y - size * .20f - (i % 2) * size * .045f, r, wool)
        c.drawCircle(x + size * .38f, y - size * .08f, size * .15f, face)
        c.drawOval(RectF(x + size * .39f, y - size * .24f, x + size * .55f, y - size * .12f), face)
        c.drawOval(RectF(x + size * .35f, y - size * .01f, x + size * .49f, y + size * .07f), face)
        val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF342E2C.toInt() }
        c.drawCircle(x + size * .43f, y - size * .10f, size * .017f, eye)
        c.drawCircle(x + size * .51f, y - size * .08f, size * .017f, eye)
        for (dx in listOf(-.28f, -.12f, .14f, .29f)) c.drawLine(x + size * dx, y + size * .17f, x + size * dx, y + size * .39f, leg)
        val smile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF9D6B5B.toInt(); style = Paint.Style.STROKE; strokeWidth = size * .012f }
        c.drawArc(RectF(x + size * .43f, y - size * .02f, x + size * .51f, y + size * .05f), 10f, 150f, false, smile)
    }

    private fun drawCow(c: Canvas, x: Float, y: Float, size: Float, variant: Int) {
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (variant % 2 == 0) 0xFFF8F3E9.toInt() else 0xFFE9E2D1.toInt() }
        val patch = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF554C47.toInt() }
        val face = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD9A995.toInt() }
        val leg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF615147.toInt(); strokeWidth = size * .05f; strokeCap = Paint.Cap.ROUND }
        c.drawOval(RectF(x - size * .42f, y - size * .27f, x + size * .28f, y + size * .23f), body)
        c.drawOval(RectF(x - size * .24f, y - size * .25f, x - size * .04f, y - size * .03f), patch)
        c.drawOval(RectF(x + size * .06f, y + size * .01f, x + size * .23f, y + size * .19f), patch)
        c.drawCircle(x + size * .34f, y - size * .09f, size * .16f, body)
        c.drawOval(RectF(x + size * .36f, y - size * .21f, x + size * .48f, y - size * .13f), face)
        c.drawOval(RectF(x + size * .32f, y + size * .00f, x + size * .50f, y + size * .12f), face)
        val horn = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE2C981.toInt(); style = Paint.Style.STROKE; strokeWidth = size * .035f; strokeCap = Paint.Cap.ROUND }
        c.drawLine(x + size * .28f, y - size * .21f, x + size * .23f, y - size * .31f, horn)
        c.drawLine(x + size * .43f, y - size * .21f, x + size * .49f, y - size * .30f, horn)
        val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF302B28.toInt() }
        c.drawCircle(x + size * .36f, y - size * .11f, size * .016f, eye)
        c.drawCircle(x + size * .44f, y - size * .11f, size * .016f, eye)
        for (dx in listOf(-.28f, -.08f, .14f, .24f)) c.drawLine(x + size * dx, y + size * .17f, x + size * dx, y + size * .39f, leg)
    }

    private fun drawKaaba(c: Canvas, w: Int, h: Int) {
        val x = w * .5f; val y = h * .68f
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC17242A.toInt() }
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE4C270.toInt(); style = Paint.Style.STROKE; strokeWidth = w * .016f }
        c.drawRoundRect(RectF(x - w * .19f, y - h * .16f, x + w * .19f, y + h * .17f), w * .015f, w * .015f, body)
        c.drawRect(x - w * .19f, y - h * .07f, x + w * .19f, y - h * .015f, gold)
        c.drawRect(x - w * .19f, y + h * .07f, x + w * .19f, y + h * .09f, gold)
    }

    fun saveToGallery(context: Context, bitmap: Bitmap, name: String): String? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$name-${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/تهاني إسلامية")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            uri.toString()
        } catch (_: Exception) { null }
    }

    fun share(context: Context, bitmap: Bitmap, title: String) {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "tahani-${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "image/png"; putExtra(android.content.Intent.EXTRA_STREAM, uri); putExtra(android.content.Intent.EXTRA_SUBJECT, title)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(intent, "مشاركة التهنئة"))
    }
}
