package com.jeiel85.luminadaily

import android.graphics.Bitmap
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PressTest {
    private val c = RuntimeEnvironment.getApplication()
    private val book = Book.of(c)
    private val phone = Press.Form(1080, 2340, 2.625f, 80f, 270f)

    /** 가장자리 여백 안에 잉크가 있으면 글자가 넘친 것이다. */
    private fun spills(b: Bitmap, f: Press.Form, margin: Int): Boolean {
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        for (y in 0 until b.height) for (x in 0 until b.width) if ((px[y * b.width + x] shr 16 and 255) > 90 && (x < margin || x >= b.width - margin || y >= f.height - f.bottom)) return true
        return false
    }

    @Test fun `어느 장도 어느 말로도 종이 밖으로 넘치지 않는다`() {
        val small = Press.Form(360, 640, 1f, 24f, 100f, large = true); val over = ArrayList<String>()
        for (p in book.pages) for (l in LANGS) {
            val b = Press.set(c, p, LocalDate.of(2026, 9, 28), l, small)
            if (spills(b, small, 16)) over += "${p.id} $l"; b.recycle()
        }
        assertEquals(emptyList<String>(), over)
    }

    @Test fun `위젯에서도 넘치지 않는다`() {
        val f = Press.Form(540, 330, 3f, 0f, 0f, tiny = true); val over = ArrayList<String>()
        for (p in book.pages) for (l in LANGS) { val b = Press.set(c, p, null, l, f); if (spills(b, f, 30)) over += "${p.id} $l"; b.recycle() }
        assertEquals(emptyList<String>(), over)
    }

    @Test fun `미리보기에 쓸 판을 뽑는다`() {
        val out = File("build/press").apply { mkdirs() }
        fun save(n: String, b: Bitmap) = File(out, "$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val d = LocalDate.of(2026, 12, 28)
        for ((id, l) in listOf("an-learn" to "ko", "wa-drum" to "en", "lz-water" to "ja", "yun-star" to "ko", "zz-frog" to "zh", "st-64" to "ko", "yun-lamp" to "en", "pa-reed" to "ja", "cg-melon" to "ko")) save("$id-$l", Press.set(c, book[id]!!, d, l, phone))
        save("tablet", Press.set(c, book["an-known"]!!, d, "ko", Press.Form(1600, 2560, 2.5f, 60f, 260f)))
        save("card", Press.set(c, book["ma-good"]!!, d, "ko", Press.Form(1080, 1920, 2.6f, 150f, 230f), mark = true))
        save("widget", Press.set(c, book["lz-step"]!!, null, "ko", Press.Form(860, 400, 2.6f, 0f, 0f, tiny = true)))
    }
}
