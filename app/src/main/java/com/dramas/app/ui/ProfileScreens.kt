package com.dramas.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import com.dramas.app.data.Api
import com.dramas.app.data.AppState
import com.dramas.app.data.TokenPack
import com.dramas.app.data.VipPlan
import com.dramas.app.data.fullDate
import kotlinx.coroutines.launch
import java.util.Locale

private val VipBanner = Brush.linearGradient(listOf(Color(0xFFFFE6A8), Color(0xFFFFB347)))

private fun discount(p: VipPlan): Int =
    if (p.compareUsd > p.priceUsd && p.compareUsd > 0) (100 - p.priceUsd * 100 / p.compareUsd).toInt() else 0

@Composable
fun ProfileScreen(
    state: AppState,
    onRewards: () -> Unit,
    onShop: () -> Unit,
    onVip: () -> Unit,
    onSettings: () -> Unit,
    onAccount: () -> Unit,
) {
    val toast = rememberToast()
    val clip = LocalClipboardManager.current
    var dialog by remember { mutableStateOf<String?>(null) }
    val plan = state.config.vipPlans.firstOrNull()
    val ctx = LocalContext.current

    fun help() {
        val c = state.config
        if (c.supportUrl.isNotBlank()) {
            if (!openUrl(ctx, c.supportUrl)) toast("Page non disponible")
        } else if (c.supportEmail.isNotBlank()) {
            val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + c.supportEmail))
                .putExtra(Intent.EXTRA_SUBJECT, "Dramas - aide (ID ${state.userId})")
            try { ctx.startActivity(mail) } catch (e: Exception) { toast("Aucune application e-mail") }
        } else {
            toast("Aide bientôt disponible")
        }
    }

    Column(Modifier.fillMaxSize().background(DW.Bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = { toast("Aucune notification") }) { Icon(Icons.Filled.Notifications, "Notifications", tint = Color.White) }
        }
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(78.dp).clip(CircleShape).background(DW.Raised), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Person, null, tint = DW.Text2, modifier = Modifier.size(44.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    if (state.email.isNotEmpty()) state.email else "Invité ${state.userId}",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1,
                )
                Row(
                    Modifier.clickable { clip.setText(AnnotatedString(state.userId)); toast("ID copié") },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ID : ${state.userId}", color = DW.Text2, fontSize = 14.sp)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Outlined.ContentCopy, null, tint = DW.Text2, modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // Bannière VIP
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(VipBanner).padding(14.dp)) {
            Column {
                Text(
                    if (state.vip) "Vous êtes VIP" else "Profitez de tous les avantages VIP",
                    color = Color(0xFF4A2A00), fontWeight = FontWeight.Bold, fontSize = 17.sp,
                )
                Text(
                    if (state.vip) "Actif jusqu'au ${fullDate(state.vipUntil)}" else "Tous les épisodes débloqués, séries réservées VIP",
                    color = Color(0xFF6B4300), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                )
                Box(
                    Modifier.padding(top = 12.dp).fillMaxWidth().height(46.dp).clip(RoundedCornerShape(999.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFFFA11A), Color(0xFFFF7A00))))
                        .clickable(onClick = onVip),
                    contentAlignment = Alignment.Center,
                ) { Text(if (state.vip) "Prolonger →" else "Activer →", color = Color(0xFF3A1F00), fontWeight = FontWeight.Bold, fontSize = 17.sp) }
            }
            if (plan != null && discount(plan) > 0 && !state.vip) {
                Text(
                    "-${discount(plan)}%", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(4.dp)).background(Color(0xFF2EE6A8)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("${state.tokens}", "Solde", Modifier.weight(1f).clickable(onClick = onShop))
            StatCard("${state.points}", "Points", Modifier.weight(1f).clickable(onClick = onRewards))
            StatCard("${state.favorites.size}", "Favoris", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))

        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(DW.Surface)) {
            MenuRow(Icons.Outlined.Person, if (state.email.isNotEmpty()) "Mon compte" else "Créer un compte / Se connecter", onClick = onAccount)
            MenuRow(Icons.Outlined.Payments, "Recharger", onClick = onShop)
            MenuRow(Icons.Outlined.CardGiftcard, "Gagner des récompenses", onClick = onRewards)
            MenuRow(Icons.Outlined.Receipt, "Historique des achats") { dialog = "tx" }
            MenuRow(Icons.Outlined.WorkspacePremium, "Consommation de jetons") { dialog = "conso" }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(DW.Surface)) {
            MenuRow(Icons.Outlined.Settings, "Paramètres", onClick = onSettings)
            MenuRow(Icons.Outlined.Info, "Aide & Feedback") { help() }
        }
    }

    dialog?.let { d ->
        val lines = if (d == "tx") state.transactions else state.consumption
        AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = DW.Surface,
            title = { Text(if (d == "tx") "Historique des achats" else "Consommation de jetons", color = Color.White) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (lines.isEmpty()) Text("Rien pour le moment.", color = DW.Text2)
                    lines.take(100).forEach { Text(it, color = DW.Text2, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp)) }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Fermer", color = DW.Primary) } },
        )
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(DW.Surface).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = DW.Text2, fontSize = 13.sp)
    }
}

