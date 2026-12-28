package com.skh.hihanaevo

import java.time.LocalDate
import java.time.LocalTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 기말고사 뒤 단축 수업(학교 일정 운영표)과 방학(잔류 일과 · 직접 넣은 방학 일정) — 날짜별 일과와 그 블록.
 * 과목 이름은 지어낸 값(요일 + 교시)입니다.
 */
class WinterPlanTest {

    private fun d(month: Int, day: Int) = LocalDate.of(if (month == 12) 2026 else 2027, month, day)

    /** 요일마다 1~7교시, 과목 이름은 "화3" 처럼 요일과 교시. */
    @Before fun installWeek() {
        val names = listOf("월", "화", "수", "목", "금")
        Timetable.installFetched(
            TimetableWeek((1..5).associateWith { wd -> (1..7).associateWith { p -> Lesson("${names[wd - 1]}$p", "R$p") } }),
        )
    }

    @After fun reset() {
        Timetable.installCustomDays(emptyMap())
        Timetable.installHomeStay(emptyMap())
        Timetable.installFetched(null)
    }

    /** 2026학년도 기수 — 17기 1학년, 16기 2학년, 15기 3학년. */
    private fun install(cohort: Int, stay: WinterStay?, classes: List<VacationClass> = emptyList(), weekendHome: Boolean = false) {
        Timetable.installCustomDays(
            WinterPlan.days(StudentCohort(cohort), stay, classes, d(12, 20), WinterPlan.vacationEnd, weekendHome) { it.dayOfWeek.value >= 6 },
        )
    }

    private fun at(date: LocalDate, h: Int, m: Int) = Timetable.blockAt(date, date.atTime(h, m)) { null }

    private val tongsa = VacationClass(
        "t1", "이정환 통합과학 정규", "302호", LocalTime.of(8, 20), LocalTime.of(10, 10), setOf(1), d(1, 12), d(2, 26),
    )

    @Test fun shortTermLessonsAreThirtyMinutes() {
        install(16, null)
        val b = at(d(12, 29), 8, 30)
        assertEquals("화1", (b.kind as BlockKind.LessonKind).lesson.subject)
        assertEquals(LocalTime.of(8, 20), b.start.toLocalTime())
        assertEquals(LocalTime.of(8, 50), b.end.toLocalTime())
        assertEquals(1, b.periodNumber)
        // 7교시는 점심 뒤 13:10.
        assertEquals("화7", (at(d(12, 29), 13, 20).kind as BlockKind.LessonKind).lesson.subject)
        assertEquals("점심시간", at(d(12, 29), 12, 30).statusLabel)
        // 오후 행사 — 교시 대신 이름.
        val event = at(d(12, 29), 14, 30)
        assertEquals("8–9교시 학급특색활동 (자율자치연계)", event.headline)
        assertNull(event.periodNumber)
        // 면학1 은 평소 1타임 자리.
        assertTrue(at(d(12, 29), 19, 30).kind is BlockKind.StudyKind)
    }

    /** 1/5(화)는 금요일 시간표(포털 공지 4177). */
    @Test fun januaryFifthUsesFriday() {
        install(17, null)
        assertEquals("금3", (at(d(1, 5), 9, 45).kind as BlockKind.LessonKind).lesson.subject)
    }

    /** 같은 날도 기수마다 다릅니다 — 12/28 10·11교시: 17기(1학년) 자습, 16기(2학년) 지역연계 발표회. */
    @Test fun cohortsDiffer() {
        install(17, null)
        assertTrue(at(d(12, 28), 16, 30).kind is BlockKind.StudyKind)
        install(16, null)
        assertEquals("지역연계 발표회", at(d(12, 28), 16, 30).title)
        // 15기(3학년)는 표에 없어 평소 일과(1교시가 08:20 30분짜리가 아님).
        install(15, null)
        assertNull(Timetable.customDay(d(12, 29)))
    }

