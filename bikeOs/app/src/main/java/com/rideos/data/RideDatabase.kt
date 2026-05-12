package com.rideos.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "rides")
data class RideLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val startTime: Long,
    val endTime: Long?,
    val distanceMeters: Float,
    val maxSpeedKmph: Float
)

@Entity(tableName = "emergency_contacts")
data class EmergencyContact(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String
)

@Dao
interface RideDao {
    @Query("SELECT * FROM rides ORDER BY startTime DESC")
    fun getAll(): Flow<List<RideLog>>

    @Query("SELECT * FROM rides WHERE id = :id")
    suspend fun getById(id: Int): RideLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(ride: RideLog): Long

    @Update
    suspend fun update(ride: RideLog)

    @Delete
    suspend fun delete(ride: RideLog)
}

@Dao
interface EmergencyContactDao {
    @Query("SELECT * FROM emergency_contacts ORDER BY name ASC")
    fun getAll(): Flow<List<EmergencyContact>>

    @Query("SELECT phone FROM emergency_contacts")
    suspend fun getAllPhones(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contact: EmergencyContact): Long

    @Delete
    suspend fun delete(contact: EmergencyContact)
}

@Database(
    entities = [RideLog::class, EmergencyContact::class],
    version = 1,
    exportSchema = false
)
abstract class RideDatabase : RoomDatabase() {
    abstract fun rideDao(): RideDao
    abstract fun emergencyContactDao(): EmergencyContactDao
}

