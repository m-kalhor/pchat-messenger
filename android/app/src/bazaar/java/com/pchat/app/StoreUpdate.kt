package com.pchat.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.farsitel.bazaar.updater.BazaarUpdater
import com.farsitel.bazaar.updater.InstallDownloadedUpdateResult
import com.farsitel.bazaar.updater.NewVersionState
import com.farsitel.bazaar.updater.NewVersionStateResult
import com.farsitel.bazaar.updater.UpdateResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 1.31: updates of the Café Bazaar build, through Bazaar's own SDK (com.github.cafebazaar:BazaarUpdater).
 * The app never downloads or installs an APK itself: it asks the Bazaar app on the phone whether a newer
 * version exists (or is already downloaded by Bazaar), and opens Bazaar's update / install screen for it.
 */
object StoreUpdate {
    const val SUPPORTED = true

    /** What Bazaar on this phone says: null = it could not tell (not installed, too old, no answer). */
    data class State(val available: Boolean, val downloaded: Boolean = false, val code: Long = 0L)

    suspend fun check(ctx: Context): State? {
        val app = ctx.applicationContext
        newVersionState(app)?.let { return it }
        return lastUpdateState(app)
    }

    /** Bazaar 30.1+: NO_NEW_VERSION / NEW_VERSION_AVAILABLE / NEW_VERSION_DOWNLOADED. */
    private suspend fun newVersionState(ctx: Context): State? {
        val d = CompletableDeferred<State?>()
        try {
            BazaarUpdater.getNewVersionState(ctx, Engine.scope) { r ->
                d.complete(
                    when (r) {
                        is NewVersionStateResult.Result -> when (r.getState()) {
                            NewVersionState.NO_NEW_VERSION -> State(false)
                            NewVersionState.NEW_VERSION_AVAILABLE -> State(true)
                            NewVersionState.NEW_VERSION_DOWNLOADED -> State(true, downloaded = true)
                            else -> null
                        }
                        else -> null
                    }
                )
            }
        } catch (e: Exception) { return null }
        return withTimeoutOrNull(8000) { d.await() }
    }

    /** Older Bazaar: the version code it has for this app. */
    private suspend fun lastUpdateState(ctx: Context): State? {
        val d = CompletableDeferred<State?>()
        try {
            BazaarUpdater.getLastUpdateState(ctx, Engine.scope) { r ->
                d.complete(
                    when (r) {
                        is UpdateResult.NeedUpdate -> State(true, code = r.getTargetVersionCode())
                        is UpdateResult.AlreadyUpdated -> State(false)
                        else -> null
                    }
                )
            }
        } catch (e: Exception) { return null }
        return withTimeoutOrNull(8000) { d.await() }
    }

    /**
     * Opens the update in Bazaar: its install screen when Bazaar already downloaded the new version
     * (one tap), else Sepan's page in Bazaar with its «به‌روزرسانی» button; the web page when Bazaar is
     * not installed. Call it from a visible screen (an Activity context).
     */
    fun open(ctx: Context, downloaded: Boolean, page: String): Boolean {
        if (downloaded) {
            try {
                BazaarUpdater.installDownloadedUpdate(ctx) { r ->
                    if (r is InstallDownloadedUpdateResult.Error) openPage(ctx, page)
                }
                return true
            } catch (e: Exception) { }
        }
        return openPage(ctx, page)
    }

    private fun openPage(ctx: Context, page: String): Boolean {
        try { BazaarUpdater.updateApplication(ctx); return true } catch (e: Exception) { }
        return try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(page)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } catch (e: Exception) { false }
    }
}
