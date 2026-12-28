package com.jeiel85.luminadaily

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.min

/** 판을 짠다. 결과 그림의 R 은 잉크, G 는 잉크 글자가 눌린 깊이, B 는 잉크 없이 누른 깊이다. */
object Press {
    class Form(val width: Int, val height: Int, val dp: Float, val top: Float, val bottom: Float, val large: Boolean = false, val tiny: Boolean = false)

    private val faces = HashMap<String, Typeface>()
    fun face(c: Context, lang: String, bold: Boolean): Typeface = synchronized(faces) {
        val name = when (lang) { "zh" -> null; "ja" -> if (bold) "ja_semibold" else "ja_regular"; else -> if (bold) "ko_semibold" else "ko_regular" }
        faces.getOrPut(name ?: "zh$bold") {
            if (name == null) Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            else Typeface.createFromAsset(c.assets, "fonts/$name.ttf")
        }
    }

    fun locale(lang: String): Locale = if (lang == "zh") Locale.SIMPLIFIED_CHINESE else Locale.forLanguageTag(lang)

    private class Slug(val text: String, val x: Float, val y: Float, val paint: Paint, val depth: Int, val blind: Boolean)

    fun set(c: Context, page: Page, day: LocalDate?, lang: String, f: Form, mark: Boolean = false): Bitmap {
        val u = f.dp * min(f.width / f.dp / 411f, 1.5f)          // 판의 기본 치수. 넓은 화면에서는 함께 커진다
        val left = maxOf(32 * u, (f.width - 640 * f.dp) / 2)
        val right = f.width - left
        fun paint(size: Float, bold: Boolean, l: String = lang) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = face(c, l, bold); textSize = size; textLocale = locale(l); color = Color.WHITE
        }
        if (f.tiny) return small(c, page, lang, f, u)
        val slugs = ArrayList<Slug>()
        var y = f.top + 26 * u
        if (day != null) {
            val small = paint(14 * u, true)
            val month = day.month.getDisplayName(TextStyle.FULL_STANDALONE, locale(lang))
            slugs += Slug(month, left, y, small, 60, false)
            val week = day.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, locale(lang)); val wp = paint(14 * u, false)
            slugs += Slug(week, right - wp.measureText(week), y, wp, 60, false)
        }
        val room = f.height - f.bottom - y
        val lines = page.lines(lang)
        val quote = paint((if (lang == "en") 38 else 41) * u * (if (f.large) 1.15f else 1f), true)
        val widest = lines.maxOf { s -> quote.measureText(s) }
        if (widest > right - left) quote.textSize *= (right - left) / widest
        val rest = page.original(lang)
        val han = rest != null && rest.none { it in 'a'..'z' || it in '가'..'힣' }
        val op = paint((if (han) 16f else 14.5f) * u, false, if (han || rest?.any { it in '가'..'힣' } == true) "ko" else "en")
        val source = rest?.let { wrap(it, op, right - left) }.orEmpty()
        fun tall() = lines.size * quote.textSize * 1.5f + source.size * op.textSize * 1.55f + 108 * u
        val numeral = if (day != null) min(136 * u, room - tall() - 30 * u) else 0f
        if (day != null && numeral > 60 * u) {
            val n = paint(numeral * 1.1f, false)
            y += numeral * .98f
            slugs += Slug(day.dayOfMonth.toString(), left - 5 * u, y, n, 255, true)
        }
        while (tall() > f.height - f.bottom - y && quote.textSize > 17 * u) quote.textSize *= .95f
        val slack = f.height - f.bottom - y - tall()
        y += quote.textSize * 1.2f + (slack * .30f).coerceIn(0f, 90 * u)
        for (line in lines) { slugs += Slug(line, left, y, quote, 255, false); y += quote.textSize * 1.5f }
        y += 4 * u
        for (s in source) { slugs += Slug(s, left, y, op, 95, false); y += op.textSize * 1.55f }
        y += 22 * u
        slugs += Slug(page.work.title[lang], left, y, paint(15 * u, true), 95, false)
        slugs += Slug(page.place[lang], left, y + 22 * u, paint(13 * u, false), 85, false)
        if (mark) { val m = paint(12 * u, true, "en"); slugs += Slug("Lumina Daily", left, f.height - 44 * u, m, 80, false) }
        return pull(slugs, f, u)
    }

    /** 위젯: 문장과 책 이름만. 줄 나눔은 그대로 두고 들어갈 수 있는 가장 큰 크기로 짠다. */
    private fun small(c: Context, page: Page, lang: String, f: Form, u: Float): Bitmap {
        val pad = 22 * f.dp; val lines = page.lines(lang); val step = if (lines.size > 3) 1.38f else 1.45f
        val q = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = face(c, lang, true); textLocale = locale(lang); color = Color.WHITE; textSize = 34 * f.dp }
        val t = Paint(q).apply { typeface = face(c, lang, false); textSize = 13 * f.dp }
        t.textSize = min(t.textSize, t.textSize * (f.width - 2 * pad) / t.measureText(page.work.title[lang]))
        q.textSize = minOf(q.textSize, q.textSize * (f.width - 2 * pad) / lines.maxOf { s -> q.measureText(s) }, (f.height - 2 * pad - 24 * f.dp) / (lines.size * step))
        var y = (f.height - 24 * f.dp - lines.size * q.textSize * step) / 2 + q.textSize * 1.08f
        val slugs = lines.map { s -> Slug(s, pad, y, q, 200, false).also { y += q.textSize * step } } + Slug(page.work.title[lang], pad, f.height - pad, t, 85, false)
        return pull(slugs, f, u)
    }

    private fun wrap(s: String, p: Paint, width: Float): List<String> {
        val out = ArrayList<String>(); var rest = s
        while (rest.isNotEmpty()) {
            var n = p.breakText(rest, true, width, null).coerceAtLeast(1)
            if (n < rest.length) { val cut = rest.lastIndexOfAny(charArrayOf(' ', '，', '、'), n - 1); if (cut > n / 3) n = cut + 1 }
            out += rest.take(n).trim(); rest = rest.drop(n).trim()
        }
        return if (out.size > 3) out.take(3).mapIndexed { i, t -> if (i == 2) "$t…" else t } else out
    }

    private fun pull(slugs: List<Slug>, f: Form, u: Float): Bitmap {
        fun layer(draw: (Canvas) -> Unit) = Bitmap.createBitmap(f.width, f.height, Bitmap.Config.ALPHA_8).also { draw(Canvas(it)) }
        val ink = layer { cv -> slugs.filter { !it.blind }.forEach { cv.drawText(it.text, it.x, it.y, it.paint) } }
        fun soft(s: Slug, r: Float) = Paint(s.paint).apply { maskFilter = BlurMaskFilter(r, BlurMaskFilter.Blur.NORMAL); alpha = s.depth }
        val deep = layer { cv -> slugs.filter { !it.blind }.forEach { cv.drawText(it.text, it.x, it.y, soft(it, .95f * u)) } }
        val blind = layer { cv -> slugs.filter { it.blind }.forEach { cv.drawText(it.text, it.x, it.y, soft(it, 1.4f * u)) } }
        val out = Bitmap.createBitmap(f.width, f.height, Bitmap.Config.ARGB_8888); val cv = Canvas(out)
        cv.drawColor(Color.BLACK)
        val add = Paint().apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.ADD) }
        for ((b, color) in listOf(ink to Color.RED, deep to Color.GREEN, blind to Color.BLUE)) { add.color = color; cv.drawBitmap(b, 0f, 0f, add); b.recycle() }
        return out
    }
}
