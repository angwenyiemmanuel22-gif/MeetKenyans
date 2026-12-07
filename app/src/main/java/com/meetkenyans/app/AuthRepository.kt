
package com.meetkenyans.app

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.user.UserSession

object AuthRepository {

    suspend fun register(
        email: String,
        password: String
    ) {
        SupabaseClient.client.auth.signUpWith(Email) {
            this.email = email
            this.password = password
        }
    }

    suspend fun login(
        email: String,
        password: String
    ): UserSession? {
        SupabaseClient.client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }

        return SupabaseClient.client.auth.currentSessionOrNull()
    }

    suspend fun logout() {
        SupabaseClient.client.auth.signOut()
    }
}
