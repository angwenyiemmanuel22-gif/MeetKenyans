
package com.meetkenyans.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.handleDeeplinks
import com.google.i18n.phonenumbers.PhoneNumberUtil
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private val Purple = Color(0xFF6728A5)
private val Pink = Color(0xFFFF4F91)
private val Ink = Color(0xFF241B2F)
private val Soft = Color(0xFFFFF5FA)

data class CountryInfo(
    val code: String,
    val name: String,
    val callingCode: String
)

private fun getInternationalCountries(): List<CountryInfo> {
    val phoneUtil = PhoneNumberUtil.getInstance()

    return Locale.getISOCountries()
        .mapNotNull { code ->
            val name = Locale("", code).displayCountry
            val callingCode = phoneUtil.getCountryCodeForRegion(code)

            if (name.isBlank() || callingCode <= 0) {
                null
            } else {
                CountryInfo(
                    code = code,
                    name = name,
                    callingCode = "+$callingCode"
                )
            }
        }
        .distinctBy { it.code }
        .sortedBy { it.name.lowercase(Locale.ROOT) }
}

private fun isValidPhoneNumber(number: String, region: String): Boolean {
    return try {
        val phoneUtil = PhoneNumberUtil.getInstance()
        val parsedNumber = phoneUtil.parse(number, region)
        phoneUtil.isValidNumber(parsedNumber)
    } catch (_: Exception) {
        false
    }
}

private fun latestEligibleBirthDate(): Calendar {
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        add(Calendar.YEAR, -18)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
}

private fun formatBirthDate(millis: Long): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(millis)
}

class MainActivity : ComponentActivity() {

    private val authenticationComplete = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        processAuthenticationLink(intent)

