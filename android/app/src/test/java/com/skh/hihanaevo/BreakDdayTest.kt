package com.skh.hihanaevo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** 시험이 끝난 뒤 홈 D-day — 겨울방학식, 방학식 날부터 개학(2026-12-19 요청). */
class BreakDdayTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    @Test fun examFirstThenBreakThenTerm() {
        // 시험 중엔 시험.
        assertEquals("시험까지", homeDday(emptyList(), d(2026, 12, 14), 2)!!.label)
        // 시험이 끝난 다음 날부터 겨울방학식(1/11)까지.
        val after = homeDday(emptyList(), d(2026, 12, 19), 2)!!
        assertEquals(listOf("방학식까지", "겨울방학식", "23"), listOf(after.label, after.name, after.days.toString()))
        assertEquals(1L, homeDday(emptyList(), d(2027, 1, 10), 1)!!.days)
        // 방학식 날부터 개학(3/2, 추정)까지.
        val term = homeDday(emptyList(), d(2027, 1, 11), 2)!!
        assertEquals(listOf("개학까지", "개학", "50"), listOf(term.label, term.name, term.days.toString()))
        assertEquals(0L, homeDday(emptyList(), d(2027, 3, 2), 2)!!.days)
        // 개학이 지나면 방학 D-day 없음(포털의 다음 시험으로).
        assertNull(SemesterCalendar.breakDday(d(2027, 3, 3), 2))
    }

    @Test fun thirdGradeHasNoBreakCeremony() {
        assertNull(SemesterCalendar.breakDday(d(2026, 12, 19), 3))
    }
}
