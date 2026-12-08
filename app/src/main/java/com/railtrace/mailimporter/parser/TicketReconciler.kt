package com.railtrace.mailimporter.parser

import com.railtrace.mailimporter.model.ParsedTicket
import com.railtrace.mailimporter.model.ReviewJourney
import com.railtrace.mailimporter.model.TicketEventType
import java.util.UUID

object TicketReconciler {
    fun reconcile(
        tickets: List<ParsedTicket>,
        onIgnoredEvent: (ticket: ParsedTicket, reason: String) -> Unit = { _, _ -> },
    ): List<ReviewJourney> {
        val ordered = tickets.sortedBy { it.messageDate }
        val activeByOrder = mutableMapOf<String, ParsedTicket>()
        val activeByKey = mutableMapOf<String, ParsedTicket>()
        val ambiguous = mutableListOf<ParsedTicket>()

        ordered.forEachIndexed { index, ticket ->
            when (ticket.eventType) {
                TicketEventType.REFUNDED,
                TicketEventType.CANCELLED,
                -> {
                    val matched = findOrderMatch(activeByOrder, ticket)
                    if (matched != null) {
                        removeActive(matched.value, activeByOrder, activeByKey)
                    } else {
                        onIgnoredEvent(ticket, "orderNotFound")
                    }
                }

                TicketEventType.RESCHEDULED -> {
                    val matched = findOrderMatch(activeByOrder, ticket)
                    if (matched == null) {
                        onIgnoredEvent(ticket, "orderNotFound")
                    } else if (!ticket.journey.isValid) {
                        onIgnoredEvent(ticket, "rescheduledJourneyInvalid")
                    } else {
                        removeActive(matched.value, activeByOrder, activeByKey)
                        addActive(ticket, index, activeByOrder, activeByKey)
                    }
                }

                TicketEventType.PURCHASE,
                TicketEventType.WAITLIST_FULFILLED,
                -> {
                    if (!ticket.journey.isValid) {
                        ambiguous += ticket
                    } else {
                        addActive(ticket, index, activeByOrder, activeByKey)
                    }
                }

                TicketEventType.IGNORED -> Unit

                TicketEventType.UNKNOWN -> {
                    if (ticket.orderNumber.isBlank()) {
                        onIgnoredEvent(ticket, "unknownWithoutOrderNumber")
                    } else if (!ticket.journey.isValid) {
                        ambiguous += ticket
                    } else {
                        addActive(ticket, index, activeByOrder, activeByKey)
                    }
                }
            }
        }

        val active = activeByKey.values.map {
            ReviewJourney(
                id = UUID.randomUUID().toString(),
                journey = it.journey,
                selected = true,
                messageDate = it.messageDate,
            )
        }
        val unresolved = ambiguous.map {
            ReviewJourney(
                id = UUID.randomUUID().toString(),
                journey = it.journey,
                selected = false,
                excludedReason = when (it.eventType) {
                    TicketEventType.REFUNDED, TicketEventType.CANCELLED ->
                        "退票或取消邮件的订单号未匹配到购票订单"
                    TicketEventType.RESCHEDULED ->
                        "改签邮件的订单号未匹配到购票订单"
                    else -> "缺少必填字段"
                },
                messageDate = it.messageDate,
            )
        }
        return (active + unresolved).sortedWith(
            compareByDescending<ReviewJourney> { it.journey.travelDate }
                .thenByDescending { it.messageDate },
        )
    }

    private fun addActive(
        ticket: ParsedTicket,
        uniqueIndex: Int,
        activeByOrder: MutableMap<String, ParsedTicket>,
        activeByKey: MutableMap<String, ParsedTicket>,
    ) {
        val duplicateKey = duplicateKey(ticket)
        val storageKey = duplicateKey?.let { "duplicate:$it" } ?: "unique:$uniqueIndex"
        val existing = duplicateKey?.let { activeByKey[storageKey] }
        val replaceExisting =
            existing == null ||
                ticket.journey.completeness > existing.journey.completeness ||
                (
                    ticket.journey.completeness == existing.journey.completeness &&
                    ticket.messageDate >= existing.messageDate
                    )
        if (replaceExisting) {
            existing?.let { removeActive(it, activeByOrder, activeByKey) }
            activeByKey[storageKey] = ticket
            orderKey(ticket)?.let { key ->
                activeByOrder[key] = ticket
            }
        }
    }

    private fun removeActive(
        ticket: ParsedTicket,
        activeByOrder: MutableMap<String, ParsedTicket>,
        activeByKey: MutableMap<String, ParsedTicket>,
    ) {
        activeByOrder.entries.removeAll { it.value == ticket }
        activeByKey.entries.removeAll { it.value == ticket }
    }

    private fun findOrderMatch(
        activeByOrder: Map<String, ParsedTicket>,
        event: ParsedTicket,
    ): Map.Entry<String, ParsedTicket>? {
        val orderNumber = normalizeOrderNumber(event.orderNumber)
        if (orderNumber.isBlank()) return null
        val candidates = activeByOrder.entries.filter {
            it.key.substringBefore(ORDER_SEPARATOR) == orderNumber
        }
        val passenger = normalizePassenger(event.journey.passengerName)
        val exactOrderKey = orderKey(event)
        return candidates.firstOrNull {
            exactOrderKey != null && it.key == exactOrderKey
        } ?: candidates.firstOrNull {
            passenger.isNotBlank() &&
                normalizePassenger(it.value.journey.passengerName) == passenger
        } ?: candidates.firstOrNull {
            journeyMatchKey(it.value) == journeyMatchKey(event)
        } ?: candidates.singleOrNull()
    }

    private fun orderKey(ticket: ParsedTicket): String? {
        val orderNumber = normalizeOrderNumber(ticket.orderNumber)
        if (orderNumber.isBlank()) return null
        return listOf(
            orderNumber,
            normalizePassenger(ticket.journey.passengerName),
            ticket.journey.carriageNo.trim(),
            ticket.journey.seatNo.trim().uppercase(),
        ).joinToString(ORDER_SEPARATOR)
    }

    private fun duplicateKey(ticket: ParsedTicket): String? {
        val journey = ticket.journey
        val values = listOf(
            journey.travelDate,
            journey.trainNo,
            normalizePassenger(journey.passengerName),
            journey.carriageNo,
            journey.seatNo,
            journey.seatType,
        ).map(String::trim)
        if (values.any(String::isBlank)) return null
        return values.joinToString(ORDER_SEPARATOR) { it.uppercase() }
    }

    private fun journeyMatchKey(ticket: ParsedTicket): String =
        listOf(
            normalizePassenger(ticket.journey.passengerName),
            ticket.journey.travelDate,
            ticket.journey.trainNo.uppercase(),
            ticket.journey.departureStation.removeSuffix("站"),
            ticket.journey.arrivalStation.removeSuffix("站"),
        ).joinToString(ORDER_SEPARATOR)

    private fun normalizeOrderNumber(value: String): String =
        value.trim().uppercase()

    private fun normalizePassenger(value: String): String =
        value.trim().removeSuffix("先生").removeSuffix("女士")

    private const val ORDER_SEPARATOR = "|"
}
