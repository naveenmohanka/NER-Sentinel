package com.kiit.nersentinel.network

import android.content.Context
import com.kiit.nersentinel.BuildConfig
import java.util.UUID

/** An installation-scoped pseudonym. Never use hardware identifiers. */
object InstallationId {
    @Synchronized
    fun get(context: Context): String {
        val prefs = context.getSharedPreferences("report_installation", Context.MODE_PRIVATE)
        return prefs.getString("id", null) ?: run {
            val prefix = if (BuildConfig.FIELD_TEST) "FIELD-TEST-" else "installation-"
            val id = prefix + UUID.randomUUID()
            check(prefs.edit().putString("id", id).commit()) { "Cannot save installation ID" }
            id
        }
    }
}
