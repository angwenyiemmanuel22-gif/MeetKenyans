package com.meetkenyans.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Purple = Color(0xFF6728A5)
private val Pink = Color(0xFFFF4F91)
private val Ink = Color(0xFF241B2F)
private val Soft = Color(0xFFFFF5FA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MeetKenyansApp() }
    }
}

@Composable
fun MeetKenyansApp() {
    var showWelcome by remember { mutableStateOf(true) }
    var authenticated by remember { mutableStateOf(false) }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Purple,
            secondary = Pink,
            background = Soft,
            surface = Color.White
        )
    ) {
        when {
            showWelcome -> WelcomeScreen { showWelcome = false }
            authenticated -> VerificationPendingScreen()
            else -> AccountScreen(onAuthenticated = { authenticated = true })
        }
    }
}

@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Purple, Color(0xFF9A3BB5), Pink)
                )
            )
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("♥", fontSize = 76.sp, color = Color.White)
            Spacer(Modifier.height(18.dp))
            Text(
                "Meet Kenyans",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(10.dp))
            Text("Meet. Connect. Discover.", fontSize = 17.sp, color = Color.White)
            Spacer(Modifier.height(45.dp))
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Purple
                )
            ) {
                Text("Get started", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(18.dp))
            Text("For adults aged 18 and above", color = Color.White, fontSize = 13.sp)
        }
    }
}

@Composable
fun AccountScreen(onAuthenticated: () -> Unit) {
    val scope = rememberCoroutineScope()

    var isRegister by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("Male") }
    var nationality by remember { mutableStateOf("Kenyan") }
    var residenceCountry by remember { mutableStateOf("Kenya") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Soft)
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(22.dp))
        Text("♥", fontSize = 48.sp, color = Pink)
        Text(
            if (isRegister) "Create your account" else "Welcome back",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )
        Text("Meet. Connect. Discover.", color = Color.Gray)

        Text(
            "Connection check: ${SupabaseClient.configurationSummary}",
            color = Color.Gray,
            fontSize = 11.sp
        )

        Spacer(Modifier.height(22.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email address") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (isRegister) {
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = dateOfBirth,
                onValueChange = { dateOfBirth = it },
                label = { Text("Date of birth (YYYY-MM-DD)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Text(
                "Gender",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                fontWeight = FontWeight.SemiBold
            )

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Male", "Female", "Prefer not to say").forEach { option ->
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = gender == option,
                            onClick = { gender = option }
                        )
                        Text(option, fontSize = 11.sp)
                    }
                }
            }

            OutlinedTextField(
                value = nationality,
                onValueChange = { nationality = it },
                label = { Text("Nationality") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = residenceCountry,
                onValueChange = { residenceCountry = it },
                label = { Text("Current country of residence") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Text(
                "You must be 18 or older to create an account.",
                color = Color.Gray,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (message.isNotBlank()) {
            Text(
                message,
                color = if (
                    message.startsWith("Error:") ||
                    message.startsWith("Configuration error:") ||
                    message.startsWith("App initialization error:")
                ) Color.Red else Purple,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            )
        }

        Spacer(Modifier.height(18.dp))

        Button(
            onClick = {
                if (email.isBlank() || password.length < 6) {
                    message = "Enter a valid email and a password of at least 6 characters."
                } else if (
                    isRegister &&
                    (
                        dateOfBirth.isBlank() ||
                        !dateOfBirth.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) ||
                        nationality.isBlank() ||
                        residenceCountry.isBlank()
                    )
                ) {
                    message = "Complete all profile fields. Use YYYY-MM-DD for date of birth."
                } else if (SupabaseClient.configurationProblem() != null) {
                    message = "Configuration error: ${SupabaseClient.configurationProblem()}"
                } else {
                    busy = true
                    message = ""

                    scope.launch {
                        try {
                            if (isRegister) {
                                AuthRepository.register(
                                    email.trim(),
                                    password,
                                    dateOfBirth.trim(),
                                    gender,
                                    nationality.trim(),
                                    residenceCountry.trim()
                                )
                                message = "Registration submitted. Check your email for a confirmation link before signing in."
                            } else {
                                AuthRepository.login(email.trim(), password)
                                onAuthenticated()
                            }
                        } catch (e: LinkageError) {
                            message = "App initialization error: ${e.cause?.message ?: e.message ?: e.javaClass.simpleName}"
                        } catch (e: Exception) {
                            message = "Error: ${e.message ?: "Please try again."}"
                        } finally {
                            busy = false
                        }
                    }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (busy) "Please wait..."
                else if (isRegister) "Create account"
                else "Sign in"
            )
        }

        TextButton(
            onClick = {
                isRegister = !isRegister
                message = ""
            }
        ) {
            Text(
                if (isRegister) "Already have an account? Sign in"
                else "New here? Create an account"
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun VerificationPendingScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Soft)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("♥", fontSize = 64.sp, color = Pink)
        Spacer(Modifier.height(18.dp))
        Text(
            "Account signed in",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Identity verification is required before you can use Discover, Likes or Chats. Identity verification has not been connected yet. Your account is not verified.",
            color = Color.DarkGray
        )
        Spacer(Modifier.height(18.dp))
        Text("Meet Kenyans", color = Purple, fontWeight = FontWeight.Bold)
    }
}