// ---------- Magasin ----------
@Composable
fun ShopScreen(state: AppState, onBack: () -> Unit, onVip: () -> Unit) {
    val toast = rememberToast()
    var selected by remember { mutableStateOf<TokenPack?>(null) }
    val picked = selected ?: state.config.packs.firstOrNull()
    Column(Modifier.fillMaxSize().background(DW.Bg)) {
        ScreenBar("Magasin", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Coin(30.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("${state.tokens} jetons", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Payés : ${state.paidTokens}  ·  Bonus : ${state.bonusTokens}", color = DW.Text2, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionTitle("Packs de jetons")
            Spacer(Modifier.height(10.dp))
            if (state.config.packs.isEmpty()) Text("Aucun pack disponible pour le moment.", color = DW.Text2)
            state.config.packs.chunked(2).forEach { row ->
                Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { p ->
                        val on = p.id == picked?.id
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(DW.Surface)
                                .border(if (on) 2.dp else 1.dp, if (on) DW.GoldA else DW.Raised, RoundedCornerShape(12.dp))
                                .clickable { selected = p },
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Coin(22.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text("${p.tokens}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    if (p.bonus > 0) "+${p.bonus} bonus" else " ",
                                    color = DW.GoldA, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                                )
                                Text(p.priceText, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                            }
                            if (p.bonusPercent > 0) {
                                Badge("+${p.bonusPercent}%", Modifier.align(Alignment.TopEnd))
                            } else if (p.label != null) {
                                Badge(p.label, Modifier.align(Alignment.TopEnd))
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (state.config.vipPlans.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                SectionTitle("Abonnement VIP")
                Spacer(Modifier.height(10.dp))
                state.config.vipPlans.forEach { plan ->
                    PlanCard(plan, false) { onVip() }
                    Spacer(Modifier.height(10.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        if (picked != null) {
            Box(Modifier.fillMaxWidth().background(DW.Surface).padding(16.dp)) {
                Button(
                    onClick = { toast(if (state.buyPack(picked)) "Achat simulé (version test)" else "Paiement bientôt disponible") },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DW.Primary),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) { Text("Acheter · ${picked.priceText}", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
        }
    }
}

@Composable
private fun PlanCard(plan: VipPlan, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DW.Surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) DW.GoldA else DW.Raised, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(plan.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (plan.note.isNotBlank()) Text(plan.note, color = DW.Text2, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                Text(if (plan.withAds) "Avec publicités" else "Sans publicité", color = DW.Text2, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(plan.priceText, color = DW.GoldA, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (plan.compareText.isNotEmpty()) {
                    Text(plan.compareText, color = DW.Disabled, fontSize = 13.sp, textDecoration = TextDecoration.LineThrough)
                }
            }
        }
        if (plan.badge.isNotBlank()) Badge(plan.badge, Modifier.align(Alignment.TopEnd))
    }
}

// ---------- VIP ----------
@Composable
fun VipScreen(state: AppState, onBack: () -> Unit) {
    val toast = rememberToast()
    var selected by remember { mutableStateOf<VipPlan?>(null) }
    val picked = selected ?: state.config.vipPlans.firstOrNull()
    Column(Modifier.fillMaxSize().background(DW.Bg)) {
        ScreenBar("VIP", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(VipBanner).padding(18.dp)) {
                Column {
                    Text(
                        if (state.vip) "VIP actif jusqu'au ${fullDate(state.vipUntil)}" else "Devenez VIP",
                        color = Color(0xFF4A2A00), fontWeight = FontWeight.Bold, fontSize = 20.sp,
                    )
                    Text("Profitez de tout le catalogue sans limite.", color = Color(0xFF6B4300), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            if (state.config.vipPlans.isEmpty()) Text("Aucune formule disponible pour le moment.", color = DW.Text2)
            state.config.vipPlans.forEach { plan ->
                PlanCard(plan, plan.id == picked?.id) { selected = plan }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(8.dp))
            SectionTitle("Vos avantages")
            Spacer(Modifier.height(8.dp))
            Benefit("Tous les épisodes débloqués, sans dépenser de jetons")
            Benefit("Accès aux séries réservées aux VIP")
            if (picked != null && !picked.withAds) Benefit("Expérience sans publicité")
            Spacer(Modifier.height(16.dp))
        }
        if (picked != null) {
            Box(Modifier.fillMaxWidth().background(DW.Surface).padding(16.dp)) {
                Button(
                    onClick = { toast(if (state.activateVip(picked)) "Adhésion simulée (version test)" else "Paiement bientôt disponible") },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DW.GoldA, contentColor = Color(0xFF1A1200)),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) { Text("Adhésion · ${picked.priceText}", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
        }
    }
}

@Composable
private fun Benefit(text: String) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Check, null, tint = DW.GoldA, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color.White, fontSize = 15.sp)
    }
}

// ---------- Paramètres ----------
@Composable
fun SettingsScreen(state: AppState, onBack: () -> Unit, onVip: () -> Unit, onAccount: () -> Unit) {
    val ctx = LocalContext.current
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    val clip = LocalClipboardManager.current
    var confirmWipe by remember { mutableStateOf(false) }

    fun page(url: String) {
        if (url.isBlank() || !openUrl(ctx, url)) toast("Page non disponible")
    }

    Column(Modifier.fillMaxSize().background(DW.Bg)) {
        ScreenBar("Paramètres", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(DW.Surface)) {
                MenuRow(Icons.Outlined.Person, "Compte", if (state.email.isNotEmpty()) state.email else "Invité", onAccount)
                MenuRow(Icons.Outlined.WorkspacePremium, "Gérer l'abonnement", if (state.vip) fullDate(state.vipUntil) else "Aucun", onVip)
                MenuRow(Icons.Outlined.Language, "Pays / Région", Locale.getDefault().displayCountry)
                MenuRow(Icons.Outlined.Info, "Conditions d'utilisation") { page(state.config.termsUrl) }
                MenuRow(Icons.Outlined.Info, "Politique de confidentialité") { page(state.config.privacyUrl) }
            }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(DW.Surface)) {
                MenuRow(Icons.Outlined.Wifi, "Diagnostic réseau") {
                    scope.launch {
                        val ms = Api.ping()
                        toast(if (ms != null) "Serveur joignable ($ms ms)" else "Serveur injoignable")
                    }
                }
                MenuRow(Icons.Outlined.Delete, "Vider le cache") {
                    ctx.imageLoader.diskCache?.clear()
                    ctx.imageLoader.memoryCache?.clear()
                    toast("Cache vidé")
                }
                MenuRow(Icons.Outlined.ContentCopy, "ID de l'appareil", state.userId) {
                    clip.setText(AnnotatedString(state.deviceId)); toast("ID copié")
                }
                MenuRow(Icons.Outlined.Star, "Évaluez-nous") {
                    val ok = openUrl(ctx, "market://details?id=${ctx.packageName}") ||
                        openUrl(ctx, "https://play.google.com/store/apps/details?id=${ctx.packageName}")
                    if (!ok) toast("Play Store indisponible")
                }
                MenuRow(Icons.Outlined.Delete, "Réinitialiser cet appareil") { confirmWipe = true }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            containerColor = DW.Surface,
            title = { Text("Réinitialiser l'appareil ?", color = Color.White) },
            text = {
                Text(
                    if (state.email.isNotEmpty()) {
                        "Favoris et historique seront effacés et vous serez déconnecté. Vos jetons restent sur votre compte."
                    } else {
                        "Favoris et historique seront effacés. Vous êtes en compte invité : vos jetons, points et VIP seront perdus définitivement."
                    },
                    color = DW.Text2,
                )
            },
            confirmButton = {
                TextButton(onClick = { state.wipeLocalData(); confirmWipe = false; toast("Appareil réinitialisé") }) {
                    Text("Réinitialiser", color = DW.Error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Annuler", color = Color.White) } },
        )
    }
}
