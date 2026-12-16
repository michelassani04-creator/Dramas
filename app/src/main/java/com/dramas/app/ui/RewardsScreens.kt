package com.dramas.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dramas.app.data.Api
import com.dramas.app.data.AppState
import com.dramas.app.data.PointItem
import com.dramas.app.data.RewardTask
import com.dramas.app.data.Series
import kotlinx.coroutines.launch

@Composable
fun RewardsScreen(state: AppState, onOpen: (Series) -> Unit, onGoHome: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(DW.Bg).statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            HeaderTab("Récompenses", page == 0) { page = 0 }
            HeaderTab("Points Membre", page == 1) { page = 1 }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            if (page == 0) RewardsPage(state, onOpen, onGoHome) else PointsPage(state)
        }
    }
}

@Composable
private fun RewardsPage(state: AppState, onOpen: (Series) -> Unit, onGoHome: () -> Unit) {
    val ctx = LocalContext.current
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }

    // Solde
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Coin(34.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("${state.tokens}", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Jetons (dont ${state.bonusTokens} bonus)", color = DW.Text2, fontSize = 13.sp)
            }
        }
    }

    // Connexion quotidienne
    val rewards = state.config.checkinRewards
    if (rewards.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Card {
            SectionTitle("Connexion quotidienne")
            val done = state.checkinDay % rewards.size
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rewards.forEachIndexed { i, r ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(if (i < done) Color(0xFF3A1019) else DW.Raised).padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Coin(20.dp)
                        Text("+$r", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("J${i + 1}", color = DW.Text2, fontSize = 11.sp)
                    }
                }
            }
            Button(
                onClick = {
                    val r = state.claimCheckin()
                    toast(if (r > 0) "+$r jetons" else "Déjà pointé aujourd'hui")
                },
                enabled = state.canCheckin,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DW.Primary, disabledContainerColor = DW.Raised),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(46.dp),
            ) { Text(if (state.canCheckin) "Pointer aujourd'hui" else "Revenez demain") }
        }
    }

    // Offres spéciales (séries avec une réduction définie dans le site admin)
    val offers = state.catalog.filter { it.offerPercent > 0 && !it.comingSoon }
    if (offers.isNotEmpty()) {
        Spacer(Modifier.height(20.dp))
        SectionTitle("Offres spéciales quotidiennes")
        LazyRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(offers, key = { it.id }) { s ->
                Column(Modifier.width(130.dp).clickable { onOpen(s) }) {
                    Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp))) {
                        PosterImage(s, Modifier.fillMaxSize())
                        Box(
                            Modifier.align(Alignment.TopStart).clip(RoundedCornerShape(bottomEnd = 8.dp))
                                .background(DW.Primary).padding(horizontal = 8.dp, vertical = 3.dp),
                        ) { Text("-${s.offerPercent}%", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    }
                    Text(
                        s.title, color = Color.White, fontSize = 14.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }

    // Tâches définies dans le site admin
    if (state.config.tasks.isNotEmpty()) {
        Spacer(Modifier.height(20.dp))
        SectionTitle("Gagner des jetons")
        Spacer(Modifier.height(10.dp))
        Card {
            state.config.tasks.forEachIndexed { i, t ->
                if (i > 0) Spacer(Modifier.height(14.dp))
                TaskRow(state, t) {
                    when (t.kind) {
                        "reserve" -> onGoHome()
                        "ads" -> {
                            if (state.runTask(t)) toast("+${t.reward} jetons")
                            else toast(if (state.simulate) "Limite atteinte pour aujourd'hui" else "Publicités bientôt disponibles")
                        }
                        "link" -> {
                            if (t.url.isNotBlank()) openUrl(ctx, t.url)
                            if (state.runTask(t)) toast("+${t.reward} jetons")
                        }
                        "invite" -> {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Rejoins-moi sur Dramas ! Mon code : ${state.userId}")
                            }
                            runCatching { ctx.startActivity(Intent.createChooser(send, "Inviter un ami")) }
                            if (state.runTask(t)) toast("+${t.reward} jetons")
                        }
                        else -> toast(if (state.runTask(t)) "+${t.reward} jetons" else "Bientôt disponible")
                    }
                }
            }
        }
    }

    // Code promo (validé par le serveur)
    Spacer(Modifier.height(20.dp))
    SectionTitle("Code promo")
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp)).background(DW.Raised).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
            if (code.isEmpty()) Text("Saisir un code", color = DW.Text2)
            BasicTextField(
                value = code,
                onValueChange = { code = it.uppercase() },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(10.dp))
        Button(
            onClick = {
                val c = code.trim()
                if (c.isNotEmpty()) scope.launch {
                    Api.redeem(c, state.deviceId)
                        .onSuccess { state.grantPromo(c, it); toast("+$it jetons"); code = "" }
                        .onFailure { toast(it.message ?: "Code invalide") }
                }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DW.Primary),
            modifier = Modifier.height(48.dp),
        ) { Text("Valider") }
    }
}

