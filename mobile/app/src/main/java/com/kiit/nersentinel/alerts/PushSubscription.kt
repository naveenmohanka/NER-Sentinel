package com.kiit.nersentinel.alerts

import android.content.Context
import com.kiit.nersentinel.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

object PushSubscription {
    private const val topic = "ner_sentinel_pilot"
    private fun prefs(context: Context) =
        context.getSharedPreferences("pilot_push", Context.MODE_PRIVATE)

    fun available(context: Context): Boolean = !BuildConfig.FIELD_TEST && FirebaseApp.getApps(context).isNotEmpty()
    fun enabled(context: Context): Boolean = prefs(context).getBoolean("enabled", false)

    fun pending(context: Context): Boolean = prefs(context).getBoolean("pending", false)

    fun set(context: Context, enabled: Boolean, done: (Boolean) -> Unit) {
        if (!available(context)) { done(false); return }
        val p = prefs(context)
        p.edit().putBoolean("enabled", enabled).putBoolean("pending", true).apply()
        val messaging = FirebaseMessaging.getInstance()
        val task = if (enabled) messaging.subscribeToTopic(topic) else messaging.unsubscribeFromTopic(topic)
        task.addOnCompleteListener { result ->
            if (result.isSuccessful && PushSubscription.enabled(context) == enabled) p.edit().putBoolean("pending", false).apply()
            done(result.isSuccessful)
        }
    }

    fun retry(context: Context) {
        if (available(context) && prefs(context).getBoolean("pending", false)) {
            set(context, enabled(context)) { }
        }
    }
}
