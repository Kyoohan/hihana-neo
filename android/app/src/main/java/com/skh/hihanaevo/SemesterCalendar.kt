package com.skh.hihanaevo

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * 2026학년도 2학기 학사 달력 — 학교가 나눠 준 '2026학년도 2학기 학사일정(2026.08.26.기준)'을 그대로 옮겨 둔 것입니다.
 *
 * 포털 학사일정은 받는 범위(어제부터 4주)·이름 표기("기말고사 학생 연수" 같은 행사)·빠진 날 때문에 정기고사와 귀가·귀교를
 * 놓치거나 잘못 잡을 때가 있어서, 이 학기 동안은 여기 값을 먼저 씁니다.
 * - 정기고사: D-day('시험까지' 칸·귀가 안내)와 시험 날 일과([ExamSchedule])의 기준. 이 범위([coverage]) 밖에서만 포털 학사일정을 봅니다.
 * - 귀가·귀교: 포털 학사일정에서 읽은 귀가·귀교와 **합쳐서**(합집합) [HomeStaySchedule.compute] 에 넣습니다 — 포털에서 귀가일이 빠져도
 *   귀가 기간이 잡히게. 짝 짓기 규칙은 기존 그대로.
 * 다음 학기 일정이 나오면 같은 모양으로 바꿔 넣으면 됩니다.
 */
object SemesterCalendar {

    /** 정기고사 하나 — 이름, 첫날·마지막 날, 치르는 학년. */
    data class ExamPeriod(val name: String, val start: LocalDate, val end: LocalDate, val grades: Set<Int>) {
        operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)

