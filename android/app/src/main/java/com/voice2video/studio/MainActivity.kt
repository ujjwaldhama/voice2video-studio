
package com.voice2video.studio

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private val Background = Color(0xFF090D16)
private val Panel = Color(0xFF151D2C)
private val Accent = Color(0xFF9BFF57)
private val Muted = Color(0xFF9AA6B8)

private const val BASE_URL =
    "https://voice2video-studio-1.onrender.com"

private val httpClient = OkHttpClient.Builder()
    .connectTimeout(30, TimeUnit.SECONDS)
    .readTimeout(5, TimeUnit.MINUTES)
    .writeTimeout(5, TimeUnit.MINUTES)
    .callTimeout(6, TimeUnit.MINUTES)
    .build()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent,
                    background = Background,
                    surface = Panel,
                    onPrimary = Color.Black,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                Voice2VideoApp()
            }
        }
    }
}

@Composable
fun Voice2VideoApp() {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = Background,
        bottomBar = {
            NavigationBar(
                containerColor = Panel,
                contentColor = Color.White
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Home, null) },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Folder, null) },
                    label = { Text("Projects") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Movie, null) },
                    label = { Text("Editor") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, null) },
                    label = { Text("Settings") }
                )
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> HomeScreen(Modifier.padding(padding))
            1 -> PlaceholderScreen("Your Projects", Modifier.padding(padding))
            2 -> PlaceholderScreen("Video Editor", Modifier.padding(padding))
            3 -> PlaceholderScreen("Settings", Modifier.padding(padding))
        }
    }
}

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    var audioUri by remember { mutableStateOf<Uri?>(null) }
    var audioName by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("My Video") }
    var videoFormat by remember { mutableStateOf("short") }
    var style by remember { mutableStateOf("cinematic") }
    var styleMenuOpen by remember { mutableStateOf(false) }

    var uploading by remember { mutableStateOf(false) }
    var transcribing by remember { mutableStateOf(false) }

    var status by remember {
        mutableStateOf("Choose a voice-over to get started.")
    }

    var projectId by remember { mutableStateOf("") }
    var uploadSuccess by remember { mutableStateOf(false) }

    var transcript by remember { mutableStateOf("") }
    var transcriptLanguage by remember { mutableStateOf("") }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            audioUri = uri
            audioName = getFileName(context, uri)
            status = "Audio selected. Ready to upload."
            projectId = ""
            uploadSuccess = false
            transcript = ""
            transcriptLanguage = ""
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "VOICE2VIDEO STUDIO",
            color = Accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Create something amazing.",
            color = Color.White,
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Turn your voice-over into a video project.",
            color = Muted,
            fontSize = 14.sp
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = Panel),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "1. Select voice-over",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                OutlinedButton(
                    onClick = { audioPicker.launch("audio/*") },
                    enabled = !uploading && !transcribing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Choose Audio File")
                }

                if (audioName.isNotBlank()) {
                    Text(
                        "Selected: $audioName",
                        color = Accent,
                        fontSize = 13.sp
                    )
                }

                HorizontalDivider(color = Color.DarkGray)

                Text(
                    "2. Project details",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Video title") },
                    enabled = !uploading && !transcribing,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Text("Video format", color = Muted)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = videoFormat == "short",
                        onClick = { videoFormat = "short" },
                        enabled = !uploading && !transcribing,
                        label = { Text("Shorts / Reels 9:16") }
                    )

                    FilterChip(
                        selected = videoFormat == "long",
                        onClick = { videoFormat = "long" },
                        enabled = !uploading && !transcribing,
                        label = { Text("YouTube 16:9") }
                    )
                }

                Text("Editing style", color = Muted)

                Box {
                    OutlinedButton(
                        onClick = { styleMenuOpen = true },
                        enabled = !uploading && !transcribing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(style.replaceFirstChar { it.uppercase() })
                    }

                    DropdownMenu(
                        expanded = styleMenuOpen,
                        onDismissRequest = { styleMenuOpen = false }
                    ) {
                        listOf(
                            "cinematic",
                            "documentary",
                            "3d",
                            "energetic"
                        ).forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(option.replaceFirstChar { it.uppercase() })
                                },
                                onClick = {
                                    style = option
                                    styleMenuOpen = false
                                }
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val uri = audioUri

                        if (uri == null) {
                            status = "Please select an audio file first."
                        } else if (title.isBlank()) {
                            status = "Please enter a video title."
                        } else {
                            uploading = true
                            uploadSuccess = false
                            projectId = ""
                            transcript = ""
                            transcriptLanguage = ""
                            status = "Uploading audio to server..."

                            uploadAudio(
                                context = context,
                                uri = uri,
                                title = title.trim(),
                                format = videoFormat,
                                style = style,
                                onResult = { success, message, id ->
                                    uploading = false
                                    status = message
                                    uploadSuccess = success
                                    projectId = id
                                }
                            )
                        }
                    },
                    enabled = !uploading && !transcribing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent,
                        contentColor = Color.Black
                    )
                ) {
                    if (uploading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.Black,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Uploading...")
                    } else {
                        Text(
                            "Create New Project",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    status,
                    color = if (uploadSuccess) Accent else Muted,
                    fontSize = 13.sp
                )

                if (projectId.isNotBlank()) {
                    Text(
                        "Project ID: $projectId",
                        color = Accent,
                        fontSize = 12.sp
                    )

                    HorizontalDivider(color = Color.DarkGray)

                    Text(
                        "3. Audio transcription",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Convert your uploaded voice-over into text.",
                        color = Muted,
                        fontSize = 13.sp
                    )

                    Button(
                        onClick = {
                            transcribing = true
                            transcript = ""
                            transcriptLanguage = ""
                            status = "Transcription started. Waiting for server..."

                            transcribeAudio(
                                projectId = projectId,
                                onResult = { success, message, text, language ->
                                    transcribing = false
                                    status = message
                                    if (success) {
                                        transcript = text
                                        transcriptLanguage = language
                                    }
                                }
                            )
                        },
                        enabled = !transcribing && !uploading && uploadSuccess,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent,
                            contentColor = Color.Black
                        )
                    ) {
                        if (transcribing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.Black,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Transcribing...")
                        } else {
                            Text(
                                "Transcribe Audio",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (transcript.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Background
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "TRANSCRIPTION COMPLETE",
                                color = Accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )

                            if (transcriptLanguage.isNotBlank()) {
                                Text(
                                    "Detected language: $transcriptLanguage",
                                    color = Muted,
                                    fontSize = 12.sp
                                )
                            }

                            Text(
                                transcript,
                                color = Color.White,
                                fontSize = 14.sp,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }
            }
        }

        Text(
            "Creative tools",
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )

        FeatureCard(
            "2D Motion Graphics",
            "Kinetic typography, shapes, callouts and animated graphics."
        )
        FeatureCard(
            "3D Motion Graphics",
            "Depth, 3D text, diagrams and camera movement."
        )
        FeatureCard(
            "Transitions",
            "Zoom, glitch, flash, whip-pan and smooth transitions."
        )
        FeatureCard(
            "Sound Design",
            "Background music, sound effects and voice enhancement."
        )
        FeatureCard(
            "Video Effects",
            "Color grading, blur, glow, speed effects and more."
        )

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun FeatureCard(title: String, description: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                color = Accent,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Spacer(Modifier.height(5.dp))
            Text(
                description,
                color = Muted,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
fun PlaceholderScreen(
    heading: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                heading,
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "This section is being developed.",
                color = Muted
            )
        }
    }
}

private fun getFileName(context: Context, uri: Uri): String {
    var name = "voiceover"

    context.contentResolver.query(
        uri,
        null,
        null,
        null,
        null
    )?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) {
            name = cursor.getString(index) ?: name
        }
    }

    return name
}

