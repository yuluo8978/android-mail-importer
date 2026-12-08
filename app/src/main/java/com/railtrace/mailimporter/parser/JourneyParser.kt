package com.railtrace.mailimporter.parser

import com.railtrace.mailimporter.model.Confidence
import com.railtrace.mailimporter.model.JourneyDraft
import com.railtrace.mailimporter.model.TicketEventType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object JourneyParser {
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private const val DATE_PATTERN =
        "(?:(?:20\\d{2})[年\\-/.])?\\d{1,2}[月\\-/.]\\d{1,2}日?"
    private const val DATE_ANCHOR_PATTERN =
        "(?:(?:20\\d{2})[年\\-/.]\\d{1,2}[月\\-/.]\\d{1,2}日?|\\d{1,2}月\\d{1,2}日?)"
    private const val PASSENGER_NAME_PATTERN =
        "[\\p{L}·•・*＊]+(?:\\s+[\\p{L}·•・*＊]+)*"
    private const val PASSENGER_TYPE_PATTERN =
        "(?:[（(](?:成人|儿童|学生|残军|军残|孩票)[）)])?"
    private const val TRAIN_PREFIX_CHARS = "GCDZTKYLSPNVX"
    private const val TRAIN_NUMBER_PATTERN = "(?:[$TRAIN_PREFIX_CHARS]\\s*\\d{1,5}|[1-9]\\d{3})"
    private const val STATION_FIELD_WARNING = "站名格式异常，请校对"
    private val ROUTE_FIELD_EDGE_CHARS = charArrayOf(
        ' ', '\t', '\n', '\r', '\u00a0', '\u3000', '，', ',', '。', '.', '：', ':', '；', ';', '、', '（', '(', '）', ')',
    )
    private val refundEventRegex = Regex("""成功办理(?:了)?退票业务|(?:已)?成功退票|退票成功""")
    private val cancelledEventRegex = Regex("""成功取消(?:了)?订单|订单(?:已)?取消成功|订单已取消""")
    private val rescheduledEventRegex = Regex("""(?:已)?成功改签(?:了)?车票|改签成功|改签后的车票信息""")
    private val waitlistEventRegex = Regex("""候补(?:订单)?兑现成功|成功兑现(?:了)?\d+张车票|成功兑现候补""")
    private val ignoredWaitlistRegex = Regex("""成功办理(?:了)?候补购票业务""")
    private val purchaseEventRegex = Regex("""购票成功|成功购票|成功购买(?:了)?车票|购买了|车票信息|订单详情""")
    private val orderNumberRegex = Regex("""订单(?:号码|号)?\s*[：:]?\s*([A-Za-z0-9]{6,24})""")
    private val passengerDateRegex = Regex(
        """(?:^|[\n:：;；。.！!？?])\s*(?:第?\s*\d{1,3}\s*[.．、:：)）]\s*)?(?:(?:乘车人|旅客(?:姓名)?|姓名)\s*(?:[：:]\s*|\s+))?$PASSENGER_NAME_PATTERN\s*$PASSENGER_TYPE_PATTERN\s*(?:[，,;；]|\s+)(?:(20\d{2})[年\-/.])?(\d{1,2})[月\-/.](\d{1,2})日?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
    )
    private val genericDateRegex = Regex(
        """(?:(20\d{2})[年\-/.])?(\d{1,2})[月\-/.](\d{1,2})日?""",
    )
    private val prefixedTrainRegex = Regex(
        """(?<![A-Za-z])([$TRAIN_PREFIX_CHARS]\s*\d{1,5})\s*次?""",
        RegexOption.IGNORE_CASE,
    )
    private val numericTrainRegex = Regex(
        """(?:车次[为是：:\s]*|)([1-9]\d{3})\s*次""",
        RegexOption.IGNORE_CASE,
    )
    private val seatTypeRegex = Regex(
        """(硬卧代硬座|软卧代软座|软卧代硬座|卧代一等座|卧代二等座|多功能座|高级软卧|一人软包|优选一等座|高级动卧|商务座|特等座|二等卧|一等卧|一等座|二等座|软卧|硬卧|动卧|软座|硬座|无座)""",
    )
    private val ticketPriceRegex = Regex(
        """票价\s*[：:]?\s*(?:人民币|[¥￥])?\s*(\d+(?:\.\d{1,2})?)\s*元?""",
    )
    private val ticketGateRegex = Regex("""检票口\s*[：:]?\s*([A-Za-z0-9-]{1,12})""")
    private val carriageInlineRegex = Regex("""(\d{1,2})\s*车(?:厢)?""")
    private val carriageLabeledRegex = Regex("""(?:车厢|车)[号：:\s]*(\d{1,2})""")
    private val berthWithCarriageRegex = Regex("""(\d{1,2})\s*车(?:厢)?\s*(\d{1,3})\s*号?\s*(上铺|中铺|下铺)""")
    private val sleeperSeatRegex = Regex("""(\d{1,3})\s*号?\s*(上铺|中铺|下铺)""")
    private val compactSeatRegex = Regex("""(\d{1,2})\s*车(?:厢)?\s*(\d{1,3}[A-Fa-f])(?=[^\dA-Za-z]|$)""")
    private val numberedSeatRegex = Regex("""(\d{1,3}[A-Fa-f]?)\s*号""")
    private val labeledSeatRegex = Regex("""(?:座位|座)[号：:\s]*(\d{1,3}[A-Fa-f]?)""")
    private val stationTimeRouteRegex = Regex(
        """([\u4e00-\u9fa5]{2,12}?)(?:站)?[\s（(]*(\d{1,2}[：:]\d{2})\s*(?:开|出发)[\s\S]{0,80}?([\u4e00-\u9fa5]{2,12}?)(?:站)?[\s（(]*(\d{1,2}[：:]\d{2})\s*(?:到|抵达|终到)""",
    )
    private val timeStationRouteRegex = Regex(
        """(\d{1,2}[：:]\d{2})\s*(?:开|出发)[\s）)]*([\u4e00-\u9fa5]{2,12}?)(?:站)?(?=[，,。\s（(]|$)[\s\S]{0,100}?(\d{1,2}[：:]\d{2})\s*(?:到|抵达|终到)[\s）)]*([\u4e00-\u9fa5]{2,12}?)(?:站)?(?=[，,。\s（(]|$)""",
    )
    private val fromToRouteRegex = Regex(
        """(?:从|由)\s*([\u4e00-\u9fa5]{2,12}?)(?:站)?\s*(?:至|到|前往|开往)\s*([\u4e00-\u9fa5]{2,12}?)(?:站)?(?=[，,。\s]|乘坐|的)""",
    )
    private val compactRouteRegex = Regex(
        """([\u4e00-\u9fa5]{2,10})(?:站)?\s*(?:-|—|→|至)\s*([\u4e00-\u9fa5]{2,10})(?:站)?""",
    )

    /**
     * 用「开车时间 → 车次」把整段路线字段框出来，例如
     * `11:00开，成都东站-成 都东站，G8739次列车` 中的 `，成都东站-成 都东站，`。
     * 环线车次的终到站会写成宫格（站名中夹空格），按字段取完整两端再清洗，
     * 不会像宽松匹配那样把 `成 都东站` 截成 `成都` 或 `成都东`。
     */
    private val routeFieldRegex = Regex(
        """(\d{1,2}[：:]\d{2})\s*(?:开|出发|发车)([\s\S]{1,80}?)(?=(?<![A-Za-z])$TRAIN_NUMBER_PATTERN\s*次)""",
        setOf(RegexOption.IGNORE_CASE),
    )
    private val routeFieldSeparatorRegex = Regex("""(?:-|—|–|－|→|~|～|至|到)""")
    private val routeFieldCellRegex = Regex("""[，,。；;、（）()]""")
    private val routeFieldTimeRegex = Regex("""\d{1,2}[：:]\d{2}\s*(?:开|出发|发车)""")
    private val stationGapRegex = Regex("""[ \t\u00a0\u1680\u2000-\u200a\u202f\u205f\u3000]+""")
    private val stationFieldRegex = Regex("""^[\p{IsHan}]{1,12}$""")
    private val departureTimeRegexes = listOf(
        Regex("""(?:开车|发车|出发|开点)(?:日期|时间)?[为是：:\s]*(?:(?:20\d{2})[年\-/.]\d{1,2}[月\-/.]\d{1,2}日?\s*)?(\d{1,2}[：:]\d{2})"""),
        Regex("""(\d{1,2}[：:]\d{2})\s*(?:开车|发车|出发|开)(?=[，,。\s）)]|$)"""),
    )
    private val arrivalTimeRegexes = listOf(
        Regex("""(?:到达|抵达|终到)(?:日期|时间)?[为是：:\s]*(?:(?:20\d{2})[年\-/.]\d{1,2}[月\-/.]\d{1,2}日?\s*)?(\d{1,2}[：:]\d{2})"""),
        Regex("""(\d{1,2}[：:]\d{2})\s*(?:到达|抵达|终到|到)(?=[，,。\s）)]|$)"""),
    )
    private val blockSplitRegex = Regex("""\n\s*\n|(?=铁路12306|(?<!\S)12306[:：])""")
    private val segmentAnchorRegex = Regex(
        """(?:(?:第?\s*\d{1,3}\s*[.．、:：)）]\s*)?(?:(?:乘车人|旅客(?:姓名)?|姓名)\s*[：:]?\s*)?$PASSENGER_NAME_PATTERN\s*$PASSENGER_TYPE_PATTERN\s*(?:[，,;；]|\s+(?=$DATE_ANCHOR_PATTERN))\s*)?$DATE_ANCHOR_PATTERN[\s\S]{0,60}?(?:(?<![A-Za-z])[$TRAIN_PREFIX_CHARS]\s*\d{1,5}\s*次?|[1-9]\d{3}\s*次)""",
        RegexOption.IGNORE_CASE,
    )
    private val labeledPassengerRegex = Regex(
        """(?:乘车人|旅客(?:姓名)?|姓名)\s*(?:[：:]\s*|\s+)($PASSENGER_NAME_PATTERN)\s*$PASSENGER_TYPE_PATTERN\s*(?:[，,;；]|\s+)(?=$DATE_PATTERN)""",
        RegexOption.IGNORE_CASE,
    )
    private val listedPassengerRegex = Regex(
        """(?:^|[\n:：;；。.！!？?])\s*(?:第?\s*\d{1,3}\s*[.．、:：)）]\s*)?($PASSENGER_NAME_PATTERN)\s*$PASSENGER_TYPE_PATTERN\s*(?:[，,;；]|\s+)(?=$DATE_PATTERN)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
    )
    private val zeroWidthRegex = Regex("""[\u200B-\u200D\uFEFF]""")
    private val horizontalWhitespaceRegex = Regex("""[ \t]+""")
    private val extraNewlineRegex = Regex("""\n{3,}""")
    private val whitespaceRegex = Regex("""\s+""")
    private val hanWhitespaceRegex = Regex("""(?<=\p{IsHan})\s+(?=\p{IsHan})""")

    fun parse(text: String, messageDate: Instant = Instant.now()): List<JourneyDraft> {
        val normalized = normalizeText(text)
        if (normalized.isBlank()) return emptyList()
        val journeys = splitSegments(normalized).map { parseSegment(it, messageDate) }
        return if (journeys.any(JourneyDraft::isValid)) {
            journeys.filterNot {
                !it.isValid && it.passengerName.isBlank() && it.travelDate.isBlank()
            }
        } else {
            journeys
        }
    }

    fun classifyEvent(text: String): TicketEventType = when {
        refundEventRegex.containsMatchIn(text) -> TicketEventType.REFUNDED
        cancelledEventRegex.containsMatchIn(text) -> TicketEventType.CANCELLED
        rescheduledEventRegex.containsMatchIn(text) -> TicketEventType.RESCHEDULED
        waitlistEventRegex.containsMatchIn(text) -> TicketEventType.WAITLIST_FULFILLED
        ignoredWaitlistRegex.containsMatchIn(text) -> TicketEventType.IGNORED
        purchaseEventRegex.containsMatchIn(text) -> TicketEventType.PURCHASE
        else -> TicketEventType.UNKNOWN
    }

    fun extractOrderNumber(text: String): String =
        orderNumberRegex.find(text)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()

    internal fun inferTravelDate(
        yearText: String?,
        monthText: String,
        dayText: String,
        reference: LocalDate,
    ): Pair<String, Boolean>? {
        val month = monthText.toIntOrNull() ?: return null
        val day = dayText.toIntOrNull() ?: return null
        if (yearText != null) {
            val date = runCatching { LocalDate.of(yearText.toInt(), month, day) }.getOrNull()
                ?: return null
            return date.format(dateFormatter) to false
        }
        val date = runCatching { LocalDate.of(reference.year, month, day) }.getOrNull()
            ?: return null
        return date.format(dateFormatter) to false
    }

    private fun parseSegment(segment: String, messageDate: Instant): JourneyDraft {
        val warnings = mutableListOf<String>()
        val confidence = mutableMapOf<String, Confidence>()
        val passenger = extractPassenger(segment)
        confidence["passengerName"] = if (passenger.isBlank()) Confidence.MISSING else Confidence.HIGH

        val dateMatch = passengerDateRegex.find(segment) ?: genericDateRegex.find(segment)
        val reference = messageDate.atZone(ZoneId.systemDefault()).toLocalDate()
        val date = dateMatch?.let {
            inferTravelDate(
                it.groupValues.getOrNull(1)?.ifBlank { null },
                it.groupValues.getOrElse(2) { "" },
                it.groupValues.getOrElse(3) { "" },
                reference,
            )
        }
        val travelDate = date?.first.orEmpty()
        confidence["travelDate"] = when {
            date == null -> Confidence.MISSING
            date.second -> Confidence.LOW
            else -> Confidence.HIGH
        }
        if (date == null) warnings += "未识别到有效乘车日期"
        if (date?.second == true) warnings += "年份根据邮件发送时间推断，请确认"

        val trainNo = (
            prefixedTrainRegex.find(segment)?.groupValues?.getOrNull(1)
                ?: numericTrainRegex.find(segment)?.groupValues?.getOrNull(1)
            ).orEmpty().replace(" ", "").uppercase()
        confidence["trainNo"] = if (trainNo.isBlank()) Confidence.MISSING else Confidence.HIGH
        if (trainNo.isBlank()) warnings += "未识别到车次"

        val route = extractRoute(segment)
        confidence["departureStation"] =
            if (route.departureStation.isBlank()) Confidence.MISSING else route.confidence
        confidence["arrivalStation"] =
            if (route.arrivalStation.isBlank()) Confidence.MISSING else route.confidence
        confidence["departureTime"] =
            if (route.departureTime.isBlank()) Confidence.MISSING else Confidence.HIGH
        confidence["arrivalTime"] =
            if (route.arrivalTime.isBlank()) Confidence.MISSING else Confidence.HIGH
        if (route.departureStation.isBlank()) warnings += "未识别到出发站"
        if (route.arrivalStation.isBlank()) warnings += "未识别到到达站"
        warnings += route.warnings

        val seatType = seatTypeRegex.find(segment)?.groupValues?.getOrNull(1).orEmpty()
        val ticketPrice = ticketPriceRegex.find(segment)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val ticketGate = ticketGateRegex
            .find(segment)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()
        val carriageNo = (
            carriageInlineRegex.find(segment)?.groupValues?.getOrNull(1)
                ?: carriageLabeledRegex.find(segment)?.groupValues?.getOrNull(1)
            ).orEmpty().padStartIfPresent(2)
        val seatNo = (
            berthWithCarriageRegex.find(segment)?.let { "${it.groupValues[2]}${it.groupValues[3]}" }
                ?: sleeperSeatRegex.find(segment)?.let { "${it.groupValues[1]}${it.groupValues[2]}" }
                ?: compactSeatRegex.find(segment)?.groupValues?.getOrNull(2)
                ?: numberedSeatRegex.find(segment)?.groupValues?.getOrNull(1)
                ?: labeledSeatRegex.find(segment)?.groupValues?.getOrNull(1)
            ).orEmpty().uppercase()

        return JourneyDraft(
            passengerName = passenger,
            travelDate = travelDate,
            departureTime = route.departureTime,
            arrivalTime = route.arrivalTime,
            trainNo = trainNo,
            departureStation = route.departureStation,
            arrivalStation = route.arrivalStation,
            ticketPrice = ticketPrice,
            ticketGate = ticketGate,
            seatType = seatType,
            carriageNo = carriageNo,
            seatNo = seatNo,
            confidence = confidence,
            warnings = warnings,
        )
    }

    private data class Route(
        val departureStation: String = "",
        val arrivalStation: String = "",
        val departureTime: String = "",
        val arrivalTime: String = "",
        val confidence: Confidence = Confidence.MISSING,
        val warnings: List<String> = emptyList(),
    )

    private data class RouteField(
        val departureTime: String,
        val value: String,
    )

    private fun extractRoute(segment: String): Route {
        val explicitDeparture = extractTime(segment, true)
        val explicitArrival = extractTime(segment, false)
        val routeFields = extractRouteFields(segment)
        var fallbackDepartureTime = ""
        for (routeField in routeFields) {
            if (fallbackDepartureTime.isBlank()) fallbackDepartureTime = routeField.departureTime
            parseRouteField(routeField.value)?.let { fieldRoute ->
                return fieldRoute.copy(
                    departureTime = routeField.departureTime.ifBlank { explicitDeparture },
                    arrivalTime = explicitArrival,
                )
            }
        }
        stationTimeRouteRegex.find(segment)?.let {
            return Route(
                normalizeStation(it.groupValues[1]),
                normalizeStation(it.groupValues[3]),
                normalizeTime(it.groupValues[2]),
                normalizeTime(it.groupValues[4]),
                Confidence.HIGH,
            )
        }
        timeStationRouteRegex.find(segment)?.let {
            return Route(
                normalizeStation(it.groupValues[2]),
                normalizeStation(it.groupValues[4]),
                normalizeTime(it.groupValues[1]),
                normalizeTime(it.groupValues[3]),
                Confidence.HIGH,
            )
        }
        fromToRouteRegex.find(segment)?.let {
            return Route(
                normalizeStation(it.groupValues[1]),
                normalizeStation(it.groupValues[2]),
                explicitDeparture,
                explicitArrival,
                Confidence.HIGH,
            )
        }
        if (routeFields.isNotEmpty()) {
            // 路线字段边界已确定但拆不出两个完整站名时，不再退回宽松匹配：
            // 环线站名里的空白一旦被截断就会读成半个站名，宁可在审核页提示校对。
            return Route(
                departureTime = explicitDeparture.ifBlank { fallbackDepartureTime },
                arrivalTime = explicitArrival,
                warnings = listOf(STATION_FIELD_WARNING),
            )
        }
        compactRouteRegex.find(segment)?.let {
            return Route(
                normalizeStation(it.groupValues[1]),
                normalizeStation(it.groupValues[2]),
                explicitDeparture,
                explicitArrival,
                Confidence.MEDIUM,
            )
        }
        return Route()
    }

    /**
     * 用开车时间和其后的车次确定路线字段边界，去掉两端标点后返回字段原文。
     * 同一段文本里若有多个「时间 + 开」，依次返回，由调用方挑选能拆出完整站名的那个。
     */
    private fun extractRouteFields(segment: String): List<RouteField> {
        val fields = mutableListOf<RouteField>()
        var searchFrom = 0
        while (searchFrom < segment.length) {
            val match = routeFieldRegex.find(segment, searchFrom) ?: break
            val value = match.groupValues[2].trim(*ROUTE_FIELD_EDGE_CHARS)
            // 字段里又出现一次开车时间，说明这个边界跨到了下一段，跳过后继续找
            if (value.isNotEmpty() && !routeFieldTimeRegex.containsMatchIn(value)) {
                fields += RouteField(normalizeTime(match.groupValues[1]), value)
                searchFrom = match.range.last + 1
            } else {
                searchFrom = match.range.first + 1
            }
        }
        return fields
    }

    /**
     * 在已框定的路线字段内按现有分隔符拆分两端，站名内只清理横向空白
     * （普通空格、不换行空格、全角空格等），再做完整字段校验。
     */
    private fun parseRouteField(value: String): Route? {
        for (cell in value.split(routeFieldCellRegex)) {
            val separator = routeFieldSeparatorRegex.find(cell) ?: continue
            val departure = cleanStationField(cell.substring(0, separator.range.first))
            val arrival = cleanStationField(cell.substring(separator.range.last + 1))
            if (!isStationField(departure) || !isStationField(arrival)) return null
            return Route(
                departureStation = normalizeStation(departure),
                arrivalStation = normalizeStation(arrival),
                confidence = Confidence.HIGH,
            )
        }
        return null
    }

    private fun cleanStationField(value: String): String =
        value.trim().replace(stationGapRegex, "")

    private fun isStationField(value: String): Boolean =
        value.isNotEmpty() && stationFieldRegex.matches(normalizeStation(value))

    private fun extractTime(segment: String, departure: Boolean): String {
        val patterns = if (departure) departureTimeRegexes else arrivalTimeRegexes
        return patterns.firstNotNullOfOrNull { pattern ->
            pattern.find(segment)?.groupValues?.getOrNull(1)?.let(::normalizeTime)
        }.orEmpty()
    }

    private fun splitSegments(text: String): List<String> {
        val blocks = text.split(blockSplitRegex)
            .filter(String::isNotBlank)
        val anchoredSegments = blocks.flatMap { block ->
            val matches = segmentAnchorRegex.findAll(block).toList()
            if (matches.isEmpty()) {
                emptyList()
            } else if (matches.size == 1) {
                listOf(block.trim())
            } else {
                matches.mapIndexed { index, match ->
                    block.substring(match.range.first, matches.getOrNull(index + 1)?.range?.first ?: block.length)
                        .trim()
                }
            }
        }.filter(String::isNotBlank)
        return anchoredSegments.ifEmpty { listOf(text.trim()) }
    }

    private fun normalizeText(input: String): String = input
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace('\u00a0', ' ')
        .replace(zeroWidthRegex, "")
        .replace(horizontalWhitespaceRegex, " ")
        .replace("【", "")
        .replace("】", "")
        .replace(extraNewlineRegex, "\n\n")
        .trim()

    private fun extractPassenger(segment: String): String {
        val value = labeledPassengerRegex.find(segment)?.groupValues?.getOrNull(1)
            ?: listedPassengerRegex.find(segment)?.groupValues?.getOrNull(1)
            ?: return ""
        return normalizePassengerName(value)
    }

    private fun normalizePassengerName(value: String): String {
        val normalized = value
            .trim()
            .removeSuffix("先生")
            .removeSuffix("女士")
            .replace(whitespaceRegex, " ")
        return normalized.replace(hanWhitespaceRegex, "")
    }

    private fun normalizeStation(value: String): String = value.trim().removeSuffix("站")

    private fun normalizeTime(value: String): String {
        val pieces = value.replace('：', ':').split(':')
        if (pieces.size != 2) return ""
        val hour = pieces[0].toIntOrNull() ?: return ""
        val minute = pieces[1].toIntOrNull() ?: return ""
        if (hour !in 0..23 || minute !in 0..59) return ""
        return "%02d:%02d".format(hour, minute)
    }

    private fun String.padStartIfPresent(length: Int): String =
        if (isBlank()) this else padStart(length, '0')
}
