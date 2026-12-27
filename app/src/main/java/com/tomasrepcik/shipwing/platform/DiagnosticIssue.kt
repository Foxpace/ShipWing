package com.tomasrepcik.shipwing.platform

import com.tomasrepcik.shipwing.platform.network.GOOGLE_API_SERVICES
import com.tomasrepcik.shipwing.platform.network.GOOGLE_ERROR_REASONS
import kotlinx.serialization.Serializable

@Serializable
@ConsistentCopyVisibility
data class DiagnosticIssue private constructor(
    val operation: String?,
    val code: AppErrorCode,
    val diagnosticMessage: String,
    val causeType: String?,
    val context: Map<String, String>,
    val isRetryable: Boolean,
    val sourceLocation: String? = null,
) {
    companion object {
        internal fun from(error: AppError, operation: String?) = DiagnosticIssue(
            operation = (operation ?: error.context["operation"])?.takeIf { it in OPERATIONS },
            code = error.code,
            diagnosticMessage = "Operation failed",
            causeType = error.cause?.javaClass?.simpleName,
            context = error.context.filter { (key, value) -> isSafeDiagnosticValue(key, value) },
            isRetryable = error.isRetryable,
            sourceLocation = error.cause?.stackTrace?.firstOrNull {
                it.className.startsWith("com.tomasrepcik.shipwing.")
            }?.let { "${it.className}.${it.methodName}:${it.lineNumber}" },
        )
    }
}

fun AppError.toDiagnosticIssue(operation: String? = null) = DiagnosticIssue.from(this, operation)

internal fun DiagnosticIssue.message(): String = buildString {
    append(ERROR_PREFIX)
    operation?.let { append(" operation=").append(it) }
    append(" code=").append(code.name)
    append(" retryable=").append(isRetryable)
    append(" diagnostic=\"").append(diagnosticMessage).append('"')
    causeType?.let { append(" cause=").append(it) }
    if (context.isNotEmpty()) append(" context=").append(context)
}

private const val ERROR_PREFIX = "[SHIPWING_ERROR]"
// Only application-defined operations and reason codes can enter logs or saved diagnostics.
private val OPERATIONS = setOf(
    "APK download", "Google access token invalidation", "Google account authorization",
    "Google account profile lookup", "Google authorization revocation", "abandonInstallSession",
    "acknowledgeBuildNotification", "apkVerification", "appDetails", "cleanupDownloads", "cleanupHistory",
    "clearRejectedGoogleToken", "closeEncryptedApk", "connectGoogleAccount", "createNotificationChannel",
    "deleteDownloadedApk", "deleteExpiredApkFile", "discardUnstoredApkFiles", "downloadable APK lookup",
    "eraseAll", "googleAuthorization", "importServiceAccount", "installation", "loadAccounts",
    "loadAppIcon", "loadPendingNotifications", "lookupBuild", "manage app", "metadata refresh", "reportedBuilds",
    "metadataNetworkPolicy", "observeAccounts", "observeApps", "observePrivacySettings", "observeSettings",
    "openDatabase", "packageInstall", "privacyAuthentication", "privacyLockSettingAuthentication",
    "publishStoreAppBuildNotification", "readInstalledApps", "readNotificationApp", "readServiceAccount",
    "readServiceAccountFile", "recordApkSetNotInstallable", "recordInstallationHistory",
    "recordSuccessfulInstallation", "refreshAccount", "refreshInstalledApp", "refreshUninstalledApp",
    "rememberSelectedTrack", "removeAccount", "removeAccountApkFile", "restorePrivacySession",
    "restorePrivacySettings", "savePrivacySession", "saveSettings", "scheduleCleanup",
    "scheduleMetadataRefresh", "service account authorization",
)

private val APK_VERIFICATION_REASONS = setOf(
    "ANDROID_VERSION", "APK_FILE_AUTHENTICATION", "APK_SIGNATURE", "BASE_APK", "DEVICE_ABI",
    "DUPLICATE_SPLIT", "DYNAMIC_FEATURE", "EMPTY_SET", "GOOGLE_CERTIFICATE", "INSTALLED_CERTIFICATE",
    "MISSING_SPLIT", "PACKAGE_NAME", "SIZE_LIMIT", "SPLIT_SIGNERS", "VERSION_CODE",
)

private val GOOGLE_METHODS = setOf("apps.search", "apps.fetchReleaseFilterOptions", "generatedApks")
private val RESPONSE_REASONS = setOf("EMPTY_BODY", "INSTALLER_TIMEOUT")
private val BOOLEAN_KEYS = setOf("cancelled", "packageOperationCancelled", "reauthorizationRequired")

private fun isSafeDiagnosticValue(key: String, value: String): Boolean = when (key) {
    "operation" -> value in OPERATIONS
    "responseReason" -> value in RESPONSE_REASONS
    "storageReason" -> value == "MISSING_PASSPHRASE"
    "apkVerificationReason" -> value in APK_VERIFICATION_REASONS
    "googleReason" -> value in GOOGLE_ERROR_REASONS
    "googleService" -> value in GOOGLE_API_SERVICES
    "googleMethod" -> value in GOOGLE_METHODS
    "httpStatus" -> value.toIntOrNull() in HTTP_STATUS_CODES
    "googleStatusCode", "biometricErrorCode" -> value.toShortOrNull() != null
    in BOOLEAN_KEYS -> value.toBooleanStrictOrNull() != null
    else -> false
}

private val HTTP_STATUS_CODES = 100..599
