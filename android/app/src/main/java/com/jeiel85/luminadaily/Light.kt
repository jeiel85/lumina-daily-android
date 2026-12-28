package com.jeiel85.luminadaily

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** 한 시각의 빛. 셰이더의 uniform 과 하나씩 맞는다. */
class Light(val x: Float, val y: Float, val height: Float, val lamp: Float, val paper: FloatArray, val sun: FloatArray, val shade: FloatArray) {
    fun at(nx: Float, ny: Float) = Light(nx, ny, height, lamp, paper, sun, shade)

    companion object {
        private class Tone(val paper: FloatArray, val sun: FloatArray, val shade: FloatArray)
        private fun c(r: Float, g: Float, b: Float) = floatArrayOf(r, g, b)
        private val MORNING = Tone(c(.955f, .935f, .89f), c(1.06f, 1f, .90f), c(.69f, .71f, .76f))
        private val NOON = Tone(c(.955f, .94f, .905f), c(1.04f, 1.02f, .98f), c(.70f, .73f, .77f))
        private val DUSK = Tone(c(.95f, .92f, .87f), c(1.10f, .86f, .62f), c(.60f, .53f, .59f))
        private val NIGHT = Tone(c(.93f, .89f, .82f), c(1.02f, .82f, .58f), c(.10f, .10f, .14f))
        private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
        private fun mix(a: FloatArray, b: FloatArray, t: Float) = FloatArray(3) { mix(a[it], b[it], t) }
        private fun mix(a: Tone, b: Tone, t: Float) = Tone(mix(a.paper, b.paper, t), mix(a.sun, b.sun, t), mix(a.shade, b.shade, t))

        fun now() = of(LocalDate.now(), LocalTime.now())

        /** 낮의 길이는 북위 37도쯤의 계절을 따른다. 위치 권한을 묻지 않으려고 어림한다. */
        fun of(date: LocalDate, time: LocalTime): Light {
            val h = time.toSecondOfDay() / 3600f
            val half = 6f + 1.2f * -cos((date.dayOfYear + 10) * 2 * PI / 365).toFloat()
            val x = (h - (12.5f - half)) / (2 * half)
            val dayness = ((0.5f - abs(x - 0.5f)) * 2 * half / 0.6f).coerceIn(-1f, 1f)
            val lamp = ((1 - dayness) / 2).let { it * it * (3 - 2 * it) }
            val t = x.coerceIn(0f, 1f)
            val arc = sin(t * PI).toFloat()
            val day = if (t < .5f) mix(MORNING, NOON, t * 2) else mix(NOON, DUSK, ((t - .5f) * 2).let { it * it })
            val tone = mix(day, NIGHT, lamp)
            return Light(
                mix(mix(-.02f, 1.02f, t), .60f, lamp), mix(.30f - .32f * arc, .40f, lamp),
                mix(.32f + .42f * arc, .40f, lamp), lamp, tone.paper, tone.sun, tone.shade,
            )
        }
    }
}
