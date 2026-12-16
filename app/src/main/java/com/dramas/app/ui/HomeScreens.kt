package com.dramas.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dramas.app.data.AppState
import com.dramas.app.data.Series
import com.dramas.app.data.compact
import com.dramas.app.data.shortDate
import kotlinx.coroutines.delay

private val TABS = listOf("TENDANCE", "CLASSEMENT", "INÉDIT", "TOP10", "CATÉGORIES", "ANIMÉ", "DOUBLÉ", "VIP", "FEMMES", "HOMMES")
private val GRID_PAD = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 90.dp)

@Composable
fun HomeScreen(state: AppState, onOpen: (Series) -> Unit, onVip: () -> Unit) {
    if (state.catalog.isEmpty()) {
        EmptyCatalog(state)
        return
    }
    val released = remember(state.catalog) { state.catalog.filter { !it.comingSoon } }
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var hint by remember { mutableIntStateOf(0) }
    val titles = remember(state.catalog) { released.map { it.title } }
    LaunchedEffect(titles.size) {
        while (titles.size > 1) {
            delay(3000)
            hint = (hint + 1) % titles.size
        }
    }

    Box(Modifier.fillMaxSize().background(DW.Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp)).background(DW.Raised).padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Search, null, tint = DW.Text2, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    titles.getOrNull(hint) ?: "Rechercher", color = DW.Text2, fontSize = 15.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (query.isNotEmpty()) {
                            Icon(
                                Icons.Filled.Close, "Effacer", tint = DW.Text2,
                                modifier = Modifier.size(20.dp).clickable { query = "" },
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(DW.Gold).clickable(onClick = onVip)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) { Text("VIP", color = Color(0xFF1A1200), fontWeight = FontWeight.Bold, fontSize = 15.sp) }
            }

            if (query.isBlank()) {
                LazyRow(contentPadding = PaddingValues(horizontal = 6.dp)) {
                    items(TABS.size) { i -> HeaderTab(TABS[i], tab == i, 20) { tab = i } }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        0 -> TrendTab(released, onOpen)
                        1 -> RankingTab(released, onOpen)
                        2 -> NewTab(state, released, onOpen)
                        3 -> TopTab(state, released, onOpen)
                        4 -> CategoriesTab(state, released, onOpen)
                        5 -> FilterGrid(released.filter { it.anime }, "Aucun anime pour le moment.", onOpen)
                        6 -> FilterGrid(released.filter { it.dubbed }, "Aucune série doublée pour le moment.", onOpen)
                        7 -> FilterGrid(released.filter { it.vipOnly || it.badge == "VIP" }, "Aucune série VIP pour le moment.", onOpen)
                        8 -> FilterGrid(released.filter { it.audience == "Femmes" }, "Aucune série pour ce public.", onOpen)
                        else -> FilterGrid(released.filter { it.audience == "Hommes" }, "Aucune série pour ce public.", onOpen)
                    }
                }
            } else {
                val q = query.trim()
                val found = released.filter {
                    it.title.contains(q, true) || it.studio.contains(q, true) || it.tags.any { t -> t.contains(q, true) } || it.genre.contains(q, true)
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    FilterGrid(found, "Aucun résultat pour « $q ».", onOpen)
                }
            }
        }
        MiniPlayer(state, onOpen, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun MiniPlayer(state: AppState, onOpen: (Series) -> Unit, modifier: Modifier) {
    val last = state.history.firstOrNull() ?: return
    val s = state.catalog.firstOrNull { it.id == last.first } ?: return
    Row(
        modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(12.dp)).background(Color(0xEE22222C))
            .clickable { onOpen(s) }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PosterImage(s, Modifier.size(width = 36.dp, height = 48.dp).clip(RoundedCornerShape(6.dp)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(s.title, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("EP.${last.second}/${s.episodes.size}", color = DW.Text2, fontSize = 12.sp)
        }
        Icon(Icons.Filled.PlayArrow, "Reprendre", tint = Color.White, modifier = Modifier.size(28.dp))
    }
}

// ---------- TENDANCE ----------
@Composable
private fun TrendTab(list: List<Series>, onOpen: (Series) -> Unit) {
    val hero = remember(list) { list.filter { it.featured }.ifEmpty { list.take(5) } }
    LazyVerticalGrid(
        GridCells.Fixed(2), contentPadding = GRID_PAD,
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (hero.isNotEmpty()) {
            item(span = { GridItemSpan(2) }) { Hero(hero, onOpen) }
        }
        items(list, key = { it.id }) { s -> SeriesCard(s, twoTags = true) { onOpen(s) } }
    }
}

@Composable
private fun Hero(list: List<Series>, onOpen: (Series) -> Unit) {
    val pager = rememberPagerState { list.size }
    HorizontalPager(pager, Modifier.fillMaxWidth()) { page ->
        val s = list[page]
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))
                .background(DW.poster(s)).clickable { onOpen(s) },
        ) {
            val img = s.bannerUrl.ifBlank { s.posterUrl }
            if (img.isNotBlank()) {
                AsyncImage(img, s.title, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))).padding(12.dp),
            ) {
                Text(s.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            s.badgeText()?.let { Badge(it, Modifier.align(Alignment.TopEnd)) }
        }
    }
}

