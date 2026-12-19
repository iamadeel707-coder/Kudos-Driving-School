package com.example.data.remote

import android.accounts.Account
import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.BuildConfig
import com.example.data.AllocationEngine
import com.example.data.model.Employee
import com.example.data.model.Inquiry
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

enum class DeliveryStatus {
    SENT,
    NEEDS_AUTH,
    NOT_CONFIGURED,
    FAILED
}

data class ChannelSendResult(
    val status: DeliveryStatus,
    val message: String,
    val pendingIntent: PendingIntent? = null
)

data class DispatchDeliveryReport(
    val employeeName: String,
    val employeePhone: String,
    val employeeEmail: String,
    val inquiryPostcode: String,
    val whatsappResult: ChannelSendResult,
    val emailResult: ChannelSendResult,
    val whatsappMessage: String,
    val emailSubject: String,
    val emailBody: String
) {
    val allSent: Boolean
        get() = whatsappResult.status == DeliveryStatus.SENT &&
            emailResult.status == DeliveryStatus.SENT

    val needsUserAction: Boolean
        get() = !allSent

    fun shortSummary(): String {
        val waLabel = when (whatsappResult.status) {
            DeliveryStatus.SENT -> "WhatsApp sent"
            DeliveryStatus.NOT_CONFIGURED -> "WhatsApp ready (tap to send)"
            DeliveryStatus.NEEDS_AUTH -> "WhatsApp needs auth"
            DeliveryStatus.FAILED -> "WhatsApp failed"
        }
        val mailLabel = when (emailResult.status) {
            DeliveryStatus.SENT -> "Gmail sent"
            DeliveryStatus.NEEDS_AUTH -> "Gmail needs sign-in"
            DeliveryStatus.NOT_CONFIGURED -> "Gmail not configured"
            DeliveryStatus.FAILED -> "Gmail failed"
        }
        return "$waLabel · $mailLabel"
    }
}

data class GmailAuthUiState(
    val isConnected: Boolean = false,
    val isChecking: Boolean = false,
    val statusText: String = "Not connected yet"
)

object DispatchMessageFormatter {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

    fun normalizeUkPhoneToE164Digits(raw: String): String {
        val digits = raw.filter(Char::isDigit)
        if (digits.isEmpty()) return ""
        val normalized = when {
            digits.startsWith("0044") && digits.length >= 13 -> "44" + digits.drop(4)
            digits.startsWith("44") && digits.length in 11..13 -> digits
            digits.startsWith("0") && digits.length in 10..11 -> "44" + digits.drop(1)
            else -> digits
        }
        return if (normalized.length in 10..15) normalized else ""
    }

    fun sanitizeHeaderValue(raw: String): String =
        raw.replace('\r', ' ').replace('\n', ' ').trim()

    fun isValidEmail(raw: String): Boolean {
        val cleaned = sanitizeHeaderValue(raw)
        return cleaned.length in 5..160 && EMAIL_REGEX.matches(cleaned)
    }

    fun buildWhatsAppText(
        employee: Employee,
        inquiry: Inquiry,
        distanceKm: Double,
        timeoutMinutes: Long
    ): String {
        val urgentTag = if (inquiry.urgent) " [URGENT]" else ""
        val distLabel = if (distanceKm > 0.0) AllocationEngine.formatDistance(distanceKm) else "Assigned"
        val notesLine = if (inquiry.notes.isNotBlank()) "\nNotes: ${inquiry.notes.trim()}" else ""
        return buildString {
            append("Kudos Driving School — New Inquiry$urgentTag\n")
            append("Hi ${employee.fullName},\n\n")
            append("A new student inquiry has been assigned to you:\n")
            append("Student: ${inquiry.studentName}\n")
            append("Phone: ${inquiry.phone}\n")
            append("Address: ${inquiry.address}, ${inquiry.postcode}\n")
            append("Area: ${inquiry.parsedArea.displayName}\n")
            append("Distance: $distLabel")
            append(notesLine)
            append("\n\nInstructions:\n")
            append("1. Open the Kudos Driving School app.\n")
            append("2. Tap ACCEPT INQUIRY or REJECT within ${timeoutMinutes} minutes.\n")
            append("3. Call the student promptly once accepted to arrange their first lesson.")
        }
    }

    fun buildEmailSubject(inquiry: Inquiry): String {
        val urgentPrefix = if (inquiry.urgent) "[URGENT] " else ""
        return sanitizeHeaderValue(
            "${urgentPrefix}Kudos Driving School Inquiry — ${inquiry.postcode} (${inquiry.studentName})"
        )
    }

