package com.genshintracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant

class GameClockTest {

    // El 11/11/2026 es miércoles.

    @Test
    fun `antes de las 4 hora del servidor sigue siendo el dia anterior`() {
        // 02:59 UTC = 03:59 en Europa (UTC+1)
        val now = Instant.parse("2026-11-11T02:59:00Z")
        assertEquals(DayOfWeek.TUESDAY, GameClock.gameDay(now, Server.EUROPE))
    }

    @Test
    fun `a las 4 en punto cambia el dia`() {
        val now = Instant.parse("2026-11-11T03:00:00Z") // 04:00 en Europa
        assertEquals(DayOfWeek.WEDNESDAY, GameClock.gameDay(now, Server.EUROPE))
    }

    @Test
    fun `cada servidor usa su propia zona horaria`() {
        val now = Instant.parse("2026-11-11T20:30:00Z")
        // Asia: 04:30 del jueves 12 -> jueves
        assertEquals(DayOfWeek.THURSDAY, GameClock.gameDay(now, Server.ASIA))
        // Europa: 21:30 del miércoles -> miércoles
        assertEquals(DayOfWeek.WEDNESDAY, GameClock.gameDay(now, Server.EUROPE))
        // América: 15:30 del miércoles -> miércoles
        assertEquals(DayOfWeek.WEDNESDAY, GameClock.gameDay(now, Server.AMERICA))
    }

    @Test
    fun `america cambia de dia a las 9 UTC`() {
        assertEquals(DayOfWeek.TUESDAY, GameClock.gameDay(Instant.parse("2026-11-11T08:59:59Z"), Server.AMERICA))
        assertEquals(DayOfWeek.WEDNESDAY, GameClock.gameDay(Instant.parse("2026-11-11T09:00:00Z"), Server.AMERICA))
    }

    @Test
    fun `proximo reinicio y tiempo restante`() {
        val now = Instant.parse("2026-11-11T02:00:00Z") // 03:00 en Europa, aún martes de juego
        assertEquals(Instant.parse("2026-11-11T03:00:00Z"), GameClock.nextReset(now, Server.EUROPE))
        assertEquals(Duration.ofHours(1), GameClock.timeUntilReset(now, Server.EUROPE))

        val later = Instant.parse("2026-11-11T10:00:00Z") // 11:00 en Europa
        assertEquals(Instant.parse("2026-11-12T03:00:00Z"), GameClock.nextReset(later, Server.EUROPE))
    }

    @Test
    fun `disponibilidad de dominios`() {
        val mondayThursday = listOf(1, 4, 7)
        assertTrue(GameClock.isAvailable(mondayThursday, 1))
        assertFalse(GameClock.isAvailable(mondayThursday, 2))
        assertTrue("el domingo todo está abierto", GameClock.isAvailable(listOf(2, 5, 7), 7))
    }

    @Test
    fun `nombre del dia en espanol`() {
        assertEquals("Miércoles", GameClock.dayName(3))
    }
}
