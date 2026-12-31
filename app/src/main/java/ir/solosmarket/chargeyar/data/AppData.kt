package ir.solosmarket.chargeyar.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class SplitMethod { PERSON, UNIT, AREA, MIXED }
enum class PayMethod { CASH, CARD, CHEQUE, OTHER }

/** منبع پرداخت هزینه اساسی — خواسته ۱.۵: از صندوق پرداخت شود یا از واحدها تسهیم شود */
enum class BasicSource { FUND, UNITS }

/** برچسب مراحل پرداخت: "پرداخت مرحله n از N" یا "قسط n از N" */
enum class StageMode { STAGE, INSTALLMENT }

/** هدف پرداخت واحد — خواسته ⑦: مدیر مشخص می‌کند پول پرداختی برای چه چیزی جمع شده */
enum class PayPurpose { CHARGE, BILLS, BASIC, CATEGORY }

/** این دسته از چه کسی دریافت شود — خواسته ⑭ */
enum class PayerType { OCCUPANT, OWNER, TENANT }
enum class BaseType { NONE, PER_UNIT, PER_AREA, PER_PERSON }
enum class BankTxKind { DEPOSIT, WITHDRAW }
enum class BankTxSource { MANUAL, PAYMENT, EXPENSE, INCOME }
enum class EventType { PAYMENT, BILL, EXPENSE, REPAIR, INSTALLMENT, NOTE, OTHER }

/** الگوی تکرار هزینه: یک‌بار یا دائمی (ماهانه خودکار) */
enum class Recurrence { ONCE, PERMANENT }

/** رابطه ساکن با واحد: مالک یا مستأجر */
enum class OccupantType { OWNER, TENANT }

@Entity(tableName = "units")
data class UnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String,
    val floor: String = "",
    val ownerName: String = "",
    val phone: String = "",
    val area: Double = 0.0,
    val residents: Int = 1,
    val parking: Int = 0,
    val storage: Int = 0,
    val notes: String = "",
    @ColumnInfo(defaultValue = "OWNER") val occupantType: OccupantType = OccupantType.OWNER,
    @ColumnInfo(defaultValue = "") val tenantName: String = "",
    @ColumnInfo(defaultValue = "") val ownerPhone: String = "",
    @ColumnInfo(defaultValue = "0") val initialDebt: Long = 0
)

/** فیلد purpose به‌صورت CSV ذخیره می‌شود (مثلا "CHARGE,BILLS")؛ پرداخت‌های قدیمی بدون فیلد = شارژ */
fun Payment.purposeList(): List<PayPurpose> {
    val list = purpose.split(",")
        .mapNotNull { s -> runCatching { PayPurpose.valueOf(s.trim()) }.getOrNull() }
    return if (list.isEmpty()) listOf(PayPurpose.CHARGE) else list
}

fun payPurposeLabel(p: PayPurpose): String = when (p) {
    PayPurpose.CHARGE -> "شارژ ساختمان"
    PayPurpose.BILLS -> "قبض‌ها"
    PayPurpose.BASIC -> "هزینه‌های اساسی"
    PayPurpose.CATEGORY -> "هزینه‌های دسته‌بندی"
}

fun payerTypeLabel(p: PayerType): String = when (p) {
    PayerType.OCCUPANT -> "ساکن واحد"
    PayerType.OWNER -> "مالک"
    PayerType.TENANT -> "مستأجر"
}

/** منبع پرداخت هزینه اساسی */
fun basicSource(b: BasicExpense): BasicSource =
    runCatching { BasicSource.valueOf(b.source) }.getOrDefault(BasicSource.FUND)

fun basicSourceLabel(b: BasicExpense): String = when (basicSource(b)) {
    BasicSource.FUND -> "از صندوق"
    BasicSource.UNITS -> "از واحدها"
}

fun basicSplitMethod(b: BasicExpense): SplitMethod =
    runCatching { SplitMethod.valueOf(b.splitMethod) }.getOrDefault(SplitMethod.UNIT)

