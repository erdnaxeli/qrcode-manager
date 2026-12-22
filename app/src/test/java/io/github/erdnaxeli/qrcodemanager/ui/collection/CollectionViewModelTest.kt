package io.github.erdnaxeli.qrcodemanager.ui.collection

import io.github.erdnaxeli.qrcodemanager.data.QrCodeEntity
import io.github.erdnaxeli.qrcodemanager.data.QrCodeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CollectionViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeRepository(initial: List<QrCodeEntity> = emptyList()) : QrCodeRepository {
        private val items = MutableStateFlow(initial)
        override fun observeAll(): Flow<List<QrCodeEntity>> = items
        override fun observeById(id: Long): Flow<QrCodeEntity?> = items.map { list -> list.firstOrNull { it.id == id } }
        override suspend fun add(name: String, value: String): Long = 0L
        override suspend fun rename(id: Long, newName: String) {
            items.value = items.value.map { if (it.id == id) it.copy(name = newName) else it }
        }
        override suspend fun delete(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun emptyCollectionSetsEmptyFlag() = runTest {
        val viewModel = CollectionViewModel(FakeRepository())
        val job = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isEmptyCollection)
        job.cancel()
    }

    @Test
    fun searchIgnoresCaseAndAccents() = runTest {
        val repo = FakeRepository(
            listOf(
                QrCodeEntity(id = 1, name = "Café Fidélité", value = "1"),
                QrCodeEntity(id = 2, name = "Bibliothèque", value = "2"),
            ),
        )
        val viewModel = CollectionViewModel(repo)
        val job = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.setSearchActive(true)
        viewModel.onSearchQueryChange("cafe")
        advanceUntilIdle()

        assertEquals(listOf("Café Fidélité"), viewModel.uiState.value.visibleItems.map { it.name })

        viewModel.onSearchQueryChange("introuvable")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasNoSearchMatches)

        viewModel.setSearchActive(false)
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.visibleItems.size)
        assertEquals("", viewModel.uiState.value.searchQuery)
        job.cancel()
    }

    @Test
    fun renameAndDeleteUpdateCollection() = runTest {
        val repo = FakeRepository(
            listOf(QrCodeEntity(id = 1, name = "Old", value = "val")),
        )
        val viewModel = CollectionViewModel(repo)
        val job = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.rename(1, "  New  ")
        advanceUntilIdle()
        assertEquals("New", viewModel.uiState.value.allItems.single().name)

        viewModel.delete(1)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isEmptyCollection)
        job.cancel()
    }
}
