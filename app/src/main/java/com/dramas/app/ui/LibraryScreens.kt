package com.dramas.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dramas.app.data.AppState
import com.dramas.app.data.Series
import com.dramas.app.data.shortDate
import java.time.LocalDate

private val LIST_PAD = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)

@Composable
fun MyListScreen(state: AppState, onOpen: (Series) -> Unit, onDiscover: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Actualisation", "Abonné", "Historique", "Rappel programmé")
    Column(Modifier.fillMaxSize().background(DW.Bg).statusBarsPadding()) {
        LazyRow(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)) {
            items(tabs.size) { i -> HeaderTab(tabs[i], tab == i, 19) { tab = i } }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> UpdatesTab(state, onOpen)
                1 -> FollowedTab(state, onOpen)
                2 -> HistoryTab(state, onOpen)
                else -> RemindersTab(state, onOpen, onDiscover)
            }
        }
    }
}

// ---------- Actualisation : studios et leurs séries ----------
@Composable
private fun UpdatesTab(state: AppState, onOpen: (Series) -> Unit) {
    val studios = remember(state.catalog) {
        state.catalog.filter { !it.comingSoon && it.studio.isNotBlank() }.groupBy { it.studio }
    }
    if (studios.isEmpty()) {
        EmptyHint("Aucune actualisation pour le moment.")
        return
    }
    val names = studios.keys.toList()
    LazyColumn(contentPadding = LIST_PAD, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        items(names.size) { i ->
            val name = names[i]
            val list = studios.getValue(name)
            val followed = name in state.followedStudios
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(DW.Raised), contentAlignment = Alignment.Center) {
                        Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${list.size} séries", color = DW.Text2, fontSize = 13.sp)
                    }
                    Box(
                        Modifier.clip(RoundedCornerShape(999.dp))
                            .background(if (followed) DW.Raised else DW.Primary)
                            .clickable { state.toggleStudio(name) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) { Text(if (followed) "Suivi" else "+ Suivre", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
                LazyRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list.sortedByDescending { it.id }.take(8), key = { it.id }) { s ->
                        Column(Modifier.width(110.dp).clickable { onOpen(s) }) {
                            Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp))) {
                                PosterImage(s, Modifier.fillMaxSize())
                                s.badgeText()?.let { Badge(it, Modifier.align(Alignment.TopEnd)) }
                            }
                            Text(s.title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

// ---------- Abonné : séries ajoutées à la liste ----------
@Composable
private fun FollowedTab(state: AppState, onOpen: (Series) -> Unit) {
    var filter by remember { mutableIntStateOf(0) }
    val mine = state.favorites.mapNotNull { id -> state.catalog.firstOrNull { it.id == id } }
    val shown = when (filter) {
        1 -> mine.filter { !it.anime }
        2 -> mine.filter { it.anime }
        else -> mine
    }
    LazyVerticalGrid(
        GridCells.Fixed(3), contentPadding = LIST_PAD,
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(3) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Tout", "Drama", "Anime").forEachIndexed { i, l -> Chip(l, filter == i) { filter = i } }
            }
        }
        if (shown.isEmpty()) {
            item(span = { GridItemSpan(3) }) { EmptyHint("Ajoutez des séries à votre liste depuis le lecteur.") }
        }
        items(shown, key = { it.id }) { s ->
            Column(Modifier.clickable { onOpen(s) }) {
                Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp))) {
                    PosterImage(s, Modifier.fillMaxSize())
                    s.badgeText()?.let { Badge(it, Modifier.align(Alignment.TopEnd)) }
                }
                Text(s.title, color = Color.White, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                Text("EP.${state.lastEpisode(s.id)}/${s.episodes.size}", color = DW.Text2, fontSize = 12.sp)
            }
        }
    }
}

// ---------- Historique ----------
@Composable
private fun HistoryTab(state: AppState, onOpen: (Series) -> Unit) {
    var filter by remember { mutableIntStateOf(0) }
    val today = LocalDate.now().toString()
    val yesterday = LocalDate.now().minusDays(1).toString()
    val rows = state.history.mapNotNull { (id, ep) ->
        state.catalog.firstOrNull { it.id == id }?.let { Triple(it, ep, state.watchedDate(id)) }
    }.filter { (s, ep, _) ->
        val finished = s.episodes.isNotEmpty() && ep >= s.episodes.size
        when (filter) {
            1 -> !finished
            2 -> finished
            else -> true
        }
    }
    LazyColumn(contentPadding = LIST_PAD, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("TOUT", "Non terminé", "Terminé").forEachIndexed { i, l -> Chip(l, filter == i) { filter = i } }
            }
        }
        if (rows.isEmpty()) item { EmptyHint("Aucun historique.") }
        val groups = listOf(
            "Aujourd'hui" to rows.filter { it.third == today },
            "Hier" to rows.filter { it.third == yesterday },
            "Plus tôt" to rows.filter { it.third != today && it.third != yesterday },
        )
        groups.forEach { (label, list) ->
            if (list.isNotEmpty()) {
                item { Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                items(list, key = { it.first.id }) { (s, ep, _) ->
                    val fav = s.id in state.favorites
                    Row(Modifier.fillMaxWidth().clickable { onOpen(s) }, verticalAlignment = Alignment.CenterVertically) {
                        PosterImage(s, Modifier.size(width = 80.dp, height = 107.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.title, color = Color.White, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("EP.$ep / ${s.episodes.size}", color = DW.Text2, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        IconButton(onClick = { state.toggleFavorite(s.id) }) {
                            Icon(
                                if (fav) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, "Ma liste",
                                tint = if (fav) DW.Primary else DW.Text2,
                            )
                        }
                        IconButton(onClick = { state.removeHistory(s.id) }) {
                            Icon(Icons.Filled.Close, "Supprimer", tint = DW.Disabled)
                        }
                    }
                }
            }
        }
    }
}

// ---------- Rappel programmé ----------
@Composable
private fun RemindersTab(state: AppState, onOpen: (Series) -> Unit, onDiscover: () -> Unit) {
    var filter by remember { mutableIntStateOf(0) } // 0 = Sorti, 1 = À venir
    val mine = state.reminders.mapNotNull { id -> state.catalog.firstOrNull { it.id == id } }
    val shown = if (filter == 0) mine.filter { !it.comingSoon } else mine.filter { it.comingSoon }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip("Sorti", filter == 0) { filter = 0 }
            Chip("À venir", filter == 1) { filter = 1 }
        }
        if (shown.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Notifications, null, tint = DW.Disabled, modifier = Modifier.size(56.dp))
                Text("Aucun rappel programmé", color = DW.Text2, modifier = Modifier.padding(top = 12.dp))
                Button(
                    onClick = onDiscover,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DW.Primary),
                    modifier = Modifier.padding(top = 16.dp),
                ) { Text("Découvrir plus") }
            }
        } else {
            LazyColumn(contentPadding = LIST_PAD, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(shown, key = { it.id }) { s ->
                    Row(Modifier.fillMaxWidth().clickable { if (!s.comingSoon) onOpen(s) }, verticalAlignment = Alignment.CenterVertically) {
                        PosterImage(s, Modifier.size(width = 80.dp, height = 107.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.title, color = Color.White, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (s.comingSoon) "Sortie : ${shortDate(s.releaseAt)}" else "Disponible",
                                color = DW.Text2, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        IconButton(onClick = { state.toggleReminder(s.id) }) {
                            Icon(Icons.Filled.Notifications, "Retirer le rappel", tint = DW.Primary)
                        }
                    }
                }
            }
        }
    }
}
