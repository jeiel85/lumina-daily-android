package com.jeiel85.luminadaily

import android.content.Context
import androidx.core.content.edit
import java.time.LocalDate
import java.util.Locale

/** 기기에 남기는 것 전부: 펼친 날, 간직한 장, 설정. */
class Store(context: Context) {
    val context: Context = context.applicationContext
    private val p = this.context.getSharedPreferences("lumina", Context.MODE_PRIVATE)

    val seen: Map<Long, String>
        get() = p.all.entries.mapNotNull { (k, v) -> if (k.startsWith("d:") && v is String) k.drop(2).toLongOrNull()?.let { it to v } else null }.toMap()

    fun today(day: Long = LocalDate.now().toEpochDay()): Page = synchronized(LOCK) {
        val page = Almanac.pick(day, seen, Book.of(this.context).pages)
        if (p.getString("d:$day", null) != page.id) p.edit(commit = true) { putString("d:$day", page.id) }
        page
    }

    fun addSeen(day: Long, id: String) { if (!p.contains("d:$day")) p.edit { putString("d:$day", id) } }

    val kept: Set<String> get() = p.getStringSet("kept", emptySet())!!.toSet()
    fun keep(id: String, on: Boolean) = p.edit { putStringSet("kept", if (on) kept + id else kept - id) }

    var chosenLang: String?
        get() = p.getString("lang", null)
        set(v) = p.edit { putString("lang", v) }
    val lang: String get() = chosenLang ?: Locale.getDefault().language.takeIf { it in LANGS } ?: "en"

    /** 알림 시각(자정부터 분). 음수면 꺼짐. */
    var remindAt: Int
        get() = p.getInt("remind", -1)
        set(v) = p.edit { putInt("remind", v) }

    var large: Boolean
        get() = p.getBoolean("large", false)
        set(v) = p.edit { putBoolean("large", v) }
    var touchedLight: Boolean
        get() = p.getBoolean("touched", false)
        set(v) = p.edit { putBoolean("touched", v) }
    var askedReminder: Boolean
        get() = p.getBoolean("asked", false)
        set(v) = p.edit { putBoolean("asked", v) }
    /** 1.x 설정을 옮겨 온 계정. 같은 계정에서 두 번 덮어쓰지 않는다. */
    var movedFrom: String?
        get() = p.getString("moved", null)
        set(v) = p.edit { putString("moved", v) }

    companion object { private val LOCK = Any() }
}