private fun uploadAudio(
    context: Context,
    uri: Uri,
    title: String,
    format: String,
    style: String,
    onResult: (Boolean, String, String) -> Unit
) {
    Thread {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)
                ?: "application/octet-stream"
            val fileName = getFileName(context, uri)

            val audioBody = object : RequestBody() {
                override fun contentType() =
                    mimeType.toMediaTypeOrNull()

                override fun contentLength(): Long {
                    return try {
                        resolver.openAssetFileDescriptor(uri, "r")
                            ?.use { it.length } ?: -1L
                    } catch (_: Exception) {
                        -1L
                    }
                }

                override fun writeTo(sink: BufferedSink) {
                    val input = resolver.openInputStream(uri)
                        ?: throw IOException("Cannot open selected audio file.")

                    input.use { stream ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = stream.read(buffer)
                            if (read == -1) break
                            sink.write(buffer, 0, read)
                        }
                    }
                }
            }

            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("title", title)
                .addFormDataPart("format", format)
                .addFormDataPart("style", style)
                .addFormDataPart("audio", fileName, audioBody)
                .build()

            val request = Request.Builder()
                .url("$BASE_URL/api/projects")
                .post(multipart)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    val errorMessage = try {
                        JSONObject(responseText).optString(
                            "detail",
                            "Server error: ${response.code}"
                        )
                    } catch (_: Exception) {
                        "Server error: ${response.code}"
                    }
                    throw IOException(errorMessage)
                }

                val json = JSONObject(responseText)
                val project = json.optJSONObject("project")
                val id = project?.optString("id").orEmpty()

                if (id.isBlank()) {
                    throw IOException("Server response did not contain a project ID.")
                }

                Handler(Looper.getMainLooper()).post {
                    onResult(
                        true,
                        "Audio uploaded successfully. Project created.",
                        id
                    )
                }
            }
        } catch (e: Exception) {
            val error = e.message ?: "Something went wrong during upload."

            Handler(Looper.getMainLooper()).post {
                onResult(false, "Upload failed: $error", "")
            }
        }
    }.start()
}

private fun transcribeAudio(
    projectId: String,
    onResult: (Boolean, String, String, String) -> Unit
) {
    Thread {
        try {
            val formBody = FormBody.Builder()
                .add("model_size", "tiny")
                .build()

            val request = Request.Builder()
                .url("$BASE_URL/api/projects/$projectId/transcribe")
                .post(formBody)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    val errorMessage = try {
                        JSONObject(responseText).optString(
                            "detail",
                            "Transcription server error: ${response.code}"
                        )
                    } catch (_: Exception) {
                        "Transcription server error: ${response.code}"
                    }

                    throw IOException(errorMessage)
                }

                val json = JSONObject(responseText)

                val transcript = json.optString("transcript", "")
                val language = json.optString("language", "")

                if (transcript.isBlank()) {
                    throw IOException(
                        "Server completed the request but returned no transcript."
                    )
                }

                Handler(Looper.getMainLooper()).post {
                    onResult(
                        true,
                        "Transcription completed successfully.",
                        transcript,
                        language
                    )
                }
            }
        } catch (e: Exception) {
            val error = e.message
                ?: "Something went wrong during transcription."

            Handler(Looper.getMainLooper()).post {
                onResult(
                    false,
                    "Transcription failed: $error",
                    "",
                    ""
                )
            }
        }
    }.start()
}
