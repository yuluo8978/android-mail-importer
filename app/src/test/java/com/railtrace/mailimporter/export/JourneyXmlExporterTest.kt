package com.railtrace.mailimporter.export

import com.railtrace.mailimporter.model.JourneyDraft
import com.railtrace.mailimporter.parser.JourneyParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class JourneyXmlExporterTest {
    @Test
    fun exportsCompatibleXmlAndEscapesText() {
        val parts = JourneyXmlExporter.export(
            listOf(
                JourneyDraft(
                    passengerName = "甲 & 乙",
                    travelDate = "2026-07-26",
                    trainNo = "G1",
                    departureStation = "北京南",
                    arrivalStation = "上海虹桥",
                    ticketPrice = 553.0,
                ),
            ),
            Instant.parse("2026-07-26T10:00:00Z"),
        )

        assertEquals(1, parts.size)
        assertTrue(parts[0].fileName.startsWith("火车旅行足迹-邮件行程-"))
        assertTrue(parts[0].content.contains("""<railTraceBackup version="1""""))
        assertTrue(parts[0].content.contains("甲 &amp; 乙"))
        assertTrue(parts[0].content.contains("<sourceType>order</sourceType>"))
        assertTrue(parts[0].content.contains("<parseVersion>8</parseVersion>"))
        assertFalse(parts[0].content.contains("<_id>"))
        assertFalse(parts[0].content.contains("departureLocation"))
    }

    @Test
    fun splitsAfterOneThousandItems() {
        val journey = JourneyDraft(
            travelDate = "2026-07-26",
            trainNo = "G1",
            departureStation = "北京南",
            arrivalStation = "上海虹桥",
        )

        val parts = JourneyXmlExporter.export(List(1001) { journey })

        assertEquals(2, parts.size)
        assertEquals(1000, parts[0].journeyCount)
        assertEquals(1, parts[1].journeyCount)
    }

    @Test
    fun exportsLoopLineJourneyWithIdenticalStations() {
        val journey = JourneyParser.parse(
            "1.张三，2026年12月14日11:00开，成都东站-成 都东站，G8739次列车，3车1F号，二等座，成人票，票价243.0元，电子客票。",
            Instant.parse("2026-11-30T00:00:00Z"),
        ).single()

        val content = JourneyXmlExporter.export(listOf(journey), Instant.parse("2026-11-30T10:00:00Z"))
            .single()
            .content

        assertTrue(content.contains("<passengerName>张三</passengerName>"))
        assertTrue(content.contains("<travelDate>2026-12-14</travelDate>"))
        assertTrue(content.contains("<departureTime>11:00</departureTime>"))
        assertTrue(content.contains("<trainNo>G8739</trainNo>"))
        assertTrue(content.contains("<departureStation>成都东</departureStation>"))
        assertTrue(content.contains("<arrivalStation>成都东</arrivalStation>"))
        assertTrue(content.contains("<carriageNo>03</carriageNo>"))
        assertTrue(content.contains("<seatNo>1F</seatNo>"))
        assertTrue(content.contains("<seatType>二等座</seatType>"))
        assertTrue(content.contains("<ticketPrice>243</ticketPrice>"))
        assertFalse(content.contains("<arrivalTime>"))
    }

    @Test
    fun preservesFullSeatTypesFromMailThroughXmlExport() {
        val seatTypes = listOf("硬卧代硬座", "软卧代软座", "软卧代硬座", "卧代一等座", "卧代二等座", "多功能座")
        val messageDate = Instant.parse("2026-11-30T00:00:00Z")
        val journeys = seatTypes.map { seatType ->
            val journey = JourneyParser.parse(
                "1.张三，2026年12月14日11:00开，北京南-上海虹桥，G1次列车，3车1F号，$seatType，成人票，票价243.0元，电子客票。",
                messageDate,
            ).single()
            assertEquals(seatType, journey.seatType)
            journey
        }

        val xml = JourneyXmlExporter.export(journeys, messageDate).single().content

        assertEquals(seatTypes, Regex("<seatType>([^<]+)</seatType>").findAll(xml).map { it.groupValues[1] }.toList())
    }
}
