package io.github.erdnaxeli.qrcodemanager.ui.add

import io.github.erdnaxeli.qrcodemanager.data.QrCodeEntity
import io.github.erdnaxeli.qrcodemanager.data.QrCodeRepository
import io.github.erdnaxeli.qrcodemanager.qr.DecodeResult
import io.github.erdnaxeli.qrcodemanager.qr.QrCodeImageDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddQrViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeRepository : QrCodeRepository {
        val added = mutableListOf<Pair<String, String>>()
        private val items = MutableStateFlow<List<QrCodeEntity>>(emptyList())

        override fun observeAll(): Flow<List<QrCodeEntity>> = items
        override fun observeById(id: Long): Flow<QrCodeEntity?> = items.map { list -> list.firstOrNull { it.id == id } }
        override suspend fun add(name: String, value: String): Long {
            added += name to value
            return added.size.toLong()
        }
        override suspend fun rename(id: Long, newName: String) = Unit
        override suspend fun delete(id: Long) = Unit
    }

    private class FakeDecoder(private val result: DecodeResult) : QrCodeImageDecoder {
        override suspend fun decode(uriString: String): DecodeResult = result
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
    fun defaultSourceIsImage() {
        val viewModel = AddQrViewModel(FakeRepository(), FakeDecoder(DecodeResult.NoQrCodeFound))
        assertEquals(InputSource.IMAGE, viewModel.uiState.value.source)
    }

    @Test
    fun saveTextModeStoresTrimmedNameAndValue() = runTest {
        val repo = FakeRepository()
        val viewModel = AddQrViewModel(repo, FakeDecoder(DecodeResult.NoQrCodeFound))

        viewModel.onSourceChange(InputSource.TEXT)
        viewModel.onNameChange("  Pass Navigo  ")
        viewModel.onTextValueChange("https://example.org/pass")
        assertTrue(viewModel.uiState.value.canSave)

        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.saved)
        assertEquals(listOf("Pass Navigo" to "https://example.org/pass"), repo.added)
    }

    @Test
    fun imageModeExtractsValueAndSavesOnlyValue() = runTest {
        val repo = FakeRepository()
        val viewModel = AddQrViewModel(repo, FakeDecoder(DecodeResult.Success("DECODED-123")))

        viewModel.onNameChange("Colis")
        viewModel.onSourceChange(InputSource.IMAGE)
        assertFalse(viewModel.uiState.value.canSave)

        viewModel.onImageSelected("content://media/picker/1")
        advanceUntilIdle()

        assertEquals("DECODED-123", viewModel.uiState.value.extractedImageValue)
        assertNull(viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.canSave)

        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.saved)
        assertEquals(listOf("Colis" to "DECODED-123"), repo.added)
    }

    @Test
    fun imageModeReportsErrorWhenNoQrFound() = runTest {
        val viewModel = AddQrViewModel(FakeRepository(), FakeDecoder(DecodeResult.NoQrCodeFound))

        viewModel.onSourceChange(InputSource.IMAGE)
        viewModel.onImageSelected("content://media/picker/2")
        advanceUntilIdle()

        assertEquals(AddQrError.NO_QR_FOUND, viewModel.uiState.value.error)
        assertEquals("", viewModel.uiState.value.extractedImageValue)
        assertFalse(viewModel.uiState.value.canSave)
    }

    @Test
    fun saveRejectsEmptyNameAndValue() = runTest {
        val viewModel = AddQrViewModel(FakeRepository(), FakeDecoder(DecodeResult.NoQrCodeFound))

        viewModel.save()
        assertEquals(AddQrError.EMPTY_NAME, viewModel.uiState.value.error)

        viewModel.onNameChange("Test")
        viewModel.save()
        assertEquals(AddQrError.EMPTY_VALUE, viewModel.uiState.value.error)
    }
}