    /** 귀가하는 날은 일과 뒤가 빕니다. 방학식 날은 10:10 까지. */
    @Test fun leaveDaysEndEarly() {
        install(16, null)
        assertEquals("담임시간", at(d(12, 31), 15, 55).headline)
        assertTrue(at(d(12, 31), 16, 30).isBlank)
        assertEquals("2–3교시 방학식 (아트센터)", at(d(1, 11), 9, 30).headline)
        assertTrue(at(d(1, 11), 11, 0).isBlank)
    }

    /** 잔류하지 않으면 방학엔 직접 넣은 일정만 — 없는 날은 하루가 빕니다. */
    @Test fun vacationShowsOnlyMyClasses() {
        install(16, WinterStay.NONE, listOf(tongsa))
        val monday = d(1, 18)
        val b = at(monday, 9, 0)
        assertEquals("방학 일정 이정환 통합과학 정규", b.headline)
        assertEquals("302호", b.room)
        assertTrue(at(monday, 7, 0).isBlank)
        assertTrue(at(monday, 11, 0).isBlank)
        assertTrue(at(d(1, 19), 9, 0).isBlank)
        // 평일인데도 2학기 시간표가 나오지 않습니다.
        assertTrue(at(d(1, 20), 9, 0).isBlank)
    }

    /**
     * 1기만 잔류 — 운영 계획 평일 일과(내 일정이 겹치는 방과후 칸을 대신), 주말은 주말 일과, 1/17 입소식, 1/29 저녁 전 퇴소,
     * 2기 기간은 내 일정만. 간식은 없습니다.
     */
    @Test fun stayFirstTerm() {
        install(16, WinterStay.FIRST, listOf(tongsa))
        assertEquals("입소식", at(d(1, 17), 21, 10).title)
        assertEquals("시청각실", at(d(1, 17), 21, 10).room)
        assertEquals("방학 일정 이정환 통합과학 정규", at(d(1, 18), 9, 0).headline)
        assertEquals("3교시 자습", at(d(1, 18), 10, 30).statusLabel)
        assertEquals("1교시 자습", at(d(1, 19), 8, 30).statusLabel)
        assertEquals("아침 식사", at(d(1, 19), 7, 30).statusLabel)
        assertEquals("점심 식사", at(d(1, 19), 13, 0).statusLabel)
        assertEquals("방학 3타임 자습", at(d(1, 19), 17, 30).statusLabel)
        assertEquals("방학 4타임 자습", at(d(1, 19), 19, 30).statusLabel)
        assertEquals("휴식 시간", at(d(1, 19), 21, 10).statusLabel)
        assertEquals("방학 5타임 자습", at(d(1, 19), 22, 0).statusLabel)
        // 주말 일과 — 오전 자유 시간, 13:30 부터 2타임.
        assertEquals("자유 시간 (방학 1타임)", at(d(1, 23), 10, 0).statusLabel)
        assertEquals("방학 2타임 자습", at(d(1, 23), 14, 0).statusLabel)
        // 퇴소일 — 조식·중식만, 저녁부터 비움.
        assertEquals("7교시 자습", at(d(1, 29), 16, 30).statusLabel)
        assertTrue(at(d(1, 29), 19, 30).isBlank)
        assertTrue(at(d(1, 30), 9, 0).isBlank)
        assertEquals("방학 일정 이정환 통합과학 정규", at(d(2, 1), 9, 0).headline)
        assertTrue(at(d(2, 2), 9, 0).isBlank)
    }

    /** 2기 — 1/31 입소, 2/5 설 연휴 귀가(저녁 전), 2/6~2/8 집, 2/9 밤 귀교, 2/16 퇴소. */
    @Test fun staySecondTermAroundLunarNewYear() {
        install(16, WinterStay.SECOND)
        assertNull(Timetable.customDay(d(1, 18))?.items?.firstOrNull())
        assertEquals("입소식", at(d(1, 31), 21, 10).title)
        assertEquals("1교시 자습", at(d(2, 1), 8, 30).statusLabel)
        assertTrue(at(d(2, 5), 19, 30).isBlank)
        assertTrue(at(d(2, 8), 14, 0).isBlank)
        assertEquals("귀교", at(d(2, 9), 19, 30).title)
        assertEquals("방학 5타임 자습", at(d(2, 9), 22, 0).statusLabel)
        assertEquals("1교시 자습", at(d(2, 10), 8, 30).statusLabel)
        assertEquals("방학 2타임 자습", at(d(2, 14), 14, 0).statusLabel)
        assertTrue(at(d(2, 16), 19, 30).isBlank)
        assertTrue(at(d(2, 17), 9, 0).isBlank)
    }

