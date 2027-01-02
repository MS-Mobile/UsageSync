package com.msmobile.usagesync.apps

import java.util.Locale
import javax.inject.Inject

/**
 * Finds the apps that are the same on different platforms. They have different IDs there, such as "com.android.chrome"
 * and "chrome.exe", so this goes by their names: equal, or different only by the company, as in "Google Chrome".
 */
class AppMatcher @Inject constructor() {
    /** Groups the keys of [names], which has the name of each app by its ID. */
    fun group(names: Map<String, String>): List<List<String>> {
        val byName = names.keys.groupBy { words(names.getValue(it)) }
        return byName.entries
            .groupBy({ (name, _) -> nameWithoutCompany(name, byName) ?: name }, { (_, apps) -> apps })
            .values.map { it.flatten() }
    }

    /** Null unless an app with the shorter name is from that company. "Microsoft Photos" is not Google's "Photos". */
    private fun nameWithoutCompany(name: List<String>, byName: Map<List<String>, List<String>>): List<String>? =
        listOf(name.first() to name.drop(1), name.last() to name.dropLast(1))
            .firstOrNull { (company, rest) -> byName[rest].orEmpty().any { companyOf(it) == company } }
            ?.second

    /** The part after the top-level domain of an ID such as "com.microsoft.emmx" or "br.com.itau". */
    private fun companyOf(app: String): String? {
        val parts = app.lowercase(Locale.ROOT).split('.').drop(1)
        val company = if (parts.firstOrNull() == "com") parts.getOrNull(1) else parts.firstOrNull()
        // Google's oldest apps, such as Chrome, have the ID of Android itself.
        return if (company == "android") "google" else company
    }

    private fun words(name: String): List<String> = name.trim().lowercase(Locale.ROOT).split(SPACES)

    private companion object {
        /** Some names have a no-break space. */
        val SPACES = Regex("""[\s\u00A0]+""")
    }
}
