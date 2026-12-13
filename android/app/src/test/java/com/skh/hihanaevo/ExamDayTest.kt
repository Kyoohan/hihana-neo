package com.skh.hihanaevo

import java.time.LocalDate
import java.time.LocalDateTime
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 시험 기간 — 개별 공지 고사장 읽기, 시험 날 계산, 시험 날 일과 블록, 홈 카드.
 * 과목·고사실은 모두 지어낸 값입니다(실제 학생 정보 아님). 줄 모양만 실제 개별 공지와 같습니다.
 */
class ExamDayTest {

    private fun d(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)

    @After fun reset() {
        Timetable.installExamDays(emptyMap())
    }

    // MARK: 개별 공지 읽기

    @Test fun parsesNoticeLine() {
        val posted = d(12, 1)
        assertEquals(
            ExamSeat(d(12, 14), 2, "Z901", "가상과목Ⅰ"),
            ExamNoticeParser.parseLine("12/14(월) /2교시 /Z901고사실 /가상과목Ⅰ", posted),
        )
        // 띄어쓰기가 달라도.
        assertEquals(
            ExamSeat(d(12, 15), 4, "Y12", "예시 과목"),
            ExamNoticeParser.parseLine("  12/15 (화)/ 4 교시/ Y12고사실 / 예시 과목 ", posted),
        )
        // 빈 칸("0")과 모양이 다른 줄은 무시.
        assertNull(ExamNoticeParser.parseLine("0", posted))
        assertNull(ExamNoticeParser.parseLine("", posted))
        assertNull(ExamNoticeParser.parseLine("12/14(월) /2교시 /0 /0", posted))
        assertNull(ExamNoticeParser.parseLine("시험 안내", posted))
        // 고사실만 비면 과목은 남깁니다.
        assertEquals(ExamSeat(d(12, 16), 1, null, "지어낸과목"), ExamNoticeParser.parseLine("12/16(수) /1교시 /0 /지어낸과목", posted))
    }

    @Test fun yearRollsOverForJanuaryExams() {
        // 12월에 올린 글의 1월 시험은 다음 해.
        assertEquals(d(1, 5, 2027), ExamNoticeParser.parseLine("1/5(화) /1교시 /X1고사실 /가상과목", d(12, 20))?.date)
        // 같은 해 안의 시험은 그대로.
        assertEquals(d(10, 12), ExamNoticeParser.parseLine("10/12(월) /3교시 /X2고사실 /가상과목", d(10, 8))?.date)
    }

    @Test fun picksExamRoomPosts() {
        assertTrue(ExamNoticeParser.isExamRoomTitle("2026학년도 2학기 중간고사 학생 고사장 조회"))
        assertTrue(ExamNoticeParser.isExamRoomTitle("2026학년도 2학기 중간고사 재시험 고사장 조회"))
        assertFalse(ExamNoticeParser.isExamRoomTitle("기말고사 학생 연수 안내"))
        assertFalse(ExamNoticeParser.isExamRoomTitle("고사장 청소 안내"))
        val today = d(12, 5)
        val posts = listOf(
            PrivacyPost("10", "2학기 중간고사 학생 고사장 조회", d(10, 8)),
            PrivacyPost("20", "2학기 기말고사 학생 고사장 조회", d(12, 3)),
            PrivacyPost("21", "2학기 기말고사 재시험 고사장 조회", d(12, 4)),
            PrivacyPost("5", "1학기 기말고사 학생 고사장 조회", d(6, 20)), // 120일 넘음
            PrivacyPost("22", "가정통신문", d(12, 4)),
        )
        assertEquals(listOf("21", "20"), ExamNoticeParser.pick(posts, today, "기말").map { it.idx })
        assertEquals(listOf("21", "20", "10"), ExamNoticeParser.pick(posts, today, null).map { it.idx })
    }

    private fun target(id: String, vararg cells: String) = JSONObject()
        .put("tgt_id", id)
        .put("contVoList", JSONArray().apply {
            cells.forEachIndexed { i, c -> put(JSONObject().put("pct_title", "과목${i + 1}").put("pct_cont", c)) }
        })

    private fun detail(vararg targets: JSONObject) = JSONObject()
        .put("result", "success")
        .put("data", JSONObject().put("targetVoList", JSONArray().apply { targets.forEach { put(it) } }))

    private fun seats(d: ExamNoticeParser.Detail) = (d as ExamNoticeParser.Detail.Seats).seats