    /** 주말마다 귀가 — 금 석식 뒤 귀가, 토 비움, 일 19~21시 귀교 뒤 5타임. */
    @Test fun weekendHome() {
        install(16, WinterStay.BOTH, weekendHome = true)
        assertEquals("저녁 식사", at(d(1, 22), 18, 0).statusLabel)
        assertEquals("주말 귀가", at(d(1, 22), 19, 0).title)
        assertTrue(at(d(1, 22), 21, 0).isBlank)
        assertTrue(at(d(1, 23), 14, 0).isBlank)
        assertEquals("귀교", at(d(1, 24), 19, 30).title)
        assertEquals("방학 5타임 자습", at(d(1, 24), 22, 0).statusLabel)
    }

    /** 귀가 기간(학사일정의 귀가~귀교)이어도 방학 일정이 있는 날은 그 일정을 보여 줍니다. */
    @Test fun homeStayKeepsVacationClasses() {
        install(16, WinterStay.NONE, listOf(tongsa))
        Timetable.installHomeStay(mapOf(d(1, 18) to Timetable.HomeStay.AWAY, d(1, 19) to Timetable.HomeStay.AWAY))
        assertEquals("방학 일정 이정환 통합과학 정규", at(d(1, 18), 9, 0).headline)
        assertTrue(at(d(1, 19), 9, 0).isBlank)
    }

    @Test fun repeatText() {
        assertEquals("매주 월", tongsa.repeatText)
        assertEquals("매주 월·수·금", tongsa.copy(weekdays = setOf(5, 1, 3)).repeatText)
        assertEquals("평일 매일", tongsa.copy(weekdays = (1..5).toSet()).repeatText)
    }

    @Test fun jsonRoundTrip() {
        assertEquals(tongsa, VacationClass.fromJson("t1", tongsa.toJson()))
        assertEquals(tongsa.copy(place = null), VacationClass.fromJson("t1", tongsa.copy(place = null).toJson()))
    }

    /** 길찾기를 켠 방학 일정만 지도 장소가 있고, 첫 일정 전에도 오늘 찾아갈 곳으로 나옵니다. */
    @Test fun mapPlaceOnlyWhenTurnedOn() {
        val academy = tongsa.copy(id = "a1", title = "수학", place = "대치 시대인재", start = LocalTime.of(13, 0), end = LocalTime.of(15, 0), map = true)
        install(16, WinterStay.NONE, listOf(tongsa, academy))
        val monday = d(1, 18)
        assertNull(at(monday, 9, 0).mapPlace)
        assertEquals("대치 시대인재", at(monday, 14, 0).mapPlace)
        assertEquals("수학", Timetable.nextMapBlock(monday.atTime(7, 0))?.title)
        assertEquals("수학", Timetable.nextMapBlock(monday.atTime(14, 0))?.title)
        assertNull(Timetable.nextMapBlock(monday.atTime(15, 0)))
        assertNull(Timetable.nextMapBlock(d(1, 19).atTime(7, 0)))
    }

    @Test fun naverMapUrlsAreEncoded() {
        assertEquals("nmap://search?query=A%26B%20%ED%95%99%EC%9B%90&appname=com.yhjang.timetable", NaverMap.appUrl(" A&B 학원 ", "com.yhjang.timetable"))
        assertEquals("https://map.naver.com/p/search/A%26B%20%ED%95%99%EC%9B%90", NaverMap.webUrl("A&B 학원"))
    }
}
