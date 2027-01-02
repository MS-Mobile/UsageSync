package com.msmobile.usagesync.util

import java.util.Locale

/** Injected instead of `Locale.getDefault()` so tests can pin a locale. */
class LocaleProvider {
    fun getLocale(): Locale = Locale.getDefault()
}
