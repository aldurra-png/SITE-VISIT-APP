package com.example

import com.example.ai.AiWritingGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiWritingGuardTest {

    @Test
    fun `normalize Arabic-Indic digits to Latin`() {
        assertEquals("220 cm vs 200 cm", AiWritingGuard.normalizeDigits("٢٢٠ cm vs ٢٠٠ cm"))
        assertEquals(setOf("220", "200"), AiWritingGuard.extractNumbers("الفتحة ٢٢٠ سم مش ٢٠٠ سم"))
    }

    @Test
    fun `example 1 - hollow plaster beside majlis door preserves source grounding`() {
        val source = "فيه تطبيل في البلاستر جنب باب المجلس والمقاول يصلحه قبل الدهان."
        val rewrite = "Hollow plaster observed adjacent to the Majlis door; contractor to rectify prior to painting."
        val flags = AiWritingGuard.checkReviewFlags(source, rewrite)
        assertTrue("No numbers should be flagged", flags.none { it.startsWith("MISSING_NUMBER") || it.startsWith("NEW_NUMBER_CHECK") })
        assertTrue(AiWritingGuard.isExcerptGrounded(source, "تطبيل في البلاستر جنب باب المجلس"))
        assertFalse(AiWritingGuard.isExcerptGrounded(source, "rebar corrosion detected"))
    }

    @Test
    fun `example 2 - unapproved Thursday proposal flags approval verification`() {
        val source = "المقاول اقترح يخلص يوم الخميس بس لسه ما وافقش الاستشاري."
        val rewrite = "Contractor proposed completion on Thursday; proposal remains pending consultant approval."
        val flags = AiWritingGuard.checkReviewFlags(source, rewrite, listOf("PENDING_PROPOSAL_NO_BINDING_DATE"))
        assertTrue(flags.contains("VERIFY_APPROVAL_STATE"))
        assertTrue(flags.contains("PENDING_PROPOSAL_NO_BINDING_DATE"))
        val arLabels = AiWritingGuard.formatFlagsForDisplay(flags, isArabic = true)
        assertTrue(arLabels.any { it.contains("مقترح غير معتمد") })
    }

    @Test
    fun `example 3 - 220 cm vs 200 cm and unapproved shop drawings caught`() {
        val source = "الفتحة ٢٢٠ سم مش ٢٠٠ سم، ولسه ما اعتمدناش الشوب دروينج."
        val badRewrite = "Opening width measured as 200 cm; shop drawings pending."
        val flags = AiWritingGuard.checkReviewFlags(source, badRewrite)
        assertTrue("Missing 220 must be flagged", flags.any { it == "MISSING_NUMBER:220" })
        assertTrue("Ambiguous shop drawing term must be flagged", flags.any { it.startsWith("AMBIGUOUS_TERM:") })
        assertTrue("Pending approval wording must be flagged", flags.contains("VERIFY_APPROVAL_STATE"))
    }

    @Test
    fun `invented new number in AI rewrite is flagged`() {
        val source = "Waterproofing test pending on roof terrace."
        val rewrite = "Waterproofing ponding test pending for 48 hours on roof terrace."
        val flags = AiWritingGuard.checkReviewFlags(source, rewrite)
        assertTrue("Invented number 48 must be flagged", flags.contains("NEW_NUMBER_CHECK:48"))
    }
}
