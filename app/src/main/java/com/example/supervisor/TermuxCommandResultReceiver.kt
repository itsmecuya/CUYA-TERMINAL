package com.example.supervisor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.CuyaApplication
import com.example.core.EnvRedactor
import com.example.core.PendingIpcRegistry
import com.example.core.TermuxCommandResult
import com.example.core.TermuxContracts
import com.example.data.model.ActivityType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives official Termux RunCommandService execution result bundles via PendingIntent.
 * Enforces single-use cryptographic nonce verification (PendingIpcRegistry) to block
 * forged or replayed callbacks, and redacts any credentials before logging.
 */
class TermuxCommandResultReceiver : BroadcastReceiver() {

    companion object {
        const val EXTRA_LABEL = "cuya_command_label"
        const val EXTRA_PROJECT_ID = "cuya_project_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val nonce = intent.getStringExtra(TermuxContracts.EXTRA_CALLBACK_NONCE)
        val verifiedEntry = PendingIpcRegistry.consumeAndValidate(nonce) ?: run {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val app = context.applicationContext as? CuyaApplication ?: return@launch
                    app.container.repository.logActivity(
                        type = ActivityType.SYSTEM,
                        title = "Rejected unverified IPC callback",
                        detail = "Missing, expired, or replayed callback nonce.",
                        isError = true
                    )
                } finally {
                    pending.finish()
                }
            }
            return
        }

        val result = TermuxCommandResult.fromIntent(intent) ?: return
        val safeLabel = EnvRedactor.redact(verifiedEntry.label)
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? CuyaApplication ?: return@launch
                val summary = buildString {
                    append("exit=${result.exitCode}")
                    if (!result.errorMessage.isNullOrBlank()) {
                        append(" • err=${result.errorMessage}")
                    } else if (result.stdout.isNotBlank()) {
                        append(" • ${result.stdout.lineSequence().first()}")
                    } else if (result.stderr.isNotBlank()) {
                        append(" • ${result.stderr.lineSequence().first()}")
                    }
                }
                app.container.repository.logActivity(
                    type = ActivityType.COMMAND,
                    title = "IPC Result: $safeLabel",
                    detail = EnvRedactor.redact(summary),
                    projectId = verifiedEntry.projectId,
                    isError = !result.isSuccess
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
