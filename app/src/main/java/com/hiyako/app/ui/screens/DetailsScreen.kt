package com.hiyako.app.ui.screens

import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.hiyako.app.data.Anime
import com.hiyako.app.data.ArabicTerms
import com.hiyako.app.data.Catalog
import com.hiyako.app.data.HistoryEntry
import com.hiyako.app.data.Pics
import com.hiyako.app.data.Snack
import com.hiyako.app.data.Store
import com.hiyako.app.data.WatchStatus
import com.hiyako.app.data.genreLabel
import com.hiyako.app.data.t
import com.hiyako.app.ui.components.AnimeBackdrop
import com.hiyako.app.ui.components.AnimeCard
import com.hiyako.app.ui.components.AppIcons
import com.hiyako.app.ui.components.EmptyState
import com.hiyako.app.ui.components.GlassSurface
import com.hiyako.app.ui.components.HistoryRow
import com.hiyako.app.ui.components.Pill
import com.hiyako.app.ui.components.PosterArt
import com.hiyako.app.ui.components.PrimaryButton
import com.hiyako.app.ui.components.QuickSheet
import com.hiyako.app.ui.components.SectionHeader
import com.hiyako.app.ui.components.StatusBadge
import com.hiyako.app.ui.components.StatusPicker
import com.hiyako.app.ui.components.animeGrid
import com.hiyako.app.ui.components.fmtVotes
import com.hiyako.app.ui.components.gridColumns
import com.hiyako.app.ui.components.isArabic
import com.hiyako.app.ui.components.onAccentColor
import com.hiyako.app.ui.components.statusKey
import com.hiyako.app.ui.components.tr
import com.hiyako.app.ui.theme.LocalPalette
import com.hiyako.app.ui.theme.MalBlue
import kotlinx.coroutines.delay
import java.util.Locale

private val tabsAr = listOf("التفاصيل", "الحلقات", "سجل المشاهدة", "الحلقات المفضلة", "المعرض", "أعمال مشابهة")
private val tabsEn = listOf("Details", "Episodes", "Watch History", "Favorite Episodes", "Gallery", "Similar Works")

private const val POSTER_VARIANTS = 5

@Composable
fun DetailsScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val catalog by Catalog.all.collectAsState()
    val a = catalog.firstOrNull { it.id == id }
    if (a == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EmptyState() }
    } else {
        DetailsContent(a, catalog, onBack, onOpen)
    }
}

/** Titles that share genres (weight 2) and tags (weight 1) with [a], best match first. */
private fun similarTo(a: Anime, all: List<Anime>): List<Anime> =
    all.filter { it.id != a.id }
        .map { other ->
            val score = other.genres.count { g -> g in a.genres } * 2 + other.tags.count { x -> x in a.tags }
            other to score
        }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .map { it.first }

private fun clock(sec: Int): String = String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)

