package com.siddu.remote.ir

import kotlin.math.abs

/** A carrier-frequency range supported by the phone's IR emitter, in Hz. */
data class FrequencyRange(val minHz: Int, val maxHz: Int) {
    operator fun contains(hz: Int): Boolean = hz in minHz..maxHz

    override fun toString(): String = "$minHz-$maxHz Hz"
}

sealed interface FrequencyResolution {
    val hz: Int

    /** The requested frequency can be used as is (or the platform reported no ranges to check). */
    data class Accepted(override val hz: Int) : FrequencyResolution

    /** Slightly outside a supported range; moved to the nearest supported edge. */
    data class Adjusted(override val hz: Int, val requestedHz: Int) : FrequencyResolution

    /** Too far from anything the hardware can emit. */
    data class Rejected(override val hz: Int) : FrequencyResolution
}

object FrequencyValidator {
    /** Remote receivers tolerate a few percent carrier error, so small misses are clamped. */
    const val TOLERANCE = 0.10

    fun resolve(requestedHz: Int, ranges: List<FrequencyRange>): FrequencyResolution {
        if (requestedHz <= 0) return FrequencyResolution.Rejected(requestedHz)
        if (ranges.isEmpty()) return FrequencyResolution.Accepted(requestedHz)
        if (ranges.any { requestedHz in it }) return FrequencyResolution.Accepted(requestedHz)

        val nearest = ranges.flatMap { listOf(it.minHz, it.maxHz) }.minBy { abs(it - requestedHz) }
        return if (abs(nearest - requestedHz) <= requestedHz * TOLERANCE) {
            FrequencyResolution.Adjusted(nearest, requestedHz)
        } else {
            FrequencyResolution.Rejected(requestedHz)
        }
    }
}
