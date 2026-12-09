package com.example.smartspend.utils

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

data class ScannedReceiptResult(
    val amount: Double?,
    val suggestedCategoryName: String?,
    val note: String,
    val fullRawText: String
)

object ReceiptScanner {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun scanFromBitmap(bitmap: Bitmap): ScannedReceiptResult {
        val image = InputImage.fromBitmap(bitmap, 0)
        val visionText = recognizer.process(image).await()
        return parseReceiptText(visionText.text)
    }

    suspend fun scanFromUri(context: Context, uri: Uri): ScannedReceiptResult {
        val image = InputImage.fromFilePath(context, uri)
        val visionText = recognizer.process(image).await()
        return parseReceiptText(visionText.text)
    }

    private fun parseReceiptText(text: String): ScannedReceiptResult {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }

        var detectedAmount: Double? = null
        var suggestedCategory: String? = null
        var detectedNote = if (lines.isNotEmpty()) lines.first() else "Hóa đơn"

        // 1. Phân loại danh mục tự động dựa trên từ khóa hóa đơn
        val lowerText = text.lowercase()
        when {
            lowerText.contains("cafe") || lowerText.contains("cà phê") || lowerText.contains("coffee") ||
            lowerText.contains("bún") || lowerText.contains("phở") || lowerText.contains("cơm") ||
            lowerText.contains("quán") || lowerText.contains("nhà hàng") || lowerText.contains("restaurant") ||
            lowerText.contains("pizza") || lowerText.contains("trà sữa") || lowerText.contains("food") -> {
                suggestedCategory = "Ăn uống"
            }
            lowerText.contains("xăng") || lowerText.contains("petrol") || lowerText.contains("petrolimex") ||
            lowerText.contains("grab") || lowerText.contains("be") || lowerText.contains("taxi") ||
            lowerText.contains("gửi xe") -> {
                suggestedCategory = "Đi lại / Xăng xe"
            }
            lowerText.contains("siêu thị") || lowerText.contains("mart") || lowerText.contains("vinmart") ||
            lowerText.contains("winmart") || lowerText.contains("co.op") || lowerText.contains("bach hoa xanh") ||
            lowerText.contains("circle k") || lowerText.contains("shopping") || lowerText.contains("shopee") ||
            lowerText.contains("lazada") || lowerText.contains("tiki") -> {
                suggestedCategory = "Mua sắm"
            }
            lowerText.contains("điện") || lowerText.contains("nước") || lowerText.contains("internet") ||
            lowerText.contains("viettel") || lowerText.contains("vnpt") || lowerText.contains("fpt") ||
            lowerText.contains("hóa đơn") -> {
                suggestedCategory = "Hóa đơn & Tiện ích"
            }
            lowerText.contains("nhà thuốc") || lowerText.contains("pharmacy") || lowerText.contains("bệnh viện") ||
            lowerText.contains("khám bệnh") || lowerText.contains("thuốc") -> {
                suggestedCategory = "Y tế & Sức khỏe"
            }
        }

        // 2. Tìm số tiền: Ưu tiên dòng chứa "Tổng cộng", "Thanh toán", "Total", "Cần trả"
        val totalKeywords = listOf("tổng cộng", "tong cong", "thanh toán", "thanh toan", "total", "cần trả", "phải trả", "tien mat")
        
        for (line in lines.reversed()) {
            val lowerLine = line.lowercase()
            val containsKeyword = totalKeywords.any { lowerLine.contains(it) }
            if (containsKeyword) {
                val parsed = extractNumber(line)
                if (parsed != null && parsed >= 1000) {
                    detectedAmount = parsed
                    break
                }
            }
        }

        // Nếu không thấy theo từ khóa, tìm số tiền lớn nhất hợp lý trong toàn bộ hóa đơn
        if (detectedAmount == null) {
            val allNumbers = lines.mapNotNull { extractNumber(it) }.filter { it in 1000.0..100000000.0 }
            if (allNumbers.isNotEmpty()) {
                detectedAmount = allNumbers.maxOrNull()
            }
        }

        if (lines.size > 1 && detectedNote.length < 4) {
            detectedNote = lines[1]
        }

        return ScannedReceiptResult(
            amount = detectedAmount,
            suggestedCategoryName = suggestedCategory,
            note = detectedNote,
            fullRawText = text
        )
    }

    private fun extractNumber(str: String): Double? {
        // Tìm chuỗi số có định dạng như: 45,000 hoặc 45.000 hoặc 45000
        val regex = Regex("""(?:(?:\d{1,3}[.,])+\d{3}|\d{4,})""")
        val matches = regex.findAll(str)
        val candidate = matches.lastOrNull()?.value ?: return null
        
        val cleanNumberStr = candidate.replace(".", "").replace(",", "")
        return cleanNumberStr.toDoubleOrNull()
    }
}
