package com.kibelenny.scry.tv

/** How long to wait before reconnect attempt [attempt] (0-based): 1 s, 2 s, 4 s, 8 s, then 15 s. */
fun reconnectDelayMs(attempt: Int): Long =
    (1_000L shl attempt.coerceIn(0, 4)).coerceAtMost(MAX_RECONNECT_DELAY_MS)

const val MAX_RECONNECT_DELAY_MS = 15_000L
