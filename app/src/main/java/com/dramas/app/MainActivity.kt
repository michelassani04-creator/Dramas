package com.dramas.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dramas.app.data.AppState
import com.dramas.app.data.Series
import com.dramas.app.ui.AccountScreen
import com.dramas.app.ui.DW
import com.dramas.app.ui.DramasTheme
import com.dramas.app.ui.EmptyCatalog
import com.dramas.app.ui.EpisodePlayer
import com.dramas.app.ui.SettingsScreen
import com.dramas.app.ui.ShopScreen
import com.dramas.app.ui.VipScreen
import com.dramas.app.ui.HomeScreen
import com.dramas.app.ui.OnboardingScreen
import com.dramas.app.ui.MyListScreen
import com.dramas.app.ui.ProfileScreen
import com.dramas.app.ui.RewardsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DramasTheme {
                val state = remember { AppState(applicationContext) }
                DramasApp(state)
            }
        }
    }
}

@Composable
fun DramasApp(state: AppState) {
    val ctx = LocalContext.current
    LaunchedEffect(state.notice) {
        state.notice?.let {
            Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show()
            state.consumeNotice()
        }
    }
    var splash by remember { mutableStateOf(true) }
    var tab by remember { mutableIntStateOf(1) }
    var viewing by remember { mutableStateOf<Series?>(null) }
    var overlay by remember { mutableStateOf<String?>(null) }

    // Écran 1 : initialisation silencieuse (profil invité local + téléchargement de la config/catalogue)
    LaunchedEffect(Unit) {
        val job = launch { state.refresh() }
        withTimeoutOrNull(1500) { job.join() }
        splash = false
    }

    if (splash) {
        SplashScreen()
        return
    }

    if (!state.onboarded && state.config.onboarding.isNotEmpty()) {
        OnboardingScreen(state.config.onboarding) { state.finishOnboarding() }
        return
    }

    BackHandler(enabled = overlay != null) { overlay = null }
    BackHandler(enabled = viewing != null) { viewing = null }

    Box(Modifier.fillMaxSize().background(DW.Bg)) {
        Scaffold(
            containerColor = DW.Bg,
            bottomBar = {
                DramasBottomBar(tab) { tab = it }
            },
        ) { inner ->
            Box(Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
                Crossfade(targetState = tab, animationSpec = tween(220), label = "tabs") { t ->
                    when (t) {
                        0 -> HomeScreen(state, onOpen = { viewing = it }, onVip = { overlay = "vip" })
                        1 -> ForYouScreen(state, paused = viewing != null || overlay != null, onSearch = { tab = 0 })
                        2 -> RewardsScreen(state, onOpen = { viewing = it }, onGoHome = { tab = 0 })
                        3 -> MyListScreen(state, onOpen = { viewing = it }, onDiscover = { tab = 0 })
                        else -> ProfileScreen(
                            state,
                            onRewards = { tab = 2 },
                            onShop = { overlay = "shop" },
                            onVip = { overlay = "vip" },
                            onSettings = { overlay = "settings" },
                            onAccount = { overlay = "account" },
                        )
                    }
                }
            }
        }

        AnimatedContent(
            targetState = overlay,
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally { it } + fadeIn()) togetherWith fadeOut()
                } else {
                    fadeIn() togetherWith (slideOutHorizontally { it } + fadeOut())
                }
            },
            modifier = Modifier.fillMaxSize(),
            label = "overlay",
        ) { o ->
            if (o != null) {
                Box(Modifier.fillMaxSize().background(DW.Bg)) {
                    when (o) {
                        "shop" -> ShopScreen(state, onBack = { overlay = null }, onVip = { overlay = "vip" })
                        "vip" -> VipScreen(state, onBack = { overlay = null })
                        "account" -> AccountScreen(state, onBack = { overlay = null })
                        else -> SettingsScreen(state, onBack = { overlay = null }, onVip = { overlay = "vip" }, onAccount = { overlay = "account" })
                    }
                }
            } else {
                Box(Modifier.size(0.dp))
            }
        }

        AnimatedContent(
            targetState = viewing,
            transitionSpec = {
                if (targetState != null) {
                    (slideInVertically { it / 2 } + fadeIn()) togetherWith fadeOut()
                } else {
                    fadeIn() togetherWith (slideOutVertically { it / 2 } + fadeOut())
                }
            },
            modifier = Modifier.fillMaxSize(),
            label = "viewing",
        ) { v ->
            if (v != null) {
                Box(Modifier.fillMaxSize().background(DW.Bg)) {
                    EpisodePlayer(state, v, active = true, onBack = { viewing = null })
                }
            } else {
                Box(Modifier.size(0.dp))
            }
        }
    }
}

@Composable
fun SplashScreen() {
    val a by animateFloatAsState(1f, tween(900), label = "fade")
    Box(Modifier.fillMaxSize().background(Color(0xFF0A0A0A)), contentAlignment = Alignment.Center) {
        Text(
            "Dramas",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp,
            modifier = Modifier.alpha(a),
        )
    }
}

@Composable
fun ForYouScreen(state: AppState, paused: Boolean, onSearch: () -> Unit) {
    val list = state.catalog.filter { !it.comingSoon }
    if (list.isEmpty()) {
        EmptyCatalog(state)
        return
    }
    // Séries mises en avant d'abord
    val ordered = remember(list) { list.sortedByDescending { it.featured } }
    val pager = rememberPagerState { ordered.size }
    HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
        EpisodePlayer(
            state = state,
            series = ordered[page],
            active = pager.currentPage == page && !paused,
            onSearch = onSearch,
        )
    }
}

@Composable
fun DramasBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        Triple("Accueil", Icons.Filled.Home, Icons.Outlined.Home),
        Triple("Pour Vous", Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle),
        Triple("Récompenses", Icons.Filled.CardGiftcard, Icons.Outlined.CardGiftcard),
        Triple("Ma Liste", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
        Triple("Profil", Icons.Filled.Person, Icons.Outlined.Person),
    )
    Row(Modifier.fillMaxWidth().background(DW.Surface).navigationBarsPadding().height(58.dp)) {
        items.forEachIndexed { i, (label, on, off) ->
            val sel = i == selected
            val tint by animateColorAsState(if (sel) DW.Primary else DW.Text2, label = "tint")
            val barWidth by animateDpAsState(if (sel) 20.dp else 0.dp, label = "bar")
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.width(barWidth).height(3.dp).background(DW.Primary))
                Spacer(Modifier.height(6.dp))
                Icon(
                    if (sel) on else off, label,
                    tint = tint,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    label, fontSize = 10.sp, maxLines = 1,
                    color = tint,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}
