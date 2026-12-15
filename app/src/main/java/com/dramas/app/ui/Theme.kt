package com.dramas.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dramas.app.data.Series

object DW {
    val Bg = Color(0xFF0A0A0D)
    val Surface = Color(0xFF16161D)
    val Raised = Color(0xFF22222C)
    val Primary = Color(0xFFFF2E54)
    val PrimaryPressed = Color(0xFFD91E40)
    val GoldA = Color(0xFFF5C542)
    val GoldB = Color(0xFFD49A1A)
    val Text2 = Color(0xFFA0A0B0)
    val Disabled = Color(0xFF5C5C6E)
    val Success = Color(0xFF10B981)
    val Error = Color(0xFFEF4444)
    val Gold = Brush.linearGradient(listOf(GoldA, GoldB))
    val SheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

    /** Dégradé de secours (affiche absente ou en chargement), teinte stable par série. */
    fun poster(s: Series): Brush {
        val hue = ((s.id * 47) % 360).toFloat()
        return Brush.linearGradient(
            listOf(Color.hsv(hue, 0.55f, 0.45f), Color.hsv(hue, 0.6f, 0.12f)),
            start = Offset(0f, 0f),
            end = Offset(400f, 900f),
        )
    }
}

@Composable
fun DramasTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = DW.Primary,
            onPrimary = Color.White,
            background = DW.Bg,
            onBackground = Color.White,
            surface = DW.Surface,
            onSurface = Color.White,
            surfaceVariant = DW.Raised,
            onSurfaceVariant = DW.Text2,
        ),
        content = content,
    )
}

@Composable
fun Badge(text: String, modifier: Modifier = Modifier) {
    val gold = text == "VIP"
    Box(
        modifier
            .clip(RoundedCornerShape(bottomStart = 6.dp))
            .background(if (gold) DW.Gold else Brush.linearGradient(listOf(DW.Primary, DW.Primary)))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text,
            color = if (gold) Color(0xFF1A1200) else Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun PosterCard(series: Series, modifier: Modifier = Modifier, badge: String? = series.badge, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(DW.poster(series))
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f))
        if (series.posterUrl.isNotBlank()) {
            AsyncImage(
                model = series.posterUrl,
                contentDescription = series.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                .padding(8.dp),
        ) {
            Text(
                series.title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badge != null) Badge(badge, Modifier.align(Alignment.TopEnd).padding(6.dp))
    }
}

@Composable
fun Coin(size: Dp = 18.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(DW.Gold),
        contentAlignment = Alignment.Center,
    ) {
        Text("J", color = Color(0xFF1A1200), fontSize = (size.value * 0.6f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = modifier)
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = modifier)
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DW.Surface)
            .padding(16.dp),
    ) { content() }
}
