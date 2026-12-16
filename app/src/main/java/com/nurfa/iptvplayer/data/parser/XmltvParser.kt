package com.nurfa.iptvplayer.data.parser

import android.util.Xml
import com.nurfa.iptvplayer.data.model.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object XmltvParser {
    private val dateFormats = listOf(
        SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US),
        SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    )

    fun parse(inputStream: InputStream): List<EpgProgramEntity> {
        val result = ArrayList<EpgProgramEntity>(512)
        val now = System.currentTimeMillis()
        val windowStart = now - 6 * 3600_000L
        val windowEnd = now + 24 * 3600_000L

        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, "UTF-8")

        var eventType = parser.eventType
        var channelId = ""
        var startMillis = 0L
        var endMillis = 0L
        var title = ""
        var desc = ""
        var insideProgramme = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "programme" -> {
                            insideProgramme = true
                            channelId = parser.getAttributeValue(null, "channel").orEmpty()
                            startMillis = parseXmltvDate(parser.getAttributeValue(null, "start"))
                            endMillis = parseXmltvDate(parser.getAttributeValue(null, "stop"))
                            title = ""
                            desc = ""
                        }
                        "title" -> if (insideProgramme) {
                            title = runCatching { parser.nextText().trim() }.getOrDefault("")
                        }
                        "desc" -> if (insideProgramme) {
                            desc = runCatching { parser.nextText().trim() }.getOrDefault("")
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "programme" && insideProgramme) {
                        insideProgramme = false
                        if (channelId.isNotEmpty() && title.isNotEmpty() &&
                            endMillis >= windowStart && startMillis <= windowEnd
                        ) {
                            result.add(
                                EpgProgramEntity(
                                    channelTvgId = channelId,
                                    title = title,
                                    description = desc,
                                    startTime = startMillis,
                                    endTime = endMillis
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return result
    }

    private fun parseXmltvDate(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val clean = raw.trim()
        for (fmt in dateFormats) {
            runCatching {
                val parsed = fmt.parse(clean)
                if (parsed != null) return parsed.time
            }
        }
        return 0L
    }
}
