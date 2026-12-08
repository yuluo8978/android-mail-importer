package com.railtrace.mailimporter.parser

import com.railtrace.mailimporter.model.JourneyDraft
import com.railtrace.mailimporter.model.TicketEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class JourneyParserTest {
    @Test
    fun parsesStandardOrderLine() {
        val result = JourneyParser.parse(
            "1.乘车人，2019年04月05日17:36开，重庆西-成都东，D1853次列车，4车8C号，二等座，票价96.0元，检票口：19B。",
            Instant.parse("2019-04-01T00:00:00Z"),
        )

        assertEquals(1, result.size)
        assertEquals("2019-04-05", result[0].travelDate)
        assertEquals("17:36", result[0].departureTime)
        assertEquals("重庆西", result[0].departureStation)
        assertEquals("成都东", result[0].arrivalStation)
        assertEquals("D1853", result[0].trainNo)
        assertEquals("04", result[0].carriageNo)
        assertEquals("8C", result[0].seatNo)
        assertEquals(96.0, result[0].ticketPrice ?: 0.0, 0.001)
        assertEquals("19B", result[0].ticketGate)
    }

    @Test
    fun splitsMultiplePassengers() {
        val text = """
            您已成功改签车票2张，改签后的车票信息如下:
            1.乘车人甲，2024年11月27日13:08开，成都东站-土溪站，C742次列车，14车1F号，二等座。
            2.乘车人乙，2024年11月27日13:08开，成都东站-土溪站，C742次列车，14车2F号，二等座。
        """.trimIndent()

        val result = JourneyParser.parse(text)

        assertEquals(2, result.size)
        assertEquals(listOf("乘车人甲", "乘车人乙"), result.map { it.passengerName })
    }

    @Test
    fun parsesPassengerFromFlattenedTableFields() {
        val text = """
            车票信息如下：乘车人：张 三 2026年08月10日09:12开，成都东-重庆北，G8681次列车，
            04车8A号，二等座。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2026-08-09T00:00:00Z"))

        assertEquals("张三", result.single().passengerName)
        assertEquals("G8681", result.single().trainNo)
    }

    @Test
    fun parsesMaskedPassengerAndParenthesizedTicketType() {
        val text = """
            您已成功购买车票，车票信息如下：
            1）张＊三（成人），2026年08月11日14:20开，重庆北-成都东，D5101次列车。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2026-08-09T00:00:00Z"))

        assertEquals("张＊三", result.single().passengerName)
    }

    @Test
    fun parsesPassengerWithExtendedHanCharacter() {
        val result = JourneyParser.parse(
            "1.㐀张，2026年08月12日08:00开，北京南-上海虹桥，G1次列车。",
            Instant.parse("2026-08-09T00:00:00Z"),
        )

        assertEquals("㐀张", result.single().passengerName)
    }

    @Test
    fun infersYearFromMessageDate() {
        val result = JourneyParser.parse(
            "您已成功购票，12月31日从杭州东站到南京南站，乘坐G36次，开车时间09:12。",
            Instant.parse("2026-01-02T00:00:00Z"),
        )

        assertEquals("2026-12-31", result.single().travelDate)
        assertTrue(result.single().warnings.isEmpty())
    }

    @Test
    fun usesMessageYearForDateWithoutYear() {
        val inferred = JourneyParser.inferTravelDate(
            null,
            "1",
            "3",
            LocalDate.of(2026, 12, 30),
        )
        assertEquals("2026-01-03", inferred?.first)
        assertEquals(false, inferred?.second)
    }

    @Test
    fun parsesRefundMailAndOrderNumber() {
        val text = """
            尊敬的张先生：
            您好！
            您于2018年06月28日在中国铁路客户服务中心网站成功办理了退票业务，
            订单号码 EF11223344，应退票款86.00元，所退车票信息如下：
            张三，2018年07月13日16:09开，成都东-达州，D5190次列车,
            02车19F号，二等座，票价86.0元，退票费0.0元，应退票款86.0元。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2018-06-28T00:00:00Z"))

        assertEquals(TicketEventType.REFUNDED, JourneyParser.classifyEvent(text))
        assertEquals("EF11223344", JourneyParser.extractOrderNumber(text))
        assertEquals("张三", result.single().passengerName)
        assertEquals("2018-07-13", result.single().travelDate)
        assertEquals("D5190", result.single().trainNo)
    }

    @Test
    fun parsesRescheduleMailAndOrderNumber() {
        val text = """
            尊敬的张先生：
            您好！
            您于2018年05月12日在中国铁路客户服务中心网站成功改签车票1张，
            新车票票款共计45.00元，属等价改签,无支付和退款手续。
            订单号码 EF22334455。改签后的车票信息如下:
            1.张三，2018年05月12日21:31开，绵阳-成都东，D1947次列车,
            07车07F号，二等座，票价45.0元。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2018-05-12T00:00:00Z"))

        assertEquals(TicketEventType.RESCHEDULED, JourneyParser.classifyEvent(text))
        assertEquals("EF22334455", JourneyParser.extractOrderNumber(text))
        assertEquals("D1947", result.single().trainNo)
        assertEquals("07", result.single().carriageNo)
        assertEquals("07F", result.single().seatNo)
    }

    @Test
    fun purchaseMailMentioningRefundIsNotClassifiedAsRefund() {
        val text = """
            您已购票成功，订单号码 EF12345678。
            张三，2018年07月13日16:09开，成都东-达州，D5190次列车。
            如需改签或退票，请登录12306网站办理。
        """.trimIndent()

        assertEquals(TicketEventType.PURCHASE, JourneyParser.classifyEvent(text))
    }

    @Test
    fun parsesRealSleeperPurchaseMail() {
        val text = """
            尊敬的张三先生：
            您于2026年05月25日在中国铁路客户服务中心网站成功购买了2张车票，
            票款共计776.00元，订单号码 ER33445566。所购车票信息如下：
            1.王五，2026年06月04日11:48开，渠县站-北京西站，T10次列车，
            15车7号下铺，硬卧，老，票价388.0元，电子客票。
            2.赵六，2026年06月04日11:48开，渠县站-北京西站，T10次列车，
            15车8号下铺，硬卧，成人票，票价388.0元，电子客票。
            温馨提示：改签、变更到站、退票相关规则详见退改说明。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2026-05-25T00:00:00Z"))

        assertEquals(TicketEventType.PURCHASE, JourneyParser.classifyEvent(text))
        assertEquals("ER33445566", JourneyParser.extractOrderNumber(text))
        assertEquals(2, result.size)
        assertEquals(listOf("王五", "赵六"), result.map { it.passengerName })
        assertEquals(listOf("7下铺", "8下铺"), result.map { it.seatNo })
        assertEquals(listOf("15", "15"), result.map { it.carriageNo })
        assertEquals(listOf("硬卧", "硬卧"), result.map { it.seatType })
        assertTrue(result.all { it.travelDate == "2026-06-04" && it.trainNo == "T10" })
        assertTrue(result.all { it.departureStation == "渠县" && it.arrivalStation == "北京西" })
    }

    @Test
    fun parsesRealWaitlistFulfillmentMail() {
        val text = """
            尊敬的张三先生：
            您在中国铁路客户服务中心网站成功办理了候补购票业务，
            成功兑现了2张车票，票款共计198.00元，订单号码 ER44556677。车票信息如下：
            1.张三，2026年05月04日14:21开，土溪站-成都东站，C787次列车,
            3车14B号，二等座，票价99.0元。
            2.李四，2026年05月04日14:21开，土溪站-成都东站，C787次列车,
            3车17F号，二等座，票价99.0元。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2026-04-20T00:00:00Z"))

        assertEquals(TicketEventType.WAITLIST_FULFILLED, JourneyParser.classifyEvent(text))
        assertEquals("ER44556677", JourneyParser.extractOrderNumber(text))
        assertEquals(2, result.size)
        assertEquals(listOf("张三", "李四"), result.map { it.passengerName })
        assertEquals(listOf("14B", "17F"), result.map { it.seatNo })
        assertTrue(result.all { it.trainNo == "C787" && it.seatType == "二等座" })
    }

    @Test
    fun parsesRealFirstClassPurchaseMail() {
        val text = """
            尊敬的张三先生：
            您于2026年01月26日在中国铁路客户服务中心网站成功购买了2张车票，
            票款共计438.00元，订单号码 ER55667788。所购车票信息如下：
            1.李四，2026年01月26日15:52开，南宁东站-贵阳北站，D1728次列车，
            1车6A号，一等座，成人票，票价219.0元，检票口4A，电子客票。
            2.张三，2026年01月26日15:52开，南宁东站-贵阳北站，D1728次列车，
            1车6C号，一等座，成人票，票价219.0元，检票口4A，电子客票。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2026-01-26T00:00:00Z"))

        assertEquals(TicketEventType.PURCHASE, JourneyParser.classifyEvent(text))
        assertEquals("ER55667788", JourneyParser.extractOrderNumber(text))
        assertEquals(2, result.size)
        assertEquals(listOf("6A", "6C"), result.map { it.seatNo })
        assertEquals(listOf("4A", "4A"), result.map { it.ticketGate })
        assertTrue(result.all { it.trainNo == "D1728" && it.seatType == "一等座" })
    }

    @Test
    fun ignoresNonTicketBlocksWhenMailContainsTicketSegments() {
        val text = """
            您已购票成功，订单号码 EF12345678。

            乘车人，2026年07月26日09:00开，北京南-上海虹桥，G1次列车，
            01车8A号，二等座，票价553.0元。

            温馨提示
            订单信息查询有效期限为30日。
            中国铁路客户服务中心
            2026年07月01日
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2026-07-01T00:00:00Z"))

        assertEquals(1, result.size)
        assertTrue(result.single().isValid)
    }

    @Test
    fun dropsInvalidExtraFragmentWhenMailContainsValidJourney() {
        val text = """
            您已购票成功，订单号码 EF12345678。
            乘车人，2016年05月30日09:00开，北京南-上海虹桥，G1次列车，
            01车8A号，二等座。
            2月31日北京南-上海虹桥，G1次列车。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2016-05-29T00:00:00Z"))

        assertEquals(1, result.size)
        assertTrue(result.single().isValid)
    }

    @Test
    fun waitlistSubmissionWithoutFulfillmentIsIgnored() {
        val text = """
            您已成功办理了候补购票业务，订单号码 EF12345678。
            候补需求为2026年07月26日北京南至上海虹桥G1次列车。
        """.trimIndent()

        assertEquals(TicketEventType.IGNORED, JourneyParser.classifyEvent(text))
    }

    @Test
    fun parsesLoopLineOrderWithPaddedArrivalStation() {
        val result = JourneyParser.parse(
            LOOP_LINE_SAMPLE.format("成都东站-成 都东站"),
            Instant.parse("2026-11-30T00:00:00Z"),
        )

        val journey = result.single()
        assertEquals("张三", journey.passengerName)
        assertEquals("2026-12-14", journey.travelDate)
        assertEquals("11:00", journey.departureTime)
        assertEquals("", journey.arrivalTime)
        assertEquals("成都东", journey.departureStation)
        assertEquals("成都东", journey.arrivalStation)
        assertEquals("G8739", journey.trainNo)
        assertEquals("03", journey.carriageNo)
        assertEquals("1F", journey.seatNo)
        assertEquals("二等座", journey.seatType)
        assertEquals(243.0, journey.ticketPrice ?: 0.0, 0.001)
        assertTrue(journey.isValid)
        assertTrue(journey.warnings.isEmpty())
    }

    @Test
    fun keepsCompleteStationNamesWhenLoopPaddingMoves() {
        listOf(
            "成都东站-成都东站",
            "成都东站-成 都东站",
            "成都 东站-成都东站",
            "成都 东站-成都 东站",
            "成都东-成 都东",
        ).forEach { route ->
            val journey = parseLoopLine(route)
            assertEquals(route, "成都东", journey.departureStation)
            assertEquals(route, "成都东", journey.arrivalStation)
            assertTrue(route, journey.isValid)
            assertTrue(route, journey.warnings.isEmpty())
        }
    }

    @Test
    fun parsesLoopLineOrderWithAnyHorizontalWhitespaceInStationNames() {
        listOf(
            "成都东站-成\u00a0都东站",
            "成都东站-成\u3000都东站",
            "成都东站-成\t都东站",
            "成都东站-成  都东站",
            "成\u3000都东站-成 都东站",
        ).forEach { route ->
            val journey = parseLoopLine(route)
            assertEquals(route, "成都东", journey.departureStation)
            assertEquals(route, "成都东", journey.arrivalStation)
        }
    }

    @Test
    fun keepsPaddedStationNameWhenRouteFieldCarriesExtraNote() {
        val journey = parseLoopLine("成都东站-成 都东站（环线）")

        assertEquals("成都东", journey.departureStation)
        assertEquals("成都东", journey.arrivalStation)
    }

    @Test
    fun flagsStationFieldWhenStationNameIsSplitAcrossLines() {
        val journey = parseLoopLine("成\n都东站-成\n都东站")

        assertEquals("", journey.departureStation)
        assertEquals("", journey.arrivalStation)
        assertTrue(journey.warnings.contains("站名格式异常，请校对"))
        assertFalse(journey.isValid)
    }

    @Test
    fun acceptsLineBreakDirectlyAfterRouteSeparator() {
        val journey = parseLoopLine("成都东站-\n成都东站")

        assertEquals("成都东", journey.departureStation)
        assertEquals("成都东", journey.arrivalStation)
        assertTrue(journey.isValid)
    }

    @Test
    fun parsesLoopLineOrderWhenLineWrapsBeforeTrainNumber() {
        val journey = JourneyParser.parse(
            """
            1.张三，2026年12月14日11:00开，成都东站-成 都东站，
            G8739次列车，3车1F号，二等座，成人票，票价243.0元，电子客票。
            """.trimIndent(),
            Instant.parse("2026-11-30T00:00:00Z"),
        ).single()

        assertEquals("成都东", journey.departureStation)
        assertEquals("成都东", journey.arrivalStation)
        assertEquals("11:00", journey.departureTime)
        assertEquals("G8739", journey.trainNo)
        assertTrue(journey.isValid)
    }

    @Test
    fun ignoresStrayDepartureTimeEarlierInMail() {
        val text = """
            您已成功购票，本次列车 08:30 开，请提前进站候车。
            1.张三，2026年12月14日11:00开，成都东站-成 都东站，G8739次列车，3车1F号，二等座，成人票，票价243.0元，电子客票。
        """.trimIndent()

        val journey = JourneyParser.parse(text, Instant.parse("2026-11-30T00:00:00Z")).single()

        assertEquals("成都东", journey.departureStation)
        assertEquals("成都东", journey.arrivalStation)
        assertEquals("11:00", journey.departureTime)
        assertEquals("G8739", journey.trainNo)
        assertTrue(journey.isValid)
    }

    @Test
    fun flagsStationFieldWhenLoopLineRouteCannotBeSplit() {
        val journey = parseLoopLine("成都东站")

        assertEquals("", journey.departureStation)
        assertEquals("", journey.arrivalStation)
        assertEquals("11:00", journey.departureTime)
        assertTrue(journey.warnings.contains("站名格式异常，请校对"))
        assertFalse(journey.isValid)
    }

    @Test
    fun parsesLoopAndStandardOrdersInOneMail() {
        val text = """
            您于2026年12月10日在中国铁路客户服务中心网站成功购买了2张车票，
            票款共计339.00元，订单号码 ER99887766。所购车票信息如下：
            1.张三，2026年12月14日11:00开，成都东站-成 都东站，G8739次列车，3车1F号，二等座，成人票，票价243.0元，电子客票。
            2.李四，2026年12月14日15:20开，重庆西-成都东，D1853次列车，4车8C号，二等座，成人票，票价96.0元，电子客票。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2026-12-10T00:00:00Z"))

        assertEquals(2, result.size)
        assertEquals(listOf("张三", "李四"), result.map { it.passengerName })
        assertEquals(listOf("G8739", "D1853"), result.map { it.trainNo })
        assertEquals(listOf("成都东", "重庆西"), result.map { it.departureStation })
        assertEquals(listOf("成都东", "成都东"), result.map { it.arrivalStation })
        assertEquals(listOf("11:00", "15:20"), result.map { it.departureTime })
        assertTrue(result.all { it.isValid && it.warnings.isEmpty() })
    }

    @Test
    fun keepsStationTimeRouteWhenRouteFieldHoldsArrivalTime() {
        val text = """
            2026年07月26日，北京南12:00开，上海虹桥16:30到，G1次列车，01车8A号，二等座，票价553.0元。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2026-07-01T00:00:00Z"))

        val journey = result.single()
        assertEquals("北京南", journey.departureStation)
        assertEquals("上海虹桥", journey.arrivalStation)
        assertEquals("12:00", journey.departureTime)
        assertEquals("16:30", journey.arrivalTime)
        assertEquals("G1", journey.trainNo)
        assertTrue(journey.isValid)
    }

    @Test
    fun parsesVxnPrefixedTrainsAndSplitsMixedSegments() {
        val text = """
            1.张三，2026年12月08日09:20开，昆明站-磨憨站，V458次列车，05车12A号，二等座，成人票，票价80.0元。
            2.张三，2026年12月09日08:00开，北京西站-石家庄站，X101次列车，01车01A号，一等座，成人票，票价128.5元。
            3.王五，2026年12月09日15:06开，北京西站-重庆西站，N9次列车，12车12号下铺，硬卧，成人票，票价416.0元。
        """.trimIndent()

        val result = JourneyParser.parse(text, Instant.parse("2026-12-07T00:00:00Z"))

        assertEquals(3, result.size)
        assertEquals(listOf("V458", "X101", "N9"), result.map { it.trainNo })
        assertEquals(listOf("昆明", "北京西", "北京西"), result.map { it.departureStation })
        assertEquals(listOf("磨憨", "石家庄", "重庆西"), result.map { it.arrivalStation })
        assertEquals(listOf("12A", "01A", "12下铺"), result.map { it.seatNo })
        assertTrue(result.all { it.isValid && it.warnings.isEmpty() })
    }

    @Test
    fun doesNotMistakeOrderNumberPrefixesForTrainNumbers() {
        val text = "您于2026年12月08日购买车票，订单号：EV12345678，EX87654321，EN98765432，北京西站08:00开，石家庄站09:20到。"

        val journey = JourneyParser.parse(text, Instant.parse("2026-12-08T00:00:00Z")).single()

        assertEquals("", journey.trainNo)
        assertTrue(journey.warnings.contains("未识别到车次"))
        assertFalse(journey.isValid)
    }

    @Test
    fun parsesBerthWithoutHaoAndCompactSeatWithoutHao() {
        val sleeperText = "1.李四，2026年11月24日07:15开，北京西-重庆西，N9次列车，软卧08车004上铺，票价416.0元。"
        val compactSeatText = "1.张三，2026年12月08日08:00开，昆明-玉溪，V458次列车，二等座05车06A，票价80.0元。"

        val sleeper = JourneyParser.parse(sleeperText, Instant.parse("2026-11-20T00:00:00Z")).single()
        val compactSeat = JourneyParser.parse(compactSeatText, Instant.parse("2026-12-07T00:00:00Z")).single()

        assertEquals("N9", sleeper.trainNo)
        assertEquals("软卧", sleeper.seatType)
        assertEquals("08", sleeper.carriageNo)
        assertEquals("004上铺", sleeper.seatNo)

        assertEquals("V458", compactSeat.trainNo)
        assertEquals("二等座", compactSeat.seatType)
        assertEquals("05", compactSeat.carriageNo)
        assertEquals("06A", compactSeat.seatNo)
    }

    @Test
    fun parsesAllSupportedSeatTypes() {
        val seatTypes = listOf(
            "硬卧代硬座", "软卧代软座", "软卧代硬座", "卧代一等座", "卧代二等座",
            "多功能座", "高级软卧", "一人软包", "优选一等座", "高级动卧",
            "商务座", "特等座", "二等卧", "一等卧", "一等座", "二等座",
            "软卧", "硬卧", "动卧", "软座", "硬座", "无座",
        )
        val messageDate = Instant.parse("2026-12-08T00:00:00Z")

        seatTypes.forEach { expected ->
            val journey = JourneyParser.parse(
                "1.张三，2026年12月08日08:00开，北京南-上海虹桥，G1次列车，01车1A号，$expected，票价100.0元。",
                messageDate,
            ).single()
            assertEquals(expected, journey.seatType)
        }
    }

    private fun parseLoopLine(route: String): JourneyDraft = JourneyParser.parse(
        LOOP_LINE_SAMPLE.format(route),
        Instant.parse("2026-11-30T00:00:00Z"),
    ).single()

    private companion object {
        const val LOOP_LINE_SAMPLE =
            "1.张三，2026年12月14日11:00开，%s，G8739次列车，3车1F号，二等座，成人票，票价243.0元，电子客票。"
    }
}
