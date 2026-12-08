package com.railtrace.mailimporter.storage

import com.railtrace.mailimporter.model.Confidence
import com.railtrace.mailimporter.model.JourneyDraft
import com.railtrace.mailimporter.model.ParsedTicket
import com.railtrace.mailimporter.model.TicketEventType
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

object PayloadCodec {
    fun encode(tickets: List<ParsedTicket>): String {
        val array = JSONArray()
        tickets.forEach { ticket ->
            val journey = ticket.journey
            array.put(
                JSONObject()
                    .put("sourceKey", ticket.sourceKey)
                    .put("accountId", ticket.accountId)
                    .put("messageDate", ticket.messageDate.toString())
                    .put("messageIdHash", ticket.messageIdHash)
                    .put("orderNumber", ticket.orderNumber)
                    .put("eventType", ticket.eventType.name)
                    .put(
                        "journey",
                        JSONObject()
                            .put("passengerName", journey.passengerName)
                            .put("travelDate", journey.travelDate)
                            .put("departureTime", journey.departureTime)
                            .put("arrivalTime", journey.arrivalTime)
                            .put("trainNo", journey.trainNo)
                            .put("departureStation", journey.departureStation)
                            .put("arrivalStation", journey.arrivalStation)
                            .put("ticketPrice", journey.ticketPrice)
                            .put("ticketGate", journey.ticketGate)
                            .put("seatType", journey.seatType)
                            .put("carriageNo", journey.carriageNo)
                            .put("seatNo", journey.seatNo)
                            .put("sourceType", journey.sourceType)
                            .put("parseVersion", journey.parseVersion)
                            .put("warnings", JSONArray(journey.warnings))
                            .put(
                                "confidence",
                                JSONObject().apply {
                                    journey.confidence.forEach { (key, value) ->
                                        put(key, value.name)
                                    }
                                },
                            ),
                    ),
            )
        }
        return array.toString()
    }

    fun decode(value: String): List<ParsedTicket> {
        val array = JSONArray(value)
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val journeyJson = item.getJSONObject("journey")
                val warningsJson = journeyJson.optJSONArray("warnings") ?: JSONArray()
                val confidenceJson = journeyJson.optJSONObject("confidence") ?: JSONObject()
                val warnings = buildList {
                    for (warningIndex in 0 until warningsJson.length()) {
                        add(warningsJson.getString(warningIndex))
                    }
                }
                val confidence = buildMap {
                    confidenceJson.keys().forEach { key ->
                        put(key, Confidence.valueOf(confidenceJson.getString(key)))
                    }
                }
                add(
                    ParsedTicket(
                        sourceKey = item.getString("sourceKey"),
                        accountId = item.getString("accountId"),
                        messageDate = Instant.parse(item.getString("messageDate")),
                        messageIdHash = item.getString("messageIdHash"),
                        orderNumber = item.optString("orderNumber"),
                        eventType = TicketEventType.valueOf(item.getString("eventType")),
                        journey = JourneyDraft(
                            passengerName = journeyJson.optString("passengerName"),
                            travelDate = journeyJson.optString("travelDate"),
                            departureTime = journeyJson.optString("departureTime"),
                            arrivalTime = journeyJson.optString("arrivalTime"),
                            trainNo = journeyJson.optString("trainNo"),
                            departureStation = journeyJson.optString("departureStation"),
                            arrivalStation = journeyJson.optString("arrivalStation"),
                            ticketPrice = if (journeyJson.isNull("ticketPrice")) {
                                null
                            } else {
                                journeyJson.optDouble("ticketPrice")
                            },
                            ticketGate = journeyJson.optString("ticketGate"),
                            seatType = journeyJson.optString("seatType"),
                            carriageNo = journeyJson.optString("carriageNo"),
                            seatNo = journeyJson.optString("seatNo"),
                            sourceType = journeyJson.optString("sourceType", "order"),
                            parseVersion = journeyJson.optInt("parseVersion", 4),
                            confidence = confidence,
                            warnings = warnings,
                        ),
                    ),
                )
            }
        }
    }
}