/** برچسب مرحله جاری/بعدی: "پرداخت مرحله ۲ از ۴ مرحله" یا "قسط ۲ از ۴ قسط" */
fun basicStageLabel(b: BasicExpense, stage: Int): String {
    val total = if (b.installments > 1) b.installments else 1
    return when (runCatching { StageMode.valueOf(b.stageMode) }.getOrDefault(StageMode.STAGE)) {
        StageMode.INSTALLMENT -> "قسط " + stage + " از " + total + " قسط"
        else -> "پرداخت مرحله " + stage + " از " + total + " مرحله"
    }
}

/** نام ساکن واحد (مستأجر در صورت اجاره، وگرنه مالک) */
fun UnitEntity.residentName(): String =
    if (occupantType == OccupantType.TENANT) tenantName else ownerName

/** نام مالک واقعی؛ فقط وقتی ساکن مستأجر است نمایش داده می‌شود */
fun UnitEntity.realOwnerLabel(): String? =
    if (occupantType == OccupantType.TENANT && ownerName.isNotBlank()) ownerName else null

/** برچسب کامل ساکن برای نمایش: "علی محمدی (مستأجر) — مالک: رضایی" */
fun UnitEntity.occupantLabel(): String {
    val res = residentName()
    return when {
        occupantType == OccupantType.TENANT && res.isNotBlank() && ownerName.isNotBlank() ->
            res + " (مستأجر) — مالک: " + ownerName
        occupantType == OccupantType.TENANT && res.isNotBlank() -> res + " (مستأجر)"
        res.isNotBlank() -> res
        else -> ""
    }
}

@Entity(tableName = "categories")
data class ExpenseCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorIndex: Int = 0,
    val method: SplitMethod = SplitMethod.UNIT,
    val builtin: Boolean = false,
    @ColumnInfo(defaultValue = "OCCUPANT") val payer: PayerType = PayerType.OCCUPANT
)

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val title: String,
    val amount: Long,
    val epochDay: Long,
    val jDate: String,
    val description: String = "",
    val methodOverride: SplitMethod? = null,
    val receiptPath: String? = null,
    @ColumnInfo(defaultValue = "") val receiptNo: String = "",
    val createdAt: Long = 0,
    @ColumnInfo(defaultValue = "ONCE") val recurrence: Recurrence = Recurrence.ONCE,
    @ColumnInfo(defaultValue = "0") val refTemplateId: Long = 0,
    /** وضعیت پرداخت هزینه/قبض (خواسته ۱.۵): فقط هزینه‌های پرداخت‌شده از صندوق کسر می‌شوند؛
     *  ردیف‌های قدیمی در مهاجرت به «پرداخت‌شده» تنظیم می‌شوند تا موجودی صندوق تغییری نکند */
    @ColumnInfo(defaultValue = "0") val paid: Boolean = false,
    @ColumnInfo(defaultValue = "0") val paidEpoch: Long = 0,
    @ColumnInfo(defaultValue = "") val paidJ: String = "",
    @ColumnInfo(defaultValue = "") val fishNo: String = ""
)

@Entity(tableName = "payments")
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val amount: Long,
    val epochDay: Long,
    val jDate: String,
    val method: PayMethod = PayMethod.CASH,
    @ColumnInfo(defaultValue = "") val receiptNo: String = "",
    val note: String = "",
    val createdAt: Long = 0,
    val receiptPath: String? = null,
    @ColumnInfo(defaultValue = "") val purpose: String = ""
)

@Entity(tableName = "other_income")
data class OtherIncome(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Long,
    val epochDay: Long,
    val jDate: String,
    val note: String = ""
)

@Entity(tableName = "periods")
data class ChargePeriod(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val fromEpoch: Long,
    val toEpoch: Long,
    val fromJ: String,
    val toJ: String,
    val configJson: String,
    val createdAt: Long = 0
)

@Entity(tableName = "insurance")
data class InsurancePolicy(
    @PrimaryKey val id: Long = 1,
    val company: String = "",
    val policyNo: String = "",
    val fromJ: String = "",
    val toJ: String = "",
    val premium: Long = 0,
    val note: String = ""
)

