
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
    private const val COUNTRY_KEY = "selected_country"

    fun getSavedLanguage(context: Context): String? {
        return context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).getString(LANGUAGE_KEY, null)
    }

    fun getSavedCountry(context: Context): String? {
        return context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).getString(COUNTRY_KEY, null)
    }

    fun saveLanguage(context: Context, languageTag: String) {
        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).edit()
            .putString(LANGUAGE_KEY, languageTag)
            .apply()
    }

    fun saveSelection(
        context: Context,
        countryCode: String,
        languageTag: String
    ) {
        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).edit()
            .putString(COUNTRY_KEY, countryCode)
            .putString(LANGUAGE_KEY, languageTag)
            .apply()
    }
}

class MeetKenyansApplication : Application() {
    override fun attachBaseContext(base: Context) {
        val savedLanguage =
            LanguagePreferences.getSavedLanguage(base)

        if (savedLanguage.isNullOrBlank()) {
            super.attachBaseContext(base)
            return
        }

        val locale = Locale.forLanguageTag(savedLanguage)
        Locale.setDefault(locale)

        val configuration =
            Configuration(base.resources.configuration)

        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)

        super.attachBaseContext(
            base.createConfigurationContext(configuration)
        )
    }
}

private data class LanguageOption(
    val tag: String
) {
    val nativeName: String
        get() {
            val locale = Locale.forLanguageTag(tag)
            return locale.getDisplayLanguage(locale)
                .replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(locale)
                    else it.toString()
                }
        }

    val englishName: String
        get() = Locale.forLanguageTag(tag)
            .getDisplayLanguage(Locale.ENGLISH)
}

private data class CountryLanguage(
    val code: String,
    val languages: List<LanguageOption>
) {
    val name: String
        get() = Locale("", code)
            .getDisplayCountry(Locale.ENGLISH)
}

private fun language(tag: String) = LanguageOption(tag)

