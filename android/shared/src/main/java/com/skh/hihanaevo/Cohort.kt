package com.skh.hihanaevo

import java.time.LocalDate

/**
 * 기수 — 하나고는 입학 해마다 기수를 붙입니다(2026학년도: 15기 3학년, 16기 2학년, 17기 1학년). 학년은 3월 1일(학년도 시작)마다
 * 하나씩 오르지만 기수는 그대로라, 앱은 기수를 저장하고 학년은 날짜마다 계산합니다(2026-12-19 사용자 요청 — 학년이 바뀌는 과도기).
 * 요약 서버(summary-worker schoolInfo)와 같은 식: 1학년 기수 = 학년도 − 2009.
 */
object Cohort {
    /** 학년도 — 3월에 시작합니다(2027-02-28 은 2026학년도). */
    fun schoolYear(date: LocalDate): Int = if (date.monthValue < 3) date.year - 1 else date.year

    /** [cohort] 기가 [date] 에 몇 학년인지 — 1~3 밖(입학 전·졸업 뒤)이면 그 값 그대로. */
    fun gradeOn(cohort: Int, date: LocalDate): Int = schoolYear(date) - 2008 - cohort

    /** [date] 에 [grade] 학년인 기수. */
    fun of(grade: Int, date: LocalDate): Int = schoolYear(date) - 2008 - grade

    /** [date] 의 재학 기수 — 3학년부터(15기, 16기, 17기). */
    fun enrolled(date: LocalDate): List<Int> = (3 downTo 1).map { of(it, date) }

    /** 학년 1~3 으로 — 화면·학년별 필터가 쓰는 값. 졸업한 기수는 3, 입학 전 기수는 1. */
    fun clampedGrade(cohort: Int, date: LocalDate): Int = gradeOn(cohort, date).coerceIn(1, 3)
}

/** 내 기수 — 정수 학년과 섞이지 않게 따로 둔 타입. 날마다 다른 일정(학사일정·귀가·게시글 일정)은 [gradeOn] 으로 그날의 학년을 씁니다. */
@JvmInline
value class StudentCohort(val number: Int) {
    /** [date] 의 학년(1~3 으로 맞춤). */
    fun gradeOn(date: LocalDate): Int = Cohort.clampedGrade(number, date)

    /** "16기". */
    val label: String get() = "${number}기"

    companion object {
        /** 그날 [grade] 학년인 기수 — 테스트·예전 값 옮기기. */
        fun ofGrade(grade: Int, date: LocalDate) = StudentCohort(Cohort.of(grade, date))
    }
}