@Entity(tableName = "settings")
data class Settings(
    @PrimaryKey val id: Long = 1,
    val buildingName: String = "",
    val address: String = "",
    val managerName: String = "",
    val phone: String = "",
    val ownerName: String = "",
    val rialMode: Boolean = false,
    val startBalance: Long = 0,
    val remindOn: Boolean = true,
    val remindDay: Int = 1,
    @ColumnInfo(defaultValue = "0") val fixedChargeOn: Boolean = false,
    @ColumnInfo(defaultValue = "1") val autoChargeOn: Boolean = true
)

@Entity(tableName = "bank_account")
data class BankAccount(
    @PrimaryKey val id: Long = 1,
    val bankName: String = "",
    val branch: String = "",
    val accountNo: String = "",
    val cardNo: String = "",
    val sheba: String = "",
    val holder: String = "",
    val startBalance: Long = 0,
    val note: String = ""
)

@Entity(tableName = "bank_txs")
data class BankTx(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val jDate: String,
    val kind: BankTxKind = BankTxKind.DEPOSIT,
    val source: BankTxSource = BankTxSource.MANUAL,
    val refId: Long = 0,
    val title: String,
    val amount: Long,
    val note: String = "",
    val createdAt: Long = 0
)

@Entity(tableName = "calendar_events")
data class CalendarEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val jDate: String,
    val type: EventType = EventType.NOTE,
    val refId: Long = 0,
    val unitId: Long? = null,
    val title: String,
    val amount: Long = 0,
    val note: String = "",
    val createdAt: Long = 0
)

@Entity(tableName = "fixed_charge_history")
data class FixedCharge(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromYm: Int,
    val amount: Long,
    val note: String = "",
    val createdAt: Long = 0
)

/** هزینه‌های اساسی (خواسته ⑥) — هزینه‌های پایه ساختمان خارج از شارژ و قبض واحدها */
@Entity(tableName = "basic_expenses")
data class BasicExpense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Long,
    val epochDay: Long,
    val jDate: String,
    val recurrence: Recurrence = Recurrence.ONCE,
    val refTemplateId: Long = 0,
    val receiptNo: String = "",
    val note: String = "",
    val receiptPath: String? = null,
    val paid: Boolean = false,
    val paidEpoch: Long = 0,
    val paidJ: String = "",
    val fishNo: String = "",
    val createdAt: Long = 0,
    /** منبع پرداخت: صندوق یا تسهیم بین واحدها (خواسته ۱.۵) */
    @ColumnInfo(defaultValue = "FUND") val source: String = "FUND",
    /** روش تسهیم بین واحدها وقتی منبع = UNITS است: PERSON / UNIT / AREA */
    @ColumnInfo(defaultValue = "UNIT") val splitMethod: String = "UNIT",
    /** تعداد مراحل/اقساط؛ ۱ یعنی پرداخت یک‌جا */
    @ColumnInfo(defaultValue = "1") val installments: Int = 1,
    /** برچسب مراحل: "مرحله" یا "قسط" */
    @ColumnInfo(defaultValue = "STAGE") val stageMode: String = "STAGE",
    /** تعداد مراحل پرداخت‌شده تا کنون */
    @ColumnInfo(defaultValue = "0") val paidStages: Int = 0,
    /** جمع مبلغی که واقعاً پرداخت شده (همان که از صندوق کسر می‌شود) */
    @ColumnInfo(defaultValue = "0") val paidAmount: Long = 0
)

data class ExpenseWithCategory(
    @Embedded val e: Expense,
    @Relation(parentColumn = "categoryId", entityColumn = "id")
    val c: ExpenseCategory?
)

@Dao
interface UnitDao {
    @Query("SELECT * FROM units ORDER BY number")
    fun all(): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units ORDER BY number")
    suspend fun listOnce(): List<UnitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(u: UnitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<UnitEntity>)

    @Query("DELETE FROM units WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM units")
    suspend fun deleteAll()
}

