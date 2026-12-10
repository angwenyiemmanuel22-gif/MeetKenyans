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

private val Purple = Color(0xFFC2185B)
private val Pink = Color(0xFFF8BBD0)
private val Ink = Color(0xFF352334)
private val Soft = Color(0xFFFFF5FA)
private val DarkCard = Color.White
private val MutedText = Color(0xFF806D7A)
private val Gold = Color(0xFFD81B60)
private val KenyanRed = Color(0xFFC2185B)

data class CountryInfo(
    val code: String,
    val name: String,
    val callingCode: String
)

private fun getInternationalCountries(): List<CountryInfo> {
    val phoneUtil = PhoneNumberUtil.getInstance()

    return Locale.getISOCountries().mapNotNull { code ->
        val name = Locale("", code).displayCountry
        val callingCode = phoneUtil.getCountryCodeForRegion(code)

        if (name.isBlank() || callingCode <= 0) {
            null
        } else {
            CountryInfo(code, name, "+$callingCode")
        }
    }.distinctBy { it.code }
        .sortedBy { it.name.lowercase(Locale.ROOT) }
}

private fun isValidPhoneNumber(
    number: String,
    region: String
): Boolean {
    return try {
        val util = PhoneNumberUtil.getInstance()
        util.isValidNumber(util.parse(number, region))
    } catch (_: Exception) {
        false
    }
}

private fun latestEligibleBirthDate(): Calendar =
    Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        add(Calendar.YEAR, -18)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

private fun formatBirthDate(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(millis)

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
    var showWelcome by remember {
        mutableStateOf(!authenticated)
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Purple,
            onPrimary = Color.White,
            secondary = Pink,
            onSecondary = Ink,
            background = Soft,
            onBackground = Ink,
            surface = Color.White,
            onSurface = Ink,
            surfaceVariant = Color(0xFFFCE4EC),
            onSurfaceVariant = MutedText,
            outline = Color(0xFFE7C8D5),
            error = Color(0xFFB3261E)
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Soft
        ) {
            when {
                authenticated -> MainAppScreen()
                showWelcome -> WelcomeScreen {
                    showWelcome = false
                }
                else -> AccountScreen(
                    onAuthenticated = onAuthenticated
                )
            }
        }
    }
}

