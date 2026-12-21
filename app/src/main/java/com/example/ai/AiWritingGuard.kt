package com.example.ai

/**
 * Deterministic client-side guardrails validating AI output against the engineer's source text.
 * Never invents missing facts; flags number/unit mismatches and ambiguous construction terms.
 */
object AiWritingGuard {

    val AMBIGUOUS_TERMS = listOf(
        "db",
        "screed",
        "upstand",
        "parapet",
        "lintel",
        "shop drawing",
        "shop drawings",
        "شوب دروينج",
        "سكريد",
        "بارابيت",
        "وزرة"
    )

    private val NUMBER_PATTERN = Regex("[0-9٠-٩]+(?:[.,][0-9٠-٩]+)?")

    private val ARABIC_TO_LATIN_DIGITS = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9'
    )

    fun normalizeDigits(input: String): String =
        buildString(input.length) {
            input.forEach { ch -> append(ARABIC_TO_LATIN_DIGITS[ch] ?: ch) }
        }

    fun extractNumbers(text: String): Set<String> =
        NUMBER_PATTERN.findAll(normalizeDigits(text))
            .map { it.value.replace(',', '.') }
            .toSet()

    fun checkReviewFlags(
        sourceText: String,
        generatedText: String,
        existingFlags: List<String> = emptyList()
    ): List<String> {
        val flags = LinkedHashSet<String>()
        flags.addAll(existingFlags.filter { it.isNotBlank() })

        val srcNumbers = extractNumbers(sourceText)
        val genNumbers = extractNumbers(generatedText)

        val missingNumbers = srcNumbers - genNumbers
        if (missingNumbers.isNotEmpty()) {
            flags.add("MISSING_NUMBER:${missingNumbers.sorted().joinToString(",")}")
        }
        val extraNumbers = genNumbers - srcNumbers
        if (extraNumbers.isNotEmpty()) {
            flags.add("NEW_NUMBER_CHECK:${extraNumbers.sorted().joinToString(",")}")
        }

        val combinedLower = (normalizeDigits(sourceText) + " " + normalizeDigits(generatedText)).lowercase()
        AMBIGUOUS_TERMS.forEach { term ->
            val regex = Regex("(?<!\\p{L})${Regex.escape(term)}(?!\\p{L})")
            if (regex.containsMatchIn(combinedLower)) {
                flags.add("AMBIGUOUS_TERM:$term")
            }
        }

        // Flag pending proposals / non-approvals explicitly
        val uncertaintySignals = listOf("اقترح", "ما وافقش", "لسه", "proposed", "not yet approved", "pending", "maybe", "unclear", "[unclear]")
        if (uncertaintySignals.any { combinedLower.contains(it) }) {
            flags.add("VERIFY_APPROVAL_STATE")
        }

        return flags.toList()
    }

    /**
     * Ensures source text excerpt actually exists in (or closely matches) the corrected dictation.
     */
    fun isExcerptGrounded(sourceText: String, excerpt: String): Boolean {
        if (excerpt.isBlank()) return false
        val normSrc = normalizeDigits(sourceText).lowercase().replace(Regex("\\s+"), " ").trim()
        val normExc = normalizeDigits(excerpt).lowercase().replace(Regex("\\s+"), " ").trim()
        return normSrc.contains(normExc)
    }

    fun formatFlagsForDisplay(flags: List<String>, isArabic: Boolean): List<String> =
        flags.map { flag ->
            when {
                flag == "SAMPLE_DATA" -> if (isArabic) "بيانات تجريبية (Sample)" else "Sample data"
                flag == "PENDING_PROPOSAL_NO_BINDING_DATE" -> if (isArabic) "مقترح غير معتمد — بدون موعد إلزامي" else "Pending proposal — no binding due date"
                flag == "PENDING_APPROVAL" -> if (isArabic) "بانتظار الاعتماد" else "Pending approval"
                flag == "VERIFY_APPROVAL_STATE" -> if (isArabic) "تحقق من حالة الموافقة وعدم الالتزام بموعد غير مؤكد" else "Verify approval state & non-binding dates"
                flag.startsWith("MISSING_NUMBER:") -> {
                    val nums = flag.removePrefix("MISSING_NUMBER:")
                    if (isArabic) "أرقام من المصدر غير موجودة في الصياغة: $nums" else "Source numbers missing in rewrite: $nums"
                }
                flag.startsWith("NEW_NUMBER_CHECK:") -> {
                    val nums = flag.removePrefix("NEW_NUMBER_CHECK:")
                    if (isArabic) "تحقق من أرقام جديدة ظهرت في الصياغة: $nums" else "Check new numbers introduced: $nums"
                }
                flag.startsWith("AMBIGUOUS_TERM:") -> {
                    val term = flag.removePrefix("AMBIGUOUS_TERM:")
                    if (isArabic) "مصطلح يحتاج مراجعة المهندس: $term" else "Verify technical term: $term"
                }
                flag.startsWith("EXCERPT_UNVERIFIED") -> if (isArabic) "المقتطف لم يُطابق النص الأصلي حرفياً" else "Excerpt did not match source literally"
                else -> flag
            }
        }
}
