package io.github.origami019.meallens.data.backup

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupContainerTest {
    private val passphrase = "a long backup passphrase".toCharArray()

    @Test
    fun roundTripKeepsDataAndPhotos() {
        val snapshot = snapshot()
        val photo = byteArrayOf(1, 2, 3, 4)
        val thumb = byteArrayOf(5, 6)
        val container = BackupContainer.create(
            snapshot = snapshot,
            passphrase = passphrase,
            photos = mapOf("20261101/photo.jpg" to photo),
            thumbs = mapOf("20261101/photo.jpg" to thumb),
        )

        val opened = BackupContainer.open(container, passphrase)
        assertEquals(snapshot.dataJson, opened.dataJson)
        assertEquals(snapshot.manifestJson, opened.manifestJson)
        assertArrayEquals(photo, opened.photos.getValue("20261101/photo.jpg"))
        assertArrayEquals(thumb, opened.thumbs.getValue("20261101/photo.jpg"))
    }

    @Test
    fun checksumMismatchRejectsContainer() {
        val snapshot = snapshot()
        val manifest = JSONObject(snapshot.manifestJson)
            .put("dataSha256", "0".repeat(64))
            .toString()
        val bad = snapshot.copy(manifestJson = manifest)
        val container = BackupContainer.create(bad, passphrase)
        assertFails {
            BackupContainer.open(container, passphrase)
        }
    }

    @Test
    fun archiveRejectsUnsafePaths() {
        assertFails {
            BackupArchive.create(
                manifestJson = "{}",
                dataJson = "{}",
                photos = mapOf("../escape.jpg" to byteArrayOf(1)),
            )
        }
    }

    @Test
    fun emptyArchiveStillContainsManifestAndData() {
        val snapshot = snapshot()
        val container = BackupContainer.create(snapshot, passphrase)
        val opened = BackupContainer.open(container, passphrase)
        assertTrue(opened.photos.isEmpty())
        assertEquals("2026-11-01T08:00:00+08:00", JSONObject(opened.manifestJson).getString("createdAt"))
    }

    private fun snapshot(): BackupSnapshot = BackupJson.createSnapshot(
        tables = BackupTables(),
        createdAt = "2026-11-01T08:00:00+08:00",
        deviceId = "device-1234",
    )

    private fun assertFails(block: () -> Unit) {
        try {
            block()
            fail("expected BackupFormatException")
        } catch (expected: BackupFormatException) {
            // expected
        }
    }
}
