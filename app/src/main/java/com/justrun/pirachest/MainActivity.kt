package com.justrun.pirachest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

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
    val catalog = listOf(
        "Movies", "TV Shows", "Anime", "Music", "Manga", "Books",
        "Games", "ROMs", "YouTube", "Torrent sources", "Live TV"
    )
    val filtered = catalog.filter { it.contains(query, ignoreCase = true) }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { ScreenHeader("Browse", "Search PiraChest sections") }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Movies, music, manga, ROMs...") },
                singleLine = true
            )
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
        items(filtered) { name ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 5.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(name, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun DownloadsScreen() {
    val downloads = remember {
        mutableStateOf(
            listOf(
                "No active Android downloads",
                "Desktop download queues are not shared with Android"
            )
        )
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { ScreenHeader("Downloads", "Android download queue") }
        items(downloads.value) { text ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(text, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
    var downloadsOverWifi by remember { mutableStateOf(true) }
    var notifications by remember { mutableStateOf(true) }
    var darkMode by remember { mutableStateOf(true) }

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
                    SettingRow("Downloads on Wi-Fi only", downloadsOverWifi) { downloadsOverWifi = it }
                    SettingRow("Download notifications", notifications) { notifications = it }
                    SettingRow("Dark mode", darkMode) { darkMode = it }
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
