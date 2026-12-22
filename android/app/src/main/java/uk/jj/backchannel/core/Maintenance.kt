package uk.jj.backchannel.core

internal object Maintenance {
    const val DAY = 24 * 60 * 60_000L
    const val CHECK_RETRY = 15 * 60_000L
    fun nextRetryMs(failures: Int): Long =
        minOf(300_000L, 10_000L shl failures.coerceIn(0, 5))

    fun due(now: Long, lastSuccess: Long, enabled: Boolean, online: Boolean) =
        enabled && online && (lastSuccess <= 0 || lastSuccess > now || now - lastSuccess >= DAY)
}
