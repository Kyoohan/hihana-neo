package com.skh.hihanaevo

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 기수 — 학년은 3월 1일마다 오르고 기수는 그대로(2026학년도: 15기 3학년, 16기 2학년, 17기 1학년). */
class CohortTest {
    private val sixteen = StudentCohort(16)

    @Test fun gradeAdvancesOnMarchFirst() {
        assertEquals(2, sixteen.gradeOn(LocalDate.of(2026, 12, 19)))
        assertEquals(2, sixteen.gradeOn(LocalDate.of(2027, 2, 28)))
        assertEquals(3, sixteen.gradeOn(LocalDate.of(2027, 3, 1)))
        assertEquals(listOf(15, 16, 17), Cohort.enrolled(LocalDate.of(2026, 12, 19)))
        assertEquals(listOf(16, 17, 18), Cohort.enrolled(LocalDate.of(2027, 3, 2)))
        assertEquals(16, Cohort.of(2, LocalDate.of(2026, 12, 19)))
    }

    /** 게시글 일정의 학년은 요약할 때의 학년도 기준 — 2월에 '2학년'으로 뽑힌 3월 일정도 16기에게 보입니다. */
    @Test fun boardEventsCompareInTheirOwnYear() {
        val march = AgendaItem(id = "b", source = AgendaSource.BOARD, title = "x", date = LocalDate.of(2027, 3, 10), grades = setOf(2), gradeYear = 2026)
        assertTrue(march.forCohort(sixteen))
        assertFalse(march.forCohort(StudentCohort(17)))
        // 학년도 표시가 없으면 그 일정 날의 학년도.
        assertTrue(march.copy(gradeYear = null, grades = setOf(3)).forCohort(sixteen))
    }

    /** 귀가·귀교의 학년은 그날의 학년 — 2월의 '2학년 귀가'와 3월의 '3학년 귀교'가 모두 16기의 것. */
    @Test fun homeStayUsesEachDaysGrade() {
        val marks = listOf(
            HomeStaySchedule.Mark(LocalDate.of(2027, 2, 26), leave = true, grades = setOf(2), name = "귀가"),
            HomeStaySchedule.Mark(LocalDate.of(2027, 3, 1), leave = false, grades = setOf(3), name = "귀교"),
        )
        val map = HomeStaySchedule.compute(marks, sixteen)
        assertEquals(Timetable.HomeStay.AWAY, map[LocalDate.of(2027, 2, 27)])
        assertTrue(HomeStaySchedule.compute(marks, StudentCohort(17)).isEmpty())
    }
}
