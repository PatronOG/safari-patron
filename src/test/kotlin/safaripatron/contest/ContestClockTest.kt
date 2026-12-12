package safaripatron.contest

import kotlin.test.*

class ContestClockTest {
    private val start = 15 * 60 * 1000L

    @Test fun mirrorsSidebarEvenWhenLocalClockIsTwoSecondsAhead() {
        val clock = ContestClock()
        val now = start + 994_000
        clock.update(now, null)
        assertEquals(176, clock.remaining)
        clock.update(now, ContestClock.read(listOf("Miria’s Contest 2m58s", "UNCOMMON with 419")))
        assertEquals(178, clock.remaining)
        clock.update(now + 50, ContestClock.read(listOf("Miria's Contest 2m57s")))
        assertEquals(177, clock.remaining)
        clock.update(now + 2050, null)
        assertEquals(175, clock.remaining)
    }

    @Test fun readsOnlyTheMiriaTimer() {
        assertEquals(60, ContestClock.read(listOf("Miria's Contest 1m")))
        assertEquals(59, ContestClock.read(listOf("Miria's Contest 59s")))
        assertEquals(1170, ContestClock.read(listOf("Miria's Contest: 19m 30s")))
        assertNull(ContestClock.read(listOf("Miria's Contest:", "Jacob's Contest 3m4s")))
        assertNull(ContestClock.read(listOf("Miria's Contest 2m99s")))
    }

    @Test fun countsDownEverySecondOfTheBreakAndRollsOverOnce() {
        val clock = ContestClock()
        val end = start + 1172_000
        clock.update(end - 1000, 1)
        assertEquals(1, clock.remaining)
        val previous = clock.window
        for (i in 0..29) {
            clock.update(end + i * 1000L, if (i < 2) 0 else null)
            assertEquals(0, clock.remaining)
            assertEquals(30 - i, clock.nextStart)
            assertEquals(previous, clock.window)
        }
        clock.update(end + 30_000, null)
        assertEquals(1170, clock.remaining)
        assertEquals(previous + 1, clock.window)
        clock.update(end + 31_000, 1169)
        assertEquals(previous + 1, clock.window)
    }

    @Test fun hiddenSidebarStillStartsTheBreakWithoutAZeroPacket() {
        val clock = ContestClock()
        clock.update(start + 1166_000, 2)
        clock.update(start + 1167_000, null)
        assertEquals(1, clock.remaining)
        clock.update(start + 1168_000, null)
        assertEquals(30, clock.nextStart)
    }
}
