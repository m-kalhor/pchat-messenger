package com.pchat.app

import android.content.Context

/** 1.31: the direct build has no store; it updates itself from the server (see ApkInstall). */
object StoreUpdate {
    const val SUPPORTED = false
    data class State(val available: Boolean, val downloaded: Boolean = false, val code: Long = 0L)
    suspend fun check(ctx: Context): State? = null
    fun open(ctx: Context, downloaded: Boolean, page: String): Boolean = false
}
