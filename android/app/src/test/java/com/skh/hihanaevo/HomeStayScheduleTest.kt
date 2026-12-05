package com.skh.hihanaevo

import com.skh.hihanaevo.Timetable.HomeStay.AWAY
import com.skh.hihanaevo.Timetable.HomeStay.LEAVE
import com.skh.hihanaevo.Timetable.HomeStay.RETURN
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 귀가 기간 계산 — 2026-11 실제 학사일정과, 이름·학년·누락 변형. */
class HomeStayScheduleTest {

    private fun d(md: String) = LocalDate.parse("2026-$md")

    private fun e(md: String, name: String, code: String = "SG02010000") = HanaScheduleEntry(
        code = code, name = name, place = null, startTime = null, endTime = null, allDay = true, date = d(md),
    )

    private fun run(entries: List<HanaScheduleEntry>, grade: Int = 2) =
        HomeStaySchedule.compute(entries.mapNotNull(HomeStaySchedule::parse), grade)

    /** 11/11 에 받은 실제 캐시의 귀가·귀교와 그 날들의 다른 일정. */
    private val real = listOf(
        e("11-12", "2학년상담", "SG02020000"),
        e("11-18", "수능 본부 설치", "SG02020000"),
        e("11-19", "대수능(3)", "SG01010000"),
        e("11-19", "1,2학년 귀가"),
        e("11-19", "수능 본부", "SG02020000"),
        e("11-20", "학부모 상담 종료(1,2학년)"),
        e("11-22", "귀교(1,2,3)"),
        e("12-04", "귀가(1,2)"),
        e("12-06", "귀교(1,2)"),
    )

    @Test fun realSchedule() {
        val map = run(real)
        assertNull("11/12 는 평소 일과(14.3 사고)", map[d("11-12")])
        assertNull(map[d("11-18")])
        assertEquals(LEAVE, map[d("11-19")])
        assertEquals(AWAY, map[d("11-20")])
        assertEquals(AWAY, map[d("11-21")])
        assertEquals(RETURN, map[d("11-22")])
        assertNull(map[d("11-23")])
        assertEquals(LEAVE, map[d("12-04")])
        assertEquals(AWAY, map[d("12-05")])
        assertEquals(RETURN, map[d("12-06")])
        assertEquals(7, map.size)
    }

    @Test fun twoShortPeriods() {
        val map = run(listOf(e("11-18", "귀가(1,2)"), e("11-19", "귀교(1,2)"), e("11-20", "귀가(1,2)"), e("11-22", "귀교(1,2,3)")))
        assertEquals(mapOf(d("11-18") to LEAVE, d("11-19") to RETURN, d("11-20") to LEAVE, d("11-21") to AWAY, d("11-22") to RETURN), map)
    }

    @Test fun unpairedReturnMarksOnlyThatDay() {
        // 귀가 이름을 못 읽어도 귀교 앞 평일을 비우지 않습니다.
        assertEquals(mapOf(d("11-22") to RETURN), run(listOf(e("11-19", "1,2학년 귀가일 안내"), e("11-22", "귀교(1,2,3)"))))
    }

    @Test fun unpairedLeaveMarksOnlyThatDay() {
        assertEquals(mapOf(d("12-04") to LEAVE), run(listOf(e("12-04", "귀가(1,2)"), e("12-06", "귀교 안내"))))
    }

    @Test fun names() {
        fun grades(name: String, code: String = "SG02010000") = HomeStaySchedule.parse(e("11-19", name, code))?.grades
        assertEquals(setOf(1, 2), grades("1,2학년 귀가"))
        assertEquals(setOf(1, 2, 3), grades("귀교(1,2,3)"))
        assertEquals(setOf(1, 2), grades("귀가 (1, 2학년)"))
        assertEquals(setOf(1, 2), grades("귀가(3학년 제외)"))
        assertEquals(emptySet<Int>(), grades("귀가(13시 이후)"))
        assertEquals(emptySet<Int>(), grades("귀가(전학년)"))
        assertEquals(emptySet<Int>(), grades("수능 귀가"))
        assertEquals(setOf(1, 2), grades("귀교（1,2）"))
        assertNull(grades("코람데오 귀가 예배"))
        assertNull(grades("버스 귀가", "SG02020000"))
        assertNull(grades("귀가", "SG03010000"))
        assertEquals(emptySet<Int>(), grades("1학기 귀가"))
    }

    @Test fun otherGradeIgnored() {
        assertEquals(emptyMap<LocalDate, Timetable.HomeStay>(), run(listOf(e("11-19", "3학년 귀가"), e("11-20", "귀가(3)"))))
    }

