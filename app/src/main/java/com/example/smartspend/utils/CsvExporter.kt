package com.example.smartspend.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.data.local.entity.TransactionWithDetails
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExporter {

    fun exportAndShareTransactions(
        context: Context,
        transactions: List<TransactionWithDetails>
    ) {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
        val fileName = "SmartSpend_BaoCao_${sdf.format(Date())}.csv"

        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val file = File(exportDir, fileName)

        FileOutputStream(file).use { fos ->
            // BOM UTF-8 để Excel đọc đúng tiếng Việt
            fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))

            val header = listOf(
                "Mã GD", "Thời gian", "Loại giao dịch", "Danh mục",
                "Số tiền (VNĐ)", "Ví tài khoản", "Ghi chú"
            )
            fos.write(header.joinToString(",") { escapeCsv(it) }.plus("\r\n").toByteArray(Charsets.UTF_8))

            transactions.forEach { tx ->
                val typeStr = when {
                    tx.isTransfer -> "Chuyển tiền nội bộ"
                    tx.type == TransactionType.INCOME -> "Thu nhập"
                    else -> "Chi tiêu"
                }
                val row = listOf(
                    tx.id.toString(),
                    Formatters.dateTime(tx.timestamp),
                    typeStr,
                    tx.categoryName,
                    tx.amount.toLong().toString(),
                    tx.walletName,
                    tx.note
                )
                fos.write(row.joinToString(",") { escapeCsv(it) }.plus("\r\n").toByteArray(Charsets.UTF_8))
            }
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "Báo cáo chi tiêu SmartSpend")
            putExtra(Intent.EXTRA_TEXT, "Báo cáo được xuất từ ứng dụng SmartSpend")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ báo cáo qua"))
    }

    private fun escapeCsv(value: String): String {
        val sanitized = value.replace("\r", " ").replace("\n", " ")
        return "\"" + sanitized.replace("\"", "\"\"") + "\""
    }
}
