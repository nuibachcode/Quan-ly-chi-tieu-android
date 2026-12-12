package com.example.smartspend.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.data.local.entity.TransactionWithDetails
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Xuất báo cáo CSV (FR10). */
object CsvExporter {

    private const val UTF8_BOM = "\uFEFF"

    /** Ghi file CSV trên luồng IO và trả về Intent chia sẻ. */
    suspend fun createReport(
        context: Context,
        transactions: List<TransactionWithDetails>
    ): Intent = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "exports").apply {
            deleteRecursively()
            mkdirs()
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(directory, "SmartSpend_BaoCao_$stamp.csv")
        file.writeText(buildCsv(transactions), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "Báo cáo chi tiêu SmartSpend")
            putExtra(Intent.EXTRA_TEXT, "Báo cáo được xuất từ ứng dụng SmartSpend")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** Nội dung CSV có BOM để Excel nhận đúng UTF-8. */
    fun buildCsv(transactions: List<TransactionWithDetails>): String = buildString {
        append(UTF8_BOM)
        appendRow(
            "Mã GD", "Thời gian", "Loại giao dịch", "Danh mục",
            "Số tiền (VNĐ)", "Ví tài khoản", "Ghi chú"
        )
        transactions.forEach { tx ->
            appendRow(
                tx.id.toString(),
                Formatters.dateTime(tx.timestamp),
                when {
                    tx.isTransfer && tx.type == TransactionType.INCOME -> "Nội bộ (vào ví)"
                    tx.isTransfer -> "Nội bộ (ra khỏi ví)"
                    tx.type == TransactionType.INCOME -> "Thu nhập"
                    else -> "Chi tiêu"
                },
                tx.categoryName,
                tx.amount.toLong().toString(),
                tx.walletName,
                tx.note
            )
        }
    }

    private fun StringBuilder.appendRow(vararg cells: String) {
        append(cells.joinToString(",", transform = ::escapeCell)).append("\r\n")
    }

    private fun escapeCell(value: String): String {
        val singleLine = value.replace(Regex("[\r\n]+"), " ")
        // Excel coi ô bắt đầu bằng các ký tự này là công thức (CSV injection)
        val safe = if (singleLine.firstOrNull() in setOf('=', '+', '-', '@', '\t')) "'$singleLine" else singleLine
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
}
