package com.genshintracker.domain

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

/** Servidores del juego con su zona horaria (sin horario de verano: el juego usa offsets fijos). */
enum class Server(val label: String, val utcOffsetHours: Int) {
    EUROPE("Europa (UTC+1)", 1),
    AMERICA("América (UTC−5)", -5),
    ASIA("Asia (UTC+8)", 8),
    TW_HK_MO("TW/HK/MO (UTC+8)", 8);

    val offset: ZoneOffset get() = ZoneOffset.ofHours(utcOffsetHours)
}

/** Cálculo del "día de juego": el día cambia a las 04:00 hora del servidor. */
object GameClock {
    const val RESET_HOUR = 4

    fun gameDate(now: Instant, server: Server): LocalDate =
        now.atOffset(server.offset).minusHours(RESET_HOUR.toLong()).toLocalDate()

    fun gameDay(now: Instant, server: Server): DayOfWeek = gameDate(now, server).dayOfWeek

    /** Día de la semana en formato 1 (lunes) … 7 (domingo), igual que en materials.json. */
    fun gameDayNumber(now: Instant, server: Server): Int = gameDay(now, server).value

    fun nextReset(now: Instant, server: Server): Instant =
        gameDate(now, server).plusDays(1).atTime(RESET_HOUR, 0).toInstant(server.offset)

    fun timeUntilReset(now: Instant, server: Server): Duration = Duration.between(now, nextReset(now, server))

    fun dayName(day: Int): String =
        DayOfWeek.of(day).getDisplayName(TextStyle.FULL, Locale.forLanguageTag("es-ES")).replaceFirstChar { it.uppercase() }

    fun shortDayName(day: Int): String =
        DayOfWeek.of(day).getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("es-ES")).replaceFirstChar { it.uppercase() }

    /** Un material de dominio está disponible hoy si su lista de días lo incluye (el domingo, todo). */
    fun isAvailable(days: List<Int>, today: Int): Boolean = days.isEmpty() || today == 7 || today in days
}

fun Duration.formatHm(): String {
    val h = toHours()
    val m = toMinutesPart()
    return if (h > 0) "${h} h ${m} min" else "$m min"
}
