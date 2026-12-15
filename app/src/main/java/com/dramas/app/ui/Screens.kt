package com.dramas.app.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dramas.app.EmptyCatalog
import com.dramas.app.data.Api
import com.dramas.app.data.AppState
import com.dramas.app.data.Series
import kotlinx.coroutines.launch

/* ======================= Petits composants ======================= */

@Composable
private fun TabTitle(text: String, selected: Boolean, size: Int, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Text(
            text, fontSize = size.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.White else DW.Text2,
        )
        Box(Modifier.padding(top = 4.dp).width(20.dp).height(3.dp).background(if (selected) Color.White else Color.Transparent))
    }
}

@Composable
private fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        color = if (selected) DW.Bg else Color.White,
        modifier = Modifier.clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color.White else DW.Raised)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun PosterImage(s: Series, modifier: Modifier = Modifier) {
    Box(modifier.background(DW.poster(s))) {
        if (s.posterUrl.isNotBlank()) {
            AsyncImage(s.posterUrl, s.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

/* ======================= ACCUEIL ======================= */

@Composable
fun HomeScreen(state: AppState, onOpen: (Series) -> Unit, onVip: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }
    var miniClosed by remember { mutableStateOf(false) }
    var genre by remember { mutableStateOf("Tout") }
    val all = state.catalog
    val genres = listOf("Tout") + state.config.genres
    val featured = all.filter { it.featured }.ifEmpty { all }.take(5)
    val heroPager = rememberPagerState { featured.size }
    val tabs = listOf("TENDANCE", "CLASSEMENT", "INÉDIT", "TOP 10")
    val base = when (tab) {
        0 -> all
        1 -> all.sortedByDescending { it.likes }
        2 -> all.sortedByDescending { it.id }
        else -> all.sortedByDescending { it.likes }.take(10)
    }
    val list = base.filter {
        (genre == "Tout" || it.genre.contains(genre, ignoreCase = true)) &&
            (query.isBlank() || it.title.contains(query, ignoreCase = true) || it.genre.contains(query, ignoreCase = true))
    }
    val last = state.history.firstOrNull()?.let { (id, ep) ->
        all.firstOrNull { it.id == id }?.let { it to ep }
    }
    val showMini = last != null && !miniClosed

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Rechercher une série...", color = DW.Text2, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = DW.Text2) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = DW.Raised,
                        unfocusedContainerColor = DW.Raised,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(DW.Gold)
                        .clickable(onClick = onVip).padding(horizontal = 16.dp, vertical = 10.dp),
                ) { Text("VIP", color = Color(0xFF1A1200), fontWeight = FontWeight.Bold) }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                tabs.forEachIndexed { i, t -> TabTitle(t, tab == i, 18) { tab = i } }
            }
            if (all.isEmpty()) {
                EmptyCatalog(state)
            } else {
                LazyVerticalGrid(
                    GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = if (showMini) 96.dp else 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (genres.size > 1) {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    genres.forEach { g -> Pill(g, genre == g) { genre = g } }
                                }
                            }
                            if (tab == 0 && query.isBlank() && genre == "Tout" && featured.isNotEmpty()) {
                                HorizontalPager(heroPager, Modifier.fillMaxWidth().height(190.dp), pageSpacing = 10.dp) { i ->
                                    val f = featured[i]
                                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(DW.poster(f)).clickable { onOpen(f) }) {
                                        val img = f.bannerUrl.ifBlank { f.posterUrl }
                                        if (img.isNotBlank()) AsyncImage(img, f.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                        Row(
                                            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(f.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, modifier = Modifier.weight(1f))
                                            Row(
                                                Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White).padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(Icons.Filled.PlayArrow, null, tint = DW.Bg, modifier = Modifier.size(16.dp))
                                                Text("Lecture", color = DW.Bg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                        if (f.badge != null) Badge(f.badge, Modifier.align(Alignment.TopStart).padding(10.dp))
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                                    repeat(featured.size) { i ->
                                        val on = heroPager.currentPage == i
                                        Box(
                                            Modifier.padding(horizontal = 3.dp).height(6.dp).width(if (on) 16.dp else 6.dp)
                                                .clip(CircleShape).background(if (on) DW.Primary else DW.Disabled),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    items(list, key = { it.id }) { s -> HomeCard(s) { onOpen(s) } }
                }
            }
        }

        // Mini-lecteur : dernier épisode en cours
        if (showMini && last != null) {
            val (s, ep) = last
            Row(
                Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp)).background(DW.Surface)
                    .clickable { onOpen(s) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PosterImage(s, Modifier.size(width = 40.dp, height = 56.dp).clip(RoundedCornerShape(6.dp)))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(s.title, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("EP en cours $ep/EP.${s.episodes.size}", color = DW.Text2, fontSize = 13.sp)
                }
                Icon(
                    Icons.Filled.PlayArrow, "Reprendre", tint = DW.Bg,
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White).padding(6.dp),
                )
                IconButton(onClick = { miniClosed = true }) {
                    Icon(Icons.Filled.Close, "Fermer", tint = DW.Text2, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun HomeCard(s: Series, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DW.Surface).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f)) {
            PosterImage(s, Modifier.fillMaxSize())
            if (s.badge != null) Badge(s.badge, Modifier.align(Alignment.TopEnd))
            Text(
                "▶ ${s.likesText}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Color(0x99000000))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Column(Modifier.padding(10.dp)) {
            Text(s.title, color = Color.White, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val g = s.genre.split(",").firstOrNull()?.trim().orEmpty()
            if (g.isNotEmpty()) {
                Text(
                    g, color = DW.Text2, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(6.dp))
                        .background(DW.Raised).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

/* ======================= RÉCOMPENSES ======================= */

@Composable
fun RewardsScreen(state: AppState) {
    val ctx = LocalContext.current
    fun toast(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()
    val rewards = state.config.checkinRewards
    val today = if (rewards.isEmpty()) 0 else state.checkinDay % rewards.size

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Coin(36.dp)
            Column(Modifier.padding(start = 12.dp)) {
                Text("${state.tokens}", color = DW.GoldA, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("Solde", color = DW.Text2, fontSize = 14.sp)
            }
        }
        Text(
            "Achetés (permanents) : ${state.paidTokens}   ·   Bonus (expirent sous 7 jours) : ${state.bonusTokens}",
            color = DW.Text2, fontSize = 12.sp,
        )
        if (rewards.isNotEmpty()) {
            Card {
                Row {
                    Text("Série de jours maintenue ", color = Color.White, fontSize = 16.sp)
                    Text("${state.checkinDay}", color = DW.Primary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rewards.forEachIndexed { i, r ->
                        val done = i < today || (i == today && !state.canCheckin)
                        val now = i == today && state.canCheckin
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                .background(if (now) DW.Primary else DW.Raised).padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("Jour${i + 1}", color = if (now) Color.White else DW.Text2, fontSize = 10.sp)
                            Coin(18.dp)
                            Text("+$r", color = if (done) DW.Success else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Button(
                    onClick = {
                        val got = state.claimCheckin()
                        if (got > 0) toast("+$got Jetons")
                    },
                    enabled = state.canCheckin,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DW.Primary),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text(if (state.canCheckin) "Réclamer la récompense du jour" else "Revenez demain", fontWeight = FontWeight.SemiBold) }
            }
        }
        SectionTitle("Gagner des récompenses")
        Card {
            TaskRow("Regarder les publicités", "+10 par pub", "Regarder (${state.adsTaskToday}/5)") {
                if (state.watchAdTask()) toast("+10 Jetons") else toast("Publicités bientôt disponibles")
            }
            TaskRow("Activer les notifications", "+30 (une fois)", if ("notif" in state.doneTasks) "Fait" else "Aller") {
                if (state.completeOnce("notif", 30)) toast("+30 Jetons") else toast("Bientôt disponible")
            }
            TaskRow("Lier une adresse e-mail ou un numéro", "+50 (une fois)", if ("link" in state.doneTasks) "Fait" else "Aller") {
                if (state.completeOnce("link", 50)) toast("+50 Jetons") else toast("Bientôt disponible")
            }
            TaskRow("Inviter un ami", "+100 quand l'ami installe l'app", "Partager") {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Rejoins-moi sur Dramas ! Mon code : ${state.userId}")
                }
                ctx.startActivity(Intent.createChooser(send, "Inviter un ami"))
            }
        }
    }
}

@Composable
private fun TaskRow(title: String, reward: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp)
            Text(reward, color = DW.GoldA, fontSize = 12.sp)
        }
        Text(
            action, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(DW.Primary)
                .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 9.dp),
        )
    }
}

/* ======================= MA LISTE ======================= */

@Composable
fun MyListScreen(state: AppState, onOpen: (Series) -> Unit) {
    var sub by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var genre by remember { mutableStateOf("Tout") }
    val genres = listOf("Tout") + state.config.genres
    val favs = state.catalog.filter {
        it.id in state.favorites && (genre == "Tout" || it.genre.contains(genre, ignoreCase = true))
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                TabTitle("Mes Favoris", sub == 0, 22) { sub = 0; editing = false }
                TabTitle("Historique", sub == 1, 22) { sub = 1; editing = false }
            }
            if (sub == 0 && state.favorites.isNotEmpty()) {
                IconButton(onClick = { editing = !editing }) {
                    Icon(Icons.Filled.Edit, "Modifier", tint = if (editing) DW.Primary else Color.White)
                }
            }
        }
        if (sub == 0) {
            if (genres.size > 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) { genres.forEach { g -> Pill(g, genre == g) { genre = g } } }
            }
            if (favs.isEmpty()) {
                Text("Aucune série suivie. Touchez le + sur une série.", color = DW.Text2, modifier = Modifier.padding(16.dp))
            }
            LazyVerticalGrid(
                GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(favs, key = { it.id }) { s ->
                    Column(Modifier.clickable { if (editing) state.toggleFavorite(s.id) else onOpen(s) }) {
                        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp))) {
                            PosterImage(s, Modifier.fillMaxSize())
                            val b = if (editing) "RETIRER" else if (state.hasNew(s)) "NOUVEAU" else s.badge
                            if (b != null) Badge(b, Modifier.align(Alignment.TopEnd))
                        }
                        Text(s.title, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                        Text("EP.${state.lastEpisode(s.id)}/EP.${s.episodes.size}", color = DW.Text2, fontSize = 12.sp)
                    }
                }
            }
        } else {
            val rows = state.history.mapNotNull { (id, ep) -> state.catalog.firstOrNull { it.id == id }?.let { it to ep } }
            if (rows.isEmpty()) Text("Votre historique est vide.", color = DW.Text2, modifier = Modifier.padding(16.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            ) {
                items(rows) { (s, ep) ->
                    Row(Modifier.fillMaxWidth().clickable { onOpen(s) }, verticalAlignment = Alignment.CenterVertically) {
                        PosterImage(s, Modifier.size(width = 60.dp, height = 90.dp).clip(RoundedCornerShape(8.dp)))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(s.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Vu jusqu'à l'épisode $ep", color = DW.Text2, fontSize = 12.sp)
                            if (state.watchedDate(s.id).isNotEmpty()) {
                                Text("Dernier visionnage : ${state.watchedDate(s.id)}", color = DW.Disabled, fontSize = 12.sp)
                            }
                        }
                        Button(
                            onClick = { onOpen(s) },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DW.Primary),
                        ) { Text("Reprendre", fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

/* ======================= PROFIL ======================= */

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = DW.Text2, modifier = Modifier.size(24.dp))
        Text(label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(start = 14.dp))
        Icon(Icons.Filled.ChevronRight, null, tint = DW.Disabled)
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(DW.Surface).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label, color = DW.Text2, fontSize = 13.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(state: AppState, onRewards: () -> Unit) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    fun toast(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()
    var dialog by remember { mutableStateOf<String?>(null) }
    var shop by remember { mutableStateOf(false) }
    var promo by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(80.dp).clip(CircleShape).background(DW.Raised), contentAlignment = Alignment.Center) {
                Text("D", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.padding(start = 16.dp)) {
                Text("Utilisateur_${state.userId}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { clip.setText(AnnotatedString(state.userId)); toast("ID copié") },
                ) {
                    Text("ID : ${state.userId}", color = DW.Text2, fontSize = 14.sp)
                    Icon(Icons.Filled.ContentCopy, "Copier", tint = DW.Text2, modifier = Modifier.padding(start = 6.dp).size(16.dp))
                }
            }
        }

        // Bannière VIP
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFFFE3A3), Color(0xFFFFB347))))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Profitez de tous les avantages exclusifs en tant que VIP", color = Color(0xFF5A3200), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Épisodes illimités", "Sans publicité", "Accès prioritaire").forEach {
                    Text(
                        it, color = Color(0xFF5A3200), fontSize = 12.sp,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x55FFFFFF)).padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFFFA43A), Color(0xFFFF7A00))))
                    .clickable {
                        val plan = state.config.vipPlans.firstOrNull()
                        if (state.vip) toast("VIP déjà actif")
                        else if (plan == null) toast("Aucune formule VIP pour le moment")
                        else if (state.activateVip(plan)) toast("VIP activé (version test)")
                        else toast("Abonnement bientôt disponible")
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (state.vip) "VIP actif" else "Activer →", color = Color(0xFF3A1F00), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("${state.tokens}", "Solde", Modifier.weight(1f))
            StatCard("${state.bonusTokens}", "Bonus", Modifier.weight(1f))
            StatCard("${state.favorites.size}", "Favoris", Modifier.weight(1f))
        }

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(DW.Surface).padding(horizontal = 16.dp)) {
            MenuRow(Icons.Filled.Payments, "Recharger") { shop = true }
            MenuRow(Icons.Filled.CardGiftcard, "Gagner des récompenses", onRewards)
            MenuRow(Icons.Filled.Receipt, "Historique des transactions") { dialog = "tx" }
            MenuRow(Icons.Filled.Download, "Historique de consommation") { dialog = "conso" }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(DW.Surface).padding(horizontal = 16.dp)) {
            MenuRow(Icons.Filled.ConfirmationNumber, "Saisir un code promo") { dialog = "promo" }
            MenuRow(Icons.Filled.Settings, "Paramètres") { toast("Bientôt disponible") }
            MenuRow(Icons.Filled.Language, "Langue") { toast("Bientôt disponible") }
            MenuRow(Icons.Filled.Info, "Aide & Feedback") { toast("Bientôt disponible") }
        }
    }

    if (shop) {
        ModalBottomSheet(onDismissRequest = { shop = false }, containerColor = DW.Surface, shape = DW.SheetShape) {
            Column(Modifier.padding(16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Boutique")
                if (state.config.packs.isEmpty()) Text("Aucun pack disponible pour le moment.", color = DW.Text2)
                state.config.packs.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(DW.Raised)
                            .clickable { if (state.buyPack(p)) toast("Achat simulé (version test)") else toast("Paiement bientôt disponible") }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Coin()
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (p.bonus > 0) "${p.tokens} (+${p.bonus} bonus)" else "${p.tokens} Jetons",
                            color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                        )
                        Text(p.priceText, color = DW.Text2)
                    }
                }
            }
        }
    }

    when (dialog) {
        "tx", "conso" -> {
            val lines = if (dialog == "tx") state.transactions else state.consumption
            AlertDialog(
                onDismissRequest = { dialog = null },
                confirmButton = { TextButton(onClick = { dialog = null }) { Text("Fermer") } },
                title = { Text(if (dialog == "tx") "Transactions" else "Consommation") },
                text = {
                    if (lines.isEmpty()) Text("Rien pour le moment.")
                    else LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(lines.toList()) { Text(it, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp)) }
                    }
                },
            )
        }
        "promo" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Code promo") },
            text = { OutlinedTextField(promo, { promo = it }, singleLine = true, placeholder = { Text("Votre code") }) },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Annuler") } },
            confirmButton = {
                TextButton(onClick = {
                    val code = promo.trim().uppercase()
                    scope.launch {
                        Api.redeem(code, state.deviceId)
                            .onSuccess { state.grantPromo(code, it); toast("+$it Jetons"); promo = ""; dialog = null }
                            .onFailure { toast(it.message ?: "Erreur") }
                    }
                }) { Text("Valider") }
            },
        )
    }
}
