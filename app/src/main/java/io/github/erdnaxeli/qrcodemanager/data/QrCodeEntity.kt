package io.github.erdnaxeli.qrcodemanager.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "qr_codes")
data class QrCodeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val value: String,
    val createdAt: Long = System.currentTimeMillis(),
)