        /**
         * 교과교실 사용 금지 시작 — 시험 주 전 목요일 0타임부터(연수 자료, 중간고사 기준 10/8(목)). 기말고사도 같다고 **가정**합니다.
         */
        val classroomBanStart: LocalDate get() = start.with(TemporalAdjusters.previous(DayOfWeek.THURSDAY))
    }

    private fun d(month: Int, day: Int, year: Int = 2026): LocalDate = LocalDate.of(year, month, day)

    private val ALL = setOf(1, 2, 3)
    private val LOWER = setOf(1, 2)

    /** 이 달력이 책임지는 기간 — 2학기 개학 전 귀교(8/17)부터 학년도 끝(2027-02-28)까지. 이 안에서는 포털 정기고사를 보지 않습니다. */
    val coverageStart: LocalDate = d(8, 17)
    val coverageEnd: LocalDate = d(2, 28, 2027)

    fun covers(date: LocalDate): Boolean = !date.isBefore(coverageStart) && !date.isAfter(coverageEnd)

    /** 정기고사 — 중간 10/12~10/16(1,2,3학년), 기말 12/14~12/18(1,2학년). */
    val exams: List<ExamPeriod> = listOf(
        ExamPeriod("2학기 중간고사", d(10, 12), d(10, 16), ALL),
        ExamPeriod("2학기 기말고사", d(12, 14), d(12, 18), LOWER),
    )

    /** 내 학년이 치르는 정기고사. */
    fun examsFor(grade: Int): List<ExamPeriod> = exams.filter { grade in it.grades }

    /** [date] 가 든 내 학년 정기고사 — 없으면 null. */
    fun examOn(date: LocalDate, grade: Int): ExamPeriod? = examsFor(grade).firstOrNull { date in it }

    /**
     * 내 학년의 다가오는(또는 지금 치르는) 정기고사 D-day. 시험 전엔 첫날까지 남은 날, 시험 중엔 오늘(D-Day) —
     * 포털 학사일정으로 셀 때(날마다 한 줄씩이라 시험 중엔 그날이 D-Day)와 같게. 없으면 null.
     */
    fun examDday(today: LocalDate, grade: Int): ExamDday? {
        val period = examsFor(grade).filter { !it.end.isBefore(today) }.minByOrNull { it.start } ?: return null
        return if (today in period) ExamDday(period.name, today, 0L)
        else ExamDday(period.name, period.start, ChronoUnit.DAYS.between(today, period.start))
    }

    /** 겨울방학식(학사일정 원문, 1·2학년) — 아래 귀가 표의 1/11 과 같은 날. */
    val winterBreakCeremony: LocalDate = d(1, 11, 2027)

    /**
     * 2027학년도 개학 — 포털 학사일정 "개학일"(공식 학사일정, 2026-12-19 확인).
     * 날짜가 바뀌면 여기만 고치면 됩니다.
     */
    val nextTermStart: LocalDate = d(3, 2, 2027)

    /**
     * 시험이 끝난 뒤의 D-day — 겨울방학식 전날까지는 방학식, 방학식 날부터 개학 날까지는 개학(사용자 요청: '겨울방학식이 되면
     * 개학일로'). 1·2학년만 — 3학년은 12/11 완전귀가라 방학식이 없습니다. 개학이 지나면 null(포털의 다음 시험으로).
     */
    fun breakDday(today: LocalDate, grade: Int): ExamDday? {
        if (grade !in LOWER || examsFor(grade).any { !it.end.isBefore(today) }) return null
        return when {
            today.isBefore(winterBreakCeremony) ->
                ExamDday("겨울방학식", winterBreakCeremony, ChronoUnit.DAYS.between(today, winterBreakCeremony), "방학식까지")
            !today.isAfter(nextTermStart) ->
                ExamDday("개학", nextTermStart, ChronoUnit.DAYS.between(today, nextTermStart), "개학까지")
            else -> null
        }
    }

    /**
     * 신청 화면에 시험 기간 안내를 띄우는 기간 — 교과교실 사용 금지가 시작되는 목요일부터 시험 끝날까지(내 학년).
     * 도서관·면학실도 같은 기간에 띄웁니다: 시험 전날 1타임 자리가 다음 날 오전 자습 자리가 되므로 그 전부터 알려야 합니다.
     */
    fun noticePeriod(today: LocalDate, grade: Int): ExamPeriod? =
        examsFor(grade).firstOrNull { !today.isBefore(it.classroomBanStart) && !today.isAfter(it.end) }

    /** 귀가·귀교 한 줄(학사일정 원문 표기). */
    private fun mark(date: LocalDate, leave: Boolean, grades: Set<Int>, note: String? = null): HomeStaySchedule.Mark {
        val word = if (leave) "귀가" else "귀교"
        val name = "$word(${grades.sorted().joinToString(",")})" + (note?.let { " $it" } ?: "")
        return HomeStaySchedule.Mark(date, leave, grades, name)
    }

    /**
     * 귀가·귀교 — 학사일정 원문 그대로. 짝 귀교가 없는 귀가(12/11 3학년 완전귀가, 1/11 겨울방학식)는 기존 규칙대로 귀가일만 표시됩니다.
     */
    internal val homeStayMarks: List<HomeStaySchedule.Mark> = listOf(
        mark(d(8, 17), false, ALL),
        mark(d(9, 4), true, ALL), mark(d(9, 6), false, ALL),
        mark(d(9, 23), true, ALL), mark(d(9, 27), false, ALL),
        mark(d(10, 16), true, ALL), mark(d(10, 18), false, ALL),
        mark(d(10, 30), true, ALL), mark(d(11, 1), false, ALL),
        mark(d(11, 18), true, LOWER), mark(d(11, 19), false, LOWER),
        mark(d(11, 20), true, ALL), mark(d(11, 22), false, ALL),
        mark(d(12, 4), true, LOWER), mark(d(12, 6), false, LOWER),
        mark(d(12, 11), true, setOf(3), "3학년 완전귀가"),
        mark(d(12, 18), true, LOWER), mark(d(12, 27), false, LOWER),
        mark(d(12, 31), true, LOWER), mark(d(1, 3, 2027), false, LOWER),
        mark(d(1, 8, 2027), true, LOWER),
        mark(d(1, 11, 2027), true, LOWER, "겨울방학식"),
    )
}
