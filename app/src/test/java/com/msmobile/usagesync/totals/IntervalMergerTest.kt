package com.msmobile.usagesync.totals

import org.junit.Assert.assertEquals
import org.junit.Test

class IntervalMergerTest {
    private val merger = IntervalMerger()
    private val day = Interval(0, 1_000)

    @Test
    fun `spec example counts the shared 20 minutes once`() {
        val totals = merger.totals(
            mapOf("tablet" to listOf(Interval(0, 60)), "phone" to listOf(Interval(40, 90))),
            day,
        )
        assertEquals(90, totals.combined)
        assertEquals(mapOf("tablet" to 60L, "phone" to 50L), totals.perDevice)
        assertEquals(20, totals.overlap)
        assertEquals(listOf(Interval(40, 60)), totals.shared)
    }

    @Test
    fun `shared time with three devices is not repeated`() = assertEquals(
        listOf(Interval(10, 30)),
        merger.shared(listOf(listOf(Interval(0, 30)), listOf(Interval(10, 40)), listOf(Interval(10, 20)))),
    )

    @Test
    fun `gaps are not counted`() = assertCombined(20, listOf(Interval(0, 10)), listOf(Interval(50, 60)))

    @Test
    fun `touching intervals join`() {
        assertEquals(listOf(Interval(0, 20)), merger.union(listOf(Interval(10, 20), Interval(0, 10))))
    }

    @Test
    fun `an interval inside another adds nothing`() = assertCombined(100, listOf(Interval(0, 100)), listOf(Interval(20, 30)))

    @Test
    fun `identical intervals count once`() = assertCombined(10, listOf(Interval(0, 10)), listOf(Interval(0, 10)))

    @Test
    fun `no sessions give zero`() = assertCombined(0, emptyList(), emptyList())

    @Test
    fun `three devices merge`() =
        assertCombined(40, listOf(Interval(0, 20)), listOf(Interval(10, 30)), listOf(Interval(20, 40)))

    @Test
    fun `split screen on one device counts once`() {
        val totals = merger.totals(mapOf("a" to listOf(Interval(0, 30), Interval(10, 20))), day)
        assertEquals(30L, totals.perDevice["a"])
        assertEquals(0L, totals.overlap)
    }

    @Test
    fun `sessions are clipped to the day`() = assertCombined(150, listOf(Interval(-50, 100)), listOf(Interval(950, 1_200)))

    private fun assertCombined(expected: Long, vararg devices: List<Interval>) {
        val byDevice = devices.withIndex().associate { (index, value) -> "d$index" to value }
        assertEquals(expected, merger.totals(byDevice, day).combined)
    }
}
