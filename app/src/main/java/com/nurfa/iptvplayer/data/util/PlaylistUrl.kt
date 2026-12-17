package com.nurfa.iptvplayer.data.util

/**
 * Merapikan URL playlist yang diketik / ditempel pengguna supaya tidak perlu repot:
 *  - membuang baris baru / tab (URL panjang yang terpotong saat dicopy) dan merapikan spasi
 *  - link halaman GitHub (…/blob/main/x.m3u) otomatis jadi link raw yang bisa diunduh
 *  - link Gist otomatis jadi link raw
 *  - bentuk singkat  user/repo/folder/file.m3u  otomatis jadi link raw
 *  - tanpa "https://" otomatis ditambahkan
 */
object PlaylistUrl {
    private val lineBreaks = Regex("""[\r\n\t]+""")
    private val githubPage = Regex(
        """^https?://(?:www\.)?github\.com/([^/]+)/([^/]+)/(?:blob|raw)/(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val gistPage = Regex(
        """^https?://gist\.github\.com/([^/]+)/([0-9a-fA-F]+)/?(?:[#?].*)?$""",
        RegexOption.IGNORE_CASE
    )
    private val shorthand = Regex(
        """^[A-Za-z0-9][A-Za-z0-9-]*/[A-Za-z0-9._-]+/.+\.(?:m3u8?|txt)$""",
        RegexOption.IGNORE_CASE
    )
    private val knownGithubHosts = listOf(
        "github.com/",
        "www.github.com/",
        "raw.githubusercontent.com/",
        "gist.github.com/",
        "gist.githubusercontent.com/"
    )

    fun normalize(input: String): String {
        var s = input.trim().trim('"', '\'', '<', '>', '(', ')')
        // Buang baris baru / tab (URL panjang yang terpotong saat dicopy); spasi di tengah jadi %20.
        s = s.replace(lineBreaks, "").trim().replace(" ", "%20")
        if (s.isEmpty()) return ""

        if (!s.contains("://")) {
            s = when {
                knownGithubHosts.any { s.startsWith(it, ignoreCase = true) } -> "https://$s"
                shorthand.matches(s) -> {
                    val parts = s.split('/', limit = 3)
                    "https://raw.githubusercontent.com/${parts[0]}/${parts[1]}/HEAD/${parts[2]}"
                }
                s.contains('.') && !s.startsWith(".") -> "https://$s"
                else -> s
            }
        }

        githubPage.matchEntire(s)?.let { m ->
            val (owner, repo, rest) = m.destructured
            val cleanRest = rest.substringBefore('?').substringBefore('#')
            return "https://raw.githubusercontent.com/$owner/$repo/$cleanRest"
        }
        gistPage.matchEntire(s)?.let { m ->
            val (user, id) = m.destructured
            return "https://gist.githubusercontent.com/$user/$id/raw"
        }
        return s
    }

    fun isValidHttpUrl(url: String): Boolean =
        (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) &&
            url.length > 10

    /** Nama playlist otomatis dari nama file di URL, mis. ".../indonesia_hd.m3u" -> "indonesia hd". */
    fun suggestName(url: String): String {
        val last = url.substringBefore('?').substringBefore('#')
            .trimEnd('/')
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
        return last.ifEmpty { "My IPTV Playlist" }
    }
}
