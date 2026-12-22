package io.github.erdnaxeli.qrcodemanager

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.erdnaxeli.qrcodemanager.data.QrCodeEntity
import io.github.erdnaxeli.qrcodemanager.ui.theme.QrCodeManagerTheme

class QrWidgetConfigurationActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val repository = (application as QrCodeManagerApplication).container.repository
        setContent {
            QrCodeManagerTheme {
                val qrCodes by repository.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
                QrWidgetConfigurationScreen(
                    qrCodes = qrCodes,
                    onQrCodeSelected = ::finishConfiguration,
                )
            }
        }
    }

    private fun finishConfiguration(qrId: Long, showName: Boolean) {
        QrCodeWidgetProvider.saveQrId(this, appWidgetId, qrId)
        QrCodeWidgetProvider.saveShowName(this, appWidgetId, showName)
        sendBroadcast(
            Intent(this, QrCodeWidgetProvider::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(appWidgetId)),
        )
        setResult(
            Activity.RESULT_OK,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
        )
        finish()
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun QrWidgetConfigurationScreen(
    qrCodes: List<QrCodeEntity>,
    onQrCodeSelected: (Long, Boolean) -> Unit,
) {
    var showName by rememberSaveable { mutableStateOf(true) }
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.qr_widget_configuration_title)) })
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showName = !showName }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = showName,
                    onCheckedChange = { showName = it },
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.qr_widget_show_name))
            }
            if (qrCodes.isEmpty()) {
                Text(
                    text = stringResource(R.string.qr_widget_empty_list),
                    modifier = Modifier.padding(24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(qrCodes, key = { it.id }) { qrCode ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onQrCodeSelected(qrCode.id, showName) },
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(text = qrCode.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = qrCode.value,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
