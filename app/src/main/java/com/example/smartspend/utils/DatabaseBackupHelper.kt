package com.example.smartspend.utils

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.example.smartspend.MainActivity
import com.example.smartspend.data.local.AppDatabase
import com.example.smartspend.domain.BusinessException
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sao lưu và khôi phục cơ sở dữ liệu (FR12). Mọi thao tác file chạy trên luồng IO. */
object DatabaseBackupHelper {

    private const val TAG = "DatabaseBackup"
    private const val CANDIDATE_NAME = "restore_candidate.db"
    private const val MIN_SUPPORTED_VERSION = 2

    /** Tạo bản sao lưu trong cache và trả về Intent chia sẻ. */
    suspend fun createBackup(context: Context): Intent = withContext(Dispatchers.IO) {
        if (!AppDatabase.checkpoint(context)) {
            throw BusinessException("Cơ sở dữ liệu đang bận, vui lòng thử lại")
        }
        // Xóa bản cũ để dữ liệu tài chính không tích tụ trong cache
        val directory = File(context.cacheDir, "backups").apply {
            deleteRecursively()
            mkdirs()
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val backup = File(directory, "SmartSpend_Backup_$stamp.db")
        context.getDatabasePath(AppDatabase.DB_NAME).copyTo(backup)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", backup)
        Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_SUBJECT, "Bản sao lưu dữ liệu SmartSpend")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Khôi phục từ file người dùng chọn.
     *
     * File được mở thử bằng chính Room ở một tên khác (chạy cả migration và kiểm tra schema).
     * Chỉ khi thành công mới thay dữ liệu đang dùng, nên file hỏng hay file lạ không làm mất dữ liệu.
     * Sau khi hàm này thành công phải gọi [restartApp].
     */
    suspend fun restore(context: Context, source: Uri) = withContext(Dispatchers.IO) {
        val candidate = context.getDatabasePath(CANDIDATE_NAME)
        try {
            deleteDatabaseFiles(candidate)
            candidate.parentFile?.mkdirs()
            val input = context.contentResolver.openInputStream(source)
                ?: throw BusinessException("Không đọc được file đã chọn")
            input.use { stream -> candidate.outputStream().use { stream.copyTo(it) } }

            validate(context, candidate)
            replaceLiveDatabase(context, candidate)
        } finally {
            deleteDatabaseFiles(candidate)
        }
    }

    private suspend fun validate(context: Context, candidate: File) {
        val invalid = BusinessException("File không phải bản sao lưu hợp lệ của SmartSpend")
        val header = ByteArray(16)
        val length = candidate.inputStream().use { it.read(header) }
        if (length < 16 || String(header, 0, 15, Charsets.US_ASCII) != "SQLite format 3") throw invalid

        val version = try {
            SQLiteDatabase.openDatabase(candidate.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                if (!db.isDatabaseIntegrityOk) throw invalid
                db.version
            }
        } catch (e: android.database.SQLException) {
            Log.w(TAG, "Không mở được file sao lưu", e)
            throw invalid
        }
        if (version > AppDatabase.VERSION) {
            throw BusinessException("Bản sao lưu được tạo từ phiên bản ứng dụng mới hơn")
        }
        if (version < MIN_SUPPORTED_VERSION) throw invalid

        val db = AppDatabase.build(context, CANDIDATE_NAME)
        try {
            if (db.walletDao().getWalletCount() == 0) throw invalid
            db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        } catch (e: IllegalStateException) {
            // Room báo schema không khớp
            Log.w(TAG, "Schema của file sao lưu không khớp", e)
            throw invalid
        } catch (e: android.database.SQLException) {
            Log.w(TAG, "Không nâng cấp được file sao lưu", e)
            throw invalid
        } finally {
            db.close()
        }
    }

    private fun replaceLiveDatabase(context: Context, candidate: File) {
        val live = context.getDatabasePath(AppDatabase.DB_NAME)
        val previous = File(live.path + ".previous")
        AppDatabase.checkpoint(context)
        AppDatabase.closeDatabase()
        File(live.path + "-wal").delete()
        File(live.path + "-shm").delete()

        previous.delete()
        if (live.exists() && !live.renameTo(previous)) throw BusinessException("Không thể thay dữ liệu hiện tại")
        if (!candidate.renameTo(live)) {
            previous.renameTo(live)
            throw BusinessException("Không thể ghi dữ liệu khôi phục, dữ liệu cũ được giữ nguyên")
        }
        previous.delete()
    }

    private fun deleteDatabaseFiles(file: File) {
        listOf("", "-wal", "-shm", "-journal").forEach { File(file.path + it).delete() }
    }

    /** Khởi động lại tiến trình để không còn đối tượng nào giữ kết nối tới database cũ. */
    fun restartApp(context: Context) {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }
}