// ---------- CLASSEMENT ----------
@Composable
private fun RankingTab(list: List<Series>, onOpen: (Series) -> Unit) {
    var period by remember { mutableIntStateOf(0) }
    val labels = listOf("Quot.", "Hebdo.", "Mens.", "Ann.")
    val ranked = remember(list, period) {
        list.sortedWith(compareByDescending<Series> { it.viewsFor(period) }.thenByDescending { it.likes })
    }
    LazyColumn(contentPadding = GRID_PAD, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { i, l ->
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(if (period == i) DW.Raised else Color.Transparent)
                            .clickable { period = i }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(l, color = if (period == i) Color.White else DW.Text2, fontWeight = FontWeight.Medium, fontSize = 16.sp)
                    }
                }
            }
        }
        items(ranked.size) { i ->
            val s = ranked[i]
            Row(Modifier.fillMaxWidth().clickable { onOpen(s) }) {
                Box(Modifier.size(width = 96.dp, height = 128.dp).clip(RoundedCornerShape(8.dp))) {
                    PosterImage(s, Modifier.fillMaxSize())
                    Text(
                        "${i + 1}", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp),
                    )
                    Row(
                        Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(6.dp))
                            .background(Color(0x99000000)).padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.LocalFireDepartment, null, tint = DW.Primary, modifier = Modifier.size(12.dp))
                        Text(compact(s.viewsFor(period)), color = Color.White, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.title, color = Color.White, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        s.synopsis, color = DW.Text2, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.chips.take(2).forEach { SmallTag(it, Modifier.weight(1f, fill = false)) }
                    }
                }
            }
        }
    }
}

