package io.github.erdnaxeli.qrcodemanager.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrCodeRepositoryTest {
    private class FakeQrCodeDao : QrCodeDao {
        private var nextId = 1L
        private val items = MutableStateFlow<List<QrCodeEntity>>(emptyList())

        override fun observeAll(): Flow<List<QrCodeEntity>> = items.map { list ->
            list.sortedWith(compareBy<QrCodeEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.name }.thenBy { it.id })
        }

        override fun observeById(id: Long): Flow<QrCodeEntity?> = items.map { list ->
            list.firstOrNull { it.id == id }
        }

        override suspend fun insert(entity: QrCodeEntity): Long {
            val id = nextId++
            items.value = items.value + entity.copy(id = id)
            return id
        }

        override suspend fun rename(id: Long, name: String): Int {
            var updated = 0
            items.value = items.value.map {
                if (it.id == id) {
                    updated++
                    it.copy(name = name)
                } else {
                    it
                }
            }
            return updated
        }

        override suspend fun deleteById(id: Long): Int {
            val before = items.value.size
            items.value = items.value.filterNot { it.id == id }
            return before - items.value.size
        }
    }

    @Test
    fun addTrimsNameAndPreservesExactValue() = runTest {
        val repository = RoomQrCodeRepository(FakeQrCodeDao(), clock = { 1234L })
        val id = repository.add(name = "  WiFi Maison  ", value = "  raw-value  ")

        val stored = repository.observeById(id).first()
        assertEquals("WiFi Maison", stored?.name)
        assertEquals("  raw-value  ", stored?.value)
        assertEquals(1234L, stored?.createdAt)
    }

    @Test(expected = IllegalArgumentException::class)
    fun addRejectsBlankName() = runTest {
        val repository = RoomQrCodeRepository(FakeQrCodeDao())
        repository.add(name = "   ", value = "abc")
    }

    @Test(expected = IllegalArgumentException::class)
    fun addRejectsBlankValue() = runTest {
        val repository = RoomQrCodeRepository(FakeQrCodeDao())
        repository.add(name = "Badge", value = "   ")
    }

    @Test
    fun renameUpdatesNameAndMaintainsSorting() = runTest {
        val repository = RoomQrCodeRepository(FakeQrCodeDao())
        val firstId = repository.add("Bravo", "1")
        repository.add("Charlie", "2")

        repository.rename(firstId, "  Alpha  ")

        val all = repository.observeAll().first()
        assertEquals(listOf("Alpha", "Charlie"), all.map { it.name })
    }

    @Test
    fun deleteRemovesEntry() = runTest {
        val repository = RoomQrCodeRepository(FakeQrCodeDao())
        val id = repository.add("Ticket", "XYZ")
        repository.delete(id)
        assertNull(repository.observeById(id).first())
    }
}
