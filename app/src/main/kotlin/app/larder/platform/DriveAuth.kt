package app.larder.platform

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.larder.data.OpFailed
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Signs in to Google Drive through Google Play services, which knows Larder by its package name and signing key (see
 * docs/google-drive.md). No password or long-lived key is ever seen or stored here: Play services holds them.
 */
class DriveAuth(private val ctx: Context) {
    /** Thrown when Google needs you to pick an account or agree. */
    class NeedsYou(val ask: PendingIntent) : Exception("Sign in to Google Drive again")

    private val client = Identity.getAuthorizationClient(ctx)
    private val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive"))).build()

    suspend fun token(refused: String? = null): String {
        if (refused != null) runCatching { GoogleAuthUtil.clearToken(ctx, refused) } // else the same stale one comes back
        val r = suspendCancellableCoroutine<AuthorizationResult> { c ->
            client.authorize(request).addOnSuccessListener { c.resume(it) }.addOnFailureListener { c.resumeWithException(OpFailed(explain(it))) }
        }
        r.pendingIntent?.takeIf { r.hasResolution() }?.let { throw NeedsYou(it) }
        return r.accessToken ?: throw OpFailed("Google didn't give Larder access")
    }

    /** The answer to [NeedsYou]. Null means you backed out. */
    fun finish(data: Intent?): String? = try {
        client.getAuthorizationResultFromIntent(data).accessToken
    } catch (e: ApiException) {
        if (e.statusCode == 16 || e.statusCode == 12501) null else throw OpFailed(explain(e))
    }

    private fun explain(e: Exception): String = when ((e as? ApiException)?.statusCode) {
        10 -> "Google doesn't know this app yet. Finish the Google Cloud setup first"
        7 -> "No internet connection"
        else -> "Google sign-in failed: ${e.message}"
    }
}
