package com.example.smartspend.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.smartspend.data.local.dao.BudgetDao
import com.example.smartspend.data.local.dao.CategoryDao
import com.example.smartspend.data.local.dao.DebtDao
import com.example.smartspend.data.local.dao.RecurringTransactionDao
import com.example.smartspend.data.local.dao.SavingsGoalDao
import com.example.smartspend.data.local.dao.TransactionDao
import com.example.smartspend.data.local.dao.WalletDao
import com.example.smartspend.data.local.entity.BudgetEntity
import com.example.smartspend.data.local.entity.CategoryEntity
import com.example.smartspend.data.local.entity.DebtEntity
import com.example.smartspend.data.local.entity.RecurringTransactionEntity
import com.example.smartspend.data.local.entity.SavingsGoalEntity
import com.example.smartspend.data.local.entity.TransactionEntity
import com.example.smartspend.data.local.entity.WalletEntity

@Database(
    entities = [
        CategoryEntity::class,
        WalletEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        RecurringTransactionEntity::class,
        DebtEntity::class
    ],
    version = AppDatabase.VERSION,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun categoryDao(): CategoryDao
    abstract fun walletDao(): WalletDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao
    abstract fun debtDao(): DebtDao

    companion object {
        const val DB_NAME = "smart_expense.db"
        const val VERSION = 4

        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `transactions` ADD COLUMN `isTransfer` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_isTransfer` ON `transactions` (`isTransfer`)"
                )
                db.execSQL(
                    "ALTER TABLE `categories` ADD COLUMN `isSystem` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `savings_goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `targetAmount` REAL NOT NULL,
                        `savedAmount` REAL NOT NULL,
                        `deadline` INTEGER,
                        `iconName` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recurring_transactions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `type` TEXT NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `walletId` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `dayOfMonth` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `lastAppliedAt` INTEGER,
                        FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recurring_transactions_categoryId` ON `recurring_transactions` (`categoryId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recurring_transactions_walletId` ON `recurring_transactions` (`walletId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `debts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `personName` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `type` TEXT NOT NULL,
                        `dueDate` INTEGER,
                        `note` TEXT NOT NULL,
                        `isSettled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /** v4: gắn kết hai chiều của giao dịch chuyển ví và liên kết khoản nợ với ví. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `transferGroupId` TEXT")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)"
                )
                db.execSQL("ALTER TABLE `debts` ADD COLUMN `walletId` INTEGER")
                // Bản cũ ghi chiều nhận ngay sau chiều chuyển: id liền kề, thời gian lệch đúng 1 ms
                db.execSQL(
                    """
                    UPDATE `transactions` SET `transferGroupId` = 'legacy-' || `id`
                    WHERE `isTransfer` = 1 AND `type` = 'EXPENSE' AND EXISTS (
                        SELECT 1 FROM `transactions` r
                        WHERE r.`id` = `transactions`.`id` + 1 AND r.`isTransfer` = 1 AND r.`type` = 'INCOME'
                          AND r.`amount` = `transactions`.`amount`
                          AND r.`timestamp` = `transactions`.`timestamp` + 1
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE `transactions` SET `transferGroupId` = 'legacy-' || (`id` - 1)
                    WHERE `isTransfer` = 1 AND `type` = 'INCOME' AND EXISTS (
                        SELECT 1 FROM `transactions` s
                        WHERE s.`id` = `transactions`.`id` - 1 AND s.`transferGroupId` = 'legacy-' || s.`id`
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATIONS = arrayOf(MIGRATION_2_3, MIGRATION_3_4)

        fun getDatabase(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                // Kiểm tra lại trong khóa: widget và Activity có thể cùng gọi hàm này
                INSTANCE ?: build(context.applicationContext).also { INSTANCE = it }
            }

        /** [name] khác mặc định được dùng để mở thử file sao lưu trước khi khôi phục. */
        fun build(context: Context, name: String = DB_NAME): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(*MIGRATIONS)
                // Chỉ bản thử nghiệm v1 (không có migration) mới bị tạo lại. Các phiên bản khác
                // nếu thiếu migration sẽ báo lỗi ngay thay vì âm thầm xóa dữ liệu người dùng.
                .fallbackToDestructiveMigrationFrom(1)
                .build()

        /** Đóng kết nối trước khi ghi đè file database khi khôi phục bản sao lưu. */
        fun closeDatabase() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        /**
         * Gộp WAL vào file .db chính để bản sao lưu đầy đủ dữ liệu mới nhất.
         * @return false nếu còn kết nối khác đang giữ WAL.
         */
        fun checkpoint(context: Context): Boolean =
            getDatabase(context).openHelper.writableDatabase
                .query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                    cursor.moveToFirst() && cursor.getInt(0) == 0
                }
    }
}
