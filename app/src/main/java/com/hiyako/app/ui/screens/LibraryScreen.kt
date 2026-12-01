package com.hiyako.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hiyako.app.data.Anime
import com.hiyako.app.data.Catalog
import com.hiyako.app.data.LibraryFilter
import com.hiyako.app.data.LibraryQuery
import com.hiyako.app.data.SortKey
import com.hiyako.app.data.StatusFilter
import com.hiyako.app.data.Store
import com.hiyako.app.data.TaxonomyRepository
import com.hiyako.app.data.TaxonomyState
import com.hiyako.app.data.genreLabel
import com.hiyako.app.data.normalizeText
import com.hiyako.app.data.t
import com.hiyako.app.ui.components.AppIcons
import com.hiyako.app.ui.components.HiyakoTextField
import com.hiyako.app.ui.components.Pill
import com.hiyako.app.ui.components.PrimaryButton
import com.hiyako.app.ui.components.QuickSheet
import com.hiyako.app.ui.components.animeGrid
import com.hiyako.app.ui.components.gridColumns
import com.hiyako.app.ui.components.isArabic
import com.hiyako.app.ui.components.onAccentColor
import com.hiyako.app.ui.components.tr
import com.hiyako.app.ui.theme.LocalPalette

private const val TAGS_SHOWN = 80