@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFFFFF5FA),
                        Color(0xFFFCE4EC),
                        Color(0xFFF8BBD0)
                    )
                )
            )
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("♥", fontSize = 76.sp, color = Purple)

            Spacer(Modifier.height(18.dp))

            Text(
                "Meet Kenyans",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Ink
            )

            Spacer(Modifier.height(10.dp))

            Text(
                "Meet. Connect. Discover.",
                fontSize = 17.sp,
                color = MutedText
            )

            Spacer(Modifier.height(45.dp))

            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KenyanRed,
                    contentColor = Color.White
                )
            ) {
                Text(
                    "Get started",
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(18.dp))

            Text(
                "For adults aged 18 and above",
                color = MutedText,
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
    var showDialog by remember {
        mutableStateOf(false)
    }

    Box(Modifier.fillMaxWidth()) {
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
            modifier = Modifier.fillMaxWidth()
        )

        Box(
            Modifier
                .matchParentSize()
                .clickable {
                    showDialog = true
                }
        )
    }

    if (showDialog) {
        CountryPickerDialog(
            label,
            countries,
            showCallingCode,
            onDismiss = {
                showDialog = false
            },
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
    var search by remember {
        mutableStateOf("")
    }

    val filtered = remember(search, countries) {
        countries.filter {
            it.name.contains(search, true) ||
                it.code.contains(search, true) ||
                it.callingCode.contains(search)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Select $label", color = Ink)
        },
        text = {
            Column {
                OutlinedTextField(
                    value = search,
                    onValueChange = {
                        search = it
                    },
                    label = {
                        Text("Search countries")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    Modifier.heightIn(max = 380.dp)
                ) {
                    items(filtered) { country ->
                        Text(
                            if (showCallingCode) {
                                "${country.name} (${country.callingCode})"
                            } else {
                                country.name
                            },
                            Modifier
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

                        HorizontalDivider(
                            color = Color(0xFFF1D5E0)
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    Text(
                        "No matching country found.",
                        Modifier.padding(12.dp),
                        color = MutedText
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        containerColor = DarkCard,
        titleContentColor = Ink,
        textContentColor = MutedText
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(onAuthenticated: () -> Unit) {
    val scope = rememberCoroutineScope()
    val countries = remember {
        getInternationalCountries()
    }

    var isRegister by remember {
        mutableStateOf(true)
    }
    var email by remember {
        mutableStateOf("")
    }
    var password by remember {
        mutableStateOf("")
    }
    var dateOfBirth by remember {
        mutableStateOf("")
    }
    var gender by remember {
        mutableStateOf("Male")
    }
    var nationality by remember {
        mutableStateOf<CountryInfo?>(null)
    }
    var residenceCountry by remember {
        mutableStateOf<CountryInfo?>(null)
    }
    var phoneNumber by remember {
        mutableStateOf("")
    }
    var message by remember {
        mutableStateOf("")
    }
    var busy by remember {
        mutableStateOf(false)
    }
    var showDatePicker by remember {
        mutableStateOf(false)
    }

    val latestBirthDate = remember {
        latestEligibleBirthDate()
    }
    val latestBirthMillis = latestBirthDate.timeInMillis
    val latestBirthYear = latestBirthDate.get(Calendar.YEAR)

    val datePickerState = rememberDatePickerState(
        yearRange = 1900..latestBirthYear,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(
                utcTimeMillis: Long
            ) = utcTimeMillis <= latestBirthMillis
        }
    )

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
            },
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
                TextButton(
                    onClick = {
                        showDatePicker = false
                    }
                ) {
                    Text("Cancel")
                }
            },
            colors = DatePickerDefaults.colors(
                containerColor = DarkCard
            )
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = DarkCard,
                    titleContentColor = Ink,
                    headlineContentColor = Ink,
                    weekdayContentColor = MutedText,
                    subheadContentColor = MutedText,
                    yearContentColor = Ink,
                    currentYearContentColor = Purple,
                    selectedYearContainerColor = KenyanRed,
                    selectedYearContentColor = Color.White,
                    dayContentColor = Ink,
                    selectedDayContainerColor = KenyanRed,
                    selectedDayContentColor = Color.White,
                    todayContentColor = Purple,
                    todayDateBorderColor = Purple
                )
            )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Soft)
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(22.dp))

        Text("♥", fontSize = 48.sp, color = Purple)

        Text(
            if (isRegister) "Create your account" else "Welcome back",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )

        Text(
            "Meet. Connect. Discover.",
            color = MutedText
        )

        Text(
            "Connection check: ${SupabaseClient.configurationSummary}",
            color = MutedText,
            fontSize = 11.sp
        )

        Spacer(Modifier.height(22.dp))

        OutlinedTextField(
            email,
            { email = it },
            label = { Text("Email address") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            )
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            password,
            { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (isRegister) {
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                dateOfBirth,
                {},
                readOnly = true,
                label = { Text("Date of birth") },
                placeholder = {
                    Text("Choose your date of birth")
                },
                trailingIcon = {
                    TextButton(
                        onClick = {
                            showDatePicker = true
                        }
                    ) {
                        Text("Calendar")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            TextButton(
                onClick = {
                    showDatePicker = true
                },
                modifier = Modifier.align(Alignment.Start)
            ) {
                Text("Choose date from calendar")
            }

            Text(
                "You must be at least 18 years old.",
                color = MutedText,
                fontSize = 12.sp
            )

            Spacer(Modifier.height(12.dp))

            Text(
                "Gender",
                Modifier.fillMaxWidth(),
                fontWeight = FontWeight.SemiBold,
                color = Ink
            )

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    "Male",
                    "Female",
                    "Prefer not to say"
                ).forEach { option ->
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = gender == option,
                            onClick = {
                                gender = option
                            }
                        )

                        Text(
                            option,
                            fontSize = 11.sp,
                            color = Ink
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            CountryPickerField(
                "Nationality",
                nationality,
                countries,
                onSelected = {
                    nationality = it
                }
            )

            Spacer(Modifier.height(10.dp))

            CountryPickerField(
                "Current country of residence",
                residenceCountry,
                countries,
                onSelected = {
                    residenceCountry = it
                }
            )

            Spacer(Modifier.height(18.dp))

            Text(
                "Phone number",
                Modifier.fillMaxWidth(),
                fontWeight = FontWeight.SemiBold,
                color = Ink
            )

            OutlinedTextField(
                value = residenceCountry?.callingCode ?: "",
                onValueChange = {},
                readOnly = true,
                label = {
                    Text("Country calling code (automatic)")
                },
                placeholder = {
                    Text("Select your country of residence first")
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                phoneNumber,
                {
                    phoneNumber = it.filter { ch ->
                        ch.isDigit() || ch.isWhitespace()
                    }
                },
                label = {
                    Text("Phone number")
                },
                placeholder = {
                    Text("Enter your phone number")
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone
                )
            )

            Text(
                "The calling code follows your current country of residence automatically. Enter your number without the country calling code.",
                color = MutedText,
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
                ) {
                    Color(0xFFB3261E)
                } else {
                    Purple
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            )
        }

        Spacer(Modifier.height(18.dp))

        Button(
            onClick = {
                if (email.isBlank() || password.length < 6) {
                    message =
                        "Enter a valid email and a password of at least 6 characters."
                } else if (
                    isRegister && (
                        dateOfBirth.isBlank() ||
                        nationality == null ||
                        residenceCountry == null ||
                        phoneNumber.isBlank()
                    )
                ) {
                    message =
                        "Complete all fields and select your nationality and country of residence."
                } else if (
                    isRegister &&
                    !isValidPhoneNumber(
                        phoneNumber.trim(),
                        residenceCountry!!.code
                    )
                ) {
                    message =
                        "Enter a valid phone number for your selected country of residence."
                } else if (
                    SupabaseClient.configurationProblem() != null
                ) {
                    message =
                        "Configuration error: ${SupabaseClient.configurationProblem()}"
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

                                message =
                                    "Registration submitted. Check your email for a confirmation link before signing in."
                            } else {
                                AuthRepository.login(
                                    email.trim(),
                                    password
                                )
                                onAuthenticated()
                            }
                        } catch (e: LinkageError) {
                            message =
                                "App initialization error: ${e.cause?.message ?: e.message ?: e.javaClass.simpleName}"
                        } catch (e: Exception) {
                            message =
                                "Error: ${e.message ?: "Please try again."}"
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
                if (busy) {
                    "Please wait..."
                } else if (isRegister) {
                    "Create account"
                } else {
                    "Sign in"
                }
            )
        }

        TextButton(
            onClick = {
                isRegister = !isRegister
                message = ""
            }
        ) {
            Text(
                if (isRegister) {
                    "Already have an account? Sign in"
                } else {
                    "New here? Create an account"
                }
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun MainAppScreen() {
    var page by remember { mutableStateOf<String?>(null) }
    var checkError by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }
    var chosenDocument by remember { mutableStateOf("National ID") }
    var selectedChatUserId by remember { mutableStateOf("") }
    var selectedChatDisplayName by remember { mutableStateOf("") }

    var profileSetupReturnPage by remember { mutableStateOf("home") }
    var returnAfterVerification by remember { mutableStateOf("home") }

    val scope = rememberCoroutineScope()

    fun markIntroSeenAndNavigate(destination: String) {
        scope.launch {
            try {
                ProfileRepository.markVerificationIntroSeen()
                page = destination
            } catch (e: Exception) {
                checkError = e.message
                    ?: "Could not save your choice. Please try again."
            }
        }
    }

    LaunchedEffect(retryKey) {
        page = null
        checkError = null

        try {
            val savedProfile = ProfileRepository.getCurrentProfile()

            page = when {
                savedProfile == null ||
                    savedProfile.interestedIn.isBlank() ||
                    !savedProfile.onboardingCompleted -> {
                    profileSetupReturnPage = "home"
                    "profile_setup"
                }

                !savedProfile.verificationIntroSeen -> {
                    returnAfterVerification = "home"
                    "verification_intro"
                }

                else -> "home"
            }
        } catch (e: Exception) {
            checkError = e.message
                ?: "Could not check your profile."
        }
    }

    val currentError = checkError

    if (currentError != null) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Soft)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "Unable to load your profile",
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = Ink
            )

            Spacer(Modifier.height(12.dp))
            Text(currentError, color = MutedText)
            Spacer(Modifier.height(20.dp))

            Button(onClick = { retryKey++ }) {
                Text("Try again")
            }
        }
        return
    }

    if (page == null) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Soft),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Gold)
                Spacer(Modifier.height(16.dp))
                Text("Checking your profile...", color = Ink)
            }
        }
        return
    }

    when (page) {
        "verification_intro" -> OptionalVerificationIntro(
            onSkip = {
                markIntroSeenAndNavigate(returnAfterVerification)
            },
            onNext = {
                markIntroSeenAndNavigate("document_choice")
            }
        )

        "document_choice" -> IdentityDocumentChoiceScreen(
            onBack = { page = "verification_intro" },
            onContinue = {
                chosenDocument = it
                page = "document_confirmation"
            }
        )

        "document_confirmation" -> IdentityDocumentConfirmationScreen(
            selectedDocument = chosenDocument,
            onBack = { page = "document_choice" },
            onDone = { page = returnAfterVerification }
        )

        "profile" -> ProfileScreen(
            onVerify = {
                returnAfterVerification = "profile"
                page = "verification_intro"
            },
            onHome = { page = "home" },
            onEditProfile = {
                profileSetupReturnPage = "profile"
                page = "profile_setup"
            },
            onManageBlockedUsers = { page = "blocked_users" }
        )

        "blocked_users" -> BlockedUsersScreen(
            onBack = { page = "profile" }
        )

        "profile_setup" -> ProfileSetupScreen(
            onSaved = {
                if (profileSetupReturnPage == "profile") {
                    page = "profile"
                } else {
                    returnAfterVerification = "home"
                    page = "verification_intro"
                }
            },
            onBack = {
                if (profileSetupReturnPage == "profile") {
                    page = "profile"
                }
            }
        )

        "messages" -> MessagingScreen(
            onBack = { page = "home" },
            onOpenConversation = { userId, displayName ->
                selectedChatUserId = userId
                selectedChatDisplayName = displayName
                page = "conversation"
            }
        )

        "conversation" -> ConversationScreen(
            otherUserId = selectedChatUserId,
            otherDisplayName = selectedChatDisplayName,
            onBack = { page = "messages" }
        )

        else -> MainHomeScreen(
            onOpenProfile = { page = "profile" },
            onVerify = {
                returnAfterVerification = "home"
                page = "verification_intro"
            },
            onOpenMessages = { page = "messages" }
        )
    }
}

@Composable
fun OptionalVerificationIntro(
    onSkip: () -> Unit,
    onNext: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Soft)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))

        Text("♥", fontSize = 64.sp, color = Purple)

        Spacer(Modifier.height(22.dp))

        Text(
            "Verify your identity",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "Identity verification is optional. Verified members receive a verification tick on their profile, helping others recognise that their identity has been checked.",
            color = MutedText
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "You can skip now and verify later from your profile. You will not receive a verification tick until the verification process is successfully completed.",
            color = MutedText,
            fontSize = 13.sp
        )

        Spacer(Modifier.weight(1f))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onSkip) {
                Text("Skip")
            }

            Button(onClick = onNext) {
                Text("Next")
            }
        }
    }
}

