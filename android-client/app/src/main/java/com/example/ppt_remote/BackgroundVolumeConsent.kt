package com.example.ppt_remote

import android.content.Context
import android.content.SharedPreferences

internal object BackgroundVolumeConsent {
    const val KEY = "disclosure_v2_accepted"

    fun preferences(context: Context): SharedPreferences =
        context.getSharedPreferences("background_volume_consent", Context.MODE_PRIVATE)

    fun isGranted(context: Context): Boolean = preferences(context).getBoolean(KEY, false)

    fun hasDecision(context: Context): Boolean = preferences(context).contains(KEY)

    fun recordDecision(context: Context, agreed: Boolean) {
        preferences(context).edit().putBoolean(KEY, agreed).apply()
    }
}