    @Test fun parsesDetailAndFailures() {
        val posted = d(12, 1)
        val seats = seats(ExamNoticeParser.parseDetail(detail(target("me01", "12/14(월) /1교시 /Z901고사실 /가상과목", "0", "12/15(화) /3교시 /Z902고사실 /예시과목")), posted, "me01"))
        assertEquals(listOf(ExamSeat(d(12, 14), 1, "Z901", "가상과목"), ExamSeat(d(12, 15), 3, "Z902", "예시과목")), seats)
        assertEquals(emptyList<ExamSeat>(), seats(ExamNoticeParser.parseDetail(detail(target("me01", "0", "0")), posted, "me01")))
        assertEquals(ExamNoticeParser.Detail.NotDetail, ExamNoticeParser.parseDetail(JSONObject().put("result", "fail"), posted, "me01"))
        assertEquals(ExamNoticeParser.Detail.NotDetail, ExamNoticeParser.parseDetail(JSONObject().put("result", "success").put("data", JSONObject()), posted, "me01"))
        assertEquals(ExamNoticeParser.Detail.NotDetail, ExamNoticeParser.parseDetail(JSONObject().put("data", JSONObject().put("targetVoList", JSONArray())), posted, "me01"))
    }

    /** 2026-12-12 제보: 대상 목록의 첫 학생이 다른 학생이었음 — 로그인 아이디가 든 대상만, 없으면 아무것도 쓰지 않음. */
    @Test fun usesOnlyMyTarget() {
        val posted = d(12, 1)
        val other = target("other7", "12/14(월) /1교시 /Z401고사실 /남의과목")
        val me = target("Me01", "12/14(월) /2교시 /Z305고사실 /내과목")
        assertEquals(listOf(ExamSeat(d(12, 14), 2, "Z305", "내과목")), seats(ExamNoticeParser.parseDetail(detail(other, me), posted, "me01")))
        assertEquals(ExamNoticeParser.Detail.NotMine, ExamNoticeParser.parseDetail(detail(other), posted, "me01"))
        assertEquals(ExamNoticeParser.Detail.NotMine, ExamNoticeParser.parseDetail(detail(other, me), posted, null))
        // 안쪽 객체의 아이디도 찾음, 숫자 아이디도.
        val nested = JSONObject().put("member", JSONObject().put("id", 25001)).put("contVoList", JSONArray().put(JSONObject().put("pct_cont", "12/16(수) /1교시 /Z101고사실 /과목")))
        assertEquals(1, seats(ExamNoticeParser.parseDetail(detail(other, nested), posted, "25001")).size)
    }

    @Test fun storedRoundTrip() {
        val stored = ExamSchedule.Stored(d(12, 5), true, listOf(ExamSeat(d(12, 14), 1, null, "가상과목")))
        assertEquals(stored, ExamSchedule.decode(ExamSchedule.encode(stored)))
    }

    // MARK: 시험 날 계산

    @Test fun planMarksCalendarWeekdaysAndKnownPeriods() {
        val seats = listOf(ExamSeat(d(12, 14), 1, "Z901", "가상과목"))
        val plan = ExamSchedule.plan(SemesterCalendar.examsFor(2), seats) { it.dayOfWeek.value >= 6 }
        assertEquals(10, plan.size) // 중간 5일 + 기말 5일
        assertTrue(plan.getValue(d(12, 14)).known)
        assertEquals(Timetable.ExamSitting("가상과목", "Z901"), plan.getValue(d(12, 14)).sittings[1])
        // 같은 기말 기간의 다른 날은 '받았는데 내 시험 없음'(자습), 중간고사 날은 '아직 모름'.
        assertTrue(plan.getValue(d(12, 15)).known)
        assertTrue(plan.getValue(d(12, 15)).sittings.isEmpty())
        assertFalse(plan.getValue(d(10, 12)).known)
        // 3학년은 기말 없음.
        assertNull(ExamSchedule.plan(SemesterCalendar.examsFor(3), emptyList()) { false }[d(12, 14)])
        // 학사 달력 밖의 재시험 날도 내 시험이 있으면 시험 날.
        val retake = ExamSchedule.plan(SemesterCalendar.examsFor(2), listOf(ExamSeat(d(12, 21), 2, null, "가상과목"))) { false }
        assertTrue(retake.getValue(d(12, 21)).known)
    }

    @Test fun fetchWindowIsThreeWeeksBeforeUntilEnd() {
        val periods = SemesterCalendar.examsFor(2)
        assertTrue(ExamSchedule.inFetchWindow(d(11, 23), periods))
        assertFalse(ExamSchedule.inFetchWindow(d(11, 22), periods))
        assertTrue(ExamSchedule.inFetchWindow(d(12, 18), periods))
        assertFalse(ExamSchedule.inFetchWindow(d(12, 19), periods))
    }

    // MARK: 시험 날 일과

    private val study1 = StudyPlace.StudyRoom("3층 Q1")
    private val study2 = StudyPlace.Library("9-99")

    private fun places(slot: PlanSlot): StudyPlace? = when (slot) {
        PlanSlot.weekday1 -> study1
        PlanSlot.weekday2 -> study2
        PlanSlot.weekday0 -> StudyPlace.OneTwo("지어낸 활동", null)
        else -> null
    }

