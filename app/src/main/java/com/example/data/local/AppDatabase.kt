package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "couriers")
data class CourierEntity(
    @PrimaryKey val idNumber: String,
    val name: String,
    val passwordSalt: String,
    val passwordHash: String,
    val status: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(tableName = "daily_records")
data class DailyRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val courierId: String,
    val courierName: String,
    val date: String,
    val orders: Long,
    val salary: Double,
    val salaryAdvance: Double = 0.0,
    val notes: String?,
    val status: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Dao
interface LogisticsDao {
    @Query("SELECT * FROM couriers ORDER BY idNumber ASC")
    fun observeAllCouriers(): Flow<List<CourierEntity>>

    @Query("SELECT * FROM couriers WHERE idNumber = :idNumber LIMIT 1")
    fun observeCourierById(idNumber: String): Flow<CourierEntity?>

    @Query("SELECT * FROM couriers WHERE idNumber = :idNumber LIMIT 1")
    suspend fun getCourierById(idNumber: String): CourierEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourier(courier: CourierEntity)

    @Transaction
    suspend fun upsertCourierAndSyncRecords(courier: CourierEntity) {
        insertCourier(courier)
        updateCourierNameInRecords(courier.idNumber, courier.name, courier.updatedAtMillis)
    }

    @Query("UPDATE couriers SET status = :status, updatedAtMillis = :updatedAtMillis WHERE idNumber = :idNumber")
    suspend fun updateCourierStatus(idNumber: String, status: String, updatedAtMillis: Long)

    @Query(
        "UPDATE couriers SET name = :name, passwordSalt = :passwordSalt, passwordHash = :passwordHash, " +
            "updatedAtMillis = :updatedAtMillis WHERE idNumber = :idNumber"
    )
    suspend fun updateCourierProfile(
        idNumber: String,
        name: String,
        passwordSalt: String,
        passwordHash: String,
        updatedAtMillis: Long,
    )

    @Query(
        "UPDATE daily_records SET courierName = :courierName, updatedAtMillis = :updatedAtMillis " +
            "WHERE courierId = :courierId"
    )
    suspend fun updateCourierNameInRecords(
        courierId: String,
        courierName: String,
        updatedAtMillis: Long,
    )

    @Transaction
    suspend fun updateCourierProfileAndSyncRecords(
        idNumber: String,
        name: String,
        passwordSalt: String,
        passwordHash: String,
        updatedAtMillis: Long,
    ) {
        updateCourierProfile(idNumber, name, passwordSalt, passwordHash, updatedAtMillis)
        updateCourierNameInRecords(idNumber, name, updatedAtMillis)
    }

    @Query("SELECT * FROM daily_records ORDER BY date DESC, createdAtMillis DESC")
    fun observeAllDailyRecords(): Flow<List<DailyRecordEntity>>

    @Query("SELECT * FROM daily_records WHERE courierId = :courierId AND status = 'active' ORDER BY date DESC, createdAtMillis DESC")
    fun observeActiveRecordsForCourier(courierId: String): Flow<List<DailyRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyRecord(record: DailyRecordEntity)

    @Query("UPDATE daily_records SET status = :status, updatedAtMillis = :updatedAtMillis WHERE id = :recordId")
    suspend fun updateRecordStatus(recordId: Long, status: String, updatedAtMillis: Long)

    @Query(
        "UPDATE daily_records SET date = :date, orders = :orders, salary = :salary, " +
            "salaryAdvance = :salaryAdvance, notes = :notes, updatedAtMillis = :updatedAtMillis WHERE id = :recordId"
    )
    suspend fun updateDailyRecord(
        recordId: Long,
        date: String,
        orders: Long,
        salary: Double,
        salaryAdvance: Double,
        notes: String?,
        updatedAtMillis: Long,
    )
}

@Database(
    entities = [CourierEntity::class, DailyRecordEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun logisticsDao(): LogisticsDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE daily_records ADD COLUMN salaryAdvance REAL NOT NULL DEFAULT 0.0"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "safa_marwa_logistics.db"
                ).addMigrations(MIGRATION_1_2)
                    .build().also { instance = it }
            }
        }
    }
}
