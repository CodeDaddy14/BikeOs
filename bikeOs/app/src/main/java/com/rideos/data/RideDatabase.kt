package com.rideos.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.Entity
import androidx.room.PrimaryKey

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

@Database(entities = [RideLog::class, EmergencyContact::class], version = 1, exportSchema = false)
abstract class RideDatabase : RoomDatabase() {
    // abstract fun rideDao(): RideDao
}