private val supportedCountries = listOf(
    CountryLanguage("KE", listOf(language("en"), language("sw"))),
    CountryLanguage("UG", listOf(language("en"), language("lg"), language("sw"))),
    CountryLanguage("TZ", listOf(language("sw"), language("en"))),
    CountryLanguage("NG", listOf(language("en"), language("ha"), language("yo"), language("ig"))),
    CountryLanguage("GH", listOf(language("en"), language("ak"), language("ee"), language("gaa"))),
    CountryLanguage("ZA", listOf(language("en"), language("zu"), language("xh"), language("af"), language("st"), language("tn"), language("ts"), language("ss"), language("ve"), language("nr"), language("nso"))),
    CountryLanguage("ET", listOf(language("am"), language("om"), language("ti"), language("so"), language("en"))),
    CountryLanguage("RW", listOf(language("rw"), language("en"), language("fr"), language("sw"))),
    CountryLanguage("BI", listOf(language("rn"), language("fr"), language("en"), language("sw"))),
    CountryLanguage("CD", listOf(language("fr"), language("ln"), language("sw"), language("kg"))),
    CountryLanguage("ZM", listOf(language("en"), language("bem"), language("ny"))),
    CountryLanguage("ZW", listOf(language("en"), language("sn"), language("nd"))),
    CountryLanguage("MW", listOf(language("en"), language("ny"))),
    CountryLanguage("BW", listOf(language("en"), language("tn"))),
    CountryLanguage("NA", listOf(language("en"), language("af"), language("naq"))),
    CountryLanguage("LS", listOf(language("st"), language("en"))),
    CountryLanguage("SZ", listOf(language("ss"), language("en"))),
    CountryLanguage("MZ", listOf(language("pt"), language("sw"))),
    CountryLanguage("EG", listOf(language("ar"), language("en"))),
    CountryLanguage("MA", listOf(language("ar"), language("fr"))),
    CountryLanguage("DZ", listOf(language("ar"), language("fr"))),
    CountryLanguage("TN", listOf(language("ar"), language("fr"))),
    CountryLanguage("SN", listOf(language("fr"), language("wo"))),
    CountryLanguage("CM", listOf(language("fr"), language("en"))),
    CountryLanguage("CI", listOf(language("fr"), language("dyu"))),
    CountryLanguage("SL", listOf(language("en"), language("kri"))),
    CountryLanguage("LR", listOf(language("en"))),
    CountryLanguage("GM", listOf(language("en"), language("wo"))),
    CountryLanguage("US", listOf(language("en"), language("es"))),
    CountryLanguage("GB", listOf(language("en"), language("cy"), language("gd"))),
    CountryLanguage("CA", listOf(language("en"), language("fr"))),
    CountryLanguage("AU", listOf(language("en"))),
    CountryLanguage("NZ", listOf(language("en"), language("mi"))),
    CountryLanguage("IN", listOf(language("hi"), language("en"), language("bn"), language("te"), language("mr"), language("ta"), language("ur"), language("gu"), language("kn"), language("ml"), language("pa"))),
    CountryLanguage("PK", listOf(language("ur"), language("en"), language("pa"), language("sd"), language("ps"))),
    CountryLanguage("BD", listOf(language("bn"), language("en"))),
    CountryLanguage("PH", listOf(language("fil"), language("en"))),
    CountryLanguage("ID", listOf(language("id"), language("en"))),
    CountryLanguage("MY", listOf(language("ms"), language("en"))),
    CountryLanguage("SG", listOf(language("en"), language("ms"), language("zh"), language("ta"))),
    CountryLanguage("CN", listOf(language("zh"), language("en"))),
    CountryLanguage("JP", listOf(language("ja"), language("en"))),
    CountryLanguage("KR", listOf(language("ko"), language("en"))),
    CountryLanguage("TH", listOf(language("th"), language("en"))),
    CountryLanguage("VN", listOf(language("vi"), language("en"))),
    CountryLanguage("BR", listOf(language("pt"), language("en"))),
    CountryLanguage("MX", listOf(language("es"), language("en"))),
    CountryLanguage("AR", listOf(language("es"), language("en"))),
    CountryLanguage("CO", listOf(language("es"), language("en"))),
    CountryLanguage("ES", listOf(language("es"), language("ca"), language("gl"), language("eu"))),
    CountryLanguage("FR", listOf(language("fr"), language("en"))),
    CountryLanguage("DE", listOf(language("de"), language("en"))),
    CountryLanguage("IT", listOf(language("it"), language("en"))),
    CountryLanguage("PT", listOf(language("pt"), language("en"))),
    CountryLanguage("NL", listOf(language("nl"), language("en"))),
    CountryLanguage("BE", listOf(language("nl"), language("fr"), language("de"))),
    CountryLanguage("CH", listOf(language("de"), language("fr"), language("it"))),
    CountryLanguage("AT", listOf(language("de"), language("en"))),
    CountryLanguage("SE", listOf(language("sv"), language("en"))),
    CountryLanguage("NO", listOf(language("no"), language("en"))),
    CountryLanguage("DK", listOf(language("da"), language("en"))),
    CountryLanguage("FI", listOf(language("fi"), language("sv"), language("en"))),
    CountryLanguage("IE", listOf(language("en"), language("ga"))),
    CountryLanguage("PL", listOf(language("pl"), language("en"))),
    CountryLanguage("UA", listOf(language("uk"), language("en"))),
    CountryLanguage("RU", listOf(language("ru"), language("en"))),
    CountryLanguage("TR", listOf(language("tr"), language("en"))),
    CountryLanguage("SA", listOf(language("ar"), language("en"))),
    CountryLanguage("AE", listOf(language("ar"), language("en"))),
    CountryLanguage("QA", listOf(language("ar"), language("en"))),
    CountryLanguage("IL", listOf(language("he"), language("ar"), language("en"))),
    CountryLanguage("IR", listOf(language("fa"), language("en"))),
    CountryLanguage("IQ", listOf(language("ar"), language("ku"), language("en")))
).sortedBy { it.name }

