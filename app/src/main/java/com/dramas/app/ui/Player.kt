package com.dramas.app.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.dramas.app.data.AppState
import com.dramas.app.data.Series
import kotlinx.coroutines.delay

@UnstableApi
@Composable
fun VideoSurface(url: String, nextUrl: String?, paused: Boolean, muted: Boolean, speed: Float, onEnded: () -> Unit) {
    val ctx = LocalContext.current
    val onEndedNow by rememberUpdatedState(onEnded)
    val player = remember(url) {
        // Tampon court (peu de données gaspillées si on swipe), qualité adaptée à l'écran, cache disque.
        val load = DefaultLoadControl.Builder()
            .setBufferDurationsMs(5_000, 12_000, 1_000, 2_000)
            .build()
        val tracks = DefaultTrackSelector(ctx).apply {
            parameters = buildUponParameters()
                .setViewportSizeToPhysicalDisplaySize(ctx, true)
                .setMaxVideoBitrate(1_500_000)
                .build()
        }
        ExoPlayer.Builder(ctx)
            .setLoadControl(load)
            .setTrackSelector(tracks)
            .setMediaSourceFactory(DefaultMediaSourceFactory(MediaCache.factory(ctx)))
            .build().apply {
                setMediaItem(MediaItem.fromUri(url))
                repeatMode = Player.REPEAT_MODE_OFF
                prepare()
            }
    }
    // Précharge le début de l'épisode suivant une fois celui-ci bien lancé
    LaunchedEffect(nextUrl) {
        if (!nextUrl.isNullOrBlank()) {
            delay(3000)
            MediaCache.preload(ctx, nextUrl)
        }
    }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) onEndedNow()
            }
        }
        player.addListener(l)
        onDispose {
            player.removeListener(l)
            player.release()
        }
    }
    LaunchedEffect(paused, player) { player.playWhenReady = !paused }
    LaunchedEffect(muted, player) { player.volume = if (muted) 0f else 1f }
    LaunchedEffect(speed, player) { player.setPlaybackSpeed(speed) }
    AndroidView(
        factory = {
            PlayerView(it).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                this.player = player
            }
        },
        update = { it.player = player },
        modifier = Modifier.fillMaxSize(),
    )
}

@OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)
@Composable
fun EpisodePlayer(
    state: AppState,
    series: Series,
    active: Boolean,
    onBack: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val total = series.episodes.size
    var episode by remember(series.id) { mutableIntStateOf(state.lastEpisode(series.id).coerceIn(1, maxOf(total, 1))) }
    var paused by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var showEpisodes by remember { mutableStateOf(false) }
    var paywallEp by remember { mutableStateOf<Int?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }

    fun goTo(ep: Int) {
        if (ep < 1 || ep > total) return
        if (state.isUnlocked(series, ep) || (state.autoUnlock && state.unlock(series, ep))) {
            episode = ep
            paused = false
        } else {
            paywallEp = ep
        }
    }

    LaunchedEffect(active, series.id) { if (active) state.recordView(series) }

    LaunchedEffect(active, episode) {
        if (active) state.markSeen(series)
        if (active && total > 0) {
            delay(3000)
            state.saveProgress(series.id, episode)
        }
    }

    val ep = series.episode(episode)
    val unlocked = ep != null && state.isUnlocked(series, episode)
    val playing = ep != null && unlocked && active && ep.videoUrl.isNotBlank()

    Box(Modifier.fillMaxSize().background(DW.poster(series))) {
        // Changement d'épisode : la vidéo glisse comme sur TikTok (l'ancienne est mise en pause et coupée)
        AnimatedContent(
            targetState = episode,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it / 3 } + fadeOut())
                } else {
                    (slideInVertically { -it } + fadeIn()) togetherWith (slideOutVertically { it / 3 } + fadeOut())
                }
            },
            modifier = Modifier.fillMaxSize(),
            label = "episode",
        ) { n ->
            val e = series.episode(n)
            val leaving = n != episode
            val canPlay = e != null && state.isUnlocked(series, n) && active && e.videoUrl.isNotBlank()
            Box(Modifier.fillMaxSize().background(DW.poster(series))) {
                if (series.posterUrl.isNotBlank() && !canPlay) {
                    AsyncImage(series.posterUrl, series.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Color(0x66000000)))
                }
                if (canPlay && e != null) {
                    VideoSurface(
                        url = e.videoUrl,
                        nextUrl = series.episode(n + 1)?.takeIf { state.isUnlocked(series, n + 1) }?.videoUrl,
                        paused = leaving || paused || paywallEp != null || showEpisodes,
                        muted = muted || leaving,
                        speed = speed,
                        onEnded = { goTo(n + 1) },
                    )
                }
            }
        }

        // Appui simple au centre : pause / lecture
        // Appui = pause ; glisser vers le haut = épisode suivant, vers le bas = épisode précédent
        Box(
            Modifier.fillMaxSize()
                .pointerInput(episode, total) {
                    var dy = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dy = 0f },
                        onVerticalDrag = { _, d -> dy += d },
                        onDragEnd = {
                            if (dy < -120f) goTo(episode + 1) else if (dy > 120f) goTo(episode - 1)
                        },
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { paused = !paused },
        )
        if (paused && unlocked) {
            Icon(Icons.Filled.PlayArrow, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.Center).size(72.dp))
        }
        if (total == 0) {
            Text("Épisodes bientôt disponibles", color = DW.Text2, modifier = Modifier.align(Alignment.Center))
        } else if (!unlocked) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Lock, null, tint = DW.GoldA, modifier = Modifier.size(48.dp))
                Text("Épisode verrouillé", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                Button(
                    onClick = { paywallEp = episode },
                    colors = ButtonDefaults.buttonColors(containerColor = DW.Primary),
                    modifier = Modifier.padding(top = 12.dp),
                ) { Text("Débloquer") }
            }
        }

        // Épisode suivant verrouillé : fond assombri + cadenas central (le tiroir de déblocage monte par-dessus)
        if (paywallEp != null) {
            Box(Modifier.fillMaxSize().background(Color(0xCC0A0A0D)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Lock, null, tint = DW.GoldA, modifier = Modifier.size(56.dp))
            }
        }

        // Dégradé de lisibilité
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(280.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, DW.Bg.copy(alpha = 0.9f)))),
        )

        // Haut : retour, recherche, son
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour", tint = Color.White) }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { muted = !muted }) {
                Icon(if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, "Son", tint = Color.White)
            }
            if (onSearch != null) {
                IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, "Rechercher", tint = Color.White) }
            }
        }

        // Colonne d'actions à droite
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            val fav = series.id in state.favorites
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(DW.poster(series))
                    .border(1.dp, Color.White, RoundedCornerShape(8.dp))
                    .clickable { state.toggleFavorite(series.id) },
            ) {
                if (series.posterUrl.isNotBlank()) {
                    AsyncImage(series.posterUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Box(
                    Modifier.align(Alignment.BottomCenter).size(18.dp).clip(CircleShape).background(DW.Primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (fav) Icons.Filled.Check else Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
            val liked = series.id in state.liked
            val likeScale by animateFloatAsState(
                targetValue = if (liked) 1.18f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy),
                label = "like",
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "J'aime",
                    tint = if (liked) DW.Primary else Color.White,
                    modifier = Modifier.size(32.dp).scale(likeScale).clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        state.toggleLike(series.id)
                    },
                )
                Text(series.likesText, color = Color.White, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { showEpisodes = true }) {
                Icon(Icons.AutoMirrored.Filled.List, "Épisodes", tint = Color.White, modifier = Modifier.size(32.dp))
                Text("Épisodes", color = Color.White, fontSize = 12.sp)
            }
            Text(
                if (speed == 1f) "1x" else "${speed}x".replace(".0x", "x"),
                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable {
                    speed = when (speed) { 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; 2f -> 0.75f; else -> 1f }
                },
            )
            Icon(
                Icons.Filled.Share, "Partager", tint = Color.White,
                modifier = Modifier.size(32.dp).clickable {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Regarde « ${series.title} » (épisode $episode) sur Dramas")
                    }
                    ctx.startActivity(Intent.createChooser(send, "Partager"))
                },
            )
        }

        // Infos en bas à gauche
        Column(
            Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 80.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (series.badge != null) Badge(series.badge)
            Text(series.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("Ép. $episode / $total · ${series.genre}", color = DW.Text2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            if (series.synopsis.isNotBlank()) {
                Text(
                    series.synopsis, color = DW.Text2, fontSize = 14.sp,
                    maxLines = if (expanded) 8 else 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { expanded = !expanded },
                )
                if (!expanded && series.synopsis.length > 90) {
                    Text("…plus", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { expanded = true })
                }
            }
            Button(
                onClick = { goTo(episode + 1) },
                enabled = episode < total,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DW.Primary),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                Text("Regarder la suite", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showEpisodes) {
        ModalBottomSheet(onDismissRequest = { showEpisodes = false }, containerColor = DW.Surface, shape = DW.SheetShape) {
            EpisodesSheet(
                state, series, episode,
                onClose = { showEpisodes = false },
                onPick = { n -> showEpisodes = false; goTo(n) },
            )
        }
    }
    paywallEp?.let { pe ->
        ModalBottomSheet(onDismissRequest = { paywallEp = null }, containerColor = DW.Surface, shape = DW.SheetShape) {
            PaywallSheet(state, series, pe, onUnlocked = { paywallEp = null; goTo(pe) })
        }
    }
}

@Composable
fun EpisodesSheet(state: AppState, series: Series, current: Int, onClose: () -> Unit, onPick: (Int) -> Unit) {
    val total = series.episodes.size
    val ranges = (1..maxOf(total, 1) step 30).map { it to minOf(it + 29, total) }
    var sel by remember { mutableIntStateOf((current - 1) / 30) }
    val r = ranges[sel.coerceIn(0, ranges.size - 1)]
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Épisodes — ${series.title}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            val isFav = series.id in state.favorites
            IconButton(onClick = { state.toggleFavorite(series.id) }) {
                Icon(
                    if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favori",
                    tint = if (isFav) DW.Primary else Color.White,
                )
            }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Fermer", tint = Color.White) }
        }
        if (ranges.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                ranges.forEachIndexed { i, (a, b) ->
                    Text(
                        "$a-$b", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = if (i == sel) Color.White else DW.Text2,
                        modifier = Modifier.clickable { sel = i },
                    )
                }
            }
        }
        LazyVerticalGrid(
            GridCells.Fixed(5),
            Modifier.heightIn(max = 300.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items((r.first..r.second).toList().filter { it <= total }) { n ->
                val isCur = n == current
                val open = state.isUnlocked(series, n)
                Box(
                    Modifier.height(48.dp).clip(RoundedCornerShape(6.dp))
                        .background(if (isCur) DW.Primary.copy(alpha = 0.15f) else DW.Raised)
                        .then(if (isCur) Modifier.border(BorderStroke(1.5.dp, DW.Primary), RoundedCornerShape(6.dp)) else Modifier)
                        .clickable { onPick(n) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$n", color = if (open) Color.White else DW.Text2, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    if (isCur) {
                        Icon(Icons.Filled.GraphicEq, null, tint = DW.Primary, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).size(12.dp))
                    }
                    if (!open) {
                        Icon(Icons.Filled.Lock, null, tint = DW.GoldA, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun PaywallSheet(state: AppState, series: Series, ep: Int, onUnlocked: () -> Unit) {
    val ctx = LocalContext.current
    val cost = state.price(series, ep)
    val base = series.episode(ep)?.price ?: 0
    val enough = state.tokens >= cost
    fun toast(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()

    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.requiresVip(series)) {
            Text("Série réservée aux VIP", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("Devenez VIP pour regarder tous les épisodes de cette série.", color = DW.Text2, fontSize = 14.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Débloquer l'épisode $ep", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("Solde : ${state.tokens} Jetons", color = DW.Text2, fontSize = 12.sp)
            }
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Coin()
                    Spacer(Modifier.width(8.dp))
                    Text("Prix : $cost Jetons", color = Color.White, fontWeight = FontWeight.SemiBold)
                    if (series.offerPercent > 0 && base > cost) {
                        Spacer(Modifier.width(8.dp))
                        Text("$base", color = DW.Disabled, textDecoration = TextDecoration.LineThrough)
                        Spacer(Modifier.width(8.dp))
                        Badge("-${series.offerPercent}%")
                    }
                }
            }
            if (enough) {
                Button(
                    onClick = { if (state.unlock(series, ep)) onUnlocked() },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DW.Primary),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Débloquer maintenant ($cost Jetons)", fontWeight = FontWeight.SemiBold) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        state.autoUnlock, { state.changeAutoUnlock(it) },
                        colors = CheckboxDefaults.colors(checkedColor = DW.Primary),
                    )
                    Text("Débloquer automatiquement les épisodes suivants", color = DW.Text2, fontSize = 13.sp)
                }
            } else {
                if (state.config.packs.isEmpty()) {
                    Text("Aucun pack de jetons n'est disponible pour le moment.", color = DW.Text2, fontSize = 13.sp)
                }
                state.config.packs.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { p ->
                            Column(
                                Modifier.weight(1f).heightIn(min = 84.dp).clip(RoundedCornerShape(10.dp)).background(DW.Raised)
                                    .then(if (p.label != null) Modifier.border(1.5.dp, DW.GoldA, RoundedCornerShape(10.dp)) else Modifier)
                                    .clickable {
                                        if (state.buyPack(p)) toast("Achat simulé (version test)") else toast("Paiement bientôt disponible")
                                    }
                                    .padding(12.dp),
                            ) {
                                if (p.label != null) Badge(p.label)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Coin()
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (p.bonus > 0) "${p.tokens} (+${p.bonus})" else "${p.tokens}",
                                        color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(p.priceText, color = DW.Text2, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            val cap = state.config.adDailyCap
            if (cap > 0) {
                OutlinedButton(
                    onClick = {
                        if (state.unlockWithAd(series, ep)) onUnlocked()
                        else if (!state.simulate) toast("Publicités bientôt disponibles")
                        else toast("Limite quotidienne atteinte")
                    },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, DW.Disabled),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Débloquer avec 1 pub (${state.adsUnlockToday}/$cap)", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        state.config.vipPlans.firstOrNull()?.let { plan ->
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DW.Gold)
                    .clickable {
                        if (state.activateVip(plan)) onUnlocked() else toast("Abonnement bientôt disponible")
                    }
                    .padding(14.dp),
            ) {
                Text(
                    "Passez VIP : tout le catalogue illimité dès ${plan.priceText} (${plan.name})",
                    color = Color(0xFF1A1200), fontWeight = FontWeight.Bold, fontSize = 14.sp,
                )
            }
        }
    }
}
