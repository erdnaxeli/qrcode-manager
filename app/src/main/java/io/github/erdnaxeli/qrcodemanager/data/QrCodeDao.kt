package io.github.erdnaxeli.qrcodemanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface QrCodeDao {
    @Query("SELECT * FROM qr_codes ORDER BY name COLLATE NOCASE ASC, id ASC")
    fun observeAll(): Flow<List<QrCodeEntity>>

    @Query("SELECT * FROM qr_codes WHERE id = :id")
    fun observeById(id: Long): Flow<QrCodeEntity?>

    @Insert
    suspend fun insert(entity: QrCodeEntity): Long

    @Query("UPDATE qr_codes SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String): Int

    @Query("DELETE FROM qr_codes WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