    private fun blockAt(date: LocalDate, h: Int, m: Int) = Timetable.blockAt(date, date.atTime(h, m), ::places)

    @Test fun examDayReplacesTimetable() {
        val day = d(12, 14)
        Timetable.installExamDays(mapOf(day to Timetable.ExamDay(mapOf(1 to Timetable.ExamSitting("가상과목", "Z901")), true, StudyPlace.Library("8-88"))))

        val entry = blockAt(day, 8, 5)
        assertEquals("8:10 입실", entry.statusLabel)
        val first = blockAt(day, 8, 30)
        assertEquals("1교시 시험", first.statusLabel)
        assertEquals("가상과목", first.title)
        assertEquals("Z901", first.room)
        val second = blockAt(day, 10, 0)
        assertEquals("2교시 자습", second.statusLabel)
        assertEquals("도서관 8-88", second.room)
        assertEquals(Accent.STUDY, second.accent)
        // 자습 교시 앞은 입실 안내 없이 쉬는 시간.
        assertEquals("쉬는 시간", blockAt(day, 9, 30).statusLabel)
        // 점심 이름은 그대로(위젯 급식 표시).
        assertEquals("점심시간", blockAt(day, 12, 30).statusLabel)
        // 기말고사는 3교시까지 — 점심 뒤엔 1타임A 전 쉬는 시간(4교시 없음).
        assertEquals("쉬는 시간", blockAt(day, 13, 30).statusLabel)
        assertTrue(Timetable.blocks(day, ::places).none { (it.kind as? BlockKind.LessonKind)?.period == 4 })
        // 0타임(1인2기)은 없고, 오후는 1타임 A·B·C(그날 1타임 위치), 밤 2타임(도서관이면 사용 불가 표시).
        assertTrue(Timetable.blocks(day, ::places).none { (it.kind as? BlockKind.StudyKind)?.session?.name == "면학 0타임" })
        val a = blockAt(day, 14, 30)
        assertEquals("면학 1타임A", a.statusLabel)
        assertEquals("3층 Q1", a.room)
        assertEquals("면학 1타임B", blockAt(day, 16, 30).statusLabel)
        assertEquals("저녁시간", blockAt(day, 18, 0).statusLabel)
        assertEquals("면학 1타임C", blockAt(day, 19, 30).statusLabel)
        val night = blockAt(day, 22, 0)
        assertEquals("면학 2타임", night.statusLabel)
        assertEquals("도서관", night.title)
        assertEquals("9-99 · ${Timetable.EXAM_LIBRARY_NOTE}", night.room)
        // 블록은 빈틈없이 이어집니다.
        val blocks = Timetable.blocks(day, ::places)
        blocks.zipWithNext().forEach { (x, y) -> assertEquals("${x.statusLabel} → ${y.statusLabel}", x.end, y.start) }
        assertEquals(day.atStartOfDay(), blocks.first().start)
        assertEquals(day.plusDays(1).atStartOfDay(), blocks.last().end)
        // 다음 날(시험 날 아님)은 평소 일과.
        assertTrue(Timetable.blocks(d(12, 19), ::places).none { (it.kind as? BlockKind.LessonKind)?.lesson?.exam != null })
    }

    @Test fun unknownExamDayShowsPeriodsAsExams() {
        val day = d(12, 15)
        Timetable.installExamDays(mapOf(day to Timetable.ExamDay(emptyMap(), false, null)))
        val first = blockAt(day, 8, 30)
        assertEquals("1교시 시험", first.statusLabel)
        assertEquals("1교시 시험", first.headline)
        assertNull(first.room)
        assertEquals("쉬는 시간 · 9:35 입실", blockAt(day, 9, 30).statusLabel)
        // 교시마다 따로 — '다음'이 1교시 다음 2교시로.
        val blocks = Timetable.blocks(day, ::places)
        assertEquals(2, Timetable.nextEvent(blocks, first, day.atTime(8, 30))?.periodNumber)
    }

    // MARK: 홈 카드

    private val known = Timetable.ExamDay(
        mapOf(1 to Timetable.ExamSitting("가상과목", "Z901"), 3 to Timetable.ExamSitting("예시과목", null)), true, null,
    )
    private fun days(vararg pairs: Pair<LocalDate, Timetable.ExamDay>): (LocalDate) -> Timetable.ExamDay? = pairs.toMap()::get

