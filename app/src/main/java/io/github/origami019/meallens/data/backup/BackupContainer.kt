package io.github.origami019.meallens.data.backup

import org.json.JSONObject

object BackupContainer {
    fun create(
        snapshot: BackupSnapshot,
        passphrase: CharArray,
        photos: Map<String, ByteArray> = emptyMap(),
        thumbs: Map<String, ByteArray> = emptyMap(),
    ): ByteArray {
        val zip = BackupArchive.create(
            manifestJson = snapshot.manifestJson,
            dataJson = snapshot.dataJson,
            photos = photos,
            thumbs = thumbs,
        )
        return BackupCrypto.encrypt(zip, passphrase)
    }

    fun open(
        container: ByteArray,
        passphrase: CharArray,
    ): BackupContents {
        val zip = BackupCrypto.decrypt(container, passphrase)
        val archive = BackupArchive.read(zip)
        val manifest = runCatching { JSONObject(archive.manifestJson) }
            .getOrElse { throw BackupFormatException("manifest.json 格式无效", it) }
        if (manifest.optString("format") != BackupJson.FORMAT_NAME) {
            throw BackupFormatException("备份格式不是 CLB1")
        }
        if (manifest.optInt("formatVersion", -1) != BackupJson.FORMAT_VERSION) {
            throw BackupFormatException("不支持的备份容器版本")
        }
        val schema = manifest.optInt("schemaVersion", -1)
        if (schema <= 0) {
            throw BackupFormatException("备份缺少有效的 schemaVersion")
        }
        if (schema > BackupJson.SCHEMA_VERSION) {
            throw BackupFormatException("备份来自更新版本的轻刻，请先升级 App")
        }
        val expectedSha = manifest.optString("dataSha256", "")
        if (expectedSha.isBlank()) {
            throw BackupFormatException("备份缺少 dataSha256")
        }
        BackupJson.verifyDataJson(archive.dataJson, expectedSha)
        return BackupContents(
            manifestJson = archive.manifestJson,
            dataJson = archive.dataJson,
            photos = archive.photos,
            thumbs = archive.thumbs,
        )
    }
}