// ---------- INÉDIT ----------
@Composable
private fun NewTab(state: AppState, released: List<Series>, onOpen: (Series) -> Unit) {
    val toast = rememberToast()
    val soon = remember(state.catalog) { state.catalog.filter { it.comingSoon }.sortedBy { it.releaseAt } }
    val groups = remember(soon) { soon.groupBy { shortDate(it.releaseAt) } }
    val fresh = remember(released) { released.sortedByDescending { it.id }.take(30) }
    LazyVerticalGrid(
        GridCells.Fixed(2), contentPadding = GRID_PAD,
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (soon.isNotEmpty()) {
            item(span = { GridItemSpan(2) }) {
                Column {
                    Text("Bientôt 🎉", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Activez le rappel pour ne pas manquer la sortie de ces nouveaux drames.",
                        color = DW.Text2, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            groups.forEach { (date, list) ->
                item(span = { GridItemSpan(2) }) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                            Icon(Icons.Outlined.CalendarToday, null, tint = DW.Text2, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(date, color = DW.Text2, fontSize = 15.sp)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(list, key = { it.id }) { s ->
                                val on = state.isReminded(s.id)
                                Column(Modifier.width(150.dp)) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp))) {
                                        PosterImage(s, Modifier.fillMaxSize())
                                        s.badgeText()?.let { Badge(it, Modifier.align(Alignment.TopEnd)) }
                                    }
                                    Text(
                                        s.title, color = Color.White, fontSize = 14.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
                                    )
                                    Box(
                                        Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                            .background(if (on) Color(0xFF3A1019) else DW.Raised)
                                            .clickable {
                                                val gained = state.toggleReminder(s.id)
                                                toast(
                                                    if (state.isReminded(s.id)) {
                                                        if (gained > 0) "Rappel activé · +$gained jetons" else "Rappel activé"
                                                    } else "Rappel retiré",
                                                )
                                            }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.Notifications, null, tint = DW.Primary, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (on) "Activé" else "Rappel", color = Color.White, fontSize = 15.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item(span = { GridItemSpan(2) }) {
            Text("Nouveauté", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        items(fresh, key = { it.id }) { s -> SeriesCard(s, twoTags = true) { onOpen(s) } }
    }
}

// ---------- TOP10 ----------
@Composable
private fun TopTab(state: AppState, released: List<Series>, onOpen: (Series) -> Unit) {
    val byViews = compareByDescending<Series> { it.views }.thenByDescending { it.likes }
    val sections = remember(released, state.config) {
        val labels = state.config.topSections
        val built = labels.map { l -> l to released.filter { it.matches(l) }.sortedWith(byViews).take(10) }
            .filter { it.second.isNotEmpty() }
        if (built.isNotEmpty()) built else listOf("Top 10" to released.sortedWith(byViews).take(10))
    }
    LazyColumn(contentPadding = GRID_PAD, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        items(sections.size) { si ->
            val (label, list) = sections[si]
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                    Text(label, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = DW.Text2)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(list.size) { i ->
                        val s = list[i]
                        Column(Modifier.width(140.dp).clickable { onOpen(s) }) {
                            Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp))) {
                                PosterImage(s, Modifier.fillMaxSize())
                                Box(
                                    Modifier.align(Alignment.TopStart)
                                        .clip(RoundedCornerShape(bottomEnd = 8.dp))
                                        .background(if (i < 3) DW.Primary else Color(0xCC22222C))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) { Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                                s.badgeText()?.let { Badge(it, Modifier.align(Alignment.TopEnd)) }
                            }
                            Text(
                                s.title, color = Color.White, fontSize = 15.sp, maxLines = 2,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
                            )
                            s.chips.firstOrNull()?.let {
                                Text(it, color = DW.Text2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- CATÉGORIES ----------
@Composable
private fun CategoriesTab(state: AppState, released: List<Series>, onOpen: (Series) -> Unit) {
    var audience by remember { mutableStateOf("Tout") }
    var sort by remember { mutableStateOf("Tout") }
    val groupSel = remember { mutableStateMapOf<Int, String>() }
    val groups = state.config.categoryGroups

    val list = released
        .filter { audience == "Tout" || it.audience == audience }
        .filter { s -> groups.indices.all { i -> val sel = groupSel[i]; sel == null || s.matches(sel) } }
        .let {
            when (sort) {
                "Tendance" -> it.sortedByDescending { s -> s.views }
                "Nouveautés" -> it.sortedByDescending { s -> s.id }
                else -> it
            }
        }

    LazyVerticalGrid(
        GridCells.Fixed(3), contentPadding = GRID_PAD,
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(3) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val opts = listOf("Tout", "Hommes", "Femmes", "LGBTQ+")
                items(opts.size) { i -> Chip(opts[i], audience == opts[i]) { audience = opts[i] } }
            }
        }
        groups.forEachIndexed { gi, group ->
            item(span = { GridItemSpan(3) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val opts = listOf("Tout") + group
                    items(opts.size) { i ->
                        val selected = if (i == 0) groupSel[gi] == null else groupSel[gi] == opts[i]
                        Chip(opts[i], selected) { if (i == 0) groupSel.remove(gi) else groupSel[gi] = opts[i] }
                    }
                }
            }
        }
        item(span = { GridItemSpan(3) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val opts = listOf("Tout", "Tendance", "Nouveautés")
                items(opts.size) { i -> Chip(opts[i], sort == opts[i]) { sort = opts[i] } }
            }
        }
        if (list.isEmpty()) {
            item(span = { GridItemSpan(3) }) { EmptyHint("Aucune série dans cette catégorie.") }
        }
        items(list, key = { it.id }) { s -> SeriesCard(s) { onOpen(s) } }
    }
}

// ---------- Grilles filtrées ----------
@Composable
private fun FilterGrid(list: List<Series>, empty: String, onOpen: (Series) -> Unit) {
    if (list.isEmpty()) {
        EmptyHint(empty)
        return
    }
    LazyVerticalGrid(
        GridCells.Fixed(2), contentPadding = GRID_PAD,
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(list, key = { it.id }) { s -> SeriesCard(s, twoTags = true) { onOpen(s) } }
    }
}
