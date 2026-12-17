package com.nurfa.iptvplayer.data.remote

import android.net.Uri
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

open class GithubException(message: String) : Exception(message)

/** Batas 60 permintaan/jam API GitHub (dihitung per jaringan/IP) sudah habis. */
class GithubRateLimitException(message: String) : GithubException(message)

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

    private fun get(url: String, githubApi: Boolean = true): String {
        val req = Request.Builder()
            .url(url)
            .header("Accept", if (githubApi) "application/vnd.github+json" else "application/json")
            .header("User-Agent", "NurfaIptvPlayer/1.1 (Android)")
            .build()
        return try {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val remaining = resp.header("X-RateLimit-Remaining")
                    val message = when {
                        resp.code == 404 ->
                            "Tidak ditemukan (404). Periksa nama user / repository, dan pastikan repository bersifat publik."
                        (resp.code == 403 || resp.code == 429) && githubApi && remaining == "0" ->
                            throw GithubRateLimitException(
                                "Batas permintaan GitHub (60 per jam, dihitung per jaringan/IP) sudah habis. " +
                                    "Ketik langsung user/repository (mis. nurfaijin7523-code/nama-repo) " +
                                    "supaya tetap bisa dimuat, atau coba lagi nanti."
                            )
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

    private val cache = HashMap<String, List<GithubPlaylistFile>>()

    fun findPlaylistFiles(owner: String, repo: String, branch: String?): List<GithubPlaylistFile> {
        val key = "$owner/$repo@${branch.orEmpty()}"
        cache[key]?.let { return it }
        val result = try {
            findViaGithubApi(owner, repo, branch)
        } catch (e: GithubRateLimitException) {
            // API GitHub terkena batas -> pakai daftar file dari jsDelivr (tanpa batas 60/jam).
            findViaJsDelivr(owner, repo, branch) ?: throw e
        }
        if (result.isNotEmpty()) cache[key] = result
        return result
    }

    private fun findViaJsDelivr(owner: String, repo: String, branch: String?): List<GithubPlaylistFile>? {
        val branches = if (!branch.isNullOrBlank()) listOf(branch) else listOf("main", "master")
        for (b in branches) {
            val urls = listOf(
                "https://data.jsdelivr.com/v1/package/gh/$owner/$repo@${Uri.encode(b)}/flat",
                "https://data.jsdelivr.com/v1/packages/gh/$owner/$repo@${Uri.encode(b)}?structure=flat"
            )
            for (u in urls) {
                val body = runCatching { get(u, githubApi = false) }.getOrNull() ?: continue
                val files = runCatching {
                    val arr = JSONObject(body).getJSONArray("files")
                    val out = ArrayList<GithubPlaylistFile>()
                    for (i in 0 until arr.length()) {
                        val node = arr.getJSONObject(i)
                        val path = node.optString("name").removePrefix("/")
                        val lower = path.lowercase()
                        if (lower.endsWith(".m3u") || lower.endsWith(".m3u8")) {
                            out.add(GithubPlaylistFile(owner, repo, b, path, node.optLong("size", 0L)))
                        }
                    }
                    out.sortedBy { it.path.lowercase() }.take(300)
                }.getOrNull()
                if (files != null) return files
            }
        }
        return null
    }

    private fun findViaGithubApi(owner: String, repo: String, branch: String?): List<GithubPlaylistFile> {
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
