import Foundation

/// 기수 ↔ 학년 — 하나고는 입학 연도로 기수를 붙입니다(2026학년도: 15기 3학년, 16기 2학년, 17기 1학년).
/// 학년도는 3월 1일에 바뀌므로 1·2월은 앞 해의 학년도(2027년 1월 = 2026학년도). 안드로이드 Cohort.kt 와 같음(2026-12-19).
/// 학년을 저장하면 3월에 손으로 바꿔야 해서(방학 중 '내년 학년'이 섞이는 과도기), 기수를 저장하고 학년은 날짜마다 계산합니다.
enum Cohort {
    static func schoolYear(_ date: LocalDate) -> Int { date.month < 3 ? date.year - 1 : date.year }

    /// 그날의 학년 — 범위를 벗어나면(졸업·입학 전) 그대로.
    static func gradeOn(_ cohort: Int, _ date: LocalDate) -> Int { schoolYear(date) - 2008 - cohort }

    /// 그날 [grade] 학년인 기수.
    static func of(grade: Int, on date: LocalDate) -> Int { schoolYear(date) - 2008 - grade }

    /// 그날 재학 중인 기수 — 3학년부터(작은 수부터).
    static func enrolled(_ date: LocalDate) -> [Int] { [3, 2, 1].map { of(grade: $0, on: date) } }

    /// 1~3 으로 묶은 학년 — 학년별 표(시험·귀가)를 고를 때.
    static func clampedGrade(_ cohort: Int, _ date: LocalDate) -> Int { min(3, max(1, gradeOn(cohort, date))) }
}

/// 내 기수 — 학년은 날짜마다 `gradeOn`.
struct StudentCohort: Hashable, Codable {
    let number: Int
    func gradeOn(_ date: LocalDate) -> Int { Cohort.clampedGrade(number, date) }
    var label: String { "\(number)기" }
    static func ofGrade(_ grade: Int, on date: LocalDate) -> StudentCohort { StudentCohort(number: Cohort.of(grade: grade, on: date)) }
}
