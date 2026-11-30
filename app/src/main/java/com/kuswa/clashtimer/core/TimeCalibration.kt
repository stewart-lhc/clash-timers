package com.kuswa.clashtimer.core

import kotlin.math.abs

/**
 * Per-account clock calibration helper (-30m .. +30m) to align widget/notification timing
 * when a device clock drifts slightly relative to Clash servers.
 */
object TimeCalibration {
    const val MIN_OFFSET_SEC = -1800L
    const val MAX_OFFSET_SEC = 1800L

    fun clamp(offsetSec: Long): Long = offsetSec.coerceIn(MIN_OFFSET_SEC, MAX_OFFSET_SEC)

    fun adjust(currentOffsetSec: Long, deltaSec: Long): Long = clamp(currentOffsetSec + deltaSec)

    fun effectiveNow(realNowSec: Long, offsetSec: Long): Long = realNowSec + offsetSec

    fun effectiveNowMs(realNowMs: Long, offsetSec: Long): Long = realNowMs + offsetSec * 1000L

    fun formatOffset(offsetSec: Long, isChinese: Boolean): String {
        if (offsetSec == 0L) return if (isChinese) "0 分钟（标准时间）" else "0m (exact)"
        val sign = if (offsetSec > 0) "+" else "-"
        val total = abs(offsetSec)
        val mins = total / 60
        val secs = total % 60
        return if (isChinese) {
            when {
                mins > 0 && secs > 0 -> "$sign${mins}分${secs}秒"
                mins > 0 -> "$sign${mins}分钟"
                else -> "$sign${secs}秒"
            }
        } else {
            when {
                mins > 0 && secs > 0 -> "$sign${mins}m ${secs}s"
                mins > 0 -> "$sign${mins}m"
                else -> "$sign${secs}s"
            }
        }
    }
}
