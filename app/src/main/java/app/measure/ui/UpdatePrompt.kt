package app.measure.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.measure.R
import app.measure.update.UpdateInfo
import app.measure.update.Updater
import kotlinx.coroutines.launch

private enum class Step { OFFER, DOWNLOADING, NEEDS_PERMISSION, FAILED }

/** Checks for a newer release once per launch and offers to install it. */
@Composable
fun UpdatePrompt() {
    val context = LocalContext.current
    val updater = remember { Updater(context.applicationContext) }
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var step by remember { mutableStateOf(Step.OFFER) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { info = updater.check() }

    val update = info ?: return
    fun start() {
        if (!updater.canInstall()) {
            step = Step.NEEDS_PERMISSION
            updater.openInstallPermissionSettings()
            return
        }
        step = Step.DOWNLOADING
        scope.launch {
            val apk = updater.download(update)
            if (apk == null) step = Step.FAILED else { updater.install(apk); info = null }
        }
    }

    AlertDialog(
        onDismissRequest = { if (step != Step.DOWNLOADING) info = null },
        title = { Text(stringResource(R.string.update_title)) },
        text = {
            when (step) {
                Step.OFFER -> Text(stringResource(R.string.update_body, update.versionName))
                Step.DOWNLOADING -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.update_downloading))
                }
                Step.NEEDS_PERMISSION -> Text(stringResource(R.string.update_permission))
                Step.FAILED -> Text(stringResource(R.string.update_failed))
            }
        },
        confirmButton = {
            if (step != Step.DOWNLOADING) {
                TextButton(onClick = ::start) {
                    Text(stringResource(if (step == Step.OFFER) R.string.update_now else R.string.update_retry))
                }
            }
        },
        dismissButton = {
            if (step != Step.DOWNLOADING) TextButton(onClick = { info = null }) { Text(stringResource(R.string.update_later)) }
        },
    )
}
