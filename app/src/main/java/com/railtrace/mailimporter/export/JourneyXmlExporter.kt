package com.railtrace.mailimporter.export

import com.railtrace.mailimporter.model.JourneyDraft
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class XmlExportPart(
    val fileName: String,
    val content: String,
    val journeyCount: Int,
)

object JourneyXmlExporter {
    const val MAX_ITEMS = 1000
    const val MAX_BYTES = 5 * 1024 * 1024
    private val fileStamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
        .withZone(ZoneId.systemDefault())

    fun export(
        journeys: List<JourneyDraft>,
        exportedAt: Instant = Instant.now(),
    ): List<XmlExportPart> {
        require(journeys.isNotEmpty()) { "没有可导出的行程" }
        val chunks = mutableListOf<List<JourneyDraft>>()
        var current = mutableListOf<JourneyDraft>()
        journeys.forEach { journey ->
            require(journey.isValid) { "存在缺少必填字段的行程" }
            require(document(listOf(journey), exportedAt).toByteArray().size <= MAX_BYTES) {
                "单条行程超过 5 MB，请缩短字段内容后重试"
            }
            val candidate = current + journey
            if (
                current.isNotEmpty() &&
                (candidate.size > MAX_ITEMS || document(candidate, exportedAt).toByteArray().size > MAX_BYTES)
            ) {
                chunks += current
                current = mutableListOf(journey)
            } else {
                current += journey
            }
        }
        if (current.isNotEmpty()) chunks += current

        return chunks.mapIndexed { index, chunk ->
            val suffix = if (chunks.size > 1) "-part${index + 1}" else ""
            XmlExportPart(
                fileName = "火车旅行足迹-邮件行程-${fileStamp.format(exportedAt)}$suffix.xml",
                content = document(chunk, exportedAt),
                journeyCount = chunk.size,
            )
        }
    }

    private fun document(journeys: List<JourneyDraft>, exportedAt: Instant): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine(
            """<railTraceBackup version="1" exportedAt="${escape(exportedAt.toString())}" journeyCount="${journeys.size}">""",
        )
        journeys.forEach { journey ->
            appendLine("  <journey>")
            tag("passengerName", journey.passengerName)
            tag("travelDate", journey.travelDate)
            tag("departureTime", journey.departureTime)
            tag("arrivalTime", journey.arrivalTime)
            tag("trainNo", journey.trainNo)
            tag("departureStation", journey.departureStation)
            tag("arrivalStation", journey.arrivalStation)
            journey.ticketPrice?.let { tag("ticketPrice", formatNumber(it)) }
            tag("ticketGate", journey.ticketGate)
            tag("seatType", journey.seatType)
            tag("carriageNo", journey.carriageNo)
            tag("seatNo", journey.seatNo)
            tag("sourceType", "order")
            tag("parseVersion", journey.parseVersion.toString())
            appendLine("  </journey>")
        }
        appendLine("</railTraceBackup>")
    }

    private fun StringBuilder.tag(name: String, value: String) {
        if (value.isNotBlank()) appendLine("    <$name>${escape(value)}</$name>")
    }

    private fun formatNumber(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

    private fun escape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