    @Test fun cardFollowsTheDay() {
        val dayOf = days(d(12, 14) to known, d(12, 15) to known)
        // 시험 전날 저녁 6시부터 '내일 시험'.
        assertNull(ExamSchedule.card(LocalDateTime.of(2026, 12, 13, 17, 0), dayOf))
        assertTrue(ExamSchedule.card(LocalDateTime.of(2026, 12, 13, 19, 0), dayOf)!!.tomorrow)
        // 아침 — 1교시가 다음, 3교시는 그 뒤.
        val morning = ExamSchedule.card(LocalDateTime.of(2026, 12, 14, 8, 0), dayOf)!!
        assertFalse(morning.tomorrow)
        assertEquals(listOf(ExamSchedule.RowState.NEXT, ExamSchedule.RowState.LATER), morning.rows.map { it.state })
        // 2교시 시간 — 1교시는 지남(흐리게), 3교시가 다음.
        val mid = ExamSchedule.card(LocalDateTime.of(2026, 12, 14, 10, 0), dayOf)!!
        assertEquals(listOf(ExamSchedule.RowState.PAST, ExamSchedule.RowState.NEXT), mid.rows.map { it.state })
        // 마지막 시험이 끝나면 내일 시험으로.
        val after = ExamSchedule.card(LocalDateTime.of(2026, 12, 14, 12, 20), dayOf)!!
        assertTrue(after.tomorrow)
        assertEquals(d(12, 15), after.date)
        // 마지막 날 시험이 끝나면 시험 이름과 함께 인사(12/15 는 학사 달력의 기말고사 기간 안).
        val last = ExamSchedule.card(LocalDateTime.of(2026, 12, 15, 12, 20), dayOf)!!
        assertTrue(last.finished)
        assertEquals("기말고사가 종료되었습니다. 수고하셨습니다.", last.doneText)
        assertTrue(last.later.isEmpty())
        assertEquals("시험이 종료되었습니다. 수고하셨습니다.", ExamSchedule.finishedText("시험"))
    }

    @Test fun laterDaysForExpandedCard() {
        val none = Timetable.ExamDay(emptyMap(), true, null)
        // 14·15·17일 시험, 16일은 내 시험 없음, 18일은 시험 기간이지만 내 시험 없음.
        val dayOf = days(d(12, 14) to known, d(12, 15) to known, d(12, 16) to none, d(12, 17) to known, d(12, 18) to none)
        val morning = ExamSchedule.card(LocalDateTime.of(2026, 12, 14, 8, 0), dayOf)!!
        // 접으면 오늘만(rows), 펼치면 15·17일 — 내 시험 없는 16·18일은 빠짐.
        assertEquals(listOf(d(12, 15), d(12, 17)), morning.later.map { it.date })
        assertEquals(2, morning.later.first().rows.size)
        // 16일: 오늘은 내 시험이 없고 내일(17일)이 남음 → '내일 시험', 그 뒤는 없음.
        val gap = ExamSchedule.card(LocalDateTime.of(2026, 12, 16, 9, 0), dayOf)!!
        assertTrue(gap.tomorrow)
        assertFalse(gap.finished)
        assertEquals(d(12, 17), gap.date)
        assertTrue(gap.later.isEmpty())
        // 17일 마지막 시험이 끝나면 인사, 18일(시험 기간 마지막 날·내 시험 없음)에도 하루 종일 인사.
        assertTrue(ExamSchedule.card(LocalDateTime.of(2026, 12, 17, 12, 20), dayOf)!!.finished)
        val friday = ExamSchedule.card(LocalDateTime.of(2026, 12, 18, 21, 0), dayOf)!!
        assertEquals("기말고사가 종료되었습니다. 수고하셨습니다.", friday.doneText)
        // 시험 기간이 끝난 다음 날은 카드 없음(브리핑으로).
        assertNull(ExamSchedule.card(LocalDateTime.of(2026, 12, 19, 9, 0), dayOf))
    }

    @Test fun morningTextIsLocal() {
        assertEquals("오늘 시험: 1교시 가상과목(Z901) · 3교시 예시과목", ExamSchedule.morningText(known).second)
        val unknown = ExamSchedule.morningText(Timetable.ExamDay(emptyMap(), false, null)).second
        assertEquals("오늘 시험: 1교시 8:30 · 2교시 9:55 · 3교시 11:20", unknown)
    }

    // MARK: 신청 화면 안내

    @Test fun applyNoticeWindow() {
        // 기말 12/14~18 → 교과교실 금지는 12/10(목)부터.
        assertNull(examApplyNotice(ApplyNoticeKind.CLASSROOM, d(12, 9), 2))
        assertEquals(
            "시험 기간 · 교과교실은 12/10(목) 0타임부터 12/18 시험 끝날까지 쓸 수 없습니다.",
            examApplyNotice(ApplyNoticeKind.CLASSROOM, d(12, 10), 2),
        )
        assertNull(examApplyNotice(ApplyNoticeKind.LIBRARY, d(12, 19), 2))
        assertNull(examApplyNotice(ApplyNoticeKind.LIBRARY, d(12, 15), 3))
    }
}
