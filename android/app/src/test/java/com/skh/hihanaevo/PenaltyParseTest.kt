package com.skh.hihanaevo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 상벌점 응답 → 학년별 누계. 포털 화면(2026-11-30)과 같은 숫자가 나오는지 — 행 모양은 실제 응답과 같고 값은 지어낸 것. */
class PenaltyParseTest {
    private fun row(year: String, grade: Int, date: String, mp: String, code: String?, point: Int, carry: String? = "N", item: String = "항목") =
        JSONObject().apply {
            put("pm_year", year); put("pm_grade", grade); put("pst_dt", date); put("pht_mp", mp)
            put("ph_cd", code ?: JSONObject.NULL); put("pht_point", point); put("pht_fw_gubun", carry ?: JSONObject.NULL)
            put("ph_cd_name", item); put("pht_cont", "내용"); put("inputdate", "$date 10:00:00.0")
        }

    private fun response(view: String, vararg rows: JSONObject) = JSONObject().apply {
        put("result", "success"); put("pst_view_gubun", view)
        put("paging", JSONObject().put("result", org.json.JSONArray(rows.toList())))
    }

    @Test fun schoolAllYearsGroupsByGradeAndCarries() {
        val json = response(
            "A",
            row("2026", 2, "2026-07-03", "M", "PT00000400", 1),
            row("2026", 2, "2026-03-03", "A", "PT01010200", 2),
            row("2026", 2, "2026-03-01", "M", "CARRY", 3, carry = "Y"),
            row("2025", 1, "2025-05-27", "M", "PT00000500", 2, carry = null),
            row("2025", 1, "2025-04-21", "M", "PT00000400", 1, carry = null),
        )
        val record = PenaltyApi.parse(json)
        assertEquals(listOf("2학년 · 2026학년도", "1학년 · 2025학년도"), record.sections.map { it.title })
        val now = record.current!!
        assertEquals(-2, now.net)          // 이월 벌 3 + 상 2 − 벌 1
        assertEquals("벌 2", penaltyNetLabel(now.net))
        assertEquals(2, now.merit)
        assertEquals(1, now.demerit)
        assertEquals(-3, now.carry)
        // 최근 것부터, 행마다 그때까지의 누계.
        assertEquals(listOf(-2, -1, -3), now.rows.map { it.second })
        assertEquals(-3, record.sections[1].net)
    }

    @Test fun livingCurrentYearOnlyAndGuidanceAdds() {
        val json = response(
            "C",
            row("2026", 2, "2026-10-19", "A", "SPT00000600", 1),
            row("2026", 2, "2026-07-13", "M", "SPT00201000", 1),
            row("2026", 2, "2026-08-01", "G", "SPT03000100", 1),
            row("2025", 1, "2025-09-01", "M", "SPT00201000", 5),
        )
        val record = PenaltyApi.parse(json)
        assertEquals(1, record.sections.size)
        assertEquals(1, record.current!!.net) // +1 −1 +1(지도 차감)
        assertEquals(1, record.current!!.guidance)
        assertTrue(record.current!!.rows.none { it.first.year == "2025" })
    }
}