@Composable
fun IdentityDocumentChoiceScreen(
    onBack: () -> Unit,
    onContinue: (String) -> Unit
) {
    var selectedDocument by remember {
        mutableStateOf("National ID")
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Soft)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("Back")
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "Choose an identity document",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "Select the document you want to use. Available document types may depend on your country.",
            color = MutedText
        )

        Spacer(Modifier.height(18.dp))

        listOf(
            "National ID",
            "Passport",
            "Driving Licence"
        ).forEach { option ->
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clickable {
                        selectedDocument = option
                    },
                colors = CardDefaults.cardColors(
                    containerColor = if (
                        selectedDocument == option
                    ) {
                        Color(0xFFFCE4EC)
                    } else {
                        DarkCard
                    }
                )
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedDocument == option,
                        onClick = {
                            selectedDocument = option
                        }
                    )

                    Spacer(Modifier.width(10.dp))

                    Text(
                        option,
                        color = Ink,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "Secure document upload and selfie checks will be enabled after the identity verification provider is connected. No document is being collected on this screen yet.",
            color = MutedText,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(22.dp))

        Button(
            onClick = {
                onContinue(selectedDocument)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Continue")
        }
    }
}

@Composable
fun IdentityDocumentConfirmationScreen(
    selectedDocument: String,
    onBack: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Soft)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TextButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.Start)
        ) {
            Text("Back")
        }

        Spacer(Modifier.height(34.dp))

        Text(
            "Identity verification",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )

        Spacer(Modifier.height(18.dp))

        Text(
            "Your document selection is ready",
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = Ink
        )

        Spacer(Modifier.height(14.dp))

        Text(
            "Selected document: $selectedDocument",
            fontWeight = FontWeight.Bold,
            color = Purple
        )

        Spacer(Modifier.height(18.dp))

        Text(
            "The next step will be secure document capture and a selfie check.",
            color = MutedText
        )

        Spacer(Modifier.height(18.dp))

        Text(
            "Document upload is not available yet. Meet Kenyans has not collected or stored any identity document. This step will be activated after our verification provider is connected.",
            color = MutedText,
            fontSize = 13.sp
        )

        Spacer(Modifier.weight(1f))

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Finish")
        }
    }
}