        setContent {
            MeetKenyansApp(
                authenticated = authenticationComplete.value,
                onAuthenticated = {
                    authenticationComplete.value = true
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processAuthenticationLink(intent)
    }

    private fun processAuthenticationLink(intent: Intent) {
        if (intent.data == null) return

        try {
            SupabaseClient.client.handleDeeplinks(intent) {
                runOnUiThread {
                    authenticationComplete.value = true
                }
            }
        } catch (e: Exception) {
            android.util.Log.e(
                "MeetKenyans",
                "Authentication link processing failed",
                e
            )
        } catch (e: LinkageError) {
            android.util.Log.e(
                "MeetKenyans",
                "Authentication library error",
                e
            )
        }
    }
}

@Composable
fun MeetKenyansApp(
    authenticated: Boolean,
    onAuthenticated: () -> Unit
) {
    var showWelcome by remember { mutableStateOf(!authenticated) }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Purple,
            secondary = Pink,
            background = Soft,
            surface = Color.White
        )
    ) {
        when {
            authenticated -> VerificationPendingScreen()
            showWelcome -> WelcomeScreen {
                showWelcome = false
            }
            else -> AccountScreen(
                onAuthenticated = onAuthenticated
            )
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

            Text(
                "Meet. Connect. Discover.",
                fontSize = 17.sp,
                color = Color.White
            )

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

            Text(
                "For adults aged 18 and above",
                color = Color.White,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
fun CountryPickerField(
    label: String,
    selectedCountry: CountryInfo?,
    countries: List<CountryInfo>,
    showCallingCode: Boolean = false,
    onSelected: (CountryInfo) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selectedCountry?.let {
                if (showCallingCode) {
                    "${it.name} (${it.callingCode})"
                } else {
                    it.name
                }
            } ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text("Choose a country") },
            trailingIcon = {
                Text("▼", color = Purple)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = true
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { showDialog = true }
        )
    }

    if (showDialog) {
        CountryPickerDialog(
            label = label,
            countries = countries,
            showCallingCode = showCallingCode,
            onDismiss = { showDialog = false },
            onSelected = {
                onSelected(it)
                showDialog = false
            }
        )
    }
}

@Composable
fun CountryPickerDialog(
    label: String,
    countries: List<CountryInfo>,
    showCallingCode: Boolean,
    onDismiss: () -> Unit,
    onSelected: (CountryInfo) -> Unit
) {
    var search by remember { mutableStateOf("") }

    val filteredCountries = remember(search, countries) {
        countries.filter {
            it.name.contains(search, ignoreCase = true) ||
                it.code.contains(search, ignoreCase = true) ||
                it.callingCode.contains(search)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Select $label")
        },
        text = {
            Column {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search countries") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp)
                ) {
                    items(filteredCountries) { country ->
                        val displayName = if (showCallingCode) {
                            "${country.name} (${country.callingCode})"
                        } else {
                            country.name
                        }

                        Text(
                            text = displayName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelected(country)
                                }
                                .padding(
                                    vertical = 12.dp,
                                    horizontal = 8.dp
                                ),
                            color = Ink
                        )

                        HorizontalDivider()
                    }
                }

                if (filteredCountries.isEmpty()) {
                    Text(
                        "No matching country found.",
                        modifier = Modifier.padding(12.dp),
                        color = Color.Gray
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(onAuthenticated: () -> Unit) {
    val scope = rememberCoroutineScope()

    val countries = remember {
        getInternationalCountries()
    }

    var isRegister by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("Male") }

    var nationality by remember { mutableStateOf<CountryInfo?>(null) }
    var residenceCountry by remember { mutableStateOf<CountryInfo?>(null) }
    var phoneNumber by remember { mutableStateOf("") }

    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val latestBirthDate = remember { latestEligibleBirthDate() }
    val latestBirthMillis = latestBirthDate.timeInMillis
    val latestBirthYear = latestBirthDate.get(Calendar.YEAR)

    val datePickerState = rememberDatePickerState(
        yearRange = 1900..latestBirthYear,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                return utcTimeMillis <= latestBirthMillis
            }
        }
    )

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            dateOfBirth = formatBirthDate(it)
                        }
                        showDatePicker = false
                    },
                    enabled = datePickerState.selectedDateMillis != null
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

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
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            )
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
                onValueChange = {},
                readOnly = true,
                label = { Text("Date of birth") },
                placeholder = { Text("Choose your date of birth") },
                trailingIcon = {
                    TextButton(onClick = { showDatePicker = true }) {
                        Text("Calendar")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            TextButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.align(Alignment.Start)
            ) {
                Text("Choose date from calendar")
            }

            Text(
                "You must be at least 18 years old.",
                color = Color.Gray,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(12.dp))

            Text(
                "Gender",
                modifier = Modifier.fillMaxWidth(),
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

            Spacer(Modifier.height(12.dp))

            CountryPickerField(
                label = "Nationality",
                selectedCountry = nationality,
                countries = countries,
                onSelected = { nationality = it }
            )

            Spacer(Modifier.height(10.dp))

            CountryPickerField(
                label = "Current country of residence",
                selectedCountry = residenceCountry,
                countries = countries,
                onSelected = { residenceCountry = it }
            )

            Spacer(Modifier.height(18.dp))

            Text(
                "Phone number",
                modifier = Modifier.fillMaxWidth(),
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = residenceCountry?.callingCode ?: "",
                onValueChange = {},
                readOnly = true,
                label = { Text("Country calling code (automatic)") },
                placeholder = {
                    Text("Select your country of residence first")
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = phoneNumber,
                onValueChange = {
                    phoneNumber = it.filter { character ->
                        character.isDigit() || character.isWhitespace()
                    }
                },
                label = { Text("Phone number") },
                placeholder = { Text("Enter your phone number") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone
                )
            )

            Text(
                "The calling code follows your current country of residence automatically. Enter your number without the country calling code.",
                color = Color.Gray,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 5.dp)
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
                        nationality == null ||
                        residenceCountry == null ||
                        phoneNumber.isBlank()
                    )
                ) {
                    message = "Complete all fields and select your nationality and country of residence."
                } else if (
                    isRegister &&
                    !isValidPhoneNumber(
                        phoneNumber.trim(),
                        residenceCountry!!.code
                    )
                ) {
                    message = "Enter a valid phone number for your selected country of residence."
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
                                    dateOfBirth,
                                    gender,
                                    nationality!!.name,
                                    residenceCountry!!.name,
                                    residenceCountry!!.callingCode,
                                    phoneNumber.trim()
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

        Text(
            "Meet Kenyans",
            color = Purple,
            fontWeight = FontWeight.Bold
        )
    }
}
