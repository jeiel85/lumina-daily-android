package com.jeiel85.luminadaily

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class BookTest {
    private val book = Book.of(RuntimeEnvironment.getApplication())

    @Test fun `펼친 날은 몇 번을 물어도 같은 장`() {
        val s = Store(RuntimeEnvironment.getApplication())
        val a = s.today(20000).id
        s.today(20001); s.today(20002)
        assertEquals(a, s.today(20000).id)
    }

    @Test fun `모두 볼 때까지 되풀이하지 않고 그 뒤에는 오래된 장부터`() {
        val seen = HashMap<Long, String>()
        for (d in 0L until book.pages.size) seen[d] = Almanac.pick(d, seen, book.pages).id
        assertEquals(book.pages.size, seen.values.toSet().size)
        val again = Almanac.pick(book.pages.size.toLong(), seen, book.pages).id
        assertTrue(seen.entries.first { it.value == again }.key < 12)
    }

    @Test fun `같은 책이 이틀 잇달아 나오지 않는다`() {
        val seen = HashMap<Long, String>(); var same = 0; var before = ""
        for (d in 0L until 330) { val p = Almanac.pick(d, seen, book.pages); seen[d] = p.id; if (p.work.id == before) same++; before = p.work.id }
        assertEquals(0, same)
    }

    @Test fun `없어진 장을 가리키는 기록에서도 고른다`() { assertNotNull(Almanac.pick(5, mapOf(5L to "gone", 4L to "gone2"), book.pages)) }

    @Test fun `간직한 표시는 나중에 바꾼 쪽을 따른다`() {
        val s = Store(RuntimeEnvironment.getApplication())
        s.keep("a", true, 10); s.keep("b", true, 10); s.keep("c", false, 30)
        val up = s.merge(mapOf("b" to Store.Mark(false, 20), "c" to Store.Mark(true, 5), "d" to Store.Mark(true, 7)))
        assertEquals(setOf("a", "d"), s.kept)
        assertEquals(setOf("a", "c"), up.keys)
    }

    @Test fun `알림은 늘 앞날의 그 시각`() {
        val now = LocalDateTime.of(2026, 12, 31, 8, 0)
        assertEquals(LocalDateTime.of(2027, 1, 1, 8, 0), Reminder.next(now, 480))
        assertEquals(LocalDateTime.of(2026, 12, 31, 8, 1), Reminder.next(now, 481))
    }

    @Test fun `1점대 알림 시각 읽기`() {
        assertEquals(510, Cloud.minutes("08:30")); assertNull(Cloud.minutes("25:00")); assertNull(Cloud.minutes("")); assertNull(Cloud.minutes(null))
    }

    @Test fun `빛은 하루 내내 튀지 않는다`() {
        for (date in listOf(LocalDate.of(2026, 6, 21), LocalDate.of(2026, 12, 21))) {
            var p = Light.of(date, LocalTime.MIN)
            for (m in 1 until 1440) {
                val l = Light.of(date, LocalTime.ofSecondOfDay(m * 60L))
                assertTrue("$date $m", kotlin.math.abs(l.x - p.x) < .06f && kotlin.math.abs(l.lamp - p.lamp) < .06f && l.height > .2f)
                p = l
            }
            assertEquals(0f, Light.of(date, LocalTime.NOON).lamp, .001f); assertEquals(1f, Light.of(date, LocalTime.MIDNIGHT).lamp, .001f)
        }
    }
}
