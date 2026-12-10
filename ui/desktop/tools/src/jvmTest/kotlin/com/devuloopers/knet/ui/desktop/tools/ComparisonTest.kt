package com.devuloopers.knet.ui.desktop.tools

import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.test.*

class ComparisonTest {
    @Test
    fun `replacement spans and inserted blank lines retain their own line numbers`() {
        val diff = compareText("start\nabc-xyz\nend", "start\nadc-xqz\n\nend")
        assertEquals(ChangeCounts(1, 1, 0), diff.counts)
        val replacement = diff.rows[1]
        assertEquals(listOf(1..1, 5..5), replacement.original?.changedSpans)
        assertEquals(listOf(1..1, 5..5), replacement.modified?.changedSpans)
        assertNull(diff.rows[2].original)
        assertEquals(ComparedLine(3, ""), diff.rows[2].modified)
        assertEquals(3, diff.rows[3].original?.number)
        assertEquals(4, diff.rows[3].modified?.number)
    }

    @Test
    fun `removals normalize line endings and preserve final blank lines`() {
        val diff = compareText("first\r\nremove\r\nlast\r\n", "first\nlast\n")
        assertEquals(ChangeCounts(0, 0, 1), diff.counts)
        assertEquals(ComparedLine(2, "remove"), diff.rows.single { it.change == Change.Removed }.original)
        assertEquals(ComparedLine(4, ""), diff.rows.last().original)
        assertEquals(ComparedLine(3, ""), diff.rows.last().modified)
        assertTrue(compareText("", "").rows.isEmpty())
        assertEquals(Change.Added, compareText("", "one").rows.single().change)
    }

    @Test
    fun `character ranges cover a whole supplementary Unicode character`() {
        val diff = compareText("A\uD834\uDD1EB", "A\uD834\uDD22B")
        assertEquals(listOf(1..2), diff.rows.single().original?.changedSpans)
        assertEquals(listOf(1..2), diff.rows.single().modified?.changedSpans)
    }

    @Test
    fun `bounds a large edit without dropping lines from either document`() {
        val left = listOf("start") + List(550) { "a$it" } + "end"
        val right = listOf("start") + List(560) { "b$it" } + "end"
        val diff = compareText(left.joinToString("\n"), right.joinToString("\n"))
        assertTrue(diff.bounded)
        assertEquals(ChangeCounts(550, 10, 0), diff.counts)
        assertEquals(left, diff.rows.mapNotNull { it.original?.text })
        assertEquals(right, diff.rows.mapNotNull { it.modified?.text })
        assertEquals(Change.Same, diff.rows.last().change)
    }

    @Test
    fun `alignment preserves both inputs and a longest common sequence across duplicate lines`() {
        val random = Random(17)
        repeat(160) {
            val left = List(random.nextInt(1, 16)) { random.nextInt(4).toString() }
            val right = List(random.nextInt(1, 16)) { random.nextInt(4).toString() }
            val diff = compareText(left.joinToString("\n"), right.joinToString("\n"))
            assertEquals(left, diff.rows.mapNotNull { it.original?.text })
            assertEquals(right, diff.rows.mapNotNull { it.modified?.text })
            assertEquals(longestCommonSubsequence(left, right), diff.rows.count { it.change == Change.Same })
        }
    }

    @Test
    fun `JWT compares members by name and tracks signature bytes separately`() {
        val left = token("""{"scope":"read","exp":1700000000,"other":{"z":0,"a":1},"removed":null}""")
        val right = token("""{"other":{"a":1,"z":0},"exp":1700001800,"scope":"read write","added":null}""", "changed")
        val diff = assertNotNull(compareJwt("Bearer $left", right))
        assertEquals(ChangeCounts(2, 1, 1), diff.counts)
        assertEquals(Change.Same, diff.payload.single { it.name == "other" }.change)
        val expires = diff.payload.single { it.name == "exp" }
        assertEquals(1_700_000_000L, expires.original?.date?.epochSeconds)
        assertEquals(1_700_001_800L, expires.modified?.date?.epochSeconds)
        assertEquals(Change.Removed, diff.payload.single { it.name == "removed" }.change)
        assertTrue(diff.signaturesDiffer)
        assertFalse(assertNotNull(compareJwt(left, " bearer $left ")).signaturesDiffer)
        assertNull(compareJwt(left, "ordinary.text.value"))
    }

    private fun longestCommonSubsequence(left: List<String>, right: List<String>): Int {
        val lengths = Array(left.size + 1) { IntArray(right.size + 1) }
        for (x in left.indices) for (y in right.indices) {
            lengths[x + 1][y + 1] = if (left[x] == right[y]) lengths[x][y] + 1 else
                maxOf(lengths[x][y + 1], lengths[x + 1][y])
        }
        return lengths.last().last()
    }
}

internal fun token(claims: String, signature: String = "fixture"): String {
    val encoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
    return listOf("""{"alg":"HS256"}""", claims, signature).joinToString(".") { encoder.encode(it.encodeToByteArray()) }
}
