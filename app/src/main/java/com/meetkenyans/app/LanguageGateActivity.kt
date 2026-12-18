
package com.meetkenyans.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

object LanguagePreferences {
    private const val PREFS_NAME = "meet_kenyans_language"
    private const val LANGUAGE_KEY = "selected_language"

    fun getSavedLanguage(context: Context): String? {
        return context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).getString(LANGUAGE_KEY, null)
    }

    fun saveLanguage(context: Context, languageTag: String) {
        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).edit()
            .putString(LANGUAGE_KEY, languageTag)
            .apply()
    }
}

class MeetKenyansApplication : Application() {
    override fun attachBaseContext(base: Context) {
        val savedLanguage = LanguagePreferences.getSavedLanguage(base)

        if (savedLanguage.isNullOrBlank()) {
            super.attachBaseContext(base)
            return
        }

        val locale = Locale.forLanguageTag(savedLanguage)
        Locale.setDefault(locale)

        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)

        super.attachBaseContext(
            base.createConfigurationContext(configuration)
        )
    }
}

private data class AppLanguage(
    val tag: String,
    val nativeName: String,
    val englishName: String
)

private fun getAvailableAppLanguages(): List<AppLanguage> {
    val languageCodes = (
        Locale.getISOLanguages().toList() +
            Locale.getAvailableLocales().map { it.language }
        )
        .filter { it.length in 2..3 && it != "und" }
        .distinct()

    return languageCodes.mapNotNull { code ->
        try {
            val locale = Locale.forLanguageTag(code)
            val nativeName = locale.getDisplayLanguage(locale)
            val englishName = locale.getDisplayLanguage(Locale.ENGLISH)

            if (
                locale.language.isBlank() ||
                nativeName.isBlank() ||
                englishName.isBlank()
            ) {
                null
            } else {
                AppLanguage(
                    tag = locale.toLanguageTag(),
                    nativeName = nativeName.replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(locale) else it.toString()
                    },
                    englishName = englishName
                )
            }
        } catch (_: Exception) {
            null
        }
    }
        .distinctBy { it.tag }
        .sortedBy { it.nativeName.lowercase(Locale.ROOT) }
}

private val LanguagePink = Color(0xFFC2185B)
private val LanguageSoft = Color(0xFFFFF5FA)
private val LanguageInk = Color(0xFF352334)
private val LanguageMuted = Color(0xFF806D7A)

class LanguageGateActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val savedLanguage = LanguagePreferences.getSavedLanguage(this)

        if (!savedLanguage.isNullOrBlank()) {
            openMainApp()
            return
        }

        setContent {
            LanguageGateScreen(
                onContinue = { languageTag ->
                    LanguagePreferences.saveLanguage(
                        this,
                        languageTag
                    )
                    openMainApp()
                }
            )
        }
    }

    private fun openMainApp() {
        startActivity(
            Intent(this, MainActivity::class.java)
        )
        finish()
    }
}

@Composable
private fun LanguageGateScreen(
    onContinue: (String) -> Unit
) {
    val languages = remember {
        getAvailableAppLanguages()
    }

    val deviceLanguage = remember {
        Locale.getDefault().language
    }

    var selectedLanguage by remember {
        mutableStateOf(
            languages.firstOrNull {
                it.tag.substringBefore("-") == deviceLanguage
            }?.tag ?: "en"
        )
    }

    var search by remember {
        mutableStateOf("")
    }

    val filteredLanguages = remember(search, languages) {
        if (search.isBlank()) {
            languages
        } else {
            languages.filter {
                it.nativeName.contains(search, ignoreCase = true) ||
                    it.englishName.contains(search, ignoreCase = true) ||
                    it.tag.contains(search, ignoreCase = true)
            }
        }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = LanguagePink,
            onPrimary = Color.White,
            background = LanguageSoft,
            onBackground = LanguageInk,
            surface = Color.White,
            onSurface = LanguageInk
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(LanguageSoft)
                .padding(22.dp)
        ) {
            Spacer(Modifier.height(18.dp))

            Text(
                "♥",
                fontSize = 48.sp,
                color = LanguagePink,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(Modifier.height(12.dp))

            Text(
                "Meet Kenyans",
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold,
                color = LanguageInk,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(Modifier.height(10.dp))

            Text(
                "Choose your language",
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                color = LanguageInk
            )

            Spacer(Modifier.height(5.dp))

            Text(
                "Select the language you prefer to use in the app.",
                color = LanguageMuted,
                fontSize = 14.sp
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search languages") },
                placeholder = { Text("For example: English, Kiswahili, العربية") },
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(12.dp))

            Text(
                "Available languages",
                fontWeight = FontWeight.SemiBold,
                color = LanguageInk
            )

            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(
                        Color.White,
                        RoundedCornerShape(14.dp)
                    )
            ) {
                items(
                    items = filteredLanguages,
                    key = { it.tag }
                ) { language ->
                    val selected = selectedLanguage == language.tag

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedLanguage = language.tag
                            }
                            .background(
                                if (selected) {
                                    Color(0xFFFCE4EC)
                                } else {
                                    Color.White
                                }
                            )
                            .padding(
                                horizontal = 14.dp,
                                vertical = 13.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = {
                                selectedLanguage = language.tag
                            }
                        )

                        Spacer(Modifier.width(10.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                language.nativeName,
                                color = LanguageInk,
                                fontWeight = FontWeight.SemiBold
                            )

                            if (language.nativeName != language.englishName) {
                                Text(
                                    language.englishName,
                                    color = LanguageMuted,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        if (selected) {
                            Text(
                                "✓",
                                color = LanguagePink,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        }
                    }

                    HorizontalDivider(
                        color = Color(0xFFF1D5E0)
                    )
                }

                if (filteredLanguages.isEmpty()) {
                    item {
                        Text(
                            "No matching language found.",
                            modifier = Modifier.padding(18.dp),
                            color = LanguageMuted
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = {
                    onContinue(selectedLanguage)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LanguagePink,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    "Continue",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
