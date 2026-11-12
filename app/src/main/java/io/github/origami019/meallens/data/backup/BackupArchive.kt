package io.github.origami019.meallens.data.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupArchiveContents(
    val manifestJson: String,
    val dataJson: String,
    val photos: Map<String, ByteArray>,
    val thumbs: Map<String, ByteArray>,
)

/**
 * ZIP container used inside CLB1:
 * manifest.json + data.json + optional photos/<path> and thumbs/<path>.
 *
 * JSON is deflated; JPEG photos are stored because they are already compressed.
 */
object BackupArchive {
    const val MANIFEST_NAME = "manifest.json"
    const val DATA_NAME = "data.json"
    const val PHOTO_PREFIX = "photos/"
    const val THUMB_PREFIX = "thumbs/"
    private const val MAX_ENTRY_BYTES = 200L * 1024L * 1024L

    fun create(
        manifestJson: String,
        dataJson: String,
        photos: Map<String, ByteArray> = emptyMap(),
        thumbs: Map<String, ByteArray> = emptyMap(),
    ): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.setLevel(6)
            zip.putNextEntry(ZipEntry(MANIFEST_NAME))
            zip.write(manifestJson.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry(DATA_NAME))
            zip.write(dataJson.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            photos.forEach { (path, bytes) ->
                zip.putStoredEntry(PHOTO_PREFIX + safeRelativePath(path), bytes)
            }
            thumbs.forEach { (path, bytes) ->
                zip.putStoredEntry(THUMB_PREFIX + safeRelativePath(path), bytes)
            }
        }
        return output.toByteArray()
    }

    fun read(zipBytes: ByteArray): BackupArchiveContents {
        var manifest: String? = null
        var data: String? = null
        val photos = linkedMapOf<String, ByteArray>()
        val thumbs = linkedMapOf<String, ByteArray>()
        val seen = mutableSetOf<String>()

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (!seen.add(name)) {
                    throw BackupFormatException("备份包含重复文件：$name")
                }
                if (entry.isDirectory) continue
                val bytes = zip.readLimited(MAX_ENTRY_BYTES, name)
                when {
                    name == MANIFEST_NAME -> manifest = bytes.toString(Charsets.UTF_8)
                    name == DATA_NAME -> data = bytes.toString(Charsets.UTF_8)
                    name.startsWith(PHOTO_PREFIX) -> {
                        photos[safeRelativePath(name.removePrefix(PHOTO_PREFIX))] = bytes
                    }
                    name.startsWith(THUMB_PREFIX) -> {
                        thumbs[safeRelativePath(name.removePrefix(THUMB_PREFIX))] = bytes
                    }
                    else -> throw BackupFormatException("备份包含未知文件：$name")
                }
                zip.closeEntry()
            }
        }

        return BackupArchiveContents(
            manifestJson = manifest ?: throw BackupFormatException("备份缺少 manifest.json"),
            dataJson = data ?: throw BackupFormatException("备份缺少 data.json"),
            photos = photos,
            thumbs = thumbs,
        )
    }

    private fun ZipOutputStream.putStoredEntry(name: String, bytes: ByteArray) {
        val crc = CRC32().apply { update(bytes) }
        val entry = ZipEntry(name).apply {
            method = ZipEntry.STORED
            size = bytes.size.toLong()
            compressedSize = bytes.size.toLong()
            this.crc = crc.value
        }
        putNextEntry(entry)
        write(bytes)
        closeEntry()
    }

    private fun safeRelativePath(path: String): String {
        val normalized = path.replace('\\', '/')
        if (normalized.isBlank() || normalized.startsWith("/")) {
            throw BackupFormatException("备份文件路径无效")
        }
        val parts = normalized.split('/')
        if (parts.any { it.isBlank() || it == "." || it == ".." }) {
            throw BackupFormatException("备份文件路径无效")
        }
        return parts.joinToString("/")
    }

    private fun ZipInputStream.readLimited(limit: Long, name: String): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read <= 0) break
            total += read
            if (total > limit) {
                throw BackupFormatException("备份文件过大：$name")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }
}