@Composable
private fun DetailsContent(a: Anime, all: List<Anime>, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val p = LocalPalette.current
    val ar = isArabic()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val watchlist by Store.watchlist.collectAsState()
    val history by Store.history.collectAsState()
    val favEps by Store.favEps.collectAsState()
    val colls by Store.collections.collectAsState()
    val gc = gridColumns()
    val current = watchlist[a.id]
    val mine = history.filter { it.animeId == a.id }
    val last = mine.firstOrNull()
    val galleryUrls = remember(a.id) { Pics.gallery(a.id) }
    val similar = remember(a.id, all.size) { similarTo(a, all) }
    var tab by remember { mutableStateOf(0) }
    var variant by remember { mutableStateOf(0) }
    var showList by remember { mutableStateOf(false) }
    var translated by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<Anime?>(null) }
    var viewer by remember { mutableStateOf(-1) }
    var range by remember { mutableStateOf(0) }
    val copyMsg = t("copyOk")
    val watchMsg = tr("تم تسجيل المشاهدة (محاكاة)", "Watch recorded (simulated)")
    val laterMsg = tr("تنبيهات هذا الأنمي تصل في مرحلة لاحقة", "Per-anime alerts arrive in a later phase")
    val statusLabel = when (a.status) {
        "On Going" -> t("airing")
        "Completed" -> t("finished")
        "Upcoming" -> t("upcomingSt")
        else -> t("hiatus")
    }

    LaunchedEffect(a.id) {
        while (true) {
            delay(5000)
            variant = (variant + 1) % POSTER_VARIANTS
        }
    }

    val watch: (Int) -> Unit = { ep ->
        val dur = 1440
        val prev = mine.firstOrNull { it.ep == ep }
        val pos = if (prev == null) 300 else minOf(prev.posSec + 300, dur)
        if (current == null) Store.setStatus(a.id, WatchStatus.WATCHING)
        Store.recordWatch(a.id, ep, pos, dur)
        Store.snack.value = Snack(watchMsg)
    }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Box(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(380.dp)) {
                        Box(Modifier.fillMaxSize().blur(28.dp)) {
                            AnimeBackdrop(a, Modifier.fillMaxSize())
                        }
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.25f), p.bg.copy(alpha = 0.7f), p.bg)
                                )
                            )
                        )
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.width(156.dp).aspectRatio(156f / 222f).clip(RoundedCornerShape(14.dp))) {
                            Crossfade(targetState = variant, label = "poster") { v ->
                                PosterArt(a, Modifier.fillMaxSize(), v % 3)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(POSTER_VARIANTS) { i ->
                                Box(
                                    Modifier.height(6.dp).width(if (i == variant) 22.dp else 6.dp).clip(CircleShape)
                                        .background(if (i == variant) p.accent else p.textDim.copy(alpha = 0.5f))
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            a.title, color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                clipboard.setText(AnnotatedString(a.title))
                                Toast.makeText(context, copyMsg, Toast.LENGTH_SHORT).show()
                            }
                        )
                        Text(
                            a.jp, color = p.textDim, fontSize = 13.sp, textAlign = TextAlign.Center,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(a.status)
                            Pill(a.type, false, {})
                            Pill("${a.year}", false, {})
                        }
                        Spacer(Modifier.height(12.dp))
                        RatingChips(a)
                    }
                    IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(4.dp)) {
                        Icon(
                            AppIcons.back, null, tint = Color.White,
                            modifier = Modifier.graphicsLayer(scaleX = if (ar) -1f else 1f)
                        )
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val progress = if (last != null && last.durSec > 0) last.posSec.toFloat() / last.durSec else null
                        ContinueButton(
                            text = if (last != null) "${t("resume")} · ${tr("حلقة", "Ep")} ${last.ep}" else t("play"),
                            progress = progress,
                            timeLabel = if (last != null) "${clock(last.posSec)} / ${clock(last.durSec)}" else null,
                            onClick = { watch(last?.ep ?: 1) },
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                        )
                        IconSquare(AppIcons.myList, current != null) { showList = !showList }
                        IconSquare(AppIcons.bell, false) { Store.snack.value = Snack(laterMsg) }
                    }
                    if (current != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${t("inList")}: ${t(current.statusKey())}",
                            color = p.textDim, fontSize = 11.sp
                        )
                    }
                    if (showList) {
                        Spacer(Modifier.height(10.dp))
                        StatusPicker(current) { Store.setStatus(a.id, it) }
                    }
                }
            }
            if (a.nextEpHours > 0) {
                item { NextEpisodeBanner(a) }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val names = if (ar) tabsAr else tabsEn
                    names.forEachIndexed { i, n -> Pill(n, tab == i, { tab = i }) }
                }
            }
            when (tab) {
                0 -> {
                    item {
                        Column(
                            Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlassSurface(Modifier.fillMaxWidth()) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            t("story"), color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        PrimaryButton(
                                            text = t("translate"),
                                            onClick = { translated = !translated },
                                            icon = AppIcons.translate,
                                            filled = false
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    val showAr = if (translated) !ar else ar
                                    Text(
                                        a.synopsis(showAr),
                                        color = p.textDim, fontSize = 13.sp, lineHeight = 21.sp
                                    )
                                }
                            }
                            GlassSurface(Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val cells = listOf(
                                        t("studio") to a.studio,
                                        t("country") to a.country,
                                        t("type") to a.type,
                                        t("status") to statusLabel,
                                        t("year") to "${a.season} ${a.year}",
                                        t("episodes") to "${a.episodes}"
                                    )
                                    cells.chunked(2).forEach { rowCells ->
                                        Row(Modifier.fillMaxWidth()) {
                                            rowCells.forEach { (k, v) ->
                                                Column(Modifier.weight(1f)) {
                                                    Text(k, color = p.textDim, fontSize = 11.sp)
                                                    Text(
                                                        v, color = p.text, fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold, maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            GlassSurface(Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(t("genres"), color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        a.genres.forEach { g -> Pill(genreLabel(g, ar), true, {}) }
                                    }
                                    if (a.tags.isNotEmpty()) {
                                        Text(
                                            tr("الوسوم", "Tags"), color = p.text, fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(
                                            Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            a.tags.forEach { g -> Pill(ArabicTerms.tag(g, ar), false, {}) }
                                        }
                                    }
                                }
                            }
                            if (colls.isNotEmpty()) {
                                GlassSurface(Modifier.fillMaxWidth()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            t("collections"), color = p.text, fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(
                                            Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            colls.forEach { c ->
                                                Pill(c.name, a.id in c.ids, { Store.toggleInCollection(c.id, a.id) })
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (similar.isNotEmpty()) {
                        item { SectionHeader(t("similar"), onMore = { tab = 5 }) }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(similar.take(12), key = { it.id }) { s ->
                                    AnimeCard(s, { onOpen(s.id) }, { sheet = s })
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val total = a.episodes
                    if (total > 100) {
                        item {
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (r in 0 until (total + 99) / 100) {
                                    Pill("${r * 100 + 1}-${minOf(total, r * 100 + 100)}", range == r, { range = r })
                                }
                            }
                        }
                    }
                    val from = if (total > 100) range * 100 else 0
                    val count = minOf(100, total - from).coerceAtLeast(0)
                    items(count) { i ->
                        val ep = from + i + 1
                        EpisodeRow(a, ep, mine.firstOrNull { it.ep == ep }, "${a.id}:$ep" in favEps, watch)
                    }
                }
                2 -> {
                    if (mine.isEmpty()) {
                        item { EmptyState() }
                    } else {
                        items(mine, key = { it.ep }) { e -> HistoryRow(e) { watch(e.ep) } }
                    }
                }
                3 -> {
                    val eps = favEps.filter { it.startsWith(a.id + ":") }
                        .mapNotNull { it.substringAfter(":").toIntOrNull() }
                        .sorted()
                    if (eps.isEmpty()) {
                        item { EmptyState() }
                    } else {
                        items(eps, key = { it }) { ep ->
                            EpisodeRow(a, ep, mine.firstOrNull { it.ep == ep }, true, watch)
                        }
                    }
                }
                4 -> {
                    if (galleryUrls.isEmpty()) {
                        item { EmptyState() }
                    } else {
                        items(galleryUrls.indices.toList().chunked(3)) { row ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { i ->
                                    PhotoTile(galleryUrls[i], Modifier.weight(1f).aspectRatio(1f).clickable { viewer = i })
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                else -> {
                    if (similar.isEmpty()) {
                        item { EmptyState() }
                    } else {
                        animeGrid(similar, gc, onOpen, { sheet = it })
                    }
                }
            }
        }
    }

    if (viewer >= 0 && viewer < galleryUrls.size) {
        Dialog(onDismissRequest = { viewer = -1 }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.94f))) {
                PhotoTile(
                    galleryUrls[viewer],
                    Modifier.align(Alignment.Center).fillMaxWidth().padding(16.dp).aspectRatio(0.75f)
                )
                Row(Modifier.align(Alignment.TopEnd).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))
                            .clickable { Store.saveArt(a.id + "#" + viewer) },
                        contentAlignment = Alignment.Center
                    ) { Icon(AppIcons.download, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))
                            .clickable { viewer = -1 },
                        contentAlignment = Alignment.Center
                    ) { Icon(AppIcons.close, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                }
            }
        }
    }
    sheet?.let { QuickSheet(it, onDismiss = { sheet = null }, onOpen = onOpen) }
}

@Composable
private fun PhotoTile(url: String, modifier: Modifier = Modifier) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(10.dp))
    )
}

/** Dual rating: MAL (blue) when known, plus the yellow AniList star with its voter count. */
@Composable
private fun RatingChips(a: Anime) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (a.mal > 0.0) {
            Row(
                Modifier.clip(shape).background(MalBlue).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MAL", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.width(6.dp))
                Text("${a.mal}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
            }
        }
        Row(
            Modifier.clip(shape).background(p.surface).border(1.dp, p.textDim.copy(alpha = 0.25f), shape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(AppIcons.star, null, tint = Color(0xFFFFC107), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("${a.al}", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.width(5.dp))
            Text("(${fmtVotes(a.votes)})", color = p.textDim, fontSize = 11.sp)
        }
    }
}

/** Main action: "Play Now", or "Continue" with a thin progress bar and the saved time. */
@Composable
private fun ContinueButton(
    text: String,
    progress: Float?,
    timeLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    val fg = onAccentColor()
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(p.accent).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.playArrow, null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (progress != null) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(fg.copy(alpha = 0.35f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(fg))
                }
                if (timeLabel != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(timeLabel, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun IconSquare(icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.size(56.dp).clip(shape).background(p.surface)
            .border(1.dp, if (active) p.accent else p.textDim.copy(alpha = 0.3f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = if (active) p.accent else p.text, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun CountBox(value: Long, label: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(p.bg).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            String.format(Locale.US, "%02d", value), color = p.text, fontSize = 20.sp,
            fontWeight = FontWeight.Black
        )
        Text(label, color = p.textDim, fontSize = 11.sp)
    }
}

@Composable
private fun NextEpisodeBanner(a: Anime) {
    val p = LocalPalette.current
    val target = remember(a.id) { System.currentTimeMillis() + a.nextEpHours * 3_600_000L }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(a.id) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val rem = (target - now).coerceAtLeast(0L)
    val title = if (a.nextEp > 0) {
        tr("الحلقة ${a.nextEp} تُعرض بعد", "Episode ${a.nextEp} airs in")
    } else {
        t("nextEp")
    }
    GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.clock, null, tint = p.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CountBox(rem / 86_400_000L, tr("يوم", "d"), Modifier.weight(1f))
                CountBox((rem / 3_600_000L) % 24, tr("ساعة", "h"), Modifier.weight(1f))
                CountBox((rem / 60_000L) % 60, tr("دقيقة", "m"), Modifier.weight(1f))
                CountBox((rem / 1000L) % 60, tr("ثانية", "s"), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun EpisodeRow(a: Anime, ep: Int, entry: HistoryEntry?, fav: Boolean, onPlay: (Int) -> Unit) {
    val p = LocalPalette.current
    val pct = if (entry != null && entry.durSec > 0) (entry.posSec * 100 / entry.durSec).coerceIn(0, 100) else 0
    val done = pct >= 95
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.width(112.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp))
                .clickable { onPlay(ep) },
            contentAlignment = Alignment.Center
        ) {
            AnimeBackdrop(a, Modifier.fillMaxSize())
            Icon(AppIcons.playArrow, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(28.dp))
            if (entry != null) {
                Box(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(pct / 100f).background(if (done) p.ok else p.warn))
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(tr("الحلقة $ep", "Episode $ep"), color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (entry != null) {
                Text(
                    if (done) tr("مكتملة", "Completed") else "$pct%",
                    color = if (done) p.ok else p.warn, fontSize = 11.sp
                )
            }
        }
        IconButton(onClick = { Store.toggleFavEp(a.id, ep) }, modifier = Modifier.size(36.dp)) {
            Icon(
                if (fav) AppIcons.heartFull else AppIcons.heart, null,
                tint = if (fav) p.accent else p.textDim, modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = { Store.recordWatch(a.id, ep, 1440, 1440) }, modifier = Modifier.size(36.dp)) {
            Icon(AppIcons.check, null, tint = if (done) p.ok else p.textDim, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = { Store.saveOffline(a.id, ep) }, modifier = Modifier.size(36.dp)) {
            Icon(AppIcons.download, null, tint = p.textDim, modifier = Modifier.size(20.dp))
        }
    }
}
