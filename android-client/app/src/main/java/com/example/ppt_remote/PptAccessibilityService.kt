package com.example.ppt_remote

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.content.SharedPreferences
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class PptAccessibilityService : AccessibilityService() {

    private val consentPreferences by lazy { BackgroundVolumeConsent.preferences(this) }
    private val consentListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == BackgroundVolumeConsent.KEY) updateKeyFiltering()
    }
    private val interceptedKeys = mutableSetOf<Int>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        consentPreferences.registerOnSharedPreferenceChangeListener(consentListener)
        updateKeyFiltering()
    }

    override fun onDestroy() {
        consentPreferences.unregisterOnSharedPreferenceChangeListener(consentListener)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false

        val command = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> "ACTION_SEND_NEXT"
            KeyEvent.KEYCODE_VOLUME_DOWN -> "ACTION_SEND_PREV"
            else -> return false
        }

        // Keep the down and up events paired even if the remote stops mid-press.
        if (event.action == KeyEvent.ACTION_UP) return interceptedKeys.remove(event.keyCode)
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (event.repeatCount != 0) return event.keyCode in interceptedKeys
        if (!BackgroundVolumeConsent.isGranted(this) || !PresentationService.isRunning) return false

        interceptedKeys.add(event.keyCode)
        startService(Intent(this, PresentationService::class.java).apply { action = command })
        return true
    }

    private fun updateKeyFiltering() {
        val info = serviceInfo
        val filterKeys = AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        info.flags = if (BackgroundVolumeConsent.isGranted(this)) {
            info.flags or filterKeys
        } else {
            info.flags and filterKeys.inv()
        }
        serviceInfo = info
    }
}
