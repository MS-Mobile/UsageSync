package com.msmobile.usagesync.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMatcherTest {
    private val matcher = AppMatcher()

    @Test
    fun `apps with the same name are the same`() {
        assertTrue(isSame("com.whatsapp" to "WhatsApp", "whatsapp.exe" to "WhatsApp"))
        assertTrue(isSame("com.miui.gallery" to "Galeria", "com.sec.android.gallery3d" to "Galeria"))
        assertTrue(isSame("com.a" to "Google\u00A0Play ", "b.exe" to "google play"))
        assertFalse(isSame("com.whatsapp" to "WhatsApp", "whatsappbeta.exe" to "WhatsApp Beta"))
    }

    @Test
    fun `names may differ by the company of the app`() {
        assertTrue(isSame("com.android.chrome" to "Chrome", "chrome.exe" to "Google Chrome"))
        assertTrue(isSame("com.google.android.apps.docs" to "Drive", "googledrivefs.exe" to "Google Drive"))
        assertTrue(isSame("com.microsoft.emmx" to "Edge", "msedge.exe" to "Microsoft Edge"))
        assertTrue(isSame("br.com.itau" to "Conta", "itau.exe" to "Conta Itau"))
    }

    @Test
    fun `names that differ by another company or by more stay apart`() {
        assertFalse(isSame("com.google.android.apps.photos" to "Photos", "photos.exe" to "Microsoft Photos"))
        assertFalse(isSame("com.google.android.googlequicksearchbox" to "Google", "chrome.exe" to "Google Chrome"))
        assertFalse(isSame("com.sec.android.app.myfiles" to "Files", "files.exe" to "Google Files"))
        assertFalse(isSame("com.google.android.calendar" to "Calendar", "calendar.exe" to "Android Calendar"))
        assertFalse(isSame("com.google.android.apps.docs" to "Drive", "docs.exe" to "Google Drive Docs"))
    }

    @Test
    fun `every app is in exactly one group`() {
        val names = mapOf(
            "com.android.chrome" to "Chrome",
            "com.google.android.googlequicksearchbox" to "Google",
            "chrome.exe" to "Google Chrome",
            "other.exe" to "Chrome",
            "nameless" to "",
        )
        val groups = matcher.group(names).map { it.toSet() }.toSet()
        val chrome = setOf("com.android.chrome", "chrome.exe", "other.exe")
        assertEquals(setOf(chrome, setOf("com.google.android.googlequicksearchbox"), setOf("nameless")), groups)
    }

    private fun isSame(one: Pair<String, String>, other: Pair<String, String>) =
        matcher.group(mapOf(one, other)).size == 1
}
