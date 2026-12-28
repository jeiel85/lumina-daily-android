package com.jeiel85.luminadaily

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    private val app = RuntimeEnvironment.getApplication()

    @org.junit.Before fun firebase() { com.google.firebase.FirebaseApp.initializeApp(app) }

    private fun shot(name: String, lang: String, content: @Composable (Store) -> Unit) {
        val s = Store(app); s.chosenLang = lang
        val today = LocalDate.now().toEpochDay()
        for (d in today - 9..today) s.today(d)
        s.keep(s.today(today - 1).id, true); s.keep(s.today(today - 4).id, true)
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent { Sheet(lang) { content(s) } }
        shadowOf(Looper.getMainLooper()).idle()
        val v = a.window.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
        val row = IntArray(b.width * b.height); b.getPixels(row, 0, b.width, 0, 0, b.width, b.height)
        assertTrue("$name 이 비었다", row.toSet().size > 50)
        File("build/press").mkdirs(); File("build/press/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `지난 장`() = shot("shelf", "ko") { Shelf(it, WORDS.getValue("ko"), "ko", {}, {}) {} }
    @Test fun `지난 장 영어`() = shot("shelf-en", "en") { Shelf(it, WORDS.getValue("en"), "en", {}, {}) {} }
    @Test fun `오늘`() = shot("page", "ko") { App(it) }
    @Test fun `설정`() = shot("settings", "ko") { Settings(it, WORDS.getValue("ko"), {}, {}, false, {}, {}) }
}
