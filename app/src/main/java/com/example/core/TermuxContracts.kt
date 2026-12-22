package com.example.core

import android.content.Intent
import android.os.Bundle
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/**
 * Official upstream Termux integration constants & engine mode definitions.
 * Verified against https://github.com/termux/termux-app (RunCommandService & TermuxConstants).
 *
 * NOTE: When compiled inside a full termux/termux-app fork, replace string constants
 * with direct references to com.termux.shared.termux.TermuxConstants.
 */
object TermuxContracts {
    const val UPSTREAM_REPO_URL = "https://github.com/termux/termux-app"
    const val UPSTREAM_AUDITED_HEAD_SHA = "e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d"
    const val UPSTREAM_VERSION_NAME = "0.118.0"
    const val UPSTREAM_VERSION_CODE = 118
    const val UPSTREAM_AGP_VERSION = "8.13.2"
    const val UPSTREAM_NDK_VERSION = "29.0.14206865"
    const val UPSTREAM_COMPILE_SDK = 36
    const val UPSTREAM_TARGET_SDK = 28
    const val UPSTREAM_MIN_SDK = 21

    const val TERMUX_PACKAGE_NAME = "com.termux"
    const val TERMUX_API_PACKAGE_NAME = "com.termux.api"
    const val TERMUX_BOOT_PACKAGE_NAME = "com.termux.boot"

    const val RUN_COMMAND_SERVICE_CLASS = "com.termux.app.RunCommandService"
    const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    const val PERMISSION_RUN_COMMAND = "com.termux.permission.RUN_COMMAND"

    // Official Termux RunCommandService Intent Extras
    const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
    const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
    const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
    const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
    const val EXTRA_SESSION_ACTION = "com.termux.RUN_COMMAND_SESSION_ACTION"
    const val EXTRA_COMMAND_LABEL = "com.termux.RUN_COMMAND_COMMAND_LABEL"
    const val EXTRA_PENDING_INTENT = "com.termux.RUN_COMMAND_PENDING_INTENT"
    const val EXTRA_RESULT_BUNDLE = "result"

    // Internal anti-forgery / anti-replay token for PendingIntent callbacks
    const val EXTRA_CALLBACK_NONCE = "cuya_callback_nonce"

    // Official Result Bundle keys (Termux >= 0.109)
    const val RESULT_STDOUT = "stdout"
    const val RESULT_STDERR = "stderr"
    const val RESULT_EXIT_CODE = "exitCode"
    const val RESULT_ERR = "err"
    const val RESULT_ERRMSG = "errmsg"

    const val TERMUX_HOME_PATH = "/data/data/com.termux/files/home"
    const val TERMUX_PREFIX_PATH = "/data/data/com.termux/files/usr"
    const val TERMUX_BIN_PATH = "/data/data/com.termux/files/usr/bin"

    // Session actions for RunCommandService
    const val SESSION_ACTION_SWITCH_NEW_AND_OPEN = "0"
    const val SESSION_ACTION_KEEP_CURRENT_OPEN = "1"
    const val SESSION_ACTION_SWITCH_NEW_NO_OPEN = "2"
    const val SESSION_ACTION_KEEP_CURRENT_NO_OPEN = "3"
}

/**
 * Strictly separates the three runtime modes so External IPC and Android Fallback
 * are never misrepresented as an embedded native Termux fork runtime.
 */
enum class RuntimeEngineMode(
    val shortLabel: String,
    val displayLabel: String,
    val isEmbeddedNative: Boolean,
    val isNativeTermux: Boolean,
    val supportsTermuxPackages: Boolean
) {
    NATIVE_TERMUX_FORK(
        shortLabel = "TERMUX NATIVE",
        displayLabel = "Native Termux Engine (Embedded Fork)",
        isEmbeddedNative = true,
        isNativeTermux = true,
        supportsTermuxPackages = true
    ),
    EXTERNAL_TERMUX_IPC(
        shortLabel = "TERMUX IPC",
        displayLabel = "External Termux via RUN_COMMAND IPC (Not Embedded)",
        isEmbeddedNative = false,
        isNativeTermux = false,
        supportsTermuxPackages = true
    ),
    ANDROID_POSIX_FALLBACK(
        shortLabel = "FALLBACK SHELL",
        displayLabel = "Fallback: Android /system/bin/sh (NOT Termux)",
        isEmbeddedNative = false,
        isNativeTermux = false,
        supportsTermuxPackages = false
    )
}