@Composable
fun LibraryScreen(onOpen: (String) -> Unit) {
    val p = LocalPalette.current
    val recents by Store.recents.collectAsState()
    val toggles by Store.toggles.collectAsState()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LibraryFilter()) }
    var showFilters by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<Anime?>(null) }
    val gc = gridColumns()
    val showAdult = toggles["adult"] ?: true
    LaunchedEffect(Unit) { TaxonomyRepository.ensureLoaded() }
    val catalog by Catalog.all.collectAsState()
    val results = remember(query, filter, showAdult, catalog) { LibraryQuery.run(query, filter, showAdult) }
    val activeCount = filter.activeCount
    val open: (String) -> Unit = { id ->
        if (query.isNotBlank()) Store.addRecent(query.trim())
        onOpen(id)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HiyakoTextField(
                value = query,
                onValueChange = { query = it },
                hint = t("search"),
                modifier = Modifier.weight(1f),
                leading = AppIcons.search,
                onSearch = { Store.addRecent(query.trim()) }
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (activeCount > 0) p.accent else p.surface)
                    .clickable { showFilters = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    AppIcons.filter, null,
                    tint = if (activeCount > 0) onAccentColor() else p.text,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (query.isBlank() && recents.isNotEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                t("recents"), color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                t("clearRecents"), color = p.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { Store.clearRecents() }
                            )
                        }
                        recents.forEach { r ->
                            Row(
                                Modifier.fillMaxWidth().clickable { query = r }.padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(AppIcons.history, null, tint = p.textDim, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(r, color = p.text, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f))
                                Icon(
                                    AppIcons.close, null, tint = p.textDim,
                                    modifier = Modifier.size(18.dp).clickable { Store.removeRecent(r) }
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "${results.size} ${t("results")}", color = p.textDim, fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            if (results.isEmpty()) {
                item {
                    Text(
                        t("noResults"), color = p.textDim, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    )
                }
            } else {
                animeGrid(results, gc, open, { sheet = it })
            }
        }
    }

    if (showFilters) {
        FilterSheet(
            initial = filter,
            showAdult = showAdult,
            onDismiss = { showFilters = false },
            onApply = { f ->
                filter = f
                showFilters = false
            }
        )
    }
    sheet?.let { QuickSheet(it, onDismiss = { sheet = null }, onOpen = onOpen) }
}

@Composable
private fun SectionHeader(title: String, info: String, open: Boolean, onToggle: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (info.isNotEmpty()) {
            Text(info, color = p.textDim, fontSize = 12.sp)
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            null, tint = p.textDim, modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun SectionDivider() {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.textDim.copy(alpha = 0.15f)))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(
    initial: LibraryFilter,
    showAdult: Boolean,
    onDismiss: () -> Unit,
    onApply: (LibraryFilter) -> Unit
) {
    val p = LocalPalette.current
    val ar = isArabic()
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tax by TaxonomyRepository.state.collectAsState()
    var f by remember { mutableStateOf(initial) }
    var openSort by remember { mutableStateOf(false) }
    var openStatus by remember { mutableStateOf(false) }
    var openGenres by remember { mutableStateOf(true) }
    var openTags by remember { mutableStateOf(false) }
    var tagQuery by remember { mutableStateOf("") }

    val current = tax
    val genreTerms = when (current) {
        is TaxonomyState.Ready -> current.genres
        is TaxonomyState.Error -> current.genres
        TaxonomyState.Loading -> emptyList()
    }
    val tagTerms = when (current) {
        is TaxonomyState.Ready -> current.tags
        is TaxonomyState.Error -> emptyList()
        TaxonomyState.Loading -> emptyList()
    }
    val genresShown = genreTerms.filter { showAdult || !it.adult }
    val tagsAll = tagTerms.filter { showAdult || !it.adult }
    val qn = normalizeText(tagQuery)
    val tagMatches = if (qn.isEmpty()) tagsAll else tagsAll.filter {
        normalizeText(it.name).contains(qn) || normalizeText(genreLabel(it.name, true)).contains(qn)
    }
    val tagsShown = tagMatches.take(TAGS_SHOWN)
    val selectedTags = f.tags.sorted()

    val sortOptions = listOf(
        SortKey.RELEVANCE to tr("الصلة", "Relevance"),
        SortKey.NAME to t("name"),
        SortKey.YEAR to t("year"),
        SortKey.RATING to t("rating")
    )
    val statusOptions = listOf(
        StatusFilter.ALL to tr("الكل", "All"),
        StatusFilter.AIRING to t("airing"),
        StatusFilter.FINISHED to t("finished")
    )
    val sortLabel = sortOptions.first { it.first == f.sort }.second
    val statusLabel = statusOptions.first { it.first == f.status }.second

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = p.surface,
        contentColor = p.text
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.85f)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                SectionHeader(t("sort"), sortLabel, openSort) { openSort = !openSort }
                if (openSort) {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sortOptions.forEach { (k, label) -> Pill(label, f.sort == k, { f = f.copy(sort = k) }) }
                    }
                }
                SectionDivider()

                SectionHeader(t("status"), statusLabel, openStatus) { openStatus = !openStatus }
                if (openStatus) {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        statusOptions.forEach { (k, label) -> Pill(label, f.status == k, { f = f.copy(status = k) }) }
                    }
                }
                SectionDivider()

                SectionHeader(t("genres"), "${f.genres.size}/${LibraryFilter.MAX_GENRES}", openGenres) { openGenres = !openGenres }
                if (openGenres) {
                    when (current) {
                        TaxonomyState.Loading -> Text(
                            tr("جاري تحميل التصنيفات...", "Loading categories..."),
                            color = p.textDim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 12.dp)
                        )
                        is TaxonomyState.Error -> Row(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                tr("تعذر التحميل، تظهر التصنيفات المحلية", "Could not load, showing local categories"),
                                color = p.textDim, fontSize = 12.sp, modifier = Modifier.weight(1f)
                            )
                            Text(
                                tr("إعادة المحاولة", "Retry"), color = p.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { TaxonomyRepository.refresh() }
                            )
                        }
                        is TaxonomyState.Ready -> Unit
                    }
                    FlowRow(
                        Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        genresShown.forEach { term ->
                            val name = term.name
                            Pill(
                                genreLabel(name, ar),
                                name in f.genres,
                                {
                                    f = if (name in f.genres) {
                                        f.copy(genres = f.genres - name)
                                    } else if (f.genres.size < LibraryFilter.MAX_GENRES) {
                                        f.copy(genres = f.genres + name)
                                    } else {
                                        f
                                    }
                                }
                            )
                        }
                    }
                }
                SectionDivider()

                SectionHeader(tr("الوسوم", "Tags"), if (f.tags.isEmpty()) "" else "${f.tags.size}", openTags) { openTags = !openTags }
                if (openTags) {
                    Text(
                        tr("الفلترة بالوسوم تعتمد على بيانات كل أنمي", "Tag filtering depends on each anime's own data"),
                        color = p.textDim, fontSize = 11.sp, modifier = Modifier.padding(bottom = 8.dp)
                    )
                    if (tagTerms.isEmpty()) {
                        Text(
                            if (current is TaxonomyState.Loading) {
                                tr("جاري تحميل الوسوم...", "Loading tags...")
                            } else {
                                tr("الوسوم غير متاحة الآن", "Tags are not available right now")
                            },
                            color = p.textDim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 12.dp)
                        )
                    } else {
                        HiyakoTextField(
                            value = tagQuery,
                            onValueChange = { tagQuery = it },
                            hint = tr("ابحث في الوسوم", "Search tags"),
                            modifier = Modifier.fillMaxWidth(),
                            leading = AppIcons.search
                        )
                        Spacer(Modifier.height(10.dp))
                        if (selectedTags.isNotEmpty()) {
                            Text(t("selected"), color = p.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                selectedTags.forEach { name ->
                                    Pill(genreLabel(name, ar), true, { f = f.copy(tags = f.tags - name) })
                                }
                            }
                        }
                        FlowRow(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            tagsShown.forEach { term ->
                                val name = term.name
                                Pill(
                                    genreLabel(name, ar),
                                    name in f.tags,
                                    { f = if (name in f.tags) f.copy(tags = f.tags - name) else f.copy(tags = f.tags + name) }
                                )
                            }
                        }
                        if (tagMatches.size > TAGS_SHOWN) {
                            Text(
                                tr("اكتب في خانة البحث لإظهار المزيد", "Type in the search box to see more"),
                                color = p.textDim, fontSize = 11.sp, modifier = Modifier.padding(bottom = 12.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = t("clear"),
                    onClick = {
                        f = LibraryFilter()
                        tagQuery = ""
                    },
                    modifier = Modifier.weight(1f),
                    filled = false
                )
                PrimaryButton(text = t("apply"), onClick = { onApply(f) }, modifier = Modifier.weight(1f))
            }
        }
    }
}
