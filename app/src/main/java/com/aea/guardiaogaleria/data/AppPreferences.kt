package com.aea.guardiaogaleria.data

import android.content.Context
import android.net.Uri

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("guardiao_preferences", Context.MODE_PRIVATE)

    var sourceTree: Uri?
        get() = prefs.getString("source_tree", null)?.let(Uri::parse)
        set(value) { prefs.edit().putString("source_tree", value?.toString()).apply() }

    var trashTree: Uri?
        get() = prefs.getString("trash_tree", null)?.let(Uri::parse)
        set(value) { prefs.edit().putString("trash_tree", value?.toString()).apply() }

    var logTree: Uri?
        get() = prefs.getString("log_tree", null)?.let(Uri::parse)
        set(value) { prefs.edit().putString("log_tree", value?.toString()).apply() }

    var simulation: Boolean
        get() = prefs.getBoolean("simulation", true)
        set(value) { prefs.edit().putBoolean("simulation", value).apply() }

    var onboardingComplete: Boolean
        get() = prefs.getBoolean("onboarding_complete", false)
        set(value) { prefs.edit().putBoolean("onboarding_complete", value).apply() }
}