private val LanguagePink = Color(0xFFC2185B)
private val LanguageSoft = Color(0xFFFFF5FA)
private val LanguageInk = Color(0xFF352334)
private val LanguageMuted = Color(0xFF806D7A)

class LanguageGateActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val savedLanguage =
            LanguagePreferences.getSavedLanguage(this)

        if (!savedLanguage.isNullOrBlank()) {
            openMainApp()
            return
        }

        setContent {
            CountryLanguageScreen(
                onContinue = { countryCode, languageTag ->
                    LanguagePreferences.saveSelection(
                        this,
                        countryCode,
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
private fun CountryLanguageScreen(
    onContinue: (String, String) -> Unit
) {
    val deviceCountry = remember {
        Locale.getDefault().country
    }

    val initialCountry = remember {
        supportedCountries.firstOrNull {
            it.code == deviceCountry
        } ?: supportedCountries.first {
            it.code == "KE"
        }
    }

    var selectedCountry by remember {
        mutableStateOf(initialCountry)
    }

    var selectedLanguage by remember {
        mutableStateOf(
            initialCountry.languages.firstOrNull {
                it.tag.substringBefore("-") ==
                    Locale.getDefault().language
            }?.tag ?: initialCountry.languages.first().tag
        )
    }

    var countrySearch by remember {
        mutableStateOf("")
    }

    val filteredCountries = remember(countrySearch) {
        if (countrySearch.isBlank()) {
            supportedCountries
        } else {
            supportedCountries.filter {
                it.name.contains(countrySearch, ignoreCase = true) ||
                    it.code.contains(countrySearch, ignoreCase = true)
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
                .padding(20.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            Text(
                "♥",
                fontSize = 44.sp,
                color = LanguagePink,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Text(
                "Meet Kenyans",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = LanguageInk,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(Modifier.height(18.dp))

            Text(
                "Choose your country",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = LanguageInk
            )

            Text(
                "We'll show you the main languages used there.",
                fontSize = 14.sp,
                color = LanguageMuted
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = countrySearch,
                onValueChange = { countrySearch = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search countries") },
                placeholder = { Text("For example: Kenya, Nigeria, India") },
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(14.dp))
            ) {
                items(
                    items = filteredCountries,
                    key = { it.code }
                ) { country ->
                    val selected = selectedCountry.code == country.code

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedCountry = country
                                selectedLanguage =
                                    country.languages.first().tag
                            }
                            .background(
                                if (selected) Color(0xFFFCE4EC)
                                else Color.White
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
                                selectedCountry = country
                                selectedLanguage =
                                    country.languages.first().tag
                            }
                        )

                        Spacer(Modifier.width(10.dp))

                        Text(
                            country.name,
                            color = LanguageInk,
                            fontWeight = if (selected) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Medium
                            }
                        )

                        Spacer(Modifier.weight(1f))

                        Text(
                            country.code,
                            color = LanguageMuted,
                            fontSize = 12.sp
                        )
                    }

                    HorizontalDivider(
                        color = Color(0xFFF1D5E0)
                    )
                }

                if (filteredCountries.isEmpty()) {
                    item {
                        Text(
                            "Country not found in this list yet.",
                            modifier = Modifier.padding(18.dp),
                            color = LanguageMuted
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                "Languages used in ${selectedCountry.name}",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = LanguageInk
            )

            Spacer(Modifier.height(6.dp))

            selectedCountry.languages.forEach { option ->
                val selected = selectedLanguage == option.tag

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedLanguage = option.tag
                        }
                        .background(
                            if (selected) Color(0xFFFCE4EC)
                            else Color.White,
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = {
                            selectedLanguage = option.tag
                        }
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        option.nativeName,
                        color = LanguageInk,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (option.nativeName != option.englishName) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "(${option.englishName})",
                            color = LanguageMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    onContinue(
                        selectedCountry.code,
                        selectedLanguage
                    )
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
        }
    }
}
