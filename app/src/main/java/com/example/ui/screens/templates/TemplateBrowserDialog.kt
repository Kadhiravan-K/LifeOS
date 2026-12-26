package com.example.ui.screens.templates

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.essentials.EssentialsCatalog
import com.example.domain.essentials.SubscriptionTemplate
import com.example.domain.essentials.TrackerTemplate
import com.example.domain.model.SemanticLabelColorEngine
import com.example.domain.model.TodoistColorPalette
import com.example.domain.templates.LifeTemplate
import com.example.domain.templates.TemplateBundle
import com.example.domain.templates.TemplateCatalog
import com.example.domain.templates.TemplateCategory
import com.example.domain.templates.TemplateImportSummary
import com.example.domain.templates.TemplateProjectStyleResolver
import com.example.ui.feedback.ProjectSoundCatalog
import com.example.ui.feedback.TaskCompletionFeedbackManager

enum class TemplateBrowserTab(val title: String, val emoji: String) {
    INDIVIDUAL("Individual Templates", "📋"),
    BUNDLES("Productivity Bundles", "📦"),
    SPECIAL_BUCKET_LISTS("Special Bucket Lists", "✨"),
    TRACKERS("Trackers", "📊"),
    SUBSCRIPTIONS("Subscriptions", "💳"),
    IMPORTED("Imported", "✅")
}