    fun buildEmailBody(
        employee: Employee,
        inquiry: Inquiry,
        distanceKm: Double,
        timeoutMinutes: Long
    ): String = buildWhatsAppText(employee, inquiry, distanceKm, timeoutMinutes)
}

/**
 * Sends inquiry instructions automatically via:
 *  - Meta WhatsApp Business Cloud API (configured via AI Studio Secrets -> BuildConfig)
 *  - Official Gmail REST API (authorized via Google Identity Services OAuth2)
 *
 * Includes zero-permission one-tap fallbacks for opening WhatsApp (wa.me) and Gmail (mailto:).
 */
class InstructorMessagingService(
    private val context: Context,
    private val adminEmail: String = ""
) {
    // Plain client with NO logging interceptor so OAuth/Bearer tokens never appear in logcat.
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val _gmailAuthState = MutableStateFlow(GmailAuthUiState())
    val gmailAuthState: StateFlow<GmailAuthUiState> = _gmailAuthState.asStateFlow()

    @Volatile
    private var cachedGmailAccessToken: String? = null

    fun isWhatsAppApiConfigured(): Boolean {
        val phoneId = BuildConfig.WHATSAPP_PHONE_NUMBER_ID.trim()
        val token = BuildConfig.WHATSAPP_ACCESS_TOKEN.trim()
        return phoneId.matches(DIGITS_ONLY_REGEX) &&
            token.isNotBlank() &&
            !token.startsWith("MY_") &&
            !phoneId.startsWith("MY_")
    }

    private fun buildGmailAuthRequest(): AuthorizationRequest {
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(GMAIL_SEND_SCOPE)))
        val cleanEmail = DispatchMessageFormatter.sanitizeHeaderValue(adminEmail)
        if (DispatchMessageFormatter.isValidEmail(cleanEmail)) {
            builder.setAccount(Account(cleanEmail, GOOGLE_ACCOUNT_TYPE))
        }
        return builder.build()
    }

    /**
     * Silently checks whether the signed-in Google account already has gmail.send consent
     * and pre-warms the in-memory access token without popping up any UI prompt.
     */
    suspend fun checkGmailConnectionSilently() {
        if (!cachedGmailAccessToken.isNullOrBlank()) return
        try {
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .authorize(buildGmailAuthRequest())
                .await()
            if (!result.hasResolution() && !result.accessToken.isNullOrBlank()) {
                cachedGmailAccessToken = result.accessToken
                _gmailAuthState.value = GmailAuthUiState(
                    isConnected = true,
                    isChecking = false,
                    statusText = "Connected to Gmail"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Stay disconnected quietly until the admin explicitly taps Connect Gmail.
        }
    }

    /**
     * Checks whether the signed-in Google account has already granted gmail.send scope.
     * If consent is needed, returns the PendingIntent for launching the Google prompt.
     */
    suspend fun requestGmailAuthorization(): Result<PendingIntent?> {
        _gmailAuthState.value = _gmailAuthState.value.copy(isChecking = true)
        return try {
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .authorize(buildGmailAuthRequest())
                .await()
            if (result.hasResolution()) {
                _gmailAuthState.value = GmailAuthUiState(
                    isConnected = false,
                    isChecking = false,
                    statusText = "Approval required — finish Google prompt"
                )
                Result.success(result.pendingIntent)
            } else {
                cachedGmailAccessToken = result.accessToken
                val connected = !cachedGmailAccessToken.isNullOrBlank()
                _gmailAuthState.value = GmailAuthUiState(
                    isConnected = connected,
                    isChecking = false,
                    statusText = if (connected) "Connected to Gmail" else "No access token returned by Google"
                )
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val friendly = formatPlayServicesAuthError(e)
            _gmailAuthState.value = GmailAuthUiState(
                isConnected = false,
                isChecking = false,
                statusText = friendly
            )
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    fun handleGmailAuthorizationResult(resultCode: Int, data: Intent?): Result<Boolean> {
        if (resultCode != Activity.RESULT_OK && data == null) {
            _gmailAuthState.value = GmailAuthUiState(
                isConnected = false,
                isChecking = false,
                statusText = "Gmail approval cancelled"
            )
            return Result.success(false)
        }
        return try {
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            cachedGmailAccessToken = token
            val ok = !token.isNullOrBlank()
            _gmailAuthState.value = GmailAuthUiState(
                isConnected = ok,
                isChecking = false,
                statusText = if (ok) "Connected to Gmail" else "Google did not return a Gmail token"
            )
            Result.success(ok)
        } catch (e: Exception) {
            val friendly = formatPlayServicesAuthError(e)
            _gmailAuthState.value = GmailAuthUiState(
                isConnected = false,
                isChecking = false,
                statusText = friendly
            )
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun dispatchInquiryAssignment(
        employee: Employee,
        inquiry: Inquiry,
        distanceKm: Double,
        timeoutMinutes: Long
    ): DispatchDeliveryReport = coroutineScope {
        val waText = DispatchMessageFormatter.buildWhatsAppText(
            employee, inquiry, distanceKm, timeoutMinutes
        )
        val emailSubject = DispatchMessageFormatter.buildEmailSubject(inquiry)
        val emailBody = DispatchMessageFormatter.buildEmailBody(
            employee, inquiry, distanceKm, timeoutMinutes
        )

        val waDeferred = async { sendWhatsAppMessage(employee.phone, waText) }
        val emailDeferred = async { sendGmailMessage(employee.email, emailSubject, emailBody) }

        DispatchDeliveryReport(
            employeeName = employee.fullName,
            employeePhone = employee.phone,
            employeeEmail = employee.email,
            inquiryPostcode = inquiry.postcode,
            whatsappResult = waDeferred.await(),
            emailResult = emailDeferred.await(),
            whatsappMessage = waText,
            emailSubject = emailSubject,
            emailBody = emailBody
        )
    }

    suspend fun sendTestEmail(toEmail: String): ChannelSendResult {
        return sendGmailMessage(
            toEmail = toEmail,
            subject = "Kudos Driving School — Gmail Auto-Send Test",
            body = "Your Gmail sending connection is live! Instructors will automatically receive inquiry instructions from this account when assigned."
        )
    }

    suspend fun sendWhatsAppMessage(
        rawPhone: String,
        body: String
    ): ChannelSendResult = withContext(Dispatchers.IO) {
        if (!isWhatsAppApiConfigured()) {
            return@withContext ChannelSendResult(
                status = DeliveryStatus.NOT_CONFIGURED,
                message = "Add WHATSAPP_PHONE_NUMBER_ID & WHATSAPP_ACCESS_TOKEN in AI Studio Secrets for silent auto-send, or tap Open WhatsApp below."
            )
        }
        val recipientDigits = DispatchMessageFormatter.normalizeUkPhoneToE164Digits(rawPhone)
        if (recipientDigits.isBlank()) {
            return@withContext ChannelSendResult(
                status = DeliveryStatus.FAILED,
                message = "Instructor phone number is invalid for WhatsApp: $rawPhone"
            )
        }

        val phoneNumberId = BuildConfig.WHATSAPP_PHONE_NUMBER_ID.trim()
        val accessToken = BuildConfig.WHATSAPP_ACCESS_TOKEN.trim()
        val url = "https://graph.facebook.com/v21.0/$phoneNumberId/messages"

        val payload = JSONObject().apply {
            put("messaging_product", "whatsapp")
            put("recipient_type", "individual")
            put("to", recipientDigits)
            put("type", "text")
            put(
                "text",
                JSONObject().apply {
                    put("preview_url", false)
                    put("body", body.take(4096))
                }
            )
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $accessToken")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    ChannelSendResult(
                        status = DeliveryStatus.SENT,
                        message = "WhatsApp message sent to +$recipientDigits"
                    )
                } else {
                    val errText = response.body?.string()?.take(180).orEmpty()
                    ChannelSendResult(
                        status = DeliveryStatus.FAILED,
                        message = "WhatsApp API error (${response.code}): ${errText.ifBlank { response.message }}"
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ChannelSendResult(
                status = DeliveryStatus.FAILED,
                message = e.localizedMessage ?: "Network error sending WhatsApp message"
            )
        }
    }

    suspend fun sendGmailMessage(
        toEmail: String,
        subject: String,
        body: String
    ): ChannelSendResult {
        val cleanTo = DispatchMessageFormatter.sanitizeHeaderValue(toEmail)
        if (!DispatchMessageFormatter.isValidEmail(cleanTo)) {
            return ChannelSendResult(
                status = DeliveryStatus.FAILED,
                message = "Instructor email address is invalid: $toEmail"
            )
        }

        // Reuse the in-memory token first so consecutive assignments send immediately.
        var accessToken = cachedGmailAccessToken
        if (accessToken.isNullOrBlank()) {
            val tokenResult = fetchFreshGmailToken()
            if (tokenResult.token == null) {
                return tokenResult.errorResult!!
            }
            accessToken = tokenResult.token
        }

        val cleanSubject = DispatchMessageFormatter.sanitizeHeaderValue(subject)
        val encodedSubject = Base64.encodeToString(
            cleanSubject.toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP
        )
        val normalizedBody = body.replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\r\n")
        val cleanFrom = DispatchMessageFormatter.sanitizeHeaderValue(adminEmail)
        val rfc2822 = buildString {
            if (DispatchMessageFormatter.isValidEmail(cleanFrom)) {
                append("From: $cleanFrom\r\n")
            }
            append("To: $cleanTo\r\n")
            append("Subject: =?UTF-8?B?$encodedSubject?=\r\n")
            append("MIME-Version: 1.0\r\n")
            append("Content-Type: text/plain; charset=UTF-8\r\n")
            append("Content-Transfer-Encoding: 8bit\r\n")
            append("\r\n")
            append(normalizedBody)
        }
        val rawUrlSafe = Base64.encodeToString(
            rfc2822.toByteArray(StandardCharsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

        var result = executeGmailSendRequest(accessToken, rawUrlSafe, cleanTo)
        // If the cached token expired (HTTP 401), clear it, silently refresh once, and retry.
        if (result.retryWithFreshToken) {
            cachedGmailAccessToken = null
            val refresh = fetchFreshGmailToken()
            if (refresh.token != null) {
                result = executeGmailSendRequest(refresh.token, rawUrlSafe, cleanTo)
            } else {
                return refresh.errorResult!!
            }
        }
        if (result.sendResult.status == DeliveryStatus.SENT) {
            _gmailAuthState.value = GmailAuthUiState(
                isConnected = true,
                isChecking = false,
                statusText = "Connected to Gmail"
            )
        } else if (result.sendResult.status == DeliveryStatus.FAILED) {
            _gmailAuthState.value = _gmailAuthState.value.copy(
                isChecking = false,
                statusText = result.sendResult.message
            )
        }
        return result.sendResult
    }

    private data class GmailTokenAttempt(
        val token: String? = null,
        val errorResult: ChannelSendResult? = null
    )

    private data class GmailHttpOutcome(
        val sendResult: ChannelSendResult,
        val retryWithFreshToken: Boolean = false
    )

    private suspend fun fetchFreshGmailToken(): GmailTokenAttempt {
        val authCheck = try {
            Identity.getAuthorizationClient(context.applicationContext)
                .authorize(buildGmailAuthRequest())
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val friendly = formatPlayServicesAuthError(e)
            _gmailAuthState.value = GmailAuthUiState(
                isConnected = false,
                isChecking = false,
                statusText = friendly
            )
            return GmailTokenAttempt(
                errorResult = ChannelSendResult(
                    status = DeliveryStatus.NEEDS_AUTH,
                    message = friendly
                )
            )
        }

        if (authCheck.hasResolution()) {
            _gmailAuthState.value = GmailAuthUiState(
                isConnected = false,
                isChecking = false,
                statusText = "Approval required — tap Connect Gmail"
            )
            return GmailTokenAttempt(
                errorResult = ChannelSendResult(
                    status = DeliveryStatus.NEEDS_AUTH,
                    message = "Tap Connect Gmail to allow automatic emails from your Gmail account.",
                    pendingIntent = authCheck.pendingIntent
                )
            )
        }

        val token = authCheck.accessToken
        if (token.isNullOrBlank()) {
            _gmailAuthState.value = GmailAuthUiState(
                isConnected = false,
                isChecking = false,
                statusText = "Google did not return a Gmail token"
            )
            return GmailTokenAttempt(
                errorResult = ChannelSendResult(
                    status = DeliveryStatus.NEEDS_AUTH,
                    message = "Tap Connect Gmail to authorize automatic email sending."
                )
            )
        }

        cachedGmailAccessToken = token
        _gmailAuthState.value = GmailAuthUiState(
            isConnected = true,
            isChecking = false,
            statusText = "Connected to Gmail"
        )
        return GmailTokenAttempt(token = token)
    }

    private suspend fun executeGmailSendRequest(
        accessToken: String,
        rawUrlSafe: String,
        cleanTo: String
    ): GmailHttpOutcome = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("raw", rawUrlSafe)
        val request = Request.Builder()
            .url(GMAIL_SEND_ENDPOINT)
            .addHeader("Authorization", "Bearer $accessToken")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    GmailHttpOutcome(
                        ChannelSendResult(
                            status = DeliveryStatus.SENT,
                            message = "Email sent via Gmail to $cleanTo"
                        )
                    )
                } else {
                    val rawBody = response.body?.string().orEmpty()
                    val parsed = parseGmailError(response.code, rawBody, response.message)
                    when {
                        response.code == 401 -> GmailHttpOutcome(
                            sendResult = ChannelSendResult(
                                status = DeliveryStatus.NEEDS_AUTH,
                                message = "Gmail session expired. Tap Connect Gmail to reconnect."
                            ),
                            retryWithFreshToken = true
                        )
                        response.code == 403 && parsed.needsScopeReconnect -> {
                            cachedGmailAccessToken = null
                            _gmailAuthState.value = GmailAuthUiState(
                                isConnected = false,
                                isChecking = false,
                                statusText = "Gmail send permission needed"
                            )
                            GmailHttpOutcome(
                                ChannelSendResult(
                                    status = DeliveryStatus.NEEDS_AUTH,
                                    message = parsed.userMessage
                                )
                            )
                        }
                        else -> GmailHttpOutcome(
                            ChannelSendResult(
                                status = DeliveryStatus.FAILED,
                                message = parsed.userMessage
                            )
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GmailHttpOutcome(
                ChannelSendResult(
                    status = DeliveryStatus.FAILED,
                    message = e.localizedMessage ?: "Network error sending email via Gmail"
                )
            )
        }
    }

    private data class ParsedGmailError(
        val userMessage: String,
        val needsScopeReconnect: Boolean = false
    )

    private fun parseGmailError(httpCode: Int, rawBody: String, fallback: String): ParsedGmailError {
        val extracted = try {
            val errObj = JSONObject(rawBody).optJSONObject("error")
            val msg = errObj?.optString("message").orEmpty()
            val reason = errObj?.optJSONArray("errors")
                ?.optJSONObject(0)
                ?.optString("reason")
                .orEmpty()
            msg to reason
        } catch (_: Exception) {
            "" to ""
        }
        val msg = extracted.first.ifBlank { fallback.ifBlank { "HTTP $httpCode" } }
        val reason = extracted.second
        val lower = (msg + " " + reason).lowercase()

        return when {
            lower.contains("has not been used in project") ||
                lower.contains("gmail api") && lower.contains("disabled") ||
                lower.contains("servicedisabled") ||
                reason.equals("accessNotConfigured", ignoreCase = true) -> ParsedGmailError(
                userMessage = "Gmail API is disabled in Google Cloud Console. Enable 'Gmail API' for project gen-lang-client-0406465937, then try again."
            )
            lower.contains("insufficient") ||
                reason.equals("insufficientPermissions", ignoreCase = true) -> ParsedGmailError(
                userMessage = "Gmail send permission is missing. Tap Connect Gmail and allow 'Send email on your behalf'.",
                needsScopeReconnect = true
            )
            else -> ParsedGmailError(
                userMessage = "Gmail API error ($httpCode): ${msg.take(220)}"
            )
        }
    }

    private fun formatPlayServicesAuthError(e: Exception): String {
        if (e is ApiException) {
            return when (e.statusCode) {
                10 -> "Google OAuth config mismatch (code 10). Check app package & SHA-1 in Google Cloud Console."
                16 -> "Gmail approval cancelled."
                7 -> "Network error contacting Google. Check internet connection."
                else -> "Gmail sign-in error (code ${e.statusCode}): ${e.localizedMessage ?: "Try again."}"
            }
        }
        return e.localizedMessage ?: "Gmail authorization failed."
    }

    companion object {
        const val GMAIL_SEND_SCOPE = "https://www.googleapis.com/auth/gmail.send"
        private const val GOOGLE_ACCOUNT_TYPE = "com.google"
        private const val GMAIL_SEND_ENDPOINT = "https://gmail.googleapis.com/gmail/v1/users/me/messages/send"
        private val DIGITS_ONLY_REGEX = Regex("^[0-9]{6,25}$")

        fun openWhatsAppChat(context: Context, rawPhone: String, message: String): Boolean {
            val digits = DispatchMessageFormatter.normalizeUkPhoneToE164Digits(rawPhone)
            if (digits.isBlank()) return false
            val uri = Uri.Builder()
                .scheme("https")
                .authority("wa.me")
                .appendPath(digits)
                .appendQueryParameter("text", message)
                .build()
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }

        fun openGmailCompose(context: Context, toEmail: String, subject: String, body: String): Boolean {
            val cleanTo = DispatchMessageFormatter.sanitizeHeaderValue(toEmail)
            if (!DispatchMessageFormatter.isValidEmail(cleanTo)) return false
            val mailtoUri = Uri.parse("mailto:${Uri.encode(cleanTo)}")
            val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanTo))
                putExtra(Intent.EXTRA_SUBJECT, DispatchMessageFormatter.sanitizeHeaderValue(subject))
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }

        fun openEnableGmailApiConsole(context: Context): Boolean {
            val uri = Uri.parse(
                "https://console.cloud.google.com/apis/library/gmail.googleapis.com?project=gen-lang-client-0406465937"
            )
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }
}
