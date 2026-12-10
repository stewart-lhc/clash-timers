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

    fun formatOffset(offsetSec: Long, strings: CoreStrings): String =
        strings.formatClockOffset(offsetSec)

    fun formatOffset(offsetSec: Long, isChinese: Boolean): String =
        formatOffset(offsetSec, if (isChinese) ChineseCoreStrings else EnglishCoreStrings)
}
