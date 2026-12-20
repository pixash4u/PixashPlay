package com.example.online

import android.content.Context
import android.content.ContextWrapper
import android.app.Activity
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

object OnlineFirebaseHolder {

    @Volatile
    private var initializedApp: FirebaseApp? = null

    fun isConfigured(context: Context): Boolean {
        val appContext = context.applicationContext
        val googleAppId = resolveStringResource(appContext, "google_app_id")
        val apiKey = resolveStringResource(appContext, "google_api_key")
        val projectId = resolveStringResource(appContext, "project_id")
        return googleAppId.isNotBlank() && apiKey.isNotBlank() && projectId.isNotBlank()
    }

    fun getWebClientId(context: Context): String? =
        resolveStringResource(context.applicationContext, "default_web_client_id")
            .takeIf { it.isNotBlank() }

    fun getProjectId(context: Context): String? =
        resolveStringResource(context.applicationContext, "project_id")
            .takeIf { it.isNotBlank() }

    @Synchronized
    fun getOrInitApp(context: Context): FirebaseApp? {
        val appContext = context.applicationContext
        initializedApp?.let { return it }
        if (!isConfigured(appContext)) return null
        return runCatching {
            val existing = FirebaseApp.getApps(appContext).firstOrNull()
            if (existing != null) {
                initializedApp = existing
                existing
            } else {
                val options = FirebaseOptions.fromResource(appContext) ?: return null
                FirebaseApp.initializeApp(appContext, options)?.also { initializedApp = it }
            }
        }.getOrNull()
    }

    fun getAuth(context: Context): FirebaseAuth? {
        val app = getOrInitApp(context) ?: return null
        return runCatching { FirebaseAuth.getInstance(app) }.getOrNull()
    }

    fun getFirestore(context: Context): FirebaseFirestore? {
        val app = getOrInitApp(context) ?: return null
        val customDbId = resolveStringResource(context.applicationContext, "firestore_database_id")
        return runCatching {
            val db = if (customDbId.isNotBlank()) {
                FirebaseFirestore.getInstance(app, customDbId)
            } else {
                FirebaseFirestore.getInstance(app)
            }
            runCatching {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
                db.firestoreSettings = settings
            }
            db
        }.getOrNull()
    }

    private fun resolveStringResource(context: Context, name: String): String {
        val resId = context.resources.getIdentifier(name, "string", context.packageName)
        if (resId == 0) return ""
        return runCatching { context.getString(resId).trim() }.getOrDefault("")
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
