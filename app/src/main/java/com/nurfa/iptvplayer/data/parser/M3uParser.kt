package com.nurfa.iptvplayer.data.parser

import com.nurfa.iptvplayer.data.model.ChannelEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

object M3uParser {
    private val tvgIdRegex = Regex("""tvg-id="([^"]*)"""", RegexOption.IGNORE_CASE)
    private val tvgLogoRegex = Regex("""tvg-logo="([^"]*)"""", RegexOption.IGNORE_CASE)
    private val groupTitleRegex = Regex("""group-title="([^"]*)"""", RegexOption.IGNORE_CASE)
    private val tvgChnoRegex = Regex("""tvg-chno="(\d+)"""", RegexOption.IGNORE_CASE)

    fun parseStream(
        inputStream: InputStream,
        playlistId: Long,
        preservedFavorites: Set<String> = emptySet()
    ): List<ChannelEntity> {
        val channels = ArrayList<ChannelEntity>(512)
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            var pendingExtInf: String? = null
            var autoNumber = 1

            var line = reader.readLine()
            while (line != null) {
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) {
                    if (trimmed.startsWith("#EXTINF:", ignoreCase = true)) {
                        pendingExtInf = trimmed
                    } else if (!trimmed.startsWith("#")) {
                        val url = trimmed
                        val meta = pendingExtInf
                        if (meta != null) {
                            val name = meta.substringAfterLast(',', "").trim()
                                .ifEmpty { "Channel $autoNumber" }
                            val logo = tvgLogoRegex.find(meta)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                            val group = groupTitleRegex.find(meta)?.groupValues?.getOrNull(1)?.trim()
                                ?.uppercase()
                                ?.ifEmpty { "GENERAL" } ?: "GENERAL"
                            val tvgId = tvgIdRegex.find(meta)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                            val chNo = tvgChnoRegex.find(meta)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                ?: autoNumber

                            channels.add(
                                ChannelEntity(
                                    playlistId = playlistId,
                                    channelNumber = chNo,
                                    name = name,
                                    streamUrl = url,
                                    logoUrl = logo,
                                    groupTitle = group,
                                    tvgId = tvgId,
                                    isFavorite = preservedFavorites.contains(url)
                                )
                            )
                            autoNumber++
                            pendingExtInf = null
                        } else if (url.startsWith("http://") || url.startsWith("https://")) {
                            channels.add(
                                ChannelEntity(
                                    playlistId = playlistId,
                                    channelNumber = autoNumber,
                                    name = "Stream $autoNumber",
                                    streamUrl = url,
                                    groupTitle = "GENERAL",
                                    isFavorite = preservedFavorites.contains(url)
                                )
                            )
                            autoNumber++
                        }
                    }
                }
                line = reader.readLine()
            }
        }
        return channels
    }
}