    @Test fun historyFillsLeaveBeforeFetchRange() {
        val stored = listOf(e("11-19", "1,2학년 귀가"), e("09-01", "귀가(1,2,3)"))
        // 11/22 에 받은 일정은 어제(11/21)부터 — 11/19 귀가는 기억에서.
        val fresh = listOf(e("11-21", "수강과목 수요조사(1,2학년)"), e("11-22", "귀교(1,2,3)"))
        val merged = HomeStaySchedule.mergeHistory(stored, fresh, d("11-22"))
        assertEquals(listOf(e("11-19", "1,2학년 귀가"), e("11-22", "귀교(1,2,3)")), merged)
        val map = HomeStaySchedule.compute(merged.mapNotNull(HomeStaySchedule::parse), 2)
        assertEquals(mapOf(d("11-19") to LEAVE, d("11-20") to AWAY, d("11-21") to AWAY, d("11-22") to RETURN), map)
    }

    /**
     * 포털 학사일정이 비어도 학사 달력(학교 배부 일정 하드코딩)으로 12/4 귀가 ~ 12/6 귀교가 잡힙니다 — 12/5 는 하루 종일 귀가 중.
     * (2026-12-05 제보: 아이폰·아이패드에서 이 귀가가 안 잡힘.) 포털에 같은 귀가·귀교가 있어도 결과는 같습니다(합집합).
     */
    @Test fun calendarCoversEmptyPortal() {
        val map = HomeStaySchedule.compute(HomeStaySchedule.withCalendar(emptyList()), 2)
        assertEquals(LEAVE, map[d("12-04")])
        assertEquals(AWAY, map[d("12-05")])
        assertEquals(RETURN, map[d("12-06")])
        val portal = listOf(e("12-04", "귀가(1,2)"), e("12-06", "귀교(1,2)")).mapNotNull(HomeStaySchedule::parse)
        val both = HomeStaySchedule.compute(HomeStaySchedule.withCalendar(portal), 2)
        assertEquals(map, both)
        // 3학년은 12/4~6 귀가가 아니고, 12/11 완전귀가는 짝 귀교가 없어 귀가일만.
        val third = HomeStaySchedule.compute(HomeStaySchedule.withCalendar(emptyList()), 3)
        assertNull(third[d("12-05")])
        assertEquals(LEAVE, third[d("12-11")])
        assertNull(third[d("12-12")])
        // 기말 뒤 겨울 귀가 12/18 ~ 12/27.
        assertEquals(AWAY, map[d("12-20")])
        assertEquals(RETURN, map[d("12-27")])
    }

    @Test fun historyDropsRowsTheSchoolRemoved() {
        // 범위 안의 날짜는 새로 받은 일정만 믿습니다 — 학교가 지운 12/04 귀가는 남지 않습니다.
        val stored = listOf(e("12-04", "귀가(1,2)"))
        val merged = HomeStaySchedule.mergeHistory(stored, listOf(e("11-30", "3학년 수능후/ 특강", "SG02020000")), d("12-01"))
        assertEquals(emptyList<HanaScheduleEntry>(), merged)
    }

    /** 관리자 보정(2026-12-05): 더하기는 새 귀가 기간을 만들고, 빼기는 학교 달력에 있던 귀가를 내 학년에서만 지웁니다. */
    @Test fun remoteFixes() {
        val fixes = HomeStayRemote.parse(org.json.JSONObject("""
            {"id":"x","items":[
              {"date":"2026-12-11","kind":"leave","grades":[1,2]},
              {"date":"2026-12-13","kind":"return","grades":[1,2]},
              {"date":"2026-12-04","kind":"leave","grades":[2],"remove":true},
              {"date":"bad","kind":"leave","grades":[]},
              {"date":"2026-12-20","kind":"stay","grades":[]}
            ]}
        """.trimIndent()))
        assertEquals(3, fixes.size)
        val marks = HomeStaySchedule.withFixes(HomeStaySchedule.withCalendar(emptyList()), fixes)
        val two = HomeStaySchedule.compute(marks, 2, fixes.filter { it.remove })
        // 더한 12/11 귀가 ~ 12/13 귀교.
        assertEquals(LEAVE, two[d("12-11")])
        assertEquals(AWAY, two[d("12-12")])
        assertEquals(RETURN, two[d("12-13")])
        // 2학년만 뺀 12/4 귀가 — 짝이 없어진 12/6 귀교만 남고 12/5 는 귀가 기간이 아님.
        assertNull(two[d("12-04")])
        assertNull(two[d("12-05")])
        assertEquals(RETURN, two[d("12-06")])
        // 1학년은 빼지 않았으니 그대로.
        val one = HomeStaySchedule.compute(marks, 1, fixes.filter { it.remove })
        assertEquals(AWAY, one[d("12-05")])
    }
}
