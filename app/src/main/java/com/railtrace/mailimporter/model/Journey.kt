package com.railtrace.mailimporter.model

import java.time.Instant

enum class MailProvider(
    val displayName: String,
    val host: String,
    val port: Int = 993,
    val requiresId: Boolean = false,
) {
    QQ("QQ 邮箱", "imap.qq.com"),
    NETEASE_163("网易 163 邮箱", "imap.163.com", requiresId = true),
    NETEASE_126("网易 126 邮箱", "imap.126.com", requiresId = true),
    GMAIL("Gmail", "imap.gmail.com"),
    OUTLOOK("Outlook", "outlook.office365.com"),
}

enum class Confidence {
    HIGH,
    MEDIUM,
    LOW,
    MISSING,
}

enum class TicketEventType {
    PURCHASE,
    WAITLIST_FULFILLED,
    RESCHEDULED,
    REFUNDED,
    CANCELLED,
    IGNORED,
    UNKNOWN,
}

data class JourneyDraft(
    val passengerName: String = "",
    val travelDate: String = "",
    val departureTime: String = "",
    val arrivalTime: String = "",
    val trainNo: String = "",
    val departureStation: String = "",
    val arrivalStation: String = "",
    val ticketPrice: Double? = null,
    val ticketGate: String = "",
    val seatType: String = "",
    val carriageNo: String = "",
    val seatNo: String = "",
    val sourceType: String = "order",
    val parseVersion: Int = 8,
    val confidence: Map<String, Confidence> = emptyMap(),
    val warnings: List<String> = emptyList(),
) {
    val identity: String
        get() = listOf(
            travelDate,
            trainNo.uppercase().replace(" ", ""),
            departureStation.removeSuffix("站"),
            arrivalStation.removeSuffix("站"),
        ).joinToString("|")

    val isValid: Boolean
        get() = travelDate.isNotBlank() &&
            trainNo.isNotBlank() &&
            departureStation.isNotBlank() &&
            arrivalStation.isNotBlank()

    val completeness: Int
        get() = listOf(
            passengerName,
            travelDate,
            departureTime,
            arrivalTime,
            trainNo,
            departureStation,
            arrivalStation,
            ticketGate,
            seatType,
            carriageNo,
            seatNo,
        ).count(String::isNotBlank) + if (ticketPrice != null) 1 else 0
}

data class ParsedTicket(
    val sourceKey: String,
    val accountId: String,
    val messageDate: Instant,
    val messageIdHash: String,
    val orderNumber: String = "",
    val eventType: TicketEventType,
    val journey: JourneyDraft,
)

data class ReviewJourney(
    val id: String,
    val journey: JourneyDraft,
    val selected: Boolean = journey.isValid,
    val excludedReason: String = "",
    val messageDate: Instant = Instant.EPOCH,
)

data class MailFolderInfo(
    val fullName: String,
    val displayName: String,
    val selectable: Boolean,
    val defaultSelected: Boolean,
)

data class ScanProgress(
    val accountIndex: Int = 0,
    val accountCount: Int = 0,
    val folder: String = "",
    val processed: Int = 0,
    val candidates: Int = 0,
    val recognized: Int = 0,
    val failed: Int = 0,
    val message: String = "",
)
