package com.example.data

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "career_profile")
data class CareerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val credits: Int = 600,
    val xp: Int = 0,
    val unlockedCourseIdsCsv: String = "vesper_pass,porto_sol",
    val framePaintId: String = "gloss_red",
    val frameLevel: Int = 1,
    val forkLevel: Int = 1,
    val shockLevel: Int = 1,
    val wheelsLevel: Int = 1,
    val callsign: String = "APEX RIDER",
    val helmetColorId: String = "ink_black",
    val gogglesColorId: String = "amber_iridium",
    val jerseyColorId: String = "vermilion",
    val glovesColorId: String = "cream_tan",
    val lastSyncedEpochMs: Long = 0L
)

@Entity(tableName = "personal_bests")
data class PersonalBestEntity(
    @PrimaryKey val recordKey: String, // "${courseId}_${assistLevel}"
    val courseId: String,
    val assistLevel: String,
    val bestTimeMs: Long,
    val topSpeedKmh: Float,
    val longestAirMs: Long,
    val recoveries: Int,
    val recordedAtEpochMs: Long
)

@Dao
interface CareerDao {
    @Query("SELECT * FROM career_profile WHERE id = 1")
    fun observeProfile(): Flow<CareerProfileEntity?>

    @Query("SELECT * FROM career_profile WHERE id = 1")
    suspend fun getProfileOnce(): CareerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProfile(profile: CareerProfileEntity)

    @Query("SELECT * FROM personal_bests")
    fun observePersonalBests(): Flow<List<PersonalBestEntity>>

    @Query("SELECT * FROM personal_bests")
    suspend fun getPersonalBestsOnce(): List<PersonalBestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePersonalBest(record: PersonalBestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePersonalBests(records: List<PersonalBestEntity>)
}

@Database(
    entities = [CareerProfileEntity::class, PersonalBestEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ApexDatabase : RoomDatabase() {
    abstract fun careerDao(): CareerDao

    companion object {
        @Volatile private var instance: ApexDatabase? = null

        fun getInstance(context: Context): ApexDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApexDatabase::class.java,
                    "apex_descent_db"
                ).build().also { instance = it }
            }
    }
}
