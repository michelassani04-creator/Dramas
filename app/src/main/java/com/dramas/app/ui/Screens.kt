package com.dramas.app.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import com.dramas.app.data.AppState
import com.dramas.app.data.Api
import com.dramas.app.data.Series
import kotlinx.coroutines.launch

/* ======================= EXPLORER ======================= */

@Composable
fun ExploreScreen(state: AppState, onOpen: (Series) -> Unit) {
    var query by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("Tout") }
    val all = state.catalog
    val genres = listOf("Tout") + state.config.genres
    val filtered = all.filter {
        (genre == "Tout" || it.genre.contains(genre, ignoreCase = true)) &&
            (query.isBlank() || it.title.contains(query, ignoreCase = true))
    }
    val featured = all.filter { it.featured }.ifEmpty { all }.take(5)
    val top = all.sortedByDescending { it.likes }.take(10)
    val heroPager = rememberPagerState { featured.size }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ScreenTitle("Dramas")
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Rechercher une série...", color = DW.Text2) },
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
                    modifier = Modifier.fillMaxWidth(),
                )
                if (genres.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(genres) { g ->
                            FilterChip(
                                selected = genre == g,
                                onClick = { genre = g },
                                label = { Text(g, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = DW.Raised,
                                    labelColor = DW.Text2,
                                    selectedContainerColor = Color.White,
                                    selectedLabelColor = DW.Bg,
                                ),
                            )
                        }
                    }
                }
            }
        }

        if (all.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { EmptyCatalog(state) }
            return@LazyVerticalGrid
        }

        if (query.isBlank() && genre == "Tout") {
            item(span = { GridItemSpan(maxLineSpan) }) {
                HorizontalPager(heroPager, Modifier.fillMaxWidth().height(190.dp), pageSpacing = 10.dp) { i ->
                    val s = featured[i]
                    Box(
                        Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(DW.poster(s))
                            .clickable { onOpen(s) },
                    ) {
                        val img = s.bannerUrl.ifBlank { s.posterUrl }
                        if (img.isNotBlank()) AsyncImage(img, s.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                                .padding(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(s.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2)
                                Row(
                                    Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White).padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.PlayArrow, null, tint = DW.Bg, modifier = Modifier.size(16.dp))
                                    Text("Lecture", color = DW.Bg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        if (s.badge != null) Badge(s.badge, Modifier.align(Alignment.TopStart).padding(10.dp))
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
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
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Top 10 Aujourd'hui") }
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(top.withIndex().toList()) { (i, s) ->
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${i + 1}", color = DW.Disabled, fontSize = 56.sp, fontWeight = FontWeight.Bold)
                            Box(Modifier.width(96.dp)) { PosterCard(s, badge = null) { onOpen(s) } }
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Catalogue") }
        }

        if (filtered.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { Text("Aucun résultat", color = DW.Text2) }
        }
        items(filtered, key = { it.id }) { s -> PosterCard(s) { onOpen(s) } }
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
        ScreenTitle("Récompenses")
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Coin(28.dp)
                Spacer(Modifier.width(10.dp))
                Text("${state.tokens} Jetons", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Text("Achetés (permanents) : ${state.paidTokens}", color = DW.Text2, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            Text("Bonus (expirent sous 7 jours) : ${state.bonusTokens}", color = DW.Text2, fontSize = 13.sp)
        }
        if (rewards.isNotEmpty()) {
            Card {
                SectionTitle("Connexion quotidienne")
                Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rewards.forEachIndexed { i, r ->
                        val done = i < today || (i == today && !state.canCheckin)
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                .background(if (i == today && state.canCheckin) DW.Primary.copy(alpha = 0.2f) else DW.Raised)
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("J${i + 1}", color = DW.Text2, fontSize = 10.sp)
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
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (state.canCheckin) "Réclamer la récompense du jour" else "Revenez demain") }
            }
        }
        Card {
            SectionTitle("Tâches quotidiennes")
            TaskRow("Regarder 5 vidéos publicitaires", "+10 par pub", "Regarder (${state.adsTaskToday}/5)") {
                if (state.watchAdTask()) toast("+10 Jetons") else toast("Publicités bientôt disponibles")
            }
            TaskRow("Activer les notifications Push", "+30 (une fois)", if ("notif" in state.doneTasks) "Fait" else "Activer") {
                if (state.completeOnce("notif", 30)) toast("+30 Jetons") else toast("Bientôt disponible")
            }
            TaskRow("Lier une adresse e-mail ou un numéro", "+50 (une fois)", if ("link" in state.doneTasks) "Fait" else "Lier") {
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
            Text(title, color = Color.White, fontSize = 14.sp)
            Text(reward, color = DW.GoldA, fontSize = 12.sp)
        }
        TextButton(onClick = onClick) { Text(action, color = DW.Primary, fontWeight = FontWeight.SemiBold) }
    }
}

/* ======================= MA LISTE ======================= */

@Composable
fun MyListScreen(state: AppState, onOpen: (Series) -> Unit) {
    var sub by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    val favs = state.catalog.filter { it.id in state.favorites }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle("Ma Liste", Modifier.weight(1f))
            if (sub == 0 && favs.isNotEmpty()) {
                TextButton(onClick = { editing = !editing }) { Text(if (editing) "Terminé" else "Modifier", color = DW.Primary) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(bottom = 12.dp)) {
            listOf("Mes Favoris", "Historique").forEachIndexed { i, l ->
                Text(
                    l, fontWeight = FontWeight.SemiBold,
                    color = if (sub == i) Color.White else DW.Text2,
                    modifier = Modifier.clickable { sub = i; editing = false },
                )
            }
        }
        if (sub == 0) {
            if (favs.isEmpty()) Text("Aucun favori. Touchez le + sur une série.", color = DW.Text2)
            LazyVerticalGrid(
                GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(favs, key = { it.id }) { s ->
                    PosterCard(s, badge = if (editing) "RETIRER" else if (state.hasNew(s)) "NOUVEAU" else s.badge) {
                        if (editing) state.toggleFavorite(s.id) else onOpen(s)
                    }
                }
            }
        } else {
            val rows = state.history.mapNotNull { (id, ep) -> state.catalog.firstOrNull { it.id == id }?.let { it to ep } }
            if (rows.isEmpty()) Text("Votre historique est vide.", color = DW.Text2)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(rows) { (s, ep) ->
                    Row(Modifier.fillMaxWidth().clickable { onOpen(s) }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(60.dp)) { PosterCard(s, badge = null) { onOpen(s) } }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(s.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Vu jusqu'à l'épisode $ep", color = DW.Text2, fontSize = 12.sp)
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

/* ======================= PROFIL & BOUTIQUE ======================= */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(state: AppState) {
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
            Box(Modifier.size(64.dp).clip(CircleShape).background(DW.Raised), contentAlignment = Alignment.Center) {
                Text("U", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.padding(start = 14.dp)) {
                Text("Utilisateur_${state.userId}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "ID : ${state.userId} (copier)", color = DW.Text2, fontSize = 13.sp,
                    modifier = Modifier.clickable { clip.setText(AnnotatedString(state.userId)); toast("ID copié") },
                )
            }
        }
        Button(
            onClick = { toast("Connexion bientôt disponible") },
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DW.Raised),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Se connecter / Sauvegarder mon compte") }

        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Coin(24.dp)
                Spacer(Modifier.width(8.dp))
                Text("${state.tokens} Jetons", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                Button(onClick = { shop = true }, colors = ButtonDefaults.buttonColors(containerColor = DW.Primary), shape = RoundedCornerShape(999.dp)) {
                    Text("Recharger")
                }
            }
        }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DW.Gold).padding(14.dp)) {
            Text(
                if (state.vip) "VIP actif" else "Activer le Pass VIP",
                color = Color(0xFF1A1200), fontWeight = FontWeight.Bold,
            )
        }

        val menu = listOf(
            "Historique des transactions" to "tx",
            "Historique de consommation" to "conso",
            "Saisir un code promo" to "promo",
            "Langue de l'application" to "lang",
            "Centre d'aide & Support" to "help",
            "Paramètres légaux" to "legal",
        )
        Card {
            menu.forEach { (label, key) ->
                Text(
                    label, color = Color.White, fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (key == "lang" || key == "help" || key == "legal") toast("Bientôt disponible") else dialog = key
                    }.padding(vertical = 12.dp),
                )
            }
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
                    else LazyColumn(Modifier.heightIn(max = 320.dp)) { items(lines.toList()) { Text(it, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp)) } }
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
