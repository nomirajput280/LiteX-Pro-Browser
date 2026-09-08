package com.litex.pro.browser

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.webkit.PermissionRequest
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.litex.pro.data.BrowserDataStore

/** Bridges WebView media permissions to Android runtime permissions plus an app-level per-site decision. */
object BrowserPermissionBridge {
    private var pending: PermissionRequest? = null
    private var pendingResources: Array<String> = emptyArray()
    private var pendingHost = ""
    private var pendingAndroidPermissions: List<String> = emptyList()
    private var promptListener: ((host: String, types: List<String>, decide: (Boolean) -> Unit) -> Unit)? = null
    private const val REQUEST_CODE = 731

    fun setPromptListener(listener: ((String, List<String>, (Boolean) -> Unit) -> Unit)?) {
        promptListener = listener
    }

    fun request(activity: Activity, request: PermissionRequest, host: String) {
        val permissions = buildList {
            if (request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) add(Manifest.permission.CAMERA)
            if (request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) add(Manifest.permission.RECORD_AUDIO)
        }
        if (permissions.isEmpty() || host.isBlank()) { request.deny(); return }

        BrowserDataStore.getInstance(activity).incrementPermissionPrompt()
        val store = SitePermissionStore.getInstance(activity)
        val types = permissions.map { it.substringAfterLast('.').lowercase() }
        if (types.all { store.isAllowed(host, it) } && permissions.all { ContextCompat.checkSelfPermission(activity, it) == PackageManager.PERMISSION_GRANTED }) {
            request.grant(request.resources)
            return
        }

        pending = request
        pendingResources = request.resources
        pendingHost = host
        pendingAndroidPermissions = permissions

        val listener = promptListener
        if (listener == null) {
            request.deny()
            clearPending()
        } else {
            listener(host, types) { allowed -> onSiteDecision(activity, allowed) }
        }
    }

    private fun onSiteDecision(activity: Activity, allowed: Boolean) {
        val req = pending ?: return
        if (!allowed) {
            req.deny()
            clearPending()
            return
        }
        val missing = pendingAndroidPermissions.filter { ContextCompat.checkSelfPermission(activity, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(activity, missing.toTypedArray(), REQUEST_CODE)
        } else {
            grantAndRemember(activity, req)
            clearPending()
        }
    }

    private fun grantAndRemember(activity: Activity, request: PermissionRequest) {
        request.grant(pendingResources)
        val store = SitePermissionStore.getInstance(activity)
        pendingResources.forEach { resource ->
            val type = when (resource) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> "camera"
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> "microphone"
                else -> "web"
            }
            store.setAllowed(pendingHost, type, true)
        }
    }

    fun onResult(activity: Activity, requestCode: Int, grantResults: IntArray) {
        if (requestCode != REQUEST_CODE) return
        val req = pending ?: return
        val ok = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        if (ok) grantAndRemember(activity, req) else req.deny()
        clearPending()
    }

    private fun clearPending() {
        pending = null
        pendingResources = emptyArray()
        pendingHost = ""
        pendingAndroidPermissions = emptyList()
    }
}
