package io.github.erdnaxeli.qrcodemanager.data

import kotlinx.coroutines.flow.Flow

interface QrCodeRepository {
    fun observeAll(): Flow<List<QrCodeEntity>>
    fun observeById(id: Long): Flow<QrCodeEntity?>
    suspend fun add(name: String, value: String): Long
    suspend fun rename(id: Long, newName: String)
    suspend fun delete(id: Long)
}

class RoomQrCodeRepository(
    private val dao: QrCodeDao,
    private val clock: () -> Long = System::currentTimeMillis,
) : QrCodeRepository {
    override fun observeAll(): Flow<List<QrCodeEntity>> = dao.observeAll()

    override fun observeById(id: Long): Flow<QrCodeEntity?> = dao.observeById(id)

    override suspend fun add(name: String, value: String): Long {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "QR code name must not be blank." }
        require(value.isNotBlank()) { "QR code value must not be blank." }
        return dao.insert(
            QrCodeEntity(
                name = trimmedName,
                value = value,
                createdAt = clock(),
            ),
        )
    }

    override suspend fun rename(id: Long, newName: String) {
        val trimmedName = newName.trim()
        require(trimmedName.isNotEmpty()) { "QR code name must not be blank." }
        dao.rename(id = id, name = trimmedName)
    }

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }
}
