package com.skh.hihanaevo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 개발자 탭의 시험 데모 (2026-12-05 요청) — 실제 시험 기간을 기다리지 않고 홈 시험 카드·시험 날 일과(타임라인·위젯·Now Bar)를
 * 오늘 날짜 기준으로 지어낸 시험 날로 보여 줍니다. 켜 둔 동안 [ExamSchedule.refresh] 가 받은 시험 대신 이것을 설치합니다.
 *
 * - 기억은 메모리에만 — 앱 프로세스가 끝나면 저절로 꺼집니다(실수로 켜 둔 채 시험 기간을 맞지 않게).
 * - [clock] 은 앱 화면의 '지금'(홈 시험 카드·'지금' 카드·타임라인)을 바꿉니다(아침·시험 중·끝난 뒤 모양 확인용).
 *   위젯·Now Bar 는 실제 시각 그대로.
 * - 과목·고사실은 지어낸 값입니다(공개 저장소로 나가는 코드라 실제 학생 것을 쓰지 않음).
 */
object ExamDemo {
    enum class Scenario(val title: String, val subtitle: String) {
        TOMORROW("내일부터 시험", "오늘이 시험 전날 — 18시부터 '내일 시험' 카드. 펼치면 남은 시험 날"),
        FIRST_DAY("오늘 시험 첫날", "고사장 받음 · 오늘 1·3교시, 내일 2교시, 모레는 내 시험 없음, 글피 1·2교시"),
        NOTICE_PENDING("고사장 공지 전", "개별 공지를 아직 못 받은 시험 기간 — 교시 시각과 입실 시각만"),
        LAST_DAY("오늘 마지막 시험", "오늘 2·4교시뿐 — 4교시가 끝나면 '기말고사가 종료되었습니다. 수고하셨습니다.'"),
    }

    /** 켜진 장면 — null 이면 꺼짐(실제 시험). */
    var scenario by mutableStateOf<Scenario?>(null)
        private set

    /** 홈 시험 카드가 쓸 시각 — null 이면 실제 시각. */
    var clock by mutableStateOf<LocalTime?>(null)
        private set

    /** 수고 인사에 쓰는 시험 이름 — 데모 날짜는 학사 달력 시험 기간 밖일 수 있어서. */
    const val TERM_NAME = "기말고사"

    fun set(scenario: Scenario?, clock: LocalTime?) {
        this.scenario = scenario
        this.clock = if (scenario == null) null else clock
    }

    /** 카드에 넘길 '지금' — 데모 시각이 있으면 오늘 날짜에 그 시각. */
    fun now(real: LocalDateTime): LocalDateTime = clock?.takeIf { scenario != null }?.let { real.with(it) } ?: real

    /** 켜져 있으면 설치할 시험 날(오늘 기준), 꺼져 있으면 null. */
    fun days(today: LocalDate): Map<LocalDate, Timetable.ExamDay>? {
        val s = scenario ?: return null
        val subjects = listOf("국어", "수학", "영어", "통합사회", "통합과학", "한국사", "정보")
        var n = 0
        fun known(vararg periods: Int) = Timetable.ExamDay(
            periods.associateWith { Timetable.ExamSitting(subjects[n++ % subjects.size], "A10${1 + n % 4}") },
            true,
            null,
        )
        val pending = Timetable.ExamDay(emptyMap(), false, null)
        val none = Timetable.ExamDay(emptyMap(), true, null)
        fun at(offset: Long) = today.plusDays(offset)
        return when (s) {
            Scenario.TOMORROW -> mapOf(at(1) to known(1, 2), at(2) to known(1, 3), at(3) to known(2))
            Scenario.FIRST_DAY -> mapOf(at(0) to known(1, 3), at(1) to known(2), at(2) to none, at(3) to known(1, 2))
            Scenario.NOTICE_PENDING -> mapOf(at(0) to pending, at(1) to pending, at(2) to pending)
            Scenario.LAST_DAY -> mapOf(at(0) to known(2, 4))
        }
    }
}
