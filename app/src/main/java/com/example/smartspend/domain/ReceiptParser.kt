package com.example.smartspend.domain

import java.text.Normalizer

data class ScannedReceiptResult(
    val amount: Double?,
    val suggestedCategoryName: String?,
    val note: String
)

/** Một đoạn chữ OCR kèm vị trí, dùng để ghép lại các cột nằm trên cùng một hàng. */
data class TextFragment(val text: String, val left: Int, val top: Int, val bottom: Int)

/** Phân tích nội dung hóa đơn bằng quy tắc từ khóa, không phụ thuộc Android hay ML Kit. */
object ReceiptParser {

    private const val MIN_AMOUNT = 1_000.0
    private const val MAX_AMOUNT = 100_000_000.0

    /** Từ khóa của dòng tổng tiền, xếp theo độ tin cậy giảm dần. */
    private val totalKeywords = listOf(
        listOf("tong thanh toan", "tong cong", "can tra", "phai tra", "phai thanh toan", "grand total"),
        listOf("thanh tien", "thanh toan", "tong tien", "total"),
        listOf("tong")
    )

    /** Dòng có chứa số tiền nhưng không phải tổng hóa đơn: tiền khách đưa, tiền thối, thuế... */
    private val excludedKeywords = listOf(
        "tien mat", "khach dua", "khach tra", "tien thua", "tien thoi", "tra lai", "cash", "change",
        "vat", "thue", "giam gia", "chiet khau", "discount", "sub total", "subtotal", "tam tinh",
        "tong so luong", "tong sl"
    )

    private val noisePattern = Regex("""\b(mst|ma so thue|tel|hotline|sdt|dien thoai|so hd|stk)\b""")

    private val categoryKeywords = listOf(
        "Y tế & Sức khỏe" to listOf("nha thuoc", "pharmacy", "pharmacity", "long chau", "benh vien", "phong kham", "thuoc tay"),
        "Đi lại / Xăng xe" to listOf("xang", "petrol", "petrolimex", "pvoil", "grab", "taxi", "gui xe", "xanh sm"),
        "Ăn uống" to listOf(
            "cafe", "ca phe", "coffee", "bun", "pho", "com", "quan an", "nha hang", "restaurant",
            "pizza", "tra sua", "food", "highlands", "kfc", "lau", "nuong", "banh mi"
        ),
        "Mua sắm" to listOf(
            "sieu thi", "mart", "vinmart", "winmart", "co.op", "coopmart", "bach hoa xanh", "circle k",
            "gs25", "shopping", "shopee", "lazada", "tiki", "aeon", "lotte"
        ),
        "Giải trí" to listOf("cgv", "cinema", "rap chieu", "karaoke", "bhd star"),
        "Hóa đơn & Tiện ích" to listOf("evn", "dien luc", "tien dien", "tien nuoc", "cap nuoc", "internet", "viettel", "vnpt", "fpt telecom")
    )

    // Số có dấu phân cách nghìn (45.000, 1,250,000) hoặc viết liền từ 4 chữ số trở lên
    private val numberPattern = Regex("""(?<![\d.,/:-])(?:\d{1,3}(?:[.,]\d{3})+|[1-9]\d{3,8})(?![\d/:-])""")

    /**
     * ML Kit đọc hóa đơn theo từng cột, nên "Tổng cộng" và "125.000" thường là hai khối rời nhau.
     * Hàm này ghép các đoạn có cùng độ cao về một dòng, từ trái sang phải.
     */
    fun mergeRows(fragments: List<TextFragment>): String {
        val rows = mutableListOf<MutableList<TextFragment>>()
        fragments.sortedBy { it.top + it.bottom }.forEach { fragment ->
            val center = (fragment.top + fragment.bottom) / 2
            val row = rows.lastOrNull()?.takeIf { current ->
                val anchor = current.first()
                center in anchor.top..anchor.bottom
            }
            if (row != null) row += fragment else rows += mutableListOf(fragment)
        }
        return rows.joinToString("\n") { row ->
            row.sortedBy { it.left }.joinToString(" ") { it.text }
        }
    }

    fun parse(text: String): ScannedReceiptResult {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val normalized = lines.map(::normalize)
        return ScannedReceiptResult(
            amount = findTotal(normalized),
            suggestedCategoryName = suggestCategory(normalized.joinToString("\n")),
            // Tên cửa hàng thường là dòng đầu tiên đủ dài và có chữ cái
            note = lines.firstOrNull { line -> line.count { it.isLetter() } >= 4 }?.take(80) ?: "Hóa đơn"
        )
    }

    private fun findTotal(lines: List<String>): Double? {
        totalKeywords.forEachIndexed { tier, keywords ->
            for (index in lines.indices.reversed()) {
                val line = lines[index]
                if (keywords.none { it in line }) continue
                // "Tổng cộng (đã gồm VAT)" vẫn là tổng tiền, nên nhóm chắc chắn nhất không cần lọc
                if (tier > 0 && isExcluded(line)) continue
                // Số tiền có thể bị tách xuống ngay dòng bên dưới
                val amount = amountsIn(line).lastOrNull()
                    ?: lines.getOrNull(index + 1)?.takeUnless(::isExcluded)?.let { amountsIn(it).lastOrNull() }
                if (amount != null) return amount
            }
        }
        return lines.filterNot { isExcluded(it) || noisePattern.containsMatchIn(it) }
            .flatMap(::amountsIn)
            .maxOrNull()
    }

    private fun suggestCategory(text: String): String? =
        categoryKeywords.firstOrNull { (_, words) ->
            // So khớp nguyên từ: "be" hay "com" không được khớp nhầm bên trong "beer", "combo"
            words.any { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(text) }
        }?.first

    private fun isExcluded(line: String) = excludedKeywords.any { it in line }

    private fun amountsIn(line: String): List<Double> = numberPattern.findAll(line)
        .mapNotNull { it.value.replace(".", "").replace(",", "").toDoubleOrNull() }
        .filter { it in MIN_AMOUNT..MAX_AMOUNT }
        .toList()

    /** Bỏ dấu tiếng Việt vì OCR chữ Latin hay đọc sót dấu. */
    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
            .replace('đ', 'd')
}