@Dao
interface CatDao {
    @Query("SELECT * FROM categories ORDER BY id")
    fun all(): Flow<List<ExpenseCategory>>

    @Query("SELECT * FROM categories ORDER BY id")
    suspend fun listOnce(): List<ExpenseCategory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(c: ExpenseCategory): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ExpenseCategory>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int
}

@Dao
interface ExpenseDao {
    @Transaction
    @Query("SELECT * FROM expenses ORDER BY epochDay DESC, id DESC")
    fun allWithCat(): Flow<List<ExpenseWithCategory>>

    @Query("SELECT * FROM expenses ORDER BY epochDay DESC, id DESC")
    suspend fun listOnce(): List<Expense>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun byId(id: Long): Expense?

    @Query("SELECT * FROM expenses")
    suspend fun listAll(): List<Expense>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: Expense): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Expense>)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}

@Dao
interface PayDao {
    @Query("SELECT * FROM payments ORDER BY epochDay DESC, id DESC")
    fun all(): Flow<List<Payment>>

    @Query("SELECT * FROM payments ORDER BY epochDay DESC, id DESC")
    suspend fun listOnce(): List<Payment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(p: Payment): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Payment>)

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM payments WHERE unitId = :unitId")
    suspend fun deleteForUnit(unitId: Long)

    @Query("DELETE FROM payments")
    suspend fun deleteAll()
}

@Dao
interface IncomeDao {
    @Query("SELECT * FROM other_income ORDER BY epochDay DESC, id DESC")
    fun all(): Flow<List<OtherIncome>>

    @Query("SELECT * FROM other_income ORDER BY epochDay DESC, id DESC")
    suspend fun listOnce(): List<OtherIncome>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(i: OtherIncome): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<OtherIncome>)

    @Query("DELETE FROM other_income WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM other_income")
    suspend fun deleteAll()
}

@Dao
interface PeriodDao {
    @Query("SELECT * FROM periods ORDER BY fromEpoch DESC")
    fun all(): Flow<List<ChargePeriod>>

    @Query("SELECT * FROM periods ORDER BY fromEpoch DESC")
    suspend fun listOnce(): List<ChargePeriod>

    @Query("SELECT * FROM periods WHERE id = :id")
    suspend fun byId(id: Long): ChargePeriod?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(p: ChargePeriod): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ChargePeriod>)

    @Query("DELETE FROM periods WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM periods")
    suspend fun deleteAll()
}

@Dao
interface InsDao {
    @Query("SELECT * FROM insurance WHERE id = 1")
    fun get(): Flow<InsurancePolicy?>

    @Query("SELECT * FROM insurance WHERE id = 1")
    suspend fun getOnce(): InsurancePolicy?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(p: InsurancePolicy)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    fun get(): Flow<Settings?>

    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun getOnce(): Settings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(s: Settings)
}

@Dao
interface BankDao {
    @Query("SELECT * FROM bank_account WHERE id = 1")
    fun get(): Flow<BankAccount?>

    @Query("SELECT * FROM bank_account WHERE id = 1")
    suspend fun getOnce(): BankAccount?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(a: BankAccount)

    @Query("SELECT * FROM bank_txs ORDER BY epochDay DESC, id DESC")
    fun allTxs(): Flow<List<BankTx>>

    @Query("SELECT * FROM bank_txs ORDER BY epochDay DESC, id DESC")
    suspend fun txsOnce(): List<BankTx>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTx(t: BankTx): Long

    @Query("DELETE FROM bank_txs WHERE id = :id")
    suspend fun deleteTx(id: Long)

    @Query("DELETE FROM bank_txs WHERE source = :source AND refId = :refId")
    suspend fun deleteTxRef(source: BankTxSource, refId: Long)

    @Query("DELETE FROM bank_txs")
    suspend fun deleteAllTxs()
}

@Dao
interface EventDao {
    @Query("SELECT * FROM calendar_events ORDER BY epochDay DESC, id DESC")
    fun all(): Flow<List<CalendarEvent>>

