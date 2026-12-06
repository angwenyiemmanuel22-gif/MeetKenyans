
package com.meetkenyans.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Purple = Color(0xFF6728A5)
private val Pink = Color(0xFFFF4F91)
private val Ink = Color(0xFF241B2F)
private val Soft = Color(0xFFFFF5FA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MeetKenyansApp()
        }
    }
}

data class Person(
    val name: String,
    val age: Int,
    val country: String,
    val bio: String
)

@Composable
fun MeetKenyansApp() {
    var started by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var personIndex by remember { mutableIntStateOf(0) }
    var likes by remember { mutableIntStateOf(0) }

    val people = listOf(
        Person("Amina", 24, "Kenya", "Enjoys travelling, music and meeting new people."),
        Person("Daniel", 27, "Uganda", "Friendly, adventurous and always learning."),
        Person("Wanjiku", 23, "Kenya", "Loves nature, good conversations and exploring."),
        Person("David", 29, "Tanzania", "Looking for genuine friendship and connection.")
    )

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Purple,
            secondary = Pink,
            background = Soft,
            surface = Color.White
        )
    ) {
        if (!started) {
            WelcomeScreen { started = true }
        } else {
            Scaffold(
                containerColor = Soft,
                bottomBar = {
                    NavigationBar(containerColor = Color.White) {
                        val tabs = listOf("Discover", "Likes", "Chats", "Wallet", "Profile")
                        val symbols = listOf("♡", "♥", "▤", "◉", "●")

                        tabs.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = {
                                    Text(
                                        symbols[index],
                                        fontSize = 21.sp
                                    )
                                },
                                label = { Text(tab) }
                            )
                        }
                    }
                }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    when (selectedTab) {
                        0 -> DiscoverScreen(
                            person = people[personIndex % people.size],
                            onLike = {
                                likes++
                                personIndex++
                            },
                            onPass = { personIndex++ }
                        )
                        1 -> LikesScreen(likes)
                        2 -> EmptyScreen("Your conversations", "Your matches and messages will appear here.")
                        3 -> WalletScreen()
                        4 -> ProfileScreen()
                    }
                }
            }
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
            Text("For adults aged 18 and above", color = Color.White, fontSize = 13.sp)
        }
    }
}

@Composable
fun DiscoverScreen(
    person: Person,
    onLike: () -> Unit,
    onPass: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Meet someone new",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )
        Text("Discover people near you and around the world.", color = Color.Gray)
        Spacer(Modifier.height(22.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .background(
                            Brush.linearGradient(listOf(Pink, Purple)),
                            RoundedCornerShape(100.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("♥", color = Color.White, fontSize = 65.sp)
                }
                Spacer(Modifier.height(25.dp))
                Text(
                    "${person.name}, ${person.age}",
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
                Text(person.country, color = Purple, fontSize = 16.sp)
                Spacer(Modifier.height(12.dp))
                Text(person.bio, color = Color.DarkGray)
            }
        }

        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedButton(
                onClick = onPass,
                modifier = Modifier.weight(1f)
            ) {
                Text("Pass")
            }
            Button(
                onClick = onLike,
                modifier = Modifier.weight(1f)
            ) {
                Text("♥ Like")
            }
        }
    }
}

@Composable
fun LikesScreen(likes: Int) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("♥", fontSize = 55.sp, color = Pink)
        Text("Your likes", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("$likes likes sent", color = Color.Gray)
        Text("Real likes and matches will be connected later.", color = Color.Gray)
    }
}

@Composable
fun EmptyScreen(title: String, message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("♡", fontSize = 55.sp, color = Pink)
        Text(title, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(message, color = Color.Gray)
    }
}

@Composable
fun WalletScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(22.dp)
    ) {
        Text("Your wallet", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = Purple),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(24.dp)) {
                Text("Coin balance", color = Color.White)
                Text("0 coins", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Premium membership", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Premium packages and payments will be connected later.", color = Color.Gray)
    }
}

@Composable
fun ProfileScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("My profile", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(25.dp))
        Text("●", fontSize = 70.sp, color = Purple)
        Text("Your profile", fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("Create an account to set up your profile.", color = Color.Gray)
    }
}