@Composable
fun TemplateBrowserDialog(
    installedTemplateIds: Set<String>,
    onInstallTemplate: (LifeTemplate, Set<Int>, Set<Int>, (TemplateImportSummary) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    initialTab: TemplateBrowserTab = TemplateBrowserTab.INDIVIDUAL,
    onImportTrackerTemplate: (TrackerTemplate) -> Unit = {},
    onImportSubscriptionTemplate: (SubscriptionTemplate) -> Unit = {},
    onPreviewSound: ((String) -> Unit)? = null
) {
    var selectedTab by remember { mutableStateOf(initialTab) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<TemplateCategory?>(null) }
    var selectedTrackerCategory by remember { mutableStateOf<String?>(null) }
    var selectedSubscriptionCategory by remember { mutableStateOf<String?>(null) }
    var addedTrackerIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var addedSubscriptionIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var previewTemplate by remember { mutableStateOf<LifeTemplate?>(null) }
    var lastImportSummary by remember { mutableStateOf<TemplateImportSummary?>(null) }

    val trackerCategories = remember {
        EssentialsCatalog.trackerTemplates.map { it.category }.distinct().sorted()
    }
    val subscriptionCategories = remember {
        EssentialsCatalog.subscriptionTemplates.map { it.category }.distinct().sorted()
    }

    val visibleTrackerTemplates = remember(searchQuery, selectedTrackerCategory) {
        EssentialsCatalog.trackerTemplates.filter {
            (selectedTrackerCategory == null || it.category == selectedTrackerCategory) &&
                (searchQuery.isBlank() ||
                    it.title.contains(searchQuery, ignoreCase = true) ||
                    it.description.contains(searchQuery, ignoreCase = true) ||
                    it.category.contains(searchQuery, ignoreCase = true))
        }
    }

    val visibleSubscriptionTemplates = remember(searchQuery, selectedSubscriptionCategory) {
        EssentialsCatalog.subscriptionTemplates.filter {
            (selectedSubscriptionCategory == null || it.category == selectedSubscriptionCategory) &&
                (searchQuery.isBlank() ||
                    it.title.contains(searchQuery, ignoreCase = true) ||
                    it.category.contains(searchQuery, ignoreCase = true) ||
                    it.notes.contains(searchQuery, ignoreCase = true))
        }
    }

    val individualTemplates = remember(searchQuery, selectedCategory) {
        TemplateCatalog.allTemplates.filter { template ->
            // In browse view, deduplicate standalone single-purpose duplicates that are already grouped inside parent multi-track templates
            template.id != "template_quick_hydration_tracker" &&
            template.category != TemplateCategory.BUCKET_LIST &&
                    (selectedCategory == null || template.category == selectedCategory) &&
                    (searchQuery.isBlank() ||
                            template.title.contains(searchQuery, ignoreCase = true) ||
                            template.description.contains(searchQuery, ignoreCase = true) ||
                            template.tags.any { it.contains(searchQuery, ignoreCase = true) })
        }
    }

    val bucketListTemplates = remember(searchQuery) {
        TemplateCatalog.allTemplates.filter { template ->
            template.category == TemplateCategory.BUCKET_LIST &&
                    (searchQuery.isBlank() ||
                            template.title.contains(searchQuery, ignoreCase = true) ||
                            template.description.contains(searchQuery, ignoreCase = true) ||
                            template.tags.any { it.contains(searchQuery, ignoreCase = true) })
        }
    }

    val productivityBundles = remember(searchQuery) {
        TemplateCatalog.allBundles.filter { bundle ->
            searchQuery.isBlank() ||
                    bundle.title.contains(searchQuery, ignoreCase = true) ||
                    bundle.description.contains(searchQuery, ignoreCase = true)
        }
    }

    val importedTemplates = remember(installedTemplateIds, searchQuery) {
        TemplateCatalog.allTemplates.filter { template ->
            installedTemplateIds.contains(template.id) &&
                    (searchQuery.isBlank() ||
                            template.title.contains(searchQuery, ignoreCase = true) ||
                            template.description.contains(searchQuery, ignoreCase = true))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .testTag("template_browser_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "📋 Routine & Habit Templates",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Curated offline master routines for your LifeOS",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Tab Selector with live counts
                val tabScrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(tabScrollState),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TemplateBrowserTab.entries.forEach { tab ->
                        val count = when (tab) {
                            TemplateBrowserTab.INDIVIDUAL -> individualTemplates.size
                            TemplateBrowserTab.BUNDLES -> productivityBundles.size
                            TemplateBrowserTab.SPECIAL_BUCKET_LISTS -> bucketListTemplates.size
                            TemplateBrowserTab.TRACKERS -> visibleTrackerTemplates.size
                            TemplateBrowserTab.SUBSCRIPTIONS -> visibleSubscriptionTemplates.size
                            TemplateBrowserTab.IMPORTED -> importedTemplates.size
                        }
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text("${tab.emoji} ${tab.title} ($count)") },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            when (selectedTab) {
                                TemplateBrowserTab.INDIVIDUAL -> "Search individual templates..."
                                TemplateBrowserTab.BUNDLES -> "Search productivity bundles..."
                                TemplateBrowserTab.SPECIAL_BUCKET_LISTS -> "Search special bucket lists..."
                                TemplateBrowserTab.TRACKERS -> "Search smart trackers..."
                                TemplateBrowserTab.SUBSCRIPTIONS -> "Search subscriptions..."
                                TemplateBrowserTab.IMPORTED -> "Search imported templates..."
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = "Search")
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))

                when (selectedTab) {
                    TemplateBrowserTab.INDIVIDUAL -> {
                        // Category Filter Chips
                        val chipScrollState = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(chipScrollState),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("All (${TemplateCatalog.allTemplates.count { it.category != TemplateCategory.BUCKET_LIST }})") },
                                shape = RoundedCornerShape(10.dp)
                            )
                            TemplateCategory.entries.filter { it != TemplateCategory.BUCKET_LIST }.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                    label = { Text("${cat.emoji} ${cat.displayName}") },
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Template List
                        if (individualTemplates.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("No templates match your filter", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    TextButton(onClick = { searchQuery = ""; selectedCategory = null }) {
                                        Text("Clear Filters")
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag("template_individual_list"),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(individualTemplates, key = { it.id }) { template ->
                                    val isInstalled = installedTemplateIds.contains(template.id)
                                    TemplateCard(
                                        template = template,
                                        isInstalled = isInstalled,
                                        onPreviewClick = { previewTemplate = template }
                                    )
                                }
                            }
                        }
                    }

                    TemplateBrowserTab.BUNDLES -> {
                        if (productivityBundles.isEmpty()) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("No bundles match '$searchQuery'", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    TextButton(onClick = { searchQuery = "" }) { Text("Clear Search") }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(productivityBundles, key = { it.id }) { bundle ->
                                    val allBundleInstalled = bundle.templateIds.all { installedTemplateIds.contains(it) }
                                    BundleCard(
                                        bundle = bundle,
                                        isInstalled = allBundleInstalled,
                                        onInstallClick = {
                                            val templatesToInstall = bundle.templateIds.mapNotNull { TemplateCatalog.getTemplateById(it) }
                                            val summaries = mutableListOf<TemplateImportSummary>()
                                            templatesToInstall.forEach { tmpl ->
                                                onInstallTemplate(tmpl, tmpl.tasks.indices.toSet(), tmpl.habits.indices.toSet()) { summary ->
                                                    summaries.add(summary)
                                                    if (summaries.size == templatesToInstall.size) {
                                                        lastImportSummary = TemplateImportSummary(
                                                            templateId = bundle.id,
                                                            templateTitle = "${bundle.emoji} ${bundle.title} Bundle",
                                                            tasksImported = summaries.sumOf { it.tasksImported },
                                                            habitsImported = summaries.sumOf { it.habitsImported },
                                                            shortcutsImported = summaries.sumOf { it.shortcutsImported },
                                                            projectsImported = summaries.sumOf { it.projectsImported },
                                                            trackersImported = summaries.sumOf { it.trackersImported },
                                                            subscriptionsImported = summaries.sumOf { it.subscriptionsImported },
                                                            challengeConfigured = summaries.any { it.challengeConfigured },
                                                            xpAwarded = summaries.sumOf { it.xpAwarded }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    TemplateBrowserTab.SPECIAL_BUCKET_LISTS -> {
                        if (bucketListTemplates.isEmpty()) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("No bucket lists match '$searchQuery'", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    TextButton(onClick = { searchQuery = "" }) { Text("Clear Search") }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(bucketListTemplates, key = { it.id }) { template ->
                                    val isInstalled = installedTemplateIds.contains(template.id)
                                    TemplateCard(
                                        template = template,
                                        isInstalled = isInstalled,
                                        onPreviewClick = { previewTemplate = template }
                                    )
                                }
                            }
                        }
                    }

                    TemplateBrowserTab.TRACKERS -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedTrackerCategory == null,
                                onClick = { selectedTrackerCategory = null },
                                label = { Text("All (${EssentialsCatalog.trackerTemplates.size})") },
                                shape = RoundedCornerShape(10.dp)
                            )
                            trackerCategories.forEach { cat ->
                                FilterChip(
                                    selected = selectedTrackerCategory == cat,
                                    onClick = { selectedTrackerCategory = if (selectedTrackerCategory == cat) null else cat },
                                    label = { Text(cat) },
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (visibleTrackerTemplates.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("No trackers match your filter", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    TextButton(onClick = { searchQuery = ""; selectedTrackerCategory = null }) {
                                        Text("Clear Filters")
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(visibleTrackerTemplates, key = { it.id }) { tracker ->
                                    val isAdded = addedTrackerIds.contains(tracker.id)
                                    ElevatedCard(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.elevatedCardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                                modifier = Modifier.size(46.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(tracker.emoji, fontSize = 24.sp)
                                                }
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    tracker.title,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    tracker.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    tracker.category,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Button(
                                                onClick = {
                                                    onImportTrackerTemplate(tracker)
                                                    addedTrackerIds = addedTrackerIds + tracker.id
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = if (isAdded) ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                ) else ButtonDefaults.buttonColors()
                                            ) {
                                                Text(if (isAdded) "Added ✓" else "Add")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TemplateBrowserTab.SUBSCRIPTIONS -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedSubscriptionCategory == null,
                                onClick = { selectedSubscriptionCategory = null },
                                label = { Text("All (${EssentialsCatalog.subscriptionTemplates.size})") },
                                shape = RoundedCornerShape(10.dp)
                            )
                            subscriptionCategories.forEach { cat ->
                                FilterChip(
                                    selected = selectedSubscriptionCategory == cat,
                                    onClick = { selectedSubscriptionCategory = if (selectedSubscriptionCategory == cat) null else cat },
                                    label = { Text(cat) },
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (visibleSubscriptionTemplates.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("No subscriptions match your filter", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    TextButton(onClick = { searchQuery = ""; selectedSubscriptionCategory = null }) {
                                        Text("Clear Filters")
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(visibleSubscriptionTemplates, key = { it.id }) { sub ->
                                    val isAdded = addedSubscriptionIds.contains(sub.id)
                                    ElevatedCard(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.elevatedCardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                                                modifier = Modifier.size(46.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(sub.emoji, fontSize = 24.sp)
                                                }
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    sub.title,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    "${sub.currency} ${sub.defaultAmount} / ${sub.frequency.displayName.lowercase()}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    sub.category,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Button(
                                                onClick = {
                                                    onImportSubscriptionTemplate(sub)
                                                    addedSubscriptionIds = addedSubscriptionIds + sub.id
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = if (isAdded) ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                ) else ButtonDefaults.buttonColors()
                                            ) {
                                                Text(if (isAdded) "Added ✓" else "Add")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TemplateBrowserTab.IMPORTED -> {
                        if (importedTemplates.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(text = "📥", fontSize = 48.sp)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "No Templates Installed Yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Select templates from Individual, Bundles, or Special Bucket Lists.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(importedTemplates, key = { it.id }) { template ->
                                    TemplateCard(
                                        template = template,
                                        isInstalled = true,
                                        onPreviewClick = { previewTemplate = template }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Deep Preview & Customization Dialog
    previewTemplate?.let { template ->
        TemplatePreviewDialog(
            template = template,
            isAlreadyInstalled = installedTemplateIds.contains(template.id),
            onDismiss = { previewTemplate = null },
            onConfirmInstall = { selectedTasks, selectedHabits ->
                onInstallTemplate(template, selectedTasks, selectedHabits) { summary ->
                    previewTemplate = null
                    lastImportSummary = summary
                }
            },
            onPreviewSound = onPreviewSound
        )
    }

    // Import Summary Success Dialog
    lastImportSummary?.let { summary ->
        ImportSuccessDialog(
            summary = summary,
            onDismiss = { lastImportSummary = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateCard(
    template: LifeTemplate,
    isInstalled: Boolean,
    onPreviewClick: () -> Unit
) {
    val accentColor = remember(template.id) {
        TemplateProjectStyleResolver.resolveTemplateAccentColor(template)
    }
    val accentCompose = accentColor.composeColor

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPreviewClick() }
            .testTag("template_card_${template.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentCompose.copy(alpha = 0.16f))
                        .border(1.5.dp, accentCompose.copy(alpha = 0.65f), CircleShape)
                        .testTag("template_accent_badge_${template.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = template.iconEmoji, fontSize = 22.sp)
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = template.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isInstalled) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Installed",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "Installed",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        if (template.variants.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                            ) {
                                Text(
                                    text = "${template.variants.size} Tracks",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentCompose.copy(alpha = 0.13f),
                        border = BorderStroke(1.dp, accentCompose.copy(alpha = 0.35f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accentCompose)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${template.category.emoji} ${template.category.displayName} · ${accentColor.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFEF3C7)
                ) {
                    Text(
                        text = "+25 XP",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB45309),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = template.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (template.projects.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    template.projects.take(3).forEach { proj ->
                        val resolved = TemplateProjectStyleResolver.resolveProjectDef(proj.name, template.projects)
                        val projColor = TodoistColorPalette.getColorById(resolved.colorId)
                        val soundOption = ProjectSoundCatalog.resolveOption(resolved.soundEffect)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = projColor.composeColor.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, projColor.composeColor.copy(alpha = 0.35f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(projColor.composeColor)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${resolved.emoji} ${resolved.name} · ${soundOption.emoji}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Badges row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (template.tasks.isNotEmpty()) {
                        DetailChip(text = "📌 ${template.tasks.size} Tasks")
                    }
                    if (template.habits.isNotEmpty()) {
                        DetailChip(text = "✨ ${template.habits.size} Habits")
                    }
                    if (template.shortcuts.isNotEmpty()) {
                        DetailChip(text = "⬡ ${template.shortcuts.size} Hex")
                    }
                }

                Button(
                    onClick = onPreviewClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = if (isInstalled) {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    Text(text = if (isInstalled) "View / Re-add" else "Preview", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun BundleCard(
    bundle: TemplateBundle,
    isInstalled: Boolean,
    onInstallClick: () -> Unit
) {
    val includedTemplates = remember(bundle) {
        bundle.templateIds.mapNotNull { TemplateCatalog.getTemplateById(it) }
    }
    val bundleAccent = remember(bundle.id) {
        TemplateProjectStyleResolver.resolveBundleAccentColor(bundle)
    }
    val totalTasks = remember(includedTemplates) { includedTemplates.sumOf { it.tasks.size } }
    val totalHabits = remember(includedTemplates) { includedTemplates.sumOf { it.habits.size } }
    val totalShortcuts = remember(includedTemplates) { includedTemplates.sumOf { it.shortcuts.size } }
    val totalTrackers = remember(includedTemplates) { includedTemplates.sumOf { it.trackers.size } }
    val totalSubs = remember(includedTemplates) { includedTemplates.sumOf { it.subscriptions.size } }
    val bundleSummaryText = remember(totalTasks, totalHabits, totalShortcuts, totalTrackers, totalSubs) {
        buildList {
            if (totalTasks > 0) add("📋 $totalTasks Tasks")
            if (totalHabits > 0) add("🌱 $totalHabits Habits")
            if (totalShortcuts > 0) add("⚡ $totalShortcuts QR")
            if (totalTrackers > 0) add("📊 $totalTrackers Trackers")
            if (totalSubs > 0) add("💳 $totalSubs Subs")
        }.joinToString(" • ")
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bundle_card_${bundle.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(bundleAccent.composeColor.copy(alpha = 0.16f))
                        .border(1.5.dp, bundleAccent.composeColor.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = bundle.emoji, fontSize = 22.sp)
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = bundle.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (isInstalled) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Installed",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "Installed",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "Includes ${includedTemplates.size} modules • +${bundle.bonusXp} XP",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = bundle.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                includedTemplates.forEach { tmpl ->
                    val tmplColor = TemplateProjectStyleResolver.resolveTemplateAccentColor(tmpl)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tmplColor.composeColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, tmplColor.composeColor.copy(alpha = 0.35f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(tmplColor.composeColor)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${tmpl.iconEmoji} ${tmpl.title}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bundleSummaryText.ifBlank { "📋 $totalTasks Tasks • 🌱 $totalHabits Habits" },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Button(
                    onClick = onInstallClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isInstalled) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primary,
                        contentColor = if (isInstalled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = if (isInstalled) Icons.Default.Check else Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = if (isInstalled) "Re-import Bundle" else "Install Bundle", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun DetailChip(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplatePreviewDialog(
    template: LifeTemplate,
    isAlreadyInstalled: Boolean,
    onDismiss: () -> Unit,
    onConfirmInstall: (Set<Int>, Set<Int>) -> Unit,
    onPreviewSound: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val templateAccent = remember(template.id) {
        TemplateProjectStyleResolver.resolveTemplateAccentColor(template)
    }
    var selectedVariantId by remember { mutableStateOf<String?>(null) }
    val activeTasks = remember(template, selectedVariantId) {
        val variant = template.variants.find { it.id == selectedVariantId }
        variant?.tasks?.takeIf { it.isNotEmpty() } ?: template.tasks
    }
    val activeHabits = remember(template, selectedVariantId) {
        val variant = template.variants.find { it.id == selectedVariantId }
        variant?.habits?.takeIf { it.isNotEmpty() } ?: template.habits
    }
    var selectedTaskIndices by remember(activeTasks) { mutableStateOf(activeTasks.indices.toSet()) }
    var selectedHabitIndices by remember(activeHabits) { mutableStateOf(activeHabits.indices.toSet()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
                .testTag("template_preview_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(templateAccent.composeColor.copy(alpha = 0.16f))
                            .border(1.5.dp, templateAccent.composeColor.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = template.iconEmoji, fontSize = 24.sp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = template.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${template.category.emoji} ${template.category.displayName} · ${templateAccent.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = template.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (template.variants.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Select Track / Variant:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedVariantId == null,
                            onClick = { selectedVariantId = null },
                            label = { Text("Standard", fontSize = 11.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                        template.variants.forEach { variant ->
                            FilterChip(
                                selected = selectedVariantId == variant.id,
                                onClick = { selectedVariantId = variant.id },
                                label = { Text("${variant.emoji} ${variant.title}", fontSize = 11.sp) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                if (isAlreadyInstalled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "You have previously imported this template. Re-importing is duplicate-protected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Divider()
                Spacer(modifier = Modifier.height(8.dp))

                // Scrollable content of items to import
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("template_preview_list"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Tasks
                    if (activeTasks.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Tasks (${selectedTaskIndices.size}/${activeTasks.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = {
                                        selectedTaskIndices = if (selectedTaskIndices.size == activeTasks.size) {
                                            emptySet()
                                        } else {
                                            activeTasks.indices.toSet()
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (selectedTaskIndices.size == activeTasks.size) "Deselect All" else "Select All",
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        items(activeTasks.indices.toList()) { idx ->
                            val taskDef = activeTasks[idx]
                            val isChecked = idx in selectedTaskIndices
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedTaskIndices = if (isChecked) {
                                            selectedTaskIndices - idx
                                        } else {
                                            selectedTaskIndices + idx
                                        }
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selectedTaskIndices = if (checked) {
                                                selectedTaskIndices + idx
                                            } else {
                                                selectedTaskIndices - idx
                                            }
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = taskDef.emoji, fontSize = 18.sp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = taskDef.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        val taskProjName = taskDef.projectName ?: if (template.projects.size == 1) template.projects.first().name else null
                                        Text(
                                            text = "${taskDef.dueTime ?: "Anytime"} • ${taskDef.durationMinutes}m • ${taskDef.recurrenceType.displayName}${if (taskProjName != null) " • 📁 $taskProjName" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (taskDef.labels.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                taskDef.labels.forEach { labelName ->
                                                    val labelColor = TodoistColorPalette.getColorById(
                                                        SemanticLabelColorEngine.resolveColorId(labelName)
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = labelColor.composeColor.copy(alpha = 0.14f),
                                                        border = BorderStroke(1.dp, labelColor.composeColor.copy(alpha = 0.4f))
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(6.dp)
                                                                    .clip(CircleShape)
                                                                    .background(labelColor.composeColor)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                text = "#${labelName.trim()}",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Habits
                    if (activeHabits.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Habits (${selectedHabitIndices.size}/${activeHabits.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = {
                                        selectedHabitIndices = if (selectedHabitIndices.size == activeHabits.size) {
                                            emptySet()
                                        } else {
                                            activeHabits.indices.toSet()
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (selectedHabitIndices.size == activeHabits.size) "Deselect All" else "Select All",
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        items(activeHabits.indices.toList()) { idx ->
                            val habitDef = activeHabits[idx]
                            val isChecked = idx in selectedHabitIndices
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedHabitIndices = if (isChecked) {
                                            selectedHabitIndices - idx
                                        } else {
                                            selectedHabitIndices + idx
                                        }
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selectedHabitIndices = if (checked) {
                                                selectedHabitIndices + idx
                                            } else {
                                                selectedHabitIndices - idx
                                            }
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = habitDef.emoji, fontSize = 18.sp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = habitDef.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = habitDef.reminderTime?.let { "⏰ Reminder at $it" } ?: "Daily Habit",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Project & Hexagons info
                    if (template.projects.isNotEmpty() || template.shortcuts.isNotEmpty() || template.challenge != null || template.trackers.isNotEmpty() || template.subscriptions.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Additional Bundled Components",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            template.projects.forEach { proj ->
                                val resolvedProj = TemplateProjectStyleResolver.resolveProjectDef(proj.name, template.projects)
                                val projColor = TodoistColorPalette.getColorById(resolvedProj.colorId)
                                val soundOption = ProjectSoundCatalog.resolveOption(resolvedProj.soundEffect)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = projColor.composeColor.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, projColor.composeColor.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .testTag("template_project_row_${resolvedProj.name}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(projColor.composeColor)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = "${resolvedProj.emoji} ${resolvedProj.name}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Color: ${projColor.name} · Sound: ${soundOption.emoji} ${soundOption.displayName}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (soundOption.feedbackSoundType != null) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier
                                                    .clickable {
                                                        if (onPreviewSound != null) {
                                                            onPreviewSound(soundOption.key)
                                                        } else {
                                                            TaskCompletionFeedbackManager
                                                                .getInstance(context)
                                                                .playProjectSound(soundOption.key)
                                                        }
                                                    }
                                                    .semantics {
                                                        contentDescription = "Preview sound ${soundOption.displayName} for ${resolvedProj.name}"
                                                    }
                                                    .testTag("template_project_sound_preview_${resolvedProj.name}")
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.PlayArrow,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text(
                                                        text = "Preview",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (template.shortcuts.isNotEmpty()) {
                                Text(
                                    text = "⚡ Honeycomb Shortcuts: Adds ${template.shortcuts.size} quick-access hex tile(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (template.trackers.isNotEmpty()) {
                                Text(
                                    text = "📊 Trackers: Adds ${template.trackers.size} smart tracker(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (template.subscriptions.isNotEmpty()) {
                                Text(
                                    text = "💳 Subscriptions: Adds ${template.subscriptions.size} subscription(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            template.challenge?.let {
                                Text(
                                    text = "🔥 75-Day Challenge: Configures ${it.rules.size} discipline rules",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Divider()
                Spacer(modifier = Modifier.height(12.dp))

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = { onConfirmInstall(selectedTaskIndices, selectedHabitIndices) },
                        modifier = Modifier
                            .weight(2f)
                            .testTag("confirm_install_template_button"),
                        shape = RoundedCornerShape(12.dp),
                        enabled = selectedTaskIndices.isNotEmpty() || selectedHabitIndices.isNotEmpty() || template.challenge != null
                    ) {
                        Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Install Selected (+25 XP)")
                    }
                }
            }
        }
    }
}

@Composable
fun ImportSuccessDialog(
    summary: TemplateImportSummary,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(0.9f)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD1FAE5)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = Color(0xFF059669),
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Template Installed!",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "${summary.templateTitle} has been loaded into your LifeOS.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = "• ${summary.tasksImported} Task(s) scheduled", fontSize = 13.sp)
                        Text(text = "• ${summary.habitsImported} Habit(s) added", fontSize = 13.sp)
                        if (summary.projectsAdded > 0) {
                            Text(text = "• ${summary.projectsAdded} Project created", fontSize = 13.sp)
                        }
                        if (summary.shortcutsAdded > 0) {
                            Text(text = "• ${summary.shortcutsAdded} Honeycomb hex shortcut(s) pinned", fontSize = 13.sp)
                        }
                        if (summary.trackersImported > 0) {
                            Text(text = "• ${summary.trackersImported} Smart tracker(s) created", fontSize = 13.sp)
                        }
                        if (summary.subscriptionsImported > 0) {
                            Text(text = "• ${summary.subscriptionsImported} Subscription(s) tracked", fontSize = 13.sp)
                        }
                        Text(text = "• +${summary.xpAwarded} XP awarded!", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Awesome!")
                }
            }
        }
    }
}