    @Query("SELECT * FROM calendar_events ORDER BY epochDay ASC, id ASC")
    suspend fun listOnce(): List<CalendarEvent>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: CalendarEvent): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CalendarEvent>)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM calendar_events WHERE type = :type AND refId = :refId")
    suspend fun deleteRef(type: EventType, refId: Long)

    @Query("DELETE FROM calendar_events")
    suspend fun deleteAll()
}

@Dao
interface FixedDao {
    @Query("SELECT * FROM fixed_charge_history ORDER BY fromYm ASC")
    fun all(): Flow<List<FixedCharge>>

    @Query("SELECT * FROM fixed_charge_history ORDER BY fromYm ASC")
    suspend fun listOnce(): List<FixedCharge>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(f: FixedCharge): Long

    @Query("DELETE FROM fixed_charge_history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM fixed_charge_history")
    suspend fun deleteAll()
}

@Dao
interface BasicDao {
    @Query("SELECT * FROM basic_expenses ORDER BY epochDay DESC, id DESC")
    fun all(): Flow<List<BasicExpense>>

    @Query("SELECT * FROM basic_expenses ORDER BY epochDay DESC, id DESC")
    suspend fun listAll(): List<BasicExpense>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(b: BasicExpense): Long

    @Query("DELETE FROM basic_expenses WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM basic_expenses")
    suspend fun deleteAll()
}

@Database(
    entities = [
        UnitEntity::class, ExpenseCategory::class, Expense::class, Payment::class,
        OtherIncome::class, ChargePeriod::class, InsurancePolicy::class, Settings::class,
        BankAccount::class, BankTx::class, CalendarEvent::class, FixedCharge::class,
        BasicExpense::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun unitDao(): UnitDao
    abstract fun catDao(): CatDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun payDao(): PayDao
    abstract fun incomeDao(): IncomeDao
    abstract fun periodDao(): PeriodDao
    abstract fun insDao(): InsDao
    abstract fun settingsDao(): SettingsDao
    abstract fun bankDao(): BankDao
    abstract fun eventDao(): EventDao
    abstract fun fixedDao(): FixedDao
    abstract fun basicDao(): BasicDao

    companion object {
        @Volatile
        private var inst: AppDatabase? = null

        /** v2 -> v3: payment receipt images, owner/tenant distinction, opening debt per unit */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE payments ADD COLUMN receiptPath TEXT")
                db.execSQL("ALTER TABLE units ADD COLUMN occupantType TEXT NOT NULL DEFAULT 'OWNER'")
                db.execSQL("ALTER TABLE units ADD COLUMN tenantName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE units ADD COLUMN ownerPhone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE units ADD COLUMN initialDebt INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3 -> v4: basic expenses module, expense recurrence, automatic charge toggle */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN recurrence TEXT NOT NULL DEFAULT 'ONCE'")
                db.execSQL("ALTER TABLE expenses ADD COLUMN refTemplateId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE settings ADD COLUMN autoChargeOn INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `basic_expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `amount` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `jDate` TEXT NOT NULL, `recurrence` TEXT NOT NULL, `refTemplateId` INTEGER NOT NULL, `receiptNo` TEXT NOT NULL, `note` TEXT NOT NULL, `receiptPath` TEXT, `paid` INTEGER NOT NULL, `paidEpoch` INTEGER NOT NULL, `paidJ` TEXT NOT NULL, `fishNo` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /** v4 -> v5: هدف پرداخت (purpose) در پرداخت‌ها + دریافت از مالک/مستأجر در دسته‌بندی‌ها */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE payments ADD COLUMN purpose TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE categories ADD COLUMN payer TEXT NOT NULL DEFAULT 'OCCUPANT'")
            }
        }

        /** v5 -> v6: وضعیت پرداخت هزینه/قبض + منبع و تسهیم و اقساط هزینه‌های اساسی.
         *  ردیف‌های قدیمی هزینه‌ها «پرداخت‌شده» و هزینه‌های اساسی مطابق وضعیت قبلی تنظیم می‌شوند
         *  تا موجودی صندوق کاربران فعلی بدون تغییر بماند. */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN paid INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE expenses ADD COLUMN paidEpoch INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE expenses ADD COLUMN paidJ TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expenses ADD COLUMN fishNo TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE expenses SET paid = 1")
                db.execSQL("ALTER TABLE basic_expenses ADD COLUMN source TEXT NOT NULL DEFAULT 'FUND'")
                db.execSQL("ALTER TABLE basic_expenses ADD COLUMN splitMethod TEXT NOT NULL DEFAULT 'UNIT'")
                db.execSQL("ALTER TABLE basic_expenses ADD COLUMN stageMode TEXT NOT NULL DEFAULT 'STAGE'")
                db.execSQL("ALTER TABLE basic_expenses ADD COLUMN installments INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE basic_expenses ADD COLUMN paidStages INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE basic_expenses ADD COLUMN paidAmount INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "UPDATE basic_expenses SET paidAmount = CASE WHEN paid=1 THEN amount ELSE 0 END, " +
                            "paidStages = CASE WHEN paid=1 THEN 1 ELSE 0 END"
                )
            }
        }

        /** v1 -> v2: keeps all existing user data, adds receipt numbers, bank, events, fixed charge */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE payments ADD COLUMN receiptNo TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expenses ADD COLUMN receiptNo TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE settings ADD COLUMN fixedChargeOn INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS `bank_account` (`id` INTEGER NOT NULL, `bankName` TEXT NOT NULL, `branch` TEXT NOT NULL, `accountNo` TEXT NOT NULL, `cardNo` TEXT NOT NULL, `sheba` TEXT NOT NULL, `holder` TEXT NOT NULL, `startBalance` INTEGER NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `bank_txs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `jDate` TEXT NOT NULL, `kind` TEXT NOT NULL, `source` TEXT NOT NULL, `refId` INTEGER NOT NULL, `title` TEXT NOT NULL, `amount` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `calendar_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `jDate` TEXT NOT NULL, `type` TEXT NOT NULL, `refId` INTEGER NOT NULL, `unitId` INTEGER, `title` TEXT NOT NULL, `amount` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `fixed_charge_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fromYm` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            }
        }

        fun get(ctx: Context): AppDatabase = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDatabase::class.java, "chargeyar.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .fallbackToDestructiveMigration()
                .build().also { inst = it }
        }
    }
}

