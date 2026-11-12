package io.github.origami019.meallens.domain.backup

/**
 * WebDAV connection data. Passwords are held only in memory; persistence and
 * Keystore encryption belong to the S-12 settings screen.
 */
data class WebDavConfig(
    val url: String,
    val username: String,
    val password: String,
    val remotePath: String = "MealLens",
) {
    init {
        require(url.startsWith("https://", ignoreCase = true)) {
            "WebDAV 地址必须使用 HTTPS"
        }
        require(username.isNotBlank()) { "WebDAV 用户名不能为空" }
        require(password.isNotBlank()) { "WebDAV 密码不能为空" }
        require(remotePathSegments.isNotEmpty()) { "远端目录不能为空" }
    }

    override fun toString(): String =
        "WebDavConfig(url=$url, username=$username, password=***, remotePath=$remotePath)"

    val remotePathSegments: List<String>
        get() = remotePath
            .trim()
            .trim('/')
            .split('/')
            .filter { it.isNotEmpty() }
            .also { segments ->
                require(segments.none { it == "." || it == ".." }) {
                    "远端目录不能包含 . 或 .."
                }
                require(segments.none { segment -> segment.any { it.isISOControl() } }) {
                    "远端目录不能包含控制字符"
                }
            }
}
