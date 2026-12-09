package app.mizzle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mizzle.data.Place

@Composable
fun SearchScreen(vm: MainViewModel, onDone: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val results by vm.searchResults.collectAsStateWithLifecycle()
    val searching by vm.searching.collectAsStateWithLifecycle()
    val recent by vm.recentPlaces.collectAsStateWithLifecycle()
    val saved by vm.savedPlaces.collectAsStateWithLifecycle()
    fun isSaved(p: Place) = saved.any { it.key == p.key }
    val viewing by vm.viewing.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; vm.search(it) },
                singleLine = true,
                placeholder = { Text("Search a town or city") },
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }
        if (searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp)) else Spacer(Modifier.height(8.dp))

        LazyColumn {
            if (query.trim().length < 2) {
                item {
                    PlaceRow(
                        title = "My location",
                        subtitle = if (viewing == null) "Showing now" else "Back to where you are",
                        icon = true,
                        onClick = { vm.view(null); onDone() },
                    )
                }
                if (saved.isNotEmpty()) {
                    item { SectionLabel("SAVED") }
                    items(saved, key = { "s" + it.key }) { p ->
                        PlaceRow(p.name, p.region, onClick = { vm.view(p); onDone() }, saved = true, onStar = { vm.toggleSaved(p) })
                    }
                }
                val recentOnly = recent.filter { !isSaved(it) }
                if (recentOnly.isNotEmpty()) {
                    item { SectionLabel("RECENT") }
                    items(recentOnly, key = { "r" + it.key }) { p ->
                        PlaceRow(
                            p.name, p.region, onClick = { vm.view(p); onDone() },
                            saved = false, onStar = { vm.toggleSaved(p) }, onRemove = { vm.forgetPlace(p) },
                        )
                    }
                }
            } else {
                if (!searching && results.isEmpty()) {
                    item { Text("Nothing found.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(results) { p: Place ->
                    PlaceRow(p.name, p.region, onClick = { vm.view(p); onDone() }, saved = isSaved(p), onStar = { vm.toggleSaved(p) })
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(
    title: String,
    subtitle: String,
    icon: Boolean = false,
    onClick: () -> Unit,
    saved: Boolean = false,
    onStar: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Accents.Rain)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 17.sp)
                if (subtitle.isNotBlank()) Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onStar != null) {
                IconButton(onClick = onStar) {
                    Icon(
                        if (saved) Icons.Filled.Star else Icons.Outlined.Star,
                        contentDescription = if (saved) "Remove bookmark" else "Bookmark",
                        tint = if (saved) androidx.compose.ui.graphics.Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (onRemove != null) {
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text, fontSize = 12.sp, letterSpacing = 1.2.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 4.dp),
    )
}
