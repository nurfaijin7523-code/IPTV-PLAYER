package com.nurfa.iptvplayer.data.remote

import android.net.Uri
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class GithubException(message: String) : Exception(message)

data class GithubRepoInfo(
    val fullName: String,
    val defaultBranch: String,
    val description: String
)

data class GithubPlaylistFile(
    val owner: String,
    val repo: String,
    val branch: String,
    val path: String,
    val sizeBytes: Long
) {
    val rawUrl: String
        get() = "https://raw.githubusercontent.com/$owner/$repo/$branch/" +
            path.split('/').joinToString("/") { Uri.encode(it) }

    /** Nama tampilan: path tanpa ekstensi, maksimal 2 level terakhir. */
    val displayName: String
        get() = path.substringBeforeLast('.')
            .split('/')
            .takeLast(2)
            .joinToString(" / ")
}

/** Hasil penguraian input pengguna: "user", "user/repo", atau link github.com. */
data class GithubTarget(val owner: String, val repo: String?, val branch: String?)

object GithubInput {
    private val ownerRegex = Regex("""^[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})$""")
    private val repoRegex = Regex("""^[A-Za-z0-9._-]{1,100}$""")

    fun parse(raw: String): GithubTarget? {
        var s = raw.trim().replace(Regex("""\s+"""), "")
        if (s.isEmpty()) return null
        s = s.removePrefix("https://").removePrefix("http://").removePrefix("www.").removePrefix("@")

        var fromRaw = false
        if (s.startsWith("github.com/", ignoreCase = true)) {
            s = s.substring("github.com/".length)
        } else if (s.startsWith("raw.githubusercontent.com/", ignoreCase = true)) {
            s = s.substring("raw.githubusercontent.com/".length)
            fromRaw = true
        }

        val seg = s.substringBefore('?').substringBefore('#').split('/').filter { it.isNotBlank() }
        if (seg.isEmpty()) return null
        val owner = seg[0]
        if (!ownerRegex.matches(owner)) return null
        val repo = seg.getOrNull(1)?.removeSuffix(".git")
        if (repo != null && !repoRegex.matches(repo)) return null

        val branch = when {
            fromRaw -> seg.getOrNull(2)
            seg.getOrNull(2).equals("tree", true) || seg.getOrNull(2).equals("blob", true) -> seg.getOrNull(3)
            else -> null
        }
        return GithubTarget(owner, repo, branch)
    }
}

class GithubClient(private val http: OkHttpClient) {

    private fun get(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "NurfaIptvPlayer/1.1 (Android)")
            .build()
        return try {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val remaining = resp.header("X-RateLimit-Remaining")
                    val message = when {
                        resp.code == 404 ->
                            "Tidak ditemukan (404). Periksa nama user / repository, dan pastikan repository bersifat publik."
                        (resp.code == 403 || resp.code == 429) && remaining == "0" ->
                            "Batas permintaan GitHub tercapai (60 per jam). Coba lagi beberapa menit lagi."
                        else -> "GitHub menolak permintaan (HTTP ${resp.code})"
                    }
                    throw GithubException(message)
                }
                resp.body?.string() ?: throw GithubException("Respons GitHub kosong")
            }
        } catch (e: GithubException) {
            throw e
        } catch (e: IOException) {
            throw GithubException("Tidak dapat terhubung ke GitHub. Periksa koneksi internet.")
        }
    }

    fun listRepos(owner: String): List<GithubRepoInfo> {
        val arr = JSONArray(get("https://api.github.com/users/$owner/repos?per_page=100&sort=updated"))
        val out = ArrayList<GithubRepoInfo>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optBoolean("archived", false)) continue
            out.add(
                GithubRepoInfo(
                    fullName = o.getString("full_name"),
                    defaultBranch = o.optString("default_branch", "main"),
                    description = if (o.isNull("description")) "" else o.optString("description", "")
                )
            )
        }
        return out
    }

    fun findPlaylistFiles(owner: String, repo: String, branch: String?): List<GithubPlaylistFile> {
        val resolvedBranch = branch?.takeIf { it.isNotBlank() }
            ?: JSONObject(get("https://api.github.com/repos/$owner/$repo"))
                .optString("default_branch", "main")

        val tree = JSONObject(
            get("https://api.github.com/repos/$owner/$repo/git/trees/${Uri.encode(resolvedBranch, "/")}?recursive=1")
        ).getJSONArray("tree")

        val files = ArrayList<GithubPlaylistFile>()
        for (i in 0 until tree.length()) {
            val node = tree.getJSONObject(i)
            if (node.optString("type") != "blob") continue
            val path = node.optString("path")
            val lower = path.lowercase()
            if (lower.endsWith(".m3u") || lower.endsWith(".m3u8")) {
                files.add(GithubPlaylistFile(owner, repo, resolvedBranch, path, node.optLong("size", 0L)))
            }
        }
        return files.sortedBy { it.path.lowercase() }.take(300)
    }
}
