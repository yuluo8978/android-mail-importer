package com.railtrace.mailimporter.parser

import com.railtrace.mailimporter.model.JourneyDraft
import com.railtrace.mailimporter.model.ParsedTicket
import com.railtrace.mailimporter.model.TicketEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TicketReconcilerTest {
    private val journey = JourneyDraft(
        passengerName = "乘车人",
        travelDate = "2026-07-26",
        trainNo = "G1",
        departureStation = "北京南",
        arrivalStation = "上海虹桥",
    )

    @Test
    fun refundRemovesEarlierPurchase() {
        val purchase = ticket("one", TicketEventType.PURCHASE, "2026-01-01T00:00:00Z")
        val refund = ticket("two", TicketEventType.REFUNDED, "2026-01-02T00:00:00Z")

        val result = TicketReconciler.reconcile(listOf(purchase, refund))

        assertEquals(0, result.count { it.selected })
    }

    @Test
    fun refundOnlyRemovesTheMatchingOrder() {
        val refundedPurchase = ticket(
            "one",
            TicketEventType.PURCHASE,
            "2026-01-01T00:00:00Z",
            orderNumber = "ORDER1",
        )
        val retainedPurchase = ticket(
            "two",
            TicketEventType.PURCHASE,
            "2026-01-01T00:01:00Z",
            value = journey.copy(trainNo = "G2"),
            orderNumber = "ORDER2",
        )
        val refund = ticket(
            "three",
            TicketEventType.REFUNDED,
            "2026-01-02T00:00:00Z",
            orderNumber = "ORDER1",
        )

        val result = TicketReconciler.reconcile(listOf(refundedPurchase, retainedPurchase, refund))

        assertEquals(listOf("G2"), result.filter { it.selected }.map { it.journey.trainNo })
    }

    @Test
    fun refundRemovesPurchaseEvenWhenRefundIdentityChanged() {
        val purchase = ticket("one", TicketEventType.PURCHASE, "2026-01-01T00:00:00Z")
        val refund = ticket(
            "two",
            TicketEventType.REFUNDED,
            "2026-01-02T00:00:00Z",
            journey.copy(arrivalStation = "上海"),
        )

        val result = TicketReconciler.reconcile(listOf(purchase, refund))

        assertEquals(0, result.count { it.selected })
        assertEquals(0, result.count { it.excludedReason.isNotBlank() })
    }

    @Test
    fun rescheduleReplacesOnlyTheMatchingOrder() {
        val oldJourney = journey.copy(
            travelDate = "2018-05-12",
            trainNo = "D1900",
            departureStation = "绵阳",
            arrivalStation = "成都东",
        )
        val newJourney = oldJourney.copy(trainNo = "D1947", departureTime = "21:31")
        val purchase = ticket(
            "one",
            TicketEventType.PURCHASE,
            "2018-05-01T00:00:00Z",
            oldJourney,
            "EF22334455",
        )
        val reschedule = ticket(
            "two",
            TicketEventType.RESCHEDULED,
            "2018-05-12T00:00:00Z",
            newJourney,
            "EF22334455",
        )

        val result = TicketReconciler.reconcile(listOf(purchase, reschedule))

        assertEquals(listOf("D1947"), result.filter { it.selected }.map { it.journey.trainNo })
        assertTrue(result.none { it.excludedReason.contains("未匹配") })
    }

    @Test
    fun passengersOnTheSameTrainAreNotDuplicates() {
        val first = ticket(
            "one",
            TicketEventType.PURCHASE,
            "2026-01-01T00:00:00Z",
            journey.copy(passengerName = "乘车人甲"),
        )
        val second = ticket(
            "two",
            TicketEventType.PURCHASE,
            "2026-01-01T00:01:00Z",
            journey.copy(passengerName = "乘车人乙"),
        )

        val result = TicketReconciler.reconcile(listOf(first, second))

        assertEquals(2, result.count { it.selected })
    }

    @Test
    fun exactDuplicateIsSilentlyCollapsedToTheMoreCompleteCopy() {
        val sameSeat = journey.copy(
            carriageNo = "01",
            seatNo = "8C",
            seatType = "二等座",
        )
        val incomplete = ticket(
            "one",
            TicketEventType.PURCHASE,
            "2026-01-01T00:00:00Z",
            sameSeat,
        )
        val complete = ticket(
            "two",
            TicketEventType.PURCHASE,
            "2026-01-02T00:00:00Z",
            sameSeat.copy(ticketGate = "4A"),
        )

        val result = TicketReconciler.reconcile(listOf(incomplete, complete))

        assertEquals(1, result.size)
        assertEquals("4A", result.single().journey.ticketGate)
        assertTrue(result.single().excludedReason.isBlank())
    }

    @Test
    fun sameJourneyWithDifferentSeatIsNotDuplicate() {
        val first = ticket(
            "one",
            TicketEventType.PURCHASE,
            "2026-01-01T00:00:00Z",
            journey.copy(carriageNo = "01", seatNo = "8A", seatType = "二等座"),
        )
        val second = ticket(
            "two",
            TicketEventType.PURCHASE,
            "2026-01-02T00:00:00Z",
            journey.copy(carriageNo = "01", seatNo = "8C", seatType = "二等座"),
        )

        val result = TicketReconciler.reconcile(listOf(first, second))

        assertEquals(2, result.size)
    }

    @Test
    fun refundMatchesTheExactSeatWithinAnOrder() {
        val firstSeat = journey.copy(
            carriageNo = "01",
            seatNo = "8A",
            seatType = "二等座",
        )
        val secondSeat = firstSeat.copy(seatNo = "8C")
        val purchaseOne = ticket(
            "one",
            TicketEventType.PURCHASE,
            "2026-01-01T00:00:00Z",
            firstSeat,
        )
        val purchaseTwo = ticket(
            "two",
            TicketEventType.PURCHASE,
            "2026-01-01T00:01:00Z",
            secondSeat,
        )
        val refundOne = ticket(
            "three",
            TicketEventType.REFUNDED,
            "2026-01-02T00:00:00Z",
            firstSeat,
        )
        val refundTwo = ticket(
            "four",
            TicketEventType.REFUNDED,
            "2026-01-02T00:01:00Z",
            secondSeat,
        )

        val result = TicketReconciler.reconcile(
            listOf(purchaseOne, purchaseTwo, refundOne, refundTwo),
        )

        assertEquals(0, result.size)
    }

    @Test
    fun missingSeatFingerprintIsNotCollapsedAsDuplicate() {
        val first = ticket("one", TicketEventType.PURCHASE, "2026-01-01T00:00:00Z")
        val second = ticket("two", TicketEventType.PURCHASE, "2026-01-02T00:00:00Z")

        val result = TicketReconciler.reconcile(listOf(first, second))

        assertEquals(2, result.size)
    }

    @Test
    fun unmatchedRefundIsLoggedButNotShownAsAnAbnormalJourney() {
        val ignored = mutableListOf<String>()
        val refund = ticket("one", TicketEventType.REFUNDED, "2026-01-02T00:00:00Z")

        val result = TicketReconciler.reconcile(listOf(refund)) { _, reason ->
            ignored += reason
        }

        assertEquals(0, result.size)
        assertEquals(listOf("orderNotFound"), ignored)
    }

    private fun ticket(
        key: String,
        event: TicketEventType,
        date: String,
        value: JourneyDraft = journey,
        orderNumber: String = "ORDER1",
    ) = ParsedTicket(
        sourceKey = key,
        accountId = "account",
        messageDate = Instant.parse(date),
        messageIdHash = key,
        orderNumber = orderNumber,
        eventType = event,
        journey = value,
    )
}
