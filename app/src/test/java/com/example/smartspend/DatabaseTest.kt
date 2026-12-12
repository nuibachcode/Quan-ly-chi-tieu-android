package com.example.smartspend

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.smartspend.data.local.AppDatabase
import com.example.smartspend.data.local.entity.DebtType
import com.example.smartspend.data.local.entity.RecurringTransactionEntity
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.data.repository.ExpenseRepository
import com.example.smartspend.domain.BusinessException
import com.example.smartspend.utils.DatabaseBackupHelper
import com.example.smartspend.utils.DateUtils
import com.example.smartspend.utils.PinManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DatabaseTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var repository: ExpenseRepository

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = ExpenseRepository(db)
        repository.startFresh()
        repository.addWallet("Ngân hàng", 1_000_000.0)
    }

    @After
    fun tearDown() {
        db.close()
        AppDatabase.closeDatabase()
    }

    private suspend fun balance(name: String) = db.walletDao().getAllWalletsOnce().single { it.name == name }.balance
    private suspend fun walletId(name: String) = db.walletDao().getAllWalletsOnce().single { it.name == name }.id
    private suspend fun transactions() = repository.allTransactions.first()

    private suspend fun expectError(block: suspend () -> Unit): String {
        try {
            block()
        } catch (e: BusinessException) {
            return e.message.orEmpty()
        }
        throw AssertionError("Phải báo lỗi nghiệp vụ")
    }

    @Test
    fun `balance follows add edit and delete`() = runBlocking {
        val bank = walletId("Ngân hàng")
        repository.insertTransaction(300_000.0, TransactionType.EXPENSE, 1, bank, "a")
        assertEquals(700_000.0, balance("Ngân hàng"), 0.0)

        val id = transactions().single().id
        // Sửa thành 1.000.000 vẫn đủ tiền vì khoản cũ được hoàn lại trước khi kiểm tra
        repository.updateTransaction(id, 1_000_000.0, TransactionType.EXPENSE, 1, bank, "a", 0)
        assertEquals(0.0, balance("Ngân hàng"), 0.0)

        repository.deleteTransaction(id)
        repository.deleteTransaction(id)
        assertEquals("Xóa hai lần chỉ hoàn tiền một lần", 1_000_000.0, balance("Ngân hàng"), 0.0)
    }

    @Test
    fun `failed edit rolls back completely`() = runBlocking {
        val bank = walletId("Ngân hàng")
        repository.insertTransaction(300_000.0, TransactionType.EXPENSE, 1, bank, "a")
        val id = transactions().single().id
        expectError { repository.updateTransaction(id, 5_000_000.0, TransactionType.EXPENSE, 1, bank, "a", 0) }
        assertEquals(700_000.0, balance("Ngân hàng"), 0.0)
        assertEquals(300_000.0, transactions().single().amount, 0.0)
    }

    @Test
    fun `transfer moves money and is deleted as a pair`() = runBlocking {
        repository.transferBetweenWallets(walletId("Ngân hàng"), walletId("Tiền mặt"), 400_000.0, "")
        assertEquals(600_000.0, balance("Ngân hàng"), 0.0)
        assertEquals(400_000.0, balance("Tiền mặt"), 0.0)
        assertNull(repository.getTotalExpense(0, Long.MAX_VALUE).first())

        repository.deleteTransaction(transactions().first().id)
        assertTrue(transactions().isEmpty())
        assertEquals(1_000_000.0, balance("Ngân hàng"), 0.0)
        assertEquals(0.0, balance("Tiền mặt"), 0.0)

        expectError { repository.transferBetweenWallets(walletId("Tiền mặt"), walletId("Ngân hàng"), 1.0, "") }
        Unit
    }

    @Test
    fun `saving goal takes money from wallet and can give it back`() = runBlocking {
        val bank = walletId("Ngân hàng")
        repository.addSavingsGoal("Laptop", 500_000.0, null)
        val goal = repository.allSavingsGoals.first().single()

        assertEquals("Chỉ nhận phần còn thiếu", 500_000.0, repository.contributeToGoal(goal.id, 800_000.0, bank), 0.0)
        assertEquals(500_000.0, balance("Ngân hàng"), 0.0)
        expectError { repository.contributeToGoal(goal.id, 1.0, bank) }

        repository.deleteSavingsGoal(goal.id, bank)
        assertEquals(1_000_000.0, balance("Ngân hàng"), 0.0)
    }

    @Test
    fun `debts linked to wallet move money both ways`() = runBlocking {
        val bank = walletId("Ngân hàng")
        repository.addDebt("Minh", 200_000.0, DebtType.LENT, null, "", bank)
        assertEquals(800_000.0, balance("Ngân hàng"), 0.0)
        val lent = repository.allDebts.first().single()
        repository.setDebtSettled(lent.id, true)
        repository.setDebtSettled(lent.id, true)
        assertEquals(1_000_000.0, balance("Ngân hàng"), 0.0)
        repository.deleteDebt(lent.id)
        assertEquals(1_000_000.0, balance("Ngân hàng"), 0.0)

        repository.addDebt("Lan", 300_000.0, DebtType.BORROWED, null, "", bank)
        assertEquals(1_300_000.0, balance("Ngân hàng"), 0.0)
        repository.deleteDebt(repository.allDebts.first().single().id)
        assertEquals(1_000_000.0, balance("Ngân hàng"), 0.0)

        repository.addDebt("An", 999_000_000.0, DebtType.LENT, null, "chỉ ghi sổ", null)
        assertEquals(1_000_000.0, balance("Ngân hàng"), 0.0)
    }

    @Test
    fun `recurring is backfilled once`() = runBlocking {
        val now = System.currentTimeMillis()
        db.recurringTransactionDao().insertRecurring(
            RecurringTransactionEntity(
                title = "Tiền trọ", amount = 100.0, type = TransactionType.EXPENSE, categoryId = 4,
                walletId = walletId("Tiền mặt"), dayOfMonth = 1,
                lastAppliedAt = DateUtils.startOfMonth(now, offset = -2) - 1
            )
        )
        assertEquals(3, repository.applyDueRecurringTransactions(now + 120_000))
        assertEquals(0, repository.applyDueRecurringTransactions(now + 120_000))
        assertEquals(-300.0, balance("Tiền mặt"), 0.0)
    }

    @Test
    fun `sample data does not come back after user deletes everything`() = runBlocking {
        repository.seedSampleDataIfEmpty()
        assertTrue(transactions().isEmpty())
        repository.resetToSampleData()
        assertTrue(transactions().size > 10)
        assertTrue(db.walletDao().getAllWalletsOnce().all { it.balance > 0 })
    }

    @Test
    fun `wallet and category guards`() = runBlocking {
        expectError { repository.addWallet("tiền mặt", 0.0) }
        repository.addCategory("Học tập", TransactionType.EXPENSE, "School", "#FF9800")
        expectError { repository.addCategory("học tập", TransactionType.EXPENSE, "School", "#FF9800") }
        val category = repository.allCategories.first().single { it.name == "Học tập" }
        repository.insertTransaction(1_000.0, TransactionType.EXPENSE, category.id, walletId("Ngân hàng"), "")
        expectError { repository.deleteCategory(category) }

        repository.deleteWallet(walletId("Ngân hàng"))
        assertTrue(transactions().isEmpty())
        expectError { repository.deleteWallet(walletId("Tiền mặt")) }
        Unit
    }

    /** Tạo file DB đúng schema v3 đã phát hành rồi mở bằng Room để chạy migration thật. */
    private fun createVersion3(file: File) {
        file.parentFile?.mkdirs()
        val schema = JSONObject(File("schemas/com.example.smartspend.data.local.AppDatabase/3.json").readText())
            .getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { sqlite ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                sqlite.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    sqlite.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) sqlite.execSQL(setup.getString(i))
            sqlite.execSQL("INSERT INTO wallets VALUES (1,'A',100,'x','#000000'),(2,'B',50,'x','#000000')")
            sqlite.execSQL(
                "INSERT INTO categories (id,name,type,iconName,colorHex,isDefault,isSystem) VALUES " +
                    "(1,'Chuyển tiền','EXPENSE','x','#000000',1,1),(2,'Nhận chuyển tiền','INCOME','x','#000000',1,1)"
            )
            sqlite.execSQL(
                "INSERT INTO transactions (id,amount,type,categoryId,walletId,timestamp,note,isTransfer) VALUES " +
                    "(1,30,'EXPENSE',1,1,1000,'',1),(2,30,'INCOME',2,2,1001,'',1),(3,5,'EXPENSE',1,1,2000,'',0)"
            )
            sqlite.execSQL("INSERT INTO debts (personName,amount,type,note,isSettled,createdAt) VALUES ('M',1,'LENT','',0,1)")
            sqlite.version = 3
        }
    }

    @Test
    fun `migration from version 3 keeps data and links old transfers`() = runBlocking {
        val file = context.getDatabasePath("migration_test.db")
        createVersion3(file)
        val migrated = AppDatabase.build(context, "migration_test.db")
        try {
            val rows = (1L..3L).map { migrated.transactionDao().getById(it)!! }
            assertNotNull(rows[0].transferGroupId)
            assertEquals(rows[0].transferGroupId, rows[1].transferGroupId)
            assertNull(rows[2].transferGroupId)
            assertNull(migrated.debtDao().getById(1)!!.walletId)

            ExpenseRepository(migrated).deleteTransaction(2)
            assertEquals(130.0, migrated.walletDao().getWalletById(1)!!.balance, 0.0)
            assertEquals(20.0, migrated.walletDao().getWalletById(2)!!.balance, 0.0)
        } finally {
            migrated.close()
        }
    }

    @Test
    fun `restore rejects bad files and accepts old backups`() = runBlocking {
        val live = ExpenseRepository(AppDatabase.getDatabase(context))
        live.startFresh()
        live.addWallet("Dữ liệu thật", 1.0)

        val bad = File(context.cacheDir, "bad.db").apply { writeText("SQLite format 3\u0000" + "rác".repeat(200)) }
        expectError { DatabaseBackupHelper.restore(context, Uri.fromFile(bad)) }

        val foreign = File(context.cacheDir, "foreign.db")
        SQLiteDatabase.openOrCreateDatabase(foreign, null).use {
            it.execSQL("CREATE TABLE wallets (id INTEGER)")
            it.version = 3
        }
        expectError { DatabaseBackupHelper.restore(context, Uri.fromFile(foreign)) }
        assertTrue(
            "File lỗi không được ảnh hưởng dữ liệu hiện tại",
            AppDatabase.getDatabase(context).walletDao().getAllWalletsOnce().any { it.name == "Dữ liệu thật" }
        )

        val old = File(context.cacheDir, "old.db")
        createVersion3(old)
        DatabaseBackupHelper.restore(context, Uri.fromFile(old))
        assertEquals(listOf("A", "B"), AppDatabase.getDatabase(context).walletDao().getAllWalletsOnce().map { it.name })
    }

    @Test
    fun `pin is hashed rate limited and upgraded from old version`() {
        var clock = 1_000_000L
        val prefs = context.getSharedPreferences("smart_spend_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("pin_enabled", true).putString("app_pin", "1234").commit()
        val pin = PinManager(context) { clock }

        assertTrue(pin.isEnabled)
        assertTrue(pin.verify("1234"))
        assertFalse(prefs.contains("app_pin"))
        assertFalse(prefs.all.values.any { it == "1234" })

        repeat(5) { assertFalse(pin.verify("0000")) }
        assertEquals(30_000L, pin.lockoutRemainingMs())
        assertFalse("PIN đúng cũng bị từ chối khi đang khóa", pin.verify("1234"))

        clock = 5L // khởi động lại máy
        assertEquals(30_000L, pin.lockoutRemainingMs())
        clock += 30_000
        assertTrue(pin.verify("1234"))
        assertEquals(PinManager.FREE_ATTEMPTS, pin.attemptsLeft())

        pin.disable()
        assertFalse(pin.isEnabled)
    }
}
