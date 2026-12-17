
package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val AUTH_REDIRECT_URL = "meetkenyans://login-callback"

object AuthRepository {

    suspend fun register(
        email: String,
        password: String,
        dateOfBirth: String,
        gender: String,
        nationality: String,
        residenceCountry: String,
        phoneCountryCode: String,
        phoneNumber: String
    ) {
        SupabaseClient.client.auth.signUpWith(
            Email,
            redirectUrl = AUTH_REDIRECT_URL
        ) {
            this.email = email
            this.password = password

            data = buildJsonObject {
                put("date_of_birth", dateOfBirth)
                put("gender", gender)
                put("nationality", nationality)
                put("residence_country", residenceCountry)
                put("phone_country_code", phoneCountryCode)
                put("phone_number", phoneNumber)
                put("full_phone_number", "$phoneCountryCode$phoneNumber")
            }
        }
    }

    suspend fun login(email: String, password: String) {
        SupabaseClient.client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    fun hasSavedSession(): Boolean {
        return SupabaseClient.client.auth.currentSessionOrNull() != null
    }

    suspend fun logout() {
        SupabaseClient.client.auth.signOut()
    }
}
