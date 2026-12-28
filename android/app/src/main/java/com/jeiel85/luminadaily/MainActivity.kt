package com.jeiel85.luminadaily

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val bars = SystemBarStyle.light(0, 0x33000000)
        enableEdgeToEdge(bars, bars)
        Reminder.set(this)
        setContent { App(Store(this)) }
    }

    override fun onStop() { super.onStop(); TodayWidget.refresh(this) }
}

/** 9:16 그림으로 찍어 보낸다. */
suspend fun send(c: Context, page: Page, day: LocalDate, lang: String, title: String) {
    val file = withContext(Dispatchers.Default) {
        val f = Press.Form(1080, 1920, 2.6f, 150f, 230f)
        val form = Press.set(c, page, day, lang, f, mark = true)
        val b = Proof.print(c, form, f.dp, Light.now()); form.recycle()
        File(c.cacheDir, "send").apply { mkdirs() }.resolve("lumina-${page.id}.png").also { o -> o.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }; b.recycle() }
    }
    val uri = FileProvider.getUriForFile(c, "${c.packageName}.fileprovider", file)
    val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    i.clipData = android.content.ClipData.newRawUri(null, uri)
    c.startActivity(Intent.createChooser(i, title))
}