data class PendingIpcEntry(
    val nonce: String,
    val label: String,
    val projectId: String?,
    val expiresAtMillis: Long
)

/**
 * Single-use, expiring cryptographic nonce registry preventing forged or replayed
 * RunCommandService PendingIntent callbacks.
 */
object PendingIpcRegistry {
    private const val TTL_MILLIS = 5 * 60 * 1000L
    private val random = SecureRandom()
    private val pending = ConcurrentHashMap<String, PendingIpcEntry>()

    fun issue(label: String, projectId: String?, nowMillis: Long = System.currentTimeMillis()): PendingIpcEntry {
        pruneExpired(nowMillis)
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        val nonce = bytes.joinToString("") { "%02x".format(it) }
        val entry = PendingIpcEntry(
            nonce = nonce,
            label = EnvRedactor.redact(label),
            projectId = projectId,
            expiresAtMillis = nowMillis + TTL_MILLIS
        )
        pending[nonce] = entry
        return entry
    }

    fun consumeAndValidate(nonce: String?, nowMillis: Long = System.currentTimeMillis()): PendingIpcEntry? {
        if (nonce.isNullOrBlank()) return null
        val entry = pending.remove(nonce) ?: return null
        return if (nowMillis <= entry.expiresAtMillis) entry else null
    }

    fun activeCount(nowMillis: Long = System.currentTimeMillis()): Int {
        pruneExpired(nowMillis)
        return pending.size
    }

    fun clear() {
        pending.clear()
    }

    private fun pruneExpired(nowMillis: Long) {
        pending.entries.removeIf { it.value.expiresAtMillis < nowMillis }
    }
}

data class TermuxCommandResult(
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val errorCode: Int = 0,
    val errorMessage: String? = null
) {
    val isSuccess: Boolean
        get() = errorCode == 0 && exitCode == 0

    fun redacted(): TermuxCommandResult = copy(
        stdout = EnvRedactor.redact(stdout),
        stderr = EnvRedactor.redact(stderr),
        errorMessage = errorMessage?.let { EnvRedactor.redact(it) }
    )

    companion object {
        fun fromIntent(intent: Intent?): TermuxCommandResult? {
            val bundle: Bundle = intent?.getBundleExtra(TermuxContracts.EXTRA_RESULT_BUNDLE) ?: return null
            return fromBundle(bundle)
        }

        fun fromBundle(bundle: Bundle): TermuxCommandResult {
            return TermuxCommandResult(
                stdout = bundle.getString(TermuxContracts.RESULT_STDOUT).orEmpty(),
                stderr = bundle.getString(TermuxContracts.RESULT_STDERR).orEmpty(),
                exitCode = bundle.getInt(TermuxContracts.RESULT_EXIT_CODE, -1),
                errorCode = bundle.getInt(TermuxContracts.RESULT_ERR, 0),
                errorMessage = bundle.getString(TermuxContracts.RESULT_ERRMSG)
            ).redacted()
        }
    }
}

data class TermuxCompatibilityReport(
    val engineMode: RuntimeEngineMode,
    val termuxInstalled: Boolean,
    val termuxApiInstalled: Boolean,
    val termuxBootInstalled: Boolean,
    val runCommandPermissionGranted: Boolean,
    val termuxHomeReadable: Boolean,
    val termuxHomeWritable: Boolean,
    val termuxPrefixAccessible: Boolean,
    val embeddedJniPtyAvailable: Boolean,
    val embeddedBootstrapAvailable: Boolean,
    val packageIdMatchesTermuxPrefix: Boolean,
    val appTargetSdk: Int,
    val execveTargetSdkWarning: Boolean
)