/*
 * Home now opens the member discovery screen.
 * Profile and verification navigation remain connected to their existing routes.
 */
@Composable
fun MainHomeScreen(
    onOpenProfile: () -> Unit,
    onVerify: () -> Unit,
    onOpenMessages: () -> Unit
) {
    DiscoveryScreen(
        onOpenProfile = onOpenProfile,
        onVerify = onVerify,
        onOpenMessages = onOpenMessages
    )
}

@Composable
fun ProfileScreen(
    onVerify: () -> Unit,
    onHome: () -> Unit,
    onEditProfile: () -> Unit,
    onManageBlockedUsers: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Soft)
            .padding(24.dp)
    ) {
        TextButton(onClick = onHome) {
            Text("Back to home")
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "My profile",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )

        Spacer(Modifier.height(22.dp))

        Text(
            "Your profile details",
            fontWeight = FontWeight.SemiBold,
            color = Ink
        )

        Text(
            "Set up your username, bio and preferences.",
            color = MutedText
        )

        Spacer(Modifier.height(14.dp))

        Button(
            onClick = onEditProfile,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Set up / Edit profile")
        }

        Spacer(Modifier.height(28.dp))

        Text(
            "Identity verification",
            fontWeight = FontWeight.SemiBold,
            color = Ink
        )

        Text(
            "Not verified",
            color = MutedText
        )

        Spacer(Modifier.height(14.dp))

        Button(
            onClick = onVerify,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Verify my identity")
        }

        Spacer(Modifier.height(28.dp))

        Text(
            "Safety and privacy",
            fontWeight = FontWeight.SemiBold,
            color = Ink
        )

        Spacer(Modifier.height(14.dp))

        OutlinedButton(
            onClick = onManageBlockedUsers,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Manage blocked users")
        }
    }
}

/*
 * Badge display rules:
 * Standard + verified: one green tick.
 * Premium + verified: two green ticks.
 * Premium + unverified: two grey ticks.
 * Standard + unverified: no tick.
 *
 * These flags are demonstration parameters only. Premium and verified status
 * must later be read from trusted server-side records, never user-controlled input.
 */
@Composable
fun MemberBadge(
    isPremium: Boolean,
    isVerified: Boolean
) {
    val tickCount =
        if (isPremium) 2 else if (isVerified) 1 else 0

    if (tickCount > 0) {
        Text(
            text = if (tickCount == 2) "✓✓" else "✓",
            color = if (isVerified) {
                Color(0xFF16A34A)
            } else {
                Color(0xFF9CA3AF)
            },
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
    }
}
