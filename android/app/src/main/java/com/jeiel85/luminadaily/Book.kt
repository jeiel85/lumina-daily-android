package com.jeiel85.luminadaily

import android.content.Context
import org.json.JSONObject

/** 네 언어로 적힌 말 하나. */
class Tongue(private val m: Map<String, String>) {
    operator fun get(lang: String): String = m[lang] ?: m.getValue("en")

    companion object {
        fun of(o: JSONObject) = Tongue(LANGS.associateWith { o.getString(it) })
    }
}

val LANGS = listOf("ko", "en", "ja", "zh")

class Work(val id: String, val title: Tongue, val who: Tongue, val era: Tongue, val about: Tongue)

/** 책 한 장. text 의 줄은 손으로 나눈 것이다. */
class Page(val id: String, val work: Work, val place: Tongue, val source: String, private val text: Tongue, val note: Tongue?) {
    fun lines(lang: String): List<String> = text[lang].split('/')
    fun plain(lang: String): String = lines(lang).joinToString(if (lang == "ja" || lang == "zh") "" else " ")

    /** 원문이 읽는 말과 같으면 따로 싣지 않는다. */
    fun original(lang: String): String? {
        val own = when {
            source.any { it in '가'..'힣' } -> "ko"
            source.any { it in 'a'..'z' } -> "en"
            else -> "hanmun"
        }
        return source.takeIf { own != lang }
    }
}

class Book(val pages: List<Page>) {
    private val byId = pages.associateBy { it.id }
    operator fun get(id: String): Page? = byId[id]

    companion object {
        @Volatile private var open: Book? = null

        fun of(c: Context): Book = open ?: synchronized(this) {
            open ?: parse(c.applicationContext.assets.open("pages.json").bufferedReader().use { it.readText() }).also { open = it }
        }

        fun parse(json: String): Book {
            val root = JSONObject(json)
            val ws = root.getJSONObject("works")
            val works = ws.keys().asSequence().associateWith { k ->
                val w = ws.getJSONObject(k)
                Work(k, Tongue.of(w), Tongue.of(w.getJSONObject("who")), Tongue.of(w.getJSONObject("when")), Tongue.of(w.getJSONObject("about")))
            }
            val ps = root.getJSONArray("pages")
            return Book(List(ps.length()) { i ->
                val p = ps.getJSONObject(i)
                Page(p.getString("id"), works.getValue(p.getString("work")), Tongue.of(p.getJSONObject("loc")),
                    p.getString("src"), Tongue.of(p), p.optJSONObject("note")?.let { Tongue.of(it) })
            })
        }
    }
}

object Almanac {
    /**
     * 그날의 장. 이미 펼친 날이면 그때 그 장이고, 아니면 아직 안 본 장 가운데서 고른다.
     * 모두 보았으면 가장 오래전에 본 장으로 돌아간다. 전날과 같은 책은 되도록 잇지 않는다.
     */
    fun pick(day: Long, seen: Map<Long, String>, pages: List<Page>): Page {
        seen[day]?.let { id -> pages.find { it.id == id }?.let { return it } }
        val last = HashMap<String, Long>()
        for ((d, id) in seen) if (d < day) last[id] = maxOf(last[id] ?: Long.MIN_VALUE, d)
        val before = seen[day - 1]?.let { id -> pages.find { it.id == id }?.work?.id }
        val unseen = pages.filter { it.id !in last }.sortedBy { mix(it.id) }
        val order = unseen.ifEmpty { pages.sortedBy { last[it.id] }.take(12) }
        return order.firstOrNull { it.work.id != before } ?: order.first()
    }

    private fun mix(id: String): Int { var h = 0x2f; for (c in id) h = (h xor c.code) * 0x01000193; return h xor (h ushr 13) }
}
