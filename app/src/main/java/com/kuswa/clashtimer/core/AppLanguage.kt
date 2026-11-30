package com.kuswa.clashtimer.core

import kotlinx.serialization.Serializable

/** In-app language preference. SYSTEM follows the Android device locale. */
@Serializable
enum class AppLanguage {
    SYSTEM,
    ZH_CN,
    EN,
}
