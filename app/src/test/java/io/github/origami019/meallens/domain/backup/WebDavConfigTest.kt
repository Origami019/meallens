package io.github.origami019.meallens.domain.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class WebDavConfigTest {

    @Test
    fun requiresHttps() {
        assertThrows(IllegalArgumentException::class.java) {
            WebDavConfig(url = "http://dav.example.com/dav", username = "u", password = "p")
        }
    }

    @Test
    fun requiresUsernameAndPassword() {
        assertThrows(IllegalArgumentException::class.java) {
            WebDavConfig(url = "https://dav.example.com/dav", username = " ", password = "p")
        }
        assertThrows(IllegalArgumentException::class.java) {
            WebDavConfig(url = "https://dav.example.com/dav", username = "u", password = "")
        }
    }

    @Test
    fun remotePathSegmentsTrimSlashesAndRejectDotSegments() {
        val config = WebDavConfig(
            url = "https://dav.example.com/dav",
            username = "u",
            password = "p",
            remotePath = "/MealLens/backups/",
        )
        assertEquals(listOf("MealLens", "backups"), config.remotePathSegments)

        assertThrows(IllegalArgumentException::class.java) {
            WebDavConfig(
                url = "https://dav.example.com/dav",
                username = "u",
                password = "p",
                remotePath = "MealLens/../other",
            ).remotePathSegments
        }
    }

    @Test
    fun toStringNeverLeaksPassword() {
        val text = WebDavConfig(
            url = "https://dav.example.com/dav",
            username = "u",
            password = "super-secret",
        ).toString()
        assertFalse(text.contains("super-secret"))
        assertEquals(true, text.contains("password=***"))
    }
}
