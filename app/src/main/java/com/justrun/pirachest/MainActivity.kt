package com.justrun.pirachest

import android.os.Bundle
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PiraChestTheme {
                PiraChestApp()
            }
        }
    }
}

private enum class Destination(
    val label: String,
    val icon: ImageVector
) {
    Home("Home", Icons.Rounded.Home),
    Browse("Browse", Icons.Rounded.Search),
    Downloads("Downloads", Icons.Rounded.Download),
    Settings("Settings", Icons.Rounded.Settings)
}

private data class LibraryItem(
    val title: String,
    val category: String,
    val icon: ImageVector
)

private data class PublicResult(
    val title: String,
    val subtitle: String,
    val url: String?
)

private object PiraChestPublicApi {
    private val http = OkHttpClient()

    suspend fun search(category: String, query: String): List<PublicResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val encoded = Uri.encode(query)
        val url = when (category) {
            "Music" -> "https://itunes.apple.com/search?term=$encoded&media=music&limit=30"
            "Movies", "TV" -> "https://api.tvmaze.com/search/shows?q=$encoded"
            "Anime", "Manga" -> "https://api.jikan.moe/v4/${if (category == "Anime") "anime" else "manga"}?q=$encoded&limit=30"
            "Books" -> "https://openlibrary.org/search.json?q=$encoded&limit=30"
            "Games" -> "https://store.steampowered.com/api/storesearch/?term=$encoded&l=english&cc=us"
            "YouTube" -> return@withContext listOf(
                PublicResult(
                    "Search YouTube",
                    "Open YouTube results for \"$query\"",
                    "https://www.youtube.com/results?search_query=$encoded"
                )
            )
            "ROMs" -> return@withContext romCatalog.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.subtitle.contains(query, ignoreCase = true)
            }.take(30)
            "Repacks" -> return@withContext listOf(
                PublicResult(
                    "Search FitGirl",
                    "Open the public FitGirl Repacks search for \"$query\"",
                    "https://fitgirl-repacks.site/?s=$encoded"
                )
            )
            else -> "https://api.tvmaze.com/search/shows?q=$encoded"
        }

        try {
            val response = http.newCall(Request.Builder().url(url).header("Accept", "application/json").build()).execute()
            if (!response.isSuccessful) return@withContext emptyList()
            val body = response.body.string()

            when (category) {
                "Music" -> {
                    val music = JsonParser.parseString(body).asJsonObject
                    val musicResults = music.getAsJsonArray("results") ?: return@withContext emptyList()
                    musicResults.mapNotNull { element ->
                        val item = element.asJsonObject
                        val title = item.get("trackName")?.asString ?: item.get("collectionName")?.asString ?: return@mapNotNull null
                        val artist = item.get("artistName")?.asString ?: "Unknown artist"
                        val preview = item.get("previewUrl")?.takeIf { !it.isJsonNull }?.asString
                        PublicResult(title, artist, preview)
                    }
                }
                "Movies", "TV" -> {
                    val shows = JsonParser.parseString(body).asJsonArray
                    shows.mapNotNull { element ->
                        val show = element.asJsonObject.getAsJsonObject("show")
                        val title = show.get("name")?.asString ?: return@mapNotNull null
                        val genre = show.getAsJsonArray("genres")?.takeIf { it.size() > 0 }
                            ?.joinToString(", ") { it.asString } ?: "TV"
                        val link = show.get("url")?.takeIf { !it.isJsonNull }?.asString
                        PublicResult(title, genre, link)
                    }
                }
                "Anime", "Manga" -> {
                    val data = JsonParser.parseString(body).asJsonObject.getAsJsonArray("data")
                    data.mapNotNull { element ->
                        val item = element.asJsonObject
                        val title = item.get("title")?.takeUnless { it.isJsonNull }?.asString
                            ?: item.getAsJsonArray("titles")?.firstOrNull()?.asJsonObject?.get("title")?.asString
                            ?: return@mapNotNull null
                        val score = item.get("score")?.takeUnless { it.isJsonNull }?.asString ?: "-"
                        val link = item.get("url")?.takeIf { !it.isJsonNull }?.asString
                        PublicResult(title, "Score $score", link)
                    }
                }
                "Books" -> {
                    val data = JsonParser.parseString(body).asJsonObject.getAsJsonArray("docs")
                    data.mapNotNull { element ->
                        val item = element.asJsonObject
                        val title = item.get("title")?.asString ?: return@mapNotNull null
                        val author = item.getAsJsonArray("author_name")?.joinToString(", ") { it.asString }
                            ?: "Unknown author"
                        val id = item.get("key")?.takeIf { !it.isJsonNull }?.asString
                        PublicResult(title, author, id?.let { "https://openlibrary.org$it" })
                    }
                }
                "Games" -> {
                    val root = JsonParser.parseString(body).asJsonObject
                    val items = root.getAsJsonArray("items") ?: return@withContext emptyList()
                    items.mapNotNull { element ->
                        val item = element.asJsonObject
                        val title = item.get("name")?.asString ?: return@mapNotNull null
                        val id = item.get("id")?.takeIf { !it.isJsonNull }?.asString
                        PublicResult(title, "Steam", id?.let { "https://store.steampowered.com/app/$it" })
                    }
                }
                else -> emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private val romCatalog = listOf(
        PublicResult("Nintendo", "NES, SNES, N64, GameCube, Switch", null),
        PublicResult("Sony", "PlayStation, PS2, PSP", null),
        PublicResult("Microsoft", "Xbox, Xbox 360", null),
        PublicResult("Sega", "Master System, Genesis, Dreamcast", null),
        PublicResult("Nintendo Game Boy", "GB, GBC, GBA", null),
        PublicResult("Arcade", "MAME and arcade systems", null)
    )
}

@Composable
private fun PiraChestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = androidx.compose.material3.darkColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF82AFFF),
            secondary = androidx.compose.ui.graphics.Color(0xFF64D8CB),
            background = androidx.compose.ui.graphics.Color(0xFF0B1020),
            surface = androidx.compose.ui.graphics.Color(0xFF151B2E)
        ),
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PiraChestApp() {
    var selected by remember { mutableIntStateOf(Destination.Home.ordinal) }
    val destination = Destination.entries[selected]

    Scaffold(
        bottomBar = {
            NavigationBar {
                Destination.entries.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (destination) {
                Destination.Home -> HomeScreen()
                Destination.Browse -> BrowseScreen()
                Destination.Downloads -> DownloadsScreen()
                Destination.Settings -> SettingsScreen()
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HomeScreen() {
    val items = listOf(
        LibraryItem("Continue watching", "Movies & TV", Icons.Rounded.Movie),
        LibraryItem("Music library", "Local and streamed", Icons.Rounded.LibraryMusic),
        LibraryItem("Downloads", "Active and saved", Icons.Rounded.CloudDownload),
        LibraryItem("ROM catalog", "70+ console platforms", Icons.Rounded.Settings)
    )

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { ScreenHeader("PiraChest", "Your entertainment and download hub") }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Welcome to PiraChest", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Games, media, music, manga, books, TV and downloads")
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
        items(items) { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(item.icon, contentDescription = null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                        Text(item.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseScreen() {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Movies") }
    var results by remember { mutableStateOf<List<PublicResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val categories = listOf("Movies", "TV", "Anime", "Music", "Manga", "Books", "Games", "ROMs", "YouTube", "Repacks")

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { ScreenHeader("Browse", "Search public PiraChest sources") }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search title, artist, game or author...") },
                singleLine = true
            )
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                categories.take(5).forEach { name ->
                    TextButton(onClick = { category = name }) {
                        Text(name, color = if (category == name) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                categories.drop(5).forEach { name ->
                    TextButton(onClick = { category = name }) {
                        Text(name, color = if (category == name) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                TextButton(
                    onClick = {
                        loading = true
                        scope.launch {
                            results = PiraChestPublicApi.search(category, query)
                            loading = false
                        }
                    }
                ) {
                    Text("Search")
                }
            }
        }
        item {
            if (loading) {
                Text(
                    "Searching...",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(results) { result ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 5.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(result.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        result.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (result.url != null) {
                        TextButton(onClick = {
                            val context = (androidx.compose.ui.platform.LocalContext.current)
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(result.url))
                            context.startActivity(intent)
                        }) {
                            Text("Open")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadsScreen() {
    var url by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Use Android's download manager for direct HTTP/HTTPS links.") }
    val context = androidx.compose.ui.platform.LocalContext.current

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { ScreenHeader("Downloads", "Android DownloadManager") }
        item {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                label = { Text("Direct download URL") },
                singleLine = true
            )
        }
        item {
            Button(
                onClick = {
                    val uri = Uri.parse(url.trim())
                    if (uri.scheme != "http" && uri.scheme != "https") {
                        message = "Enter a valid HTTP or HTTPS download URL."
                    } else {
                        val fileName = Uri.parse(url).lastPathSegment ?: "PiraChest-download"
                        val request = DownloadManager.Request(uri)
                            .setTitle(fileName)
                            .setDescription("PiraChest Android download")
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                        val id = manager.enqueue(request)
                        message = "Download queued (ID $id)."
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text("Download")
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(message, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("pirachest_android", Context.MODE_PRIVATE) }
    var downloadsOverWifi by remember { mutableStateOf(prefs.getBoolean("wifi_only", true)) }
    var notifications by remember { mutableStateOf(prefs.getBoolean("notifications", true)) }
    var darkMode by remember { mutableStateOf(prefs.getBoolean("dark_mode", true)) }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { ScreenHeader("Settings", "PiraChest Android") }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    SettingRow("Downloads on Wi-Fi only", downloadsOverWifi) {
                        downloadsOverWifi = it
                        prefs.edit().putBoolean("wifi_only", it).apply()
                    }
                    SettingRow("Download notifications", notifications) {
                        notifications = it
                        prefs.edit().putBoolean("notifications", it).apply()
                    }
                    SettingRow("Dark mode", darkMode) {
                        darkMode = it
                        prefs.edit().putBoolean("dark_mode", it).apply()
                    }
                }
            }
        }
        item {
            Text(
                "Version 1.1.4 Android",
                modifier = Modifier.padding(20.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
