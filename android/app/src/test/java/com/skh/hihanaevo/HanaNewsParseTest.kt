package com.skh.hihanaevo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** 하나뉴스 — 학교 홈페이지 표본(2026-12-03 받은 1쪽·마지막 76쪽·글 59845)을 그대로 읽어 봅니다. */
class HanaNewsParseTest {
    private fun sample(name: String): String =
        requireNotNull(javaClass.getResourceAsStream("/hananews/$name")) { "표본 $name 이 없습니다" }
            .bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test
    fun firstPageHasNineWithPhotos() {
        val page = HanaNewsParser.parseList(sample("list.html"), 1)
        assertEquals(9, page.items.size)
        val first = page.items.first()
        assertEquals(59845L, first.id)
        assertEquals("2026학년도 2학기 1인2기 발표회 개최", first.title)
        assertEquals(LocalDate.of(2026, 12, 1), first.date)
        assertEquals("https://www.hana.hs.kr/data//edit/img/imgfile_01533591244.JPG", first.image)
        assertTrue(first.excerpt!!.startsWith("2026학년도 2학기 1인2기 발표회"))
        // 요약 앞의 &nbsp; 는 풀어서 잘라 냅니다.
        assertTrue(page.items[2].excerpt!!.startsWith("2026학년도 하나고등학교 축제"))
        assertEquals(76, page.lastPage)
        assertFalse(page.isLast)
    }

    @Test
    fun lastPageHasNoPhotosAndEnds() {
        val page = HanaNewsParser.parseList(sample("list-page76.html"), 76)
        assertEquals(4, page.items.size)
        assertTrue(page.items.all { it.image == null })
        assertTrue(page.items.all { it.excerpt == null })
        assertEquals(5633L, page.items.first().id)
        // 제목 안의 겹친 공백은 한 칸으로.
        assertEquals("영국 명문 ‘이튼칼리지’ 교장 하나고 방문", page.items.first().title)
        assertEquals(LocalDate.of(2010, 4, 22), page.items.first().date)
        assertTrue(page.isLast)
    }

    @Test
    fun detailBecomesParagraphsAndPhotos() {
        val post = HanaNewsParser.parseDetail(sample("detail.html"), 59845)
        assertEquals("2026학년도 2학기 1인2기 발표회 개최", post.title)
        assertEquals(LocalDate.of(2026, 12, 1), post.date)
        assertEquals(706, post.views)

        val blocks = post.blocks
        val first = blocks.first()
        assertTrue(first is HanaNewsBlock.Paragraph)
        assertTrue((first as HanaNewsBlock.Paragraph).text.startsWith("2026학년도 2학기 1인2기 발표회 ‘겨울의 여백에"))
        // 문단 · 빈 줄 · 문단 · 빈 줄 · 문단 순서.
        assertTrue(blocks[1] is HanaNewsBlock.Gap)
        assertTrue(blocks[2] is HanaNewsBlock.Paragraph)
        assertTrue(blocks[3] is HanaNewsBlock.Gap)
        assertTrue(blocks[4] is HanaNewsBlock.Paragraph)

        val photos = blocks.filterIsInstance<HanaNewsBlock.Photo>()
        assertTrue("사진 ${photos.size}장", photos.size >= 10)
        assertTrue(photos.all { it.url.startsWith("https://www.hana.hs.kr/") })
        // 빈 줄은 이어 나오지 않고, 맨 끝에도 남지 않습니다(사진 뒤 <br> 은 빈 줄 아님).
        assertTrue(blocks.zipWithNext().none { (a, b) -> a is HanaNewsBlock.Gap && b is HanaNewsBlock.Gap })
        assertFalse(blocks.last() is HanaNewsBlock.Gap)
    }

    @Test
    fun consecutiveBlankParagraphsMerge() {
        val blocks = HanaNewsParser.blocks("<p>가</p><p><br></p><p>&nbsp;</p><p><br></p><p>나<br>다</p><p><br></p>")
        assertEquals(
            listOf(HanaNewsBlock.Paragraph("가"), HanaNewsBlock.Gap, HanaNewsBlock.Paragraph("나\n다")),
            blocks,
        )
    }

    @Test
    fun tableTextBecomesParagraphAndRelativeImageGetsHost() {
        val blocks = HanaNewsParser.blocks(
            "<table><tr><td>일시</td><td>12월 1일</td></tr></table><p><img src=\"/data/edit/a.jpg\"></p><p><img src=\"/assets/images/noImg.jpg\"></p>",
        )
        assertEquals(
            listOf(HanaNewsBlock.Paragraph("일시 12월 1일"), HanaNewsBlock.Photo("https://www.hana.hs.kr/data/edit/a.jpg")),
            blocks,
        )
    }

    @Test
    fun cacheRoundTrip() {
        val page = HanaNewsParser.parseList(sample("list.html"), 1)
        val back = HanaNewsParser.decodePage(HanaNewsParser.encodePage(page))
        assertNotNull(back)
        assertEquals(page, back)
        val last = HanaNewsParser.decodePage(HanaNewsParser.encodePage(HanaNewsParser.parseList(sample("list-page76.html"), 76)))!!
        assertNull(last.items.first().image)
        assertNull(last.items.first().excerpt)
        assertTrue(last.isLast)
    }
}
