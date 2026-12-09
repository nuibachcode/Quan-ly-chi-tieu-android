package com.example.smartspend.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.smartspend.MainActivity
import com.example.smartspend.data.local.AppDatabase
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DatabaseBackupHelper {

    private const val DB_NAME = "smart_expense.db"

    fun backupDatabase(context: Context): Boolean {
        try {
            AppDatabase.checkpoint()
            val dbFile = context.getDatabasePath(DB_NAME)
            if (!dbFile.exists()) return false

            val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            val backupFileName = "SmartSpend_Backup_${sdf.format(Date())}.db"

            val backupDir = File(context.cacheDir, "backups")
            if (!backupDir.exists()) backupDir.mkdirs()

            val backupFile = File(backupDir, backupFileName)

            FileInputStream(dbFile).use { input ->
                FileOutputStream(backupFile).use { output ->
                    input.copyTo(output)
                }
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                backupFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_SUBJECT, "Bản sao lưu dữ liệu SmartSpend")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(shareIntent, "Lưu file sao lưu vào"))
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }

    fun restoreDatabase(context: Context, backupUri: Uri): Boolean {
        val tempFile = File(context.cacheDir, "restore_temp.db")
        return try {
            // 1. Sao chép nội dung người dùng chọn vào file tạm và kiểm tra header SQLite
            context.contentResolver.openInputStream(backupUri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: return false

            if (tempFile.length() < 100L) {
                tempFile.delete()
                return false
            }
            val header = ByteArray(16)
            FileInputStream(tempFile).use { input -> input.read(header) }
            if (String(header, 0, 15) != "SQLite format 3") {
                tempFile.delete()
                return false
            }

            // 2. Đóng Room rồi mới ghi đè file database
            val dbFile = context.getDatabasePath(DB_NAME)
            dbFile.parentFile?.mkdirs()
            AppDatabase.closeDatabase()
            File(dbFile.path + "-wal").delete()
            File(dbFile.path + "-shm").delete()

            FileInputStream(tempFile).use { input ->
                FileOutputStream(dbFile).use { output -> input.copyTo(output) }
            }
            tempFile.delete()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            tempFile.delete()
            false
        }
    }

    fun restartApp(context: Context) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        context.startActivity(intent)
        (context as? Activity)?.finishAffinity()
    }
}
