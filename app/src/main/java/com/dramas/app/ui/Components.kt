package com.dramas.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dramas.app.data.AppState
import com.dramas.app.data.Series
import kotlinx.coroutines.launch

@Composable
fun rememberToast(): (String) -> Unit {
    val ctx = LocalContext.current
    return remember { { t: String -> Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show() } }
}

fun openUrl(ctx: Context, url: String): Boolean = try {
    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: Exception) {
    false
}

/** Libellé du badge d'une affiche : VIP, Doublé, ou le badge défini dans le site admin. */
fun Series.badgeText(): String? = when {
    vipOnly -> "VIP"
    dubbed -> "Doublé"
    else -> badge
}

@Composable
fun HeaderTab(text: String, selected: Boolean, size: Int = 20, onClick: () -> Unit) {
    Column(
        Modifier
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            color = if (selected) Color.White else DW.Text2,
            fontSize = (if (selected) size else size - 3).sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
        Box(
            Modifier.padding(top = 4.dp).width(26.dp).height(3.dp)
                .background(if (selected) DW.Primary else Color.Transparent, RoundedCornerShape(2.dp)),
        )
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF3A1019) else DW.Raised)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(text, color = if (selected) DW.Primary else Color.White, fontSize = 15.sp, maxLines = 1)
    }
}

@Composable
fun SmallTag(text: String, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(6.dp)).background(DW.Raised).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(text, color = Color(0xFFCCCCD6), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun PosterImage(s: Series, modifier: Modifier = Modifier) {
    Box(modifier.background(DW.poster(s))) {
        if (s.posterUrl.isNotBlank()) {
            AsyncImage(
                model = s.posterUrl,
                contentDescription = s.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/** Affiche 2:3 avec badge, titre sur 2 lignes et, au choix, une ou deux étiquettes. */
@Composable
fun SeriesCard(s: Series, modifier: Modifier = Modifier, twoTags: Boolean = false, onClick: () -> Unit) {
    Column(modifier.clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp))) {
            PosterImage(s, Modifier.fillMaxSize())
            s.badgeText()?.let { Badge(it, Modifier.align(Alignment.TopEnd)) }
        }
        Text(
            s.title, color = Color.White, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (twoTags) {
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                s.chips.take(2).forEach { SmallTag(it, Modifier.weight(1f, fill = false)) }
            }
        } else {
            s.chips.firstOrNull()?.let {
                Text(it, color = DW.Text2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun ScreenBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour", tint = Color.White) }
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun MenuRow(icon: ImageVector, label: String, trailing: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, color = DW.Text2, fontSize = 14.sp, maxLines = 1)
        if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = DW.Disabled)
    }
}

@Composable
fun EmptyCatalog(state: AppState) {
    val scope = rememberCoroutineScope()
    if (state.loading) {
        LoadingSkeleton()
        return
    }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state.loading) {
            CircularProgressIndicator(color = DW.Primary)
        } else {
            Text(state.loadError ?: "Aucune série publiée pour le moment.", color = DW.Text2, textAlign = TextAlign.Center)
            Button(
                onClick = { scope.launch { state.refresh() } },
                colors = ButtonDefaults.buttonColors(containerColor = DW.Primary),
                modifier = Modifier.padding(top = 16.dp),
            ) { Text("Réessayer") }
        }
    }
}

@Composable
fun EmptyHint(text: String) {
    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        Text(text, color = DW.Text2, textAlign = TextAlign.Center)
    }
}
