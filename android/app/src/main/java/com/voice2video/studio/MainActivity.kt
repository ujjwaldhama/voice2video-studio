
package com.voice2video.studio

import android.os.Bundle
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Background = Color(0xFF090D16)
private val Panel = Color(0xFF151D2C)
private val Accent = Color(0xFF9BFF57)
private val Muted = Color(0xFF9AA8BC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent,
                    background = Background,
                    surface = Panel
                )
            ) {
                Voice2VideoHome()
            }
        }
    }
}

@Composable
fun Voice2VideoHome() {
    var selectedFile by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("No voice-over selected") }
    var activeTab by remember { mutableStateOf("Home") }
    var message by remember { mutableStateOf("") }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedFile = uri
            fileName = "Audio selected successfully"
        }
    }

    Scaffold(
        containerColor = Background,
        bottomBar = {
            NavigationBar(
                containerColor = Panel,
                contentColor = Accent
            ) {
                val tabs = listOf(
                    "Home" to Icons.Default.Home,
                    "Projects" to Icons.Default.VideoLibrary,
                    "Editor" to Icons.Default.Movie,
                    "Settings" to Icons.Default.Settings
                )

                tabs.forEach { (name, icon) ->
                    NavigationBarItem(
                        selected = activeTab == name,
                        onClick = {
                            activeTab = name
                            if (name != "Home") {
                                message = "$name section is being developed."
                            } else {
                                message = ""
                            }
                        },
                        icon = { Icon(icon, contentDescription = name) },
                        label = { Text(name) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Accent,
                            selectedTextColor = Accent,
                            indicatorColor = Color(0xFF293B2B),
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "VOICE2VIDEO",
                        color = Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Text(
                        "Studio",
                        color = Color.White,
                        fontSize = 29.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = "AI Studio",
                    tint = Accent,
                    modifier = Modifier.size(34.dp)
                )
            }

            Spacer(Modifier.height(28.dp))

            Text(
                "Create something amazing.",
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(7.dp))

            Text(
                "Turn your voice into engaging videos with AI-powered editing.",
                color = Muted,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )

            Spacer(Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Panel
                )
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = Accent,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Start with your voice",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        "Select an audio recording to start a new video project.",
                        color = Muted,
                        fontSize = 13.sp
                    )

                    Spacer(Modifier.height(18.dp))

                    OutlinedButton(
                        onClick = {
                            audioPicker.launch("audio/*")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Choose Voice-over")
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        fileName,
                        color = if (selectedFile != null) Accent else Muted,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = {
                            message = if (selectedFile == null) {
                                "Please select an audio file first."
                            } else {
                                "Audio selected. Backend processing will be connected in the next steps."
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent,
                            contentColor = Color(0xFF10170C)
                        )
                    ) {
                        Text(
                            "Create New Project",
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.ArrowForward, null)
                    }
                }
            }

            if (message.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    message,
                    color = Accent,
                    fontSize = 13.sp
                )
            }

            Spacer(Modifier.height(28.dp))

            Text(
                "EDITING FEATURES",
                color = Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )

            Spacer(Modifier.height(14.dp))

            FeatureCard(
                Icons.Default.ViewInAr,
                "3D & 2D Motion Graphics",
                "Animated text, 3D scenes, depth and visual effects."
            )

            FeatureCard(
                Icons.Default.AutoFixHigh,
                "Cinematic Transitions",
                "Smooth cuts, zooms, blur, glitch and motion transitions."
            )

            FeatureCard(
                Icons.Default.GraphicEq,
                "Sound Design",
                "Music, sound effects, voice sync and audio mixing."
            )

            FeatureCard(
                Icons.Default.MovieFilter,
                "Advanced Video Effects",
                "Color grading, speed effects and cinematic styling."
            )

            Spacer(Modifier.height(24.dp))

            Text(
                "Your creative studio. Your videos.",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun FeatureCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 11.dp),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(
            containerColor = Panel
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(27.dp)
            )

            Spacer(Modifier.width(14.dp))

            Column {
                Text(
                    title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    description,
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
