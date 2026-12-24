package com.msmobile.usagesync.totals

import javax.inject.Inject

class IntervalMerger @Inject constructor() {
    fun union(intervals: List<Interval>): List<Interval> {
        val merged = mutableListOf<Interval>()
        intervals.filter { it.end > it.start }.sortedBy { it.start }.forEach { next ->
            val last = merged.lastOrNull()
            if (last != null && next.start <= last.end) {
                merged[merged.lastIndex] = last.copy(end = maxOf(last.end, next.end))
            } else {
                merged += next
            }
        }
        return merged
    }

    /** Periods covered by at least two of [groups], each of which must already be merged. */
    fun shared(groups: List<List<Interval>>): List<Interval> = union(
        groups.flatMapIndexed { index, group ->
            groups.drop(index + 1).flatten().flatMap { other -> group.mapNotNull { it.clipTo(other) } }
        },
    )

    fun totals(byDevice: Map<String, List<Interval>>, day: Interval): Totals {
        val clipped = byDevice.mapValues { (_, intervals) -> union(intervals.mapNotNull { it.clipTo(day) }) }
        val perDevice = clipped.mapValues { (_, intervals) -> intervals.sumOf { it.length } }
        val combined = union(clipped.values.flatten()).sumOf { it.length }
        return Totals(combined, perDevice, perDevice.values.sum() - combined, clipped, shared(clipped.values.toList()))
    }
}
