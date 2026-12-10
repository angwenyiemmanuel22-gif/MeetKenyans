package com.meetkenyans.app

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage

object SupabaseClient {
    private val supabaseUrl = BuildConfig.SUPABASE_URL.trim()
    private val publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()

    val configurationSummary: String
        get() = "URL: ${if (supabaseUrl.isBlank()) "MISSING" else "present"} | Publishable key: ${if (publishableKey.isBlank()) "MISSING" else "present"}"

    fun configurationProblem(): String? {
        if (supabaseUrl.isBlank()) return "Supabase URL is missing from this APK build."
        if (!supabaseUrl.startsWith("https://")) return "Supabase URL must start with https://."
        if (publishableKey.isBlank()) return "Supabase publishable key is missing from this APK build."
        return null
    }

    val client by lazy {
        val problem = configurationProblem()
        check(problem == null) { problem ?: "Supabase configuration is invalid." }

        createSupabaseClient(
            supabaseUrl = supabaseUrl,
            supabaseKey = publishableKey
        ) {
            install(Auth) {
                host = "login-callback"
                scheme = "meetkenyans"
            }
            install(Postgrest)
            install(Realtime)
            install(Storage)
        }
    }
}