object BuiltinCats {
    fun create(): List<ExpenseCategory> = listOf(
        ExpenseCategory(name = "شارژ مدیریتی", colorIndex = 0, method = SplitMethod.UNIT, builtin = true),
        ExpenseCategory(name = "آب", colorIndex = 1, method = SplitMethod.PERSON, builtin = true),
        ExpenseCategory(name = "برق", colorIndex = 2, method = SplitMethod.UNIT, builtin = true),
        ExpenseCategory(name = "گاز", colorIndex = 3, method = SplitMethod.AREA, builtin = true),
        ExpenseCategory(name = "نگهبانی", colorIndex = 4, method = SplitMethod.UNIT, builtin = true),
        ExpenseCategory(name = "آسانسور", colorIndex = 5, method = SplitMethod.AREA, builtin = true),
        ExpenseCategory(name = "نظافت", colorIndex = 6, method = SplitMethod.UNIT, builtin = true),
        ExpenseCategory(name = "تعمیرات", colorIndex = 7, method = SplitMethod.UNIT, builtin = true),
        ExpenseCategory(name = "فضاسازی و باغچه", colorIndex = 8, method = SplitMethod.AREA, builtin = true),
        ExpenseCategory(name = "بیمه", colorIndex = 9, method = SplitMethod.UNIT, builtin = true),
        ExpenseCategory(name = "عوارض شهرداری", colorIndex = 10, method = SplitMethod.AREA, builtin = true),
        ExpenseCategory(name = "متفرقه", colorIndex = 11, method = SplitMethod.UNIT, builtin = true)
        // دسته‌های سیستمی به‌صورت پیش‌فرض از ساکن واحد دریافت می‌شوند (payer = OCCUPANT)
    )
}