@Composable
private fun TaskRow(state: AppState, t: RewardTask, onClick: () -> Unit) {
    val done = state.taskDone(t)
    val progress = if (t.limit > 0) "  ${state.taskCount(t)}/${t.limit}" else ""
    val action = when {
        done -> "Fait"
        t.kind == "reserve" -> "Réserver"
        t.kind == "ads" -> "Regarder"
        t.kind == "notif" -> "Activer"
        t.kind == "email" -> "Lier"
        t.kind == "invite" -> "Inviter"
        else -> "Aller"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(t.title, color = Color.White, fontSize = 15.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Coin(14.dp)
                Spacer(Modifier.width(4.dp))
                Text("+${t.reward}$progress", color = DW.GoldA, fontSize = 13.sp)
            }
        }
        Box(
            Modifier.clip(RoundedCornerShape(999.dp))
                .background(if (done) DW.Raised else DW.Primary)
                .then(if (done) Modifier else Modifier.clickable(onClick = onClick))
                .padding(horizontal = 18.dp, vertical = 8.dp),
        ) { Text(action, color = if (done) DW.Disabled else Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
    }
}

@Composable
private fun PointsPage(state: AppState) {
    val toast = rememberToast()
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF3A1019), Color(0xFF16161D)))).padding(20.dp),
    ) {
        Column {
            Text("Mes points", color = DW.Text2, fontSize = 14.sp)
            Text("${state.points}", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
            val chest = state.config.chestPoints
            if (chest > 0) {
                Text("Coffre quotidien : +$chest points", color = DW.Text2, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                Button(
                    onClick = { val g = state.openChest(); toast(if (g > 0) "+$g points" else "Déjà ouvert aujourd'hui") },
                    enabled = state.canOpenChest,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DW.Primary, disabledContainerColor = DW.Raised),
                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth().height(46.dp),
                ) { Text(if (state.canOpenChest) "Débloquer maintenant" else "Revenez demain") }
            }
        }
    }
    Spacer(Modifier.height(20.dp))
    SectionTitle("Échange")
    Spacer(Modifier.height(10.dp))
    if (state.config.pointItems.isEmpty()) {
        EmptyHint("Aucun article d'échange pour le moment.")
    }
    state.config.pointItems.forEach { item ->
        ExchangeRow(state, item) {
            toast(if (state.exchange(item)) "Échange réussi : VIP +${item.days} j" else "Points insuffisants")
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ExchangeRow(state: AppState, item: PointItem, onClick: () -> Unit) {
    val ok = state.points >= item.points
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DW.Surface).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.title, color = Color.White, fontSize = 15.sp)
            Text("${item.points} points", color = DW.Text2, fontSize = 13.sp)
        }
        Box(
            Modifier.clip(RoundedCornerShape(999.dp)).background(if (ok) DW.Primary else DW.Raised)
                .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp),
        ) { Text("Échanger", color = if (ok) Color.White else DW.Disabled, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
    }
}
