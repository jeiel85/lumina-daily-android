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

    /** 다른 기기에서 먼저 펼친 장이 있으면 그날의 장을 그것으로 맞춘다. */
    fun putSeen(day: Long, id: String) = p.edit { putString("d:$day", id) }

    /** 장마다 간직했는지와 마지막으로 바꾼 때. 기기끼리는 나중에 바꾼 쪽을 따른다. */
    class Mark(val on: Boolean, val at: Long)

    val marks: Map<String, Mark>
        get() = p.all.entries.mapNotNull { (k, v) -> if (k.startsWith("k:") && v is Long && v != 0L) k.drop(2) to Mark(v > 0, kotlin.math.abs(v)) else null }.toMap()
    val kept: Set<String> get() = marks.filterValues { it.on }.keys
    fun keep(id: String, on: Boolean, at: Long = System.currentTimeMillis()) = p.edit { putLong("k:$id", if (on) at else -at) }

    /** 서버의 표시를 받아들이고, 서버에 올려야 할 것(이쪽이 더 새것)을 돌려준다. */
    fun merge(there: Map<String, Mark>): Map<String, Mark> {
        val here = marks
        for ((id, m) in there) if (m.at > (here[id]?.at ?: 0)) keep(id, m.on, m.at)
        return here.filter { (id, m) -> m.at > (there[id]?.at ?: 0) }
    }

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
