package io.github.erdnaxeli.qrcodemanager

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.erdnaxeli.qrcodemanager.QrCodeWidgetProvider
import io.github.erdnaxeli.qrcodemanager.ui.add.AddQrScreen
import io.github.erdnaxeli.qrcodemanager.ui.add.AddQrViewModel
import io.github.erdnaxeli.qrcodemanager.ui.collection.CollectionScreen
import io.github.erdnaxeli.qrcodemanager.ui.collection.CollectionViewModel
import io.github.erdnaxeli.qrcodemanager.ui.detail.QrDetailScreen
import io.github.erdnaxeli.qrcodemanager.ui.detail.QrDetailViewModel
import io.github.erdnaxeli.qrcodemanager.ui.theme.QrCodeManagerTheme
import kotlinx.coroutines.flow.first

class MainActivity : ComponentActivity() {
    private var pendingWidgetQrId by mutableLongStateOf(-1L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as QrCodeManagerApplication).container
        pendingWidgetQrId = intent.getLongExtra(QrCodeWidgetProvider.EXTRA_QR_ID, -1L)
        setContent {
            QrCodeManagerTheme {
                QrCodeNavHost(
                    container = container,
                    initialQrId = pendingWidgetQrId,
                    onInitialQrIdHandled = ::clearPendingWidgetQrId,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingWidgetQrId = intent.getLongExtra(QrCodeWidgetProvider.EXTRA_QR_ID, -1L)
    }

    private fun clearPendingWidgetQrId() {
        intent.removeExtra(QrCodeWidgetProvider.EXTRA_QR_ID)
        pendingWidgetQrId = -1L
    }
}

private object Routes {
    const val COLLECTION = "collection"
    const val ADD = "add"
    const val DETAIL = "detail/{qrId}"
    const val ARG_QR_ID = "qrId"

    fun detail(qrId: Long): String = "detail/$qrId"
}

@Composable
private fun QrCodeNavHost(
    container: AppContainer,
    initialQrId: Long,
    onInitialQrIdHandled: () -> Unit,
) {
    val navController = rememberNavController()
    val startDestination = remember {
        if (initialQrId > 0L) Routes.detail(initialQrId) else Routes.COLLECTION
    }
    val currentBackStackEntryState = navController.currentBackStackEntryAsState()
    val currentBackStackEntry = currentBackStackEntryState.value
    val requestedQrIsVisible = initialQrId <= 0L ||
        (currentBackStackEntry?.destination?.route == Routes.DETAIL &&
            currentBackStackEntry?.arguments?.getLong(Routes.ARG_QR_ID) == initialQrId)

    LaunchedEffect(initialQrId) {
        if (initialQrId > 0L) {
            val isAlreadyAtTarget = navController.currentBackStackEntry?.let { entry ->
                entry.destination.route == Routes.DETAIL &&
                    entry.arguments?.getLong(Routes.ARG_QR_ID) == initialQrId
            } == true
            if (!isAlreadyAtTarget && navController.currentBackStackEntry != null) {
                navController.navigate(Routes.detail(initialQrId)) {
                    popUpTo(navController.graph.id)
                    launchSingleTop = true
                }
            }
            navController.currentBackStackEntryFlow.first { entry ->
                entry.destination.route == Routes.DETAIL &&
                    entry.arguments?.getLong(Routes.ARG_QR_ID) == initialQrId
            }
            snapshotFlow {
                currentBackStackEntryState.value?.let { entry ->
                    entry.destination.route == Routes.DETAIL &&
                        entry.arguments?.getLong(Routes.ARG_QR_ID) == initialQrId
                } == true
            }.first { it }
            onInitialQrIdHandled()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
        ) {
            composable(Routes.COLLECTION) {
                val viewModel: CollectionViewModel = viewModel(
                    factory = CollectionViewModel.factory(container.repository),
                )
                CollectionScreen(
                    viewModel = viewModel,
                    onQrClick = { qrId -> navController.navigate(Routes.detail(qrId)) },
                    onAddClick = { navController.navigate(Routes.ADD) },
                )
            }

            composable(Routes.ADD) {
                val viewModel: AddQrViewModel = viewModel(
                    factory = AddQrViewModel.factory(
                        repository = container.repository,
                        imageDecoder = container.qrCodeImageDecoder,
                    ),
                )
                AddQrScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(
                    navArgument(Routes.ARG_QR_ID) { type = NavType.LongType },
                ),
            ) { backStackEntry ->
                val qrId = backStackEntry.arguments?.getLong(Routes.ARG_QR_ID) ?: return@composable
                val viewModel: QrDetailViewModel = viewModel(
                    factory = QrDetailViewModel.factory(
                        qrId = qrId,
                        repository = container.repository,
                        generator = container.qrCodeGenerator,
                    ),
                )
                QrDetailScreen(
                    viewModel = viewModel,
                    onNavigateBack = {
                        if (!navController.popBackStack()) {
                            navController.navigate(Routes.COLLECTION) {
                                launchSingleTop = true
                            }
                        }
                    },
                )
            }
        }
        if (!requestedQrIsVisible) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {}
        }
    }
}
