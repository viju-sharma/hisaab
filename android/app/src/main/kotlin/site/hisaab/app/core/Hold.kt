package site.hisaab.app.core

/** How long a hold-to-confirm button must be held. Letting go any earlier cancels. */
const val HOLD_MS = 900L

/** How full the button is, from 0 to 1. Times are milliseconds on any one clock. */
fun holdProgress(startedAt: Long, now: Long): Float = ((now - startedAt).toFloat() / HOLD_MS).coerceIn(0f, 1f)

fun holdFires(startedAt: Long, releasedAt: Long): Boolean = releasedAt - startedAt >= HOLD_MS
