package com.iamsandeshk.calculator.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.iamsandeshk.calculator.tools.Section
import com.iamsandeshk.calculator.tools.Tool
import com.iamsandeshk.calculator.tools.Tools
import kotlinx.coroutines.launch

@Composable
fun MenuScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val pager = rememberPagerState { Section.entries.size }
    Column(Modifier.fillMaxSize()) {
        val q = query
        if (q != null) {
            BackHandler { query = null }
            SearchBar(q, "Search calculators", { query = it }, { query = null })
            val found = remember(q) { Tools.all.filter { it.matches(q) } }
            if (found.isEmpty()) Text(
                if (q.isBlank()) "Type a name, such as age or loan." else "No calculator matches “$q”.",
                Modifier.padding(24.dp), MaterialTheme.colorScheme.onSurfaceVariant,
            ) else ToolGrid(found, onOpen)
        } else {
            TopBar("Calculators", onBack) { IconKey(Icons.search, "Search calculators", { query = "" }) }
            SectionTabs(pager)
            HorizontalPager(pager, Modifier.weight(1f)) { page ->
                ToolGrid(remember(page) { Tools.all.filter { it.section.ordinal == page } }, onOpen)
            }
        }
    }
}

/** Section names with an underline that travels with the swipe. */
@Composable
private fun SectionTabs(pager: androidx.compose.foundation.pager.PagerState) {
    val bounds = remember { mutableStateMapOf<Int, Rect>() }
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    // Very large names don't fit side by side, so then the row scrolls and follows the page.
    val big = LocalDensity.current.fontScale > 1.15f
    val scroll = rememberScrollState()
    LaunchedEffect(pager.currentPage) { bounds[pager.currentPage]?.let { scroll.animateScrollTo(it.left.toInt()) } }
    Row(
        (if (big) Modifier.fillMaxWidth().horizontalScroll(scroll) else Modifier.fillMaxWidth()).padding(horizontal = 24.dp).drawBehind {
            drawRect(palette.line, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
            val f = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 3f)
            val a = bounds[f.toInt()] ?: return@drawBehind
            val b = bounds[(f.toInt() + 1).coerceAtMost(3)] ?: return@drawBehind
            val k = f - f.toInt()
            val left = a.left + (b.left - a.left) * k
            val width = a.width + (b.width - a.width) * k
            drawRoundRect(palette.accent, Offset(left, size.height - 3.dp.toPx()), Size(width, 3.dp.toPx()), CornerRadius(2.dp.toPx()))
        },
        if (big) Arrangement.spacedBy(28.dp) else Arrangement.SpaceBetween,
    ) {
        Section.entries.forEachIndexed { i, section ->
            val on = pager.currentPage == i
            Box(
                Modifier.onPlaced { bounds[i] = it.boundsInParent() }.heightIn(min = 48.dp)
                    .clickable(role = Role.Tab) { scope.launch { pager.animateScrollToPage(i) } }.semantics { selected = on },
                Alignment.Center,
            ) {
                Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, maxLines = 1,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ToolGrid(tools: List<Tool>, onOpen: (String) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val scale = LocalDensity.current.fontScale
    val columns = if (maxWidth < 600.dp && scale > 1.3f) 2 else (maxWidth / 120.dp).toInt().coerceIn(3, 7)
    LazyVerticalGrid(
        GridCells.Fixed(columns), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 26.dp, 16.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(tools, key = { it.id }) { tool ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Key(tool.title, { onOpen(tool.id) }, { plainKey }, Modifier.size(84.dp)) { KeyIcon(Icons.tool(tool.id), 34.dp) }
                Text(tool.title, Modifier.padding(top = 11.dp).clearAndSetSemantics {}, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium, minLines = 2, maxLines = 3)
            }
        }
    }
}
