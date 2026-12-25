package com.tony.appbooster.domain.model.thermal

/** How warm the phone is, ordered from coolest to hottest. */
enum class ThermalLevel {
    /** The system does not report temperature (before Android 10). */
    UNAVAILABLE,

    /** No thermal limit in place. */
    NORMAL,

    /** Slightly warm; nothing is slowed down in a noticeable way. */
    LIGHT,

    /** Warm; the system starts slowing things down. */
    MODERATE,

    /** Hot; heavy work should pause. */
    HOT
}
