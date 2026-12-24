package ir.solosmarket.chargeyar.data

import android.content.Context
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
import kotlinx.coroutines.flow.Flow

enum class SplitMethod { PERSON, UNIT, AREA, MIXED }
enum class PayMethod { CASH, CARD, CHEQUE, OTHER }
enum class BaseType { NONE, PER_UNIT, PER_AREA, PER_PERSON }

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
    val notes: String = ""
)

@Entity(tableName = "categories")
data class ExpenseCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorIndex: Int = 0,
    val method: SplitMethod = SplitMethod.UNIT,
    val builtin: Boolean = false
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
    val createdAt: Long = 0
)

@Entity(tableName = "payments")
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val amount: Long,
    val epochDay: Long,
    val jDate: String,
    val method: PayMethod = PayMethod.CASH,
    val note: String = "",
    val createdAt: Long = 0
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
    val remindDay: Int = 1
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

@Database(
    entities = [
        UnitEntity::class, ExpenseCategory::class, Expense::class, Payment::class,
        OtherIncome::class, ChargePeriod::class, InsurancePolicy::class, Settings::class
    ],
    version = 1,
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

    companion object {
        @Volatile
        private var inst: AppDatabase? = null

        fun get(ctx: Context): AppDatabase = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDatabase::class.java, "chargeyar.db")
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
    )
}
