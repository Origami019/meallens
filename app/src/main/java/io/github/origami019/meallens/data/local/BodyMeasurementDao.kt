package io.github.origami019.meallens.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyMeasurementDao {
    @Insert
    suspend fun insert(measurement: BodyMeasurementEntity): Long

    @Query("SELECT * FROM body_measurement ORDER BY date DESC, id DESC LIMIT 1")
    suspend fun latest(): BodyMeasurementEntity?

    @Query("SELECT * FROM body_measurement ORDER BY date, id")
    fun observeAll(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM body_measurement ORDER BY date, id")
    suspend fun getAll(): List<BodyMeasurementEntity>

    @Query("DELETE FROM body_measurement")
    suspend fun clearAll()
}
