package com.example.ui.screens.glossary

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.glossary.BuiltInLearningCategories
import com.example.domain.glossary.GlossaryModuleManager
import com.example.domain.glossary.GlossaryPackJson
import com.example.domain.glossary.GlossaryTerm
import com.example.domain.glossary.LearningCategory
import com.example.domain.glossary.LearningProgressStatus
import com.example.domain.modules.FeatureModule
import com.example.domain.modules.FeatureModuleManager
import com.example.domain.modules.ModuleManifest
import com.example.ui.components.FeatureModuleCard
import com.example.ui.viewmodel.LifeViewModel

/**
 * Structured Glossary & Learning Planner Foundation (#2, Issue 11).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlossaryScreen(
    viewModel: LifeViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allTerms by viewModel.allGlossaryTerms.collectAsStateWithLifecycle()
    val learningCategories by viewModel.learningCategories.collectAsStateWithLifecycle()
    val allFeatureModules by viewModel.allFeatureModules.collectAsStateWithLifecycle()

    GlossaryScreenContent(
        allTerms = allTerms,
        learningCategories = learningCategories,
        featureModules = allFeatureModules,
        onBack = onBack,
        onRecordTermView = { termId -> viewModel.recordGlossaryTermView(termId) },
        onToggleBookmark = { termId, next -> viewModel.toggleGlossaryBookmark(termId, next) },
        onTogglePurchased = { termId, next -> viewModel.toggleGlossaryPurchased(termId, next) },
        onToggleLearningCategory = { termId, categoryId, assigned ->
            viewModel.toggleGlossaryTermLearningCategory(termId, categoryId, assigned)
        },
        onCreateLearningCategory = { name, onDone ->
            viewModel.createLearningCategory(name) { result ->
                onDone(result)
            }
        },
        onSetLearningStatus = { termId, status ->
            viewModel.setGlossaryLearningStatus(termId, status)
        },
        onSaveStudyGoal = { termId, goal ->
            viewModel.saveGlossaryStudyGoal(termId, goal)
        },
        onRecordPracticeSession = { termId ->
            viewModel.recordGlossaryPracticeSession(termId)
            Toast.makeText(context, "Practice session logged", Toast.LENGTH_SHORT).show()
        },
        onSchedulePracticeTask = { term, categories ->
            viewModel.schedulePracticeTaskForGlossaryTerm(term, categories) {
                Toast.makeText(context, "Practice task added to today's plan", Toast.LENGTH_SHORT).show()
            }
        },
        onSavePersonalNote = { termId, note -> viewModel.saveGlossaryPersonalNote(termId, note) },
        onInstallModule = { manifest, packJson -> viewModel.installFeatureModule(manifest, packJson) },
        onUninstallModule = { moduleId -> viewModel.uninstallFeatureModule(moduleId) },
        onImportGlossaryPack = { parsed, sha, raw ->
            viewModel.installGlossaryPack(parsed, expectedSha256 = sha.ifBlank { null }, rawContent = raw)
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlossaryScreenContent(
    allTerms: List<GlossaryTerm>,
    learningCategories: List<LearningCategory>,
    featureModules: List<FeatureModule> = emptyList(),
    onBack: () -> Unit = {},
    onRecordTermView: (Long) -> Unit = {},
    onToggleBookmark: (Long, Boolean) -> Unit = { _, _ -> },
    onTogglePurchased: (Long, Boolean) -> Unit = { _, _ -> },
    onToggleLearningCategory: (Long, Long, Boolean) -> Unit = { _, _, _ -> },
    onCreateLearningCategory: (String, (Result<LearningCategory>) -> Unit) -> Unit = { _, _ -> },
    onSetLearningStatus: (Long, LearningProgressStatus) -> Unit = { _, _ -> },
    onSaveStudyGoal: (Long, String) -> Unit = { _, _ -> },
    onRecordPracticeSession: (Long) -> Unit = {},
    onSchedulePracticeTask: (GlossaryTerm, List<LearningCategory>) -> Unit = { _, _ -> },
    onSavePersonalNote: (Long, String) -> Unit = { _, _ -> },
    onInstallModule: (ModuleManifest, GlossaryPackJson) -> Unit = { _, _ -> },
    onUninstallModule: (String) -> Unit = {},
    onImportGlossaryPack: (GlossaryPackJson, String, String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedLearningCategoryId by remember { mutableStateOf<Long?>(null) }
    var showOnlyBookmarked by remember { mutableStateOf(false) }
    var showOnlyPurchased by remember { mutableStateOf(false) }
    var selectedPackId by remember { mutableStateOf<String?>(null) }

    var selectedTermForDetailId by remember { mutableStateOf<Long?>(null) }
    var selectedTermForPlannerId by remember { mutableStateOf<Long?>(null) }
    var showPackManagerSheet by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }

    val selectedTermForDetail = remember(allTerms, selectedTermForDetailId) {
        selectedTermForDetailId?.let { id -> allTerms.find { it.id == id } }
    }
    val selectedTermForPlanner = remember(allTerms, selectedTermForPlannerId) {
        selectedTermForPlannerId?.let { id -> allTerms.find { it.id == id } }
    }

    val purchasedCount = remember(allTerms) { allTerms.count { it.isPurchased } }
    val categories = remember(allTerms) { allTerms.map { it.category }.distinct().sorted() }

    val filteredTerms = remember(
        allTerms,
        searchQuery,
        selectedCategory,
        selectedLearningCategoryId,
        showOnlyBookmarked,
        showOnlyPurchased,
        selectedPackId
    ) {
        allTerms.filter { term ->
            val matchesQuery = searchQuery.isBlank() ||
                term.term.contains(searchQuery, ignoreCase = true) ||
                term.definition.contains(searchQuery, ignoreCase = true) ||
                term.category.contains(searchQuery, ignoreCase = true) ||
                term.tags.any { it.contains(searchQuery, ignoreCase = true) } ||
                term.learningCategories.any { it.name.contains(searchQuery, ignoreCase = true) }

            val matchesCategory = selectedCategory == null || term.category.equals(selectedCategory, ignoreCase = true)
            val matchesLearningCategory = selectedLearningCategoryId == null ||
                term.learningCategories.any { it.id == selectedLearningCategoryId }
            val matchesBookmark = !showOnlyBookmarked || term.isBookmarked
            val matchesPurchased = !showOnlyPurchased || term.isPurchased
            val matchesPack = selectedPackId == null || term.packId == selectedPackId

            matchesQuery && matchesCategory && matchesLearningCategory && matchesBookmark && matchesPurchased && matchesPack
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Glossary",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("glossary_screen_title")
                        )
                        Text(
                            text = "${filteredTerms.size} terms • $purchasedCount purchased",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showPackManagerSheet = true },
                        modifier = Modifier.testTag("glossary_packs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = "Knowledge Packs",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search terms, definitions, learning topics...") },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "Search")
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("glossary_search_field")
            )

            // Primary Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedCategory == null &&
                        selectedLearningCategoryId == null &&
                        !showOnlyBookmarked &&
                        !showOnlyPurchased &&
                        selectedPackId == null,
                    onClick = {
                        selectedCategory = null
                        selectedLearningCategoryId = null
                        showOnlyBookmarked = false
                        showOnlyPurchased = false
                        selectedPackId = null
                    },
                    label = { Text("All (${allTerms.size})", fontSize = 11.sp) },
                    modifier = Modifier.testTag("glossary_filter_all")
                )

                FilterChip(
                    selected = showOnlyPurchased,
                    onClick = { showOnlyPurchased = !showOnlyPurchased },
                    leadingIcon = {
                        Icon(
                            imageVector = if (showOnlyPurchased) Icons.Filled.ShoppingBag else Icons.Outlined.ShoppingBag,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text("Purchased ($purchasedCount)", fontSize = 11.sp) },
                    modifier = Modifier.testTag("glossary_filter_purchased")
                )

                FilterChip(
                    selected = showOnlyBookmarked,
                    onClick = { showOnlyBookmarked = !showOnlyBookmarked },
                    leadingIcon = {
                        Icon(
                            imageVector = if (showOnlyBookmarked) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text("Bookmarked", fontSize = 11.sp) },
                    modifier = Modifier.testTag("glossary_filter_bookmarked")
                )

                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = if (selectedCategory == cat) null else cat
                        },
                        label = { Text(cat, fontSize = 11.sp) }
                    )
                }

                if (learningCategories.isNotEmpty()) {
                    learningCategories.forEach { lCat ->
                        FilterChip(
                            selected = selectedLearningCategoryId == lCat.id,
                            onClick = {
                                selectedLearningCategoryId = if (selectedLearningCategoryId == lCat.id) null else lCat.id
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.School,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                            },
                            label = { Text(lCat.name, fontSize = 11.sp) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (filteredTerms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "📚 No Glossary Terms Found",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) "No definitions match \"$searchQuery\"." else "Adjust your filters or explore offline packs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        FilledTonalButton(onClick = { showPackManagerSheet = true }) {
                            Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Explore Packs")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredTerms, key = { it.id }) { term ->
                        GlossaryTermCard(
                            term = term,
                            learningCategories = learningCategories,
                            onCardClick = { selectedTermForDetailId = term.id },
                            onToggleBookmark = { onToggleBookmark(term.id, !term.isBookmarked) },
                            onTogglePurchased = { onTogglePurchased(term.id, !term.isPurchased) },
                            onToggleLearningCategory = { categoryId, assigned ->
                                onToggleLearningCategory(term.id, categoryId, assigned)
                            },
                            onCreateLearningCategory = { rawName, onDone ->
                                onCreateLearningCategory(rawName) { res ->
                                    res.onSuccess { cat ->
                                        onToggleLearningCategory(term.id, cat.id, true)
                                    }
                                    onDone(res)
                                }
                            },
                            onSetLearningStatus = { status ->
                                onSetLearningStatus(term.id, status)
                            },
                            onOpenLearningPlanner = {
                                selectedTermForPlannerId = term.id
                            }
                        )
                    }
                }
            }
        }
    }

    // Detail Dialog
    selectedTermForDetail?.let { term ->
        LaunchedEffect(term.id) {
            onRecordTermView(term.id)
        }
        GlossaryTermDetailDialog(
            term = term,
            onDismiss = { selectedTermForDetailId = null },
            onToggleBookmark = { onToggleBookmark(term.id, !term.isBookmarked) },
            onTogglePurchased = { onTogglePurchased(term.id, !term.isPurchased) },
            onOpenLearningPlanner = {
                selectedTermForDetailId = null
                selectedTermForPlannerId = term.id
            },
            onSavePersonalNote = { note -> onSavePersonalNote(term.id, note) },
            onSelectRelatedTerm = { relTerm ->
                searchQuery = relTerm
                selectedTermForDetailId = null
            }
        )
    }

    // Learning Topic Planner Dialog (Entry point for planning/practicing a purchased topic)
    selectedTermForPlanner?.let { term ->
        LearningTopicPlannerDialog(
            term = term,
            learningCategories = learningCategories,
            onToggleLearningCategory = { catId, assigned ->
                onToggleLearningCategory(term.id, catId, assigned)
            },
            onCreateLearningCategory = { name, onDone ->
                onCreateLearningCategory(name) { res ->
                    res.onSuccess { created ->
                        onToggleLearningCategory(term.id, created.id, true)
                    }
                    onDone(res)
                }
            },
            onSetLearningStatus = { status ->
                onSetLearningStatus(term.id, status)
            },
            onSaveStudyGoal = { goal ->
                onSaveStudyGoal(term.id, goal)
            },
            onRecordPracticeSession = {
                onRecordPracticeSession(term.id)
            },
            onSchedulePracticeTask = { assignedCats ->
                onSchedulePracticeTask(term, assignedCats)
            },
            onDismiss = { selectedTermForPlannerId = null }
        )
    }

    // Knowledge Packs Management BottomSheet
    if (showPackManagerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPackManagerSheet = false },
            sheetState = sheetState
        ) {
            GlossaryPackManagerContent(
                featureModules = featureModules,
                onInstallModule = onInstallModule,
                onUninstallModule = onUninstallModule,
                onOpenImportDialog = { showImportJsonDialog = true },
                onClose = { showPackManagerSheet = false }
            )
        }
    }

    // Import JSON Dialog
    if (showImportJsonDialog) {
        ImportGlossaryJsonDialog(
            onDismiss = { showImportJsonDialog = false },
            onImport = { jsonStr, sha ->
                try {
                    val parsed = GlossaryModuleManager.parsePackJson(jsonStr)
                    onImportGlossaryPack(parsed, sha, jsonStr)
                    showImportJsonDialog = false
                } catch (_: Exception) {}
            }
        )
    }
}

/**
 * Redesigned Material 3 Glossary card supporting non-struck purchased items and an expandable
 * learning-planner action bar below purchased items.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlossaryTermCard(
    term: GlossaryTerm,
    onCardClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    modifier: Modifier = Modifier,
    learningCategories: List<LearningCategory> = emptyList(),
    onTogglePurchased: () -> Unit = {},
    onToggleLearningCategory: (Long, Boolean) -> Unit = { _, _ -> },
    onCreateLearningCategory: (String, (Result<LearningCategory>) -> Unit) -> Unit = { _, _ -> },
    onSetLearningStatus: (LearningProgressStatus) -> Unit = {},
    onOpenLearningPlanner: () -> Unit = {}
) {
    var isActionBarExpanded by remember(term.id) { mutableStateOf(false) }
    var showCustomCategoryInput by remember(term.id) { mutableStateOf(false) }
    var customCategoryName by remember(term.id) { mutableStateOf("") }
    var customCategoryError by remember(term.id) { mutableStateOf<String?>(null) }

    val assignedCategoryIds = remember(term.learningCategories) {
        term.learningCategories.map { it.id }.toSet()
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (term.isPurchased) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        ),
        border = if (term.isPurchased) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
            .testTag("glossary_term_card_${term.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Crucial: Never apply TextDecoration.LineThrough when purchased; keep title readable.
                        Text(
                            text = term.term,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textDecoration = null,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("glossary_term_title_${term.id}")
                        )
                    }
                    if (!term.phonetic.isNullOrBlank()) {
                        Text(
                            text = term.phonetic,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(
                            text = term.category,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (term.isBookmarked) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (term.isBookmarked) "Remove bookmark" else "Bookmark term",
                            tint = if (term.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Keep description normally readable at full contrast regardless of purchased state.
            Text(
                text = term.definition,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textDecoration = null,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("glossary_term_definition_${term.id}")
            )

            if (term.tags.isNotEmpty() || term.personalNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (term.personalNote.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "📝 Note",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    term.tags.take(3).forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                        ) {
                            Text(
                                text = "#$tag",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Status & Purchase Control Row (independent of learning completion status)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (term.isPurchased) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.testTag("glossary_purchased_badge_${term.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Purchased",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    if (term.learningStatus != LearningProgressStatus.NOT_STARTED) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (term.isLearningCompleted) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            },
                            modifier = Modifier.testTag("glossary_learning_badge_${term.id}")
                        ) {
                            Text(
                                text = term.learningStatus.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (term.isLearningCompleted) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onTogglePurchased,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .semantics {
                            contentDescription = if (term.isPurchased) {
                                "Marked purchased: ${term.term}"
                            } else {
                                "Mark ${term.term} as purchased"
                            }
                        }
                        .testTag("glossary_purchase_toggle_${term.id}")
                ) {
                    Icon(
                        imageVector = if (term.isPurchased) Icons.Filled.ShoppingBag else Icons.Outlined.ShoppingBag,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (term.isPurchased) "Purchased" else "Mark Purchased",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Dedicated interactive Learning Planner action bar below purchased items
            AnimatedVisibility(visible = term.isPurchased) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("glossary_learning_action_bar_${term.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { isActionBarExpanded = !isActionBarExpanded }
                                    .testTag("glossary_learning_bar_toggle_${term.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.School,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "Learning Action Bar",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (term.learningCategories.isEmpty()) {
                                            "Tap to assign categories (DSA, Formulas...)"
                                        } else {
                                            term.learningCategories.joinToString(" • ") { it.name }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isActionBarExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (isActionBarExpanded) "Collapse learning options" else "Expand learning options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            FilledTonalButton(
                                onClick = onOpenLearningPlanner,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("glossary_plan_practice_btn_${term.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Plan / Practice", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        AnimatedVisibility(visible = isActionBarExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                                Text(
                                    text = "Assign Learning Categories",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    learningCategories.forEach { cat ->
                                        val isAssigned = cat.id in assignedCategoryIds
                                        FilterChip(
                                            selected = isAssigned,
                                            onClick = { onToggleLearningCategory(cat.id, !isAssigned) },
                                            leadingIcon = if (isAssigned) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            } else null,
                                            label = { Text(cat.name, fontSize = 11.sp) },
                                            modifier = Modifier.testTag(
                                                "glossary_learning_cat_chip_${term.id}_${cat.normalizedKey}"
                                            )
                                        )
                                    }

                                    FilterChip(
                                        selected = showCustomCategoryInput,
                                        onClick = {
                                            showCustomCategoryInput = !showCustomCategoryInput
                                            customCategoryError = null
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        },
                                        label = { Text("Custom", fontSize = 11.sp) },
                                        modifier = Modifier.testTag("glossary_add_custom_category_toggle_${term.id}")
                                    )
                                }

                                if (showCustomCategoryInput) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = customCategoryName,
                                            onValueChange = {
                                                customCategoryName = it
                                                customCategoryError = null
                                            },
                                            placeholder = { Text("New category name...", fontSize = 12.sp) },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("glossary_custom_category_input_${term.id}")
                                        )
                                        Button(
                                            onClick = {
                                                val normalized = BuiltInLearningCategories.normalizeKey(customCategoryName)
                                                if (normalized.isBlank()) {
                                                    customCategoryError = "Enter a category name"
                                                } else {
                                                    onCreateLearningCategory(customCategoryName) { result ->
                                                        result.onSuccess {
                                                            customCategoryName = ""
                                                            customCategoryError = null
                                                            showCustomCategoryInput = false
                                                        }.onFailure { err ->
                                                            customCategoryError = err.message ?: "Unable to add"
                                                        }
                                                    }
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.testTag("glossary_custom_category_save_${term.id}")
                                        ) {
                                            Text("Add", fontSize = 12.sp)
                                        }
                                    }
                                    customCategoryError?.let { err ->
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                                Text(
                                    text = "Learning Progress (Independent of Purchase)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LearningProgressStatus.entries.forEach { status ->
                                        FilterChip(
                                            selected = term.learningStatus == status,
                                            onClick = { onSetLearningStatus(status) },
                                            label = { Text(status.label, fontSize = 11.sp) },
                                            modifier = Modifier.testTag(
                                                "glossary_learning_status_${term.id}_${status.name.lowercase()}"
                                            )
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

/**
 * Compact dialog providing the entry point to plan, categorize, log practice sessions, or schedule
 * a practice task for a purchased Glossary topic without automatically marking it learned/completed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearningTopicPlannerDialog(
    term: GlossaryTerm,
    learningCategories: List<LearningCategory>,
    onToggleLearningCategory: (Long, Boolean) -> Unit,
    onCreateLearningCategory: (String, (Result<LearningCategory>) -> Unit) -> Unit,
    onSetLearningStatus: (LearningProgressStatus) -> Unit,
    onSaveStudyGoal: (String) -> Unit,
    onRecordPracticeSession: () -> Unit,
    onSchedulePracticeTask: (List<LearningCategory>) -> Unit,
    onDismiss: () -> Unit
) {
    var goalText by remember(term.id, term.studyGoal) { mutableStateOf(term.studyGoal) }
    var newCategoryInput by remember(term.id) { mutableStateOf("") }
    var categoryError by remember(term.id) { mutableStateOf<String?>(null) }
    val assignedIds = remember(term.learningCategories) { term.learningCategories.map { it.id }.toSet() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("glossary_learning_planner_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    Text(
                        text = "Plan & Practice Topic",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = term.term,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = "Learning Categories",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    learningCategories.forEach { cat ->
                        val assigned = cat.id in assignedIds
                        FilterChip(
                            selected = assigned,
                            onClick = { onToggleLearningCategory(cat.id, !assigned) },
                            label = { Text(cat.name, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = newCategoryInput,
                    onValueChange = {
                        newCategoryInput = it
                        categoryError = null
                    },
                    placeholder = { Text("New category name...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    onClick = {
                        if (BuiltInLearningCategories.normalizeKey(newCategoryInput).isBlank()) {
                            categoryError = "Enter category name"
                        } else {
                            onCreateLearningCategory(newCategoryInput) { res ->
                                res.onSuccess {
                                    newCategoryInput = ""
                                    categoryError = null
                                }.onFailure { err ->
                                    categoryError = err.message
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Add Category", fontSize = 12.sp)
                }
                categoryError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }

                HorizontalDivider()

                Text(
                    text = "Learning Progress",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LearningProgressStatus.entries.forEach { status ->
                        FilterChip(
                            selected = term.learningStatus == status,
                            onClick = { onSetLearningStatus(status) },
                            label = { Text(status.label, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    placeholder = { Text("Focus goal (e.g. Solve 5 practice problems)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("glossary_study_goal_input")
                )
                OutlinedButton(
                    onClick = { onSaveStudyGoal(goalText) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Focus Goal")
                }

                HorizontalDivider()

                Text(
                    text = "Practice Sessions Logged: ${term.practiceCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FilledTonalButton(
                    onClick = onRecordPracticeSession,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("glossary_log_practice_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Log Practice Session (+1)")
                }

                Button(
                    onClick = {
                        onSchedulePracticeTask(term.learningCategories)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("glossary_schedule_practice_task_btn")
                ) {
                    Text("Create Practice Task in Planner")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

/**
 * Detailed modal sheet/dialog for a single glossary definition.
 */
@Composable
fun GlossaryTermDetailDialog(
    term: GlossaryTerm,
    onDismiss: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSavePersonalNote: (String) -> Unit,
    onSelectRelatedTerm: (String) -> Unit,
    onTogglePurchased: () -> Unit = {},
    onOpenLearningPlanner: () -> Unit = {}
) {
    var isEditingNote by remember { mutableStateOf(false) }
    var noteText by remember(term.id, term.personalNote) { mutableStateOf(term.personalNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = term.term,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textDecoration = null
                    )
                    if (!term.phonetic.isNullOrBlank()) {
                        Text(
                            text = term.phonetic,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        imageVector = if (term.isBookmarked) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Bookmark",
                        tint = if (term.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "📁 ${term.category}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (term.isPurchased) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Purchased • ${term.learningStatus.label}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Purchase & Learning Planner Actions inside Detail Dialog
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onTogglePurchased,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (term.isPurchased) "Purchased" else "Mark Purchased",
                            fontSize = 12.sp
                        )
                    }
                    if (term.isPurchased) {
                        FilledTonalButton(
                            onClick = onOpenLearningPlanner,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Learning Planner", fontSize = 12.sp)
                        }
                    }
                }

                // Definition
                Column {
                    Text(
                        text = "Definition",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = term.definition,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 20.sp
                    )
                }

                // Detailed Explanation
                if (term.detailedExplanation.isNotBlank()) {
                    Column {
                        Text(
                            text = "Deep Dive & Mechanism",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = term.detailedExplanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }

                // Practical Examples
                if (term.examples.isNotEmpty()) {
                    Column {
                        Text(
                            text = "Practical Examples",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        term.examples.forEach { eg ->
                            Row(
                                modifier = Modifier.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text("• ", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text(
                                    text = eg,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                // Profile-isolated Personal Note
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Personal Reflection (Profile Isolated)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (isEditingNote) {
                            TextButton(
                                onClick = {
                                    onSavePersonalNote(noteText)
                                    isEditingNote = false
                                },
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Save", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            TextButton(
                                onClick = { isEditingNote = true },
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text(if (noteText.isBlank()) "+ Add Note" else "Edit", fontSize = 11.sp)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    if (isEditingNote) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            placeholder = { Text("Record personal insights or study notes...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(90.dp),
                            shape = RoundedCornerShape(8.dp)
                        )
                    } else if (noteText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = noteText,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "No personal reflections for this profile yet. Tap '+ Add Note' to create one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                // Related Terms
                if (term.relatedTerms.isNotEmpty()) {
                    Column {
                        Text(
                            text = "Related Mental Models",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            term.relatedTerms.forEach { rel ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.clickable { onSelectRelatedTerm(rel) }
                                ) {
                                    Text(
                                        text = rel,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

/**
 * BottomSheet content for managing knowledge pack modules.
 */
@Composable
fun GlossaryPackManagerContent(
    featureModules: List<FeatureModule>,
    onInstallModule: (ModuleManifest, GlossaryPackJson) -> Unit,
    onUninstallModule: (String) -> Unit,
    onOpenImportDialog: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "📦 Glossary Packs & Modules",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Verified offline declarative packs (#2, #10)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) {
                Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
            }
        }

        OutlinedButton(
            onClick = onOpenImportDialog,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(imageVector = Icons.Default.LibraryBooks, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Import Custom JSON Pack (with SHA-256 Check)")
        }

        Text(
            text = "Curated Feature Modules (${featureModules.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        val catalogMap = remember {
            FeatureModuleManager.CURATED_CATALOG.associate { it.first.id to it.second }
        }

        featureModules.forEach { module ->
            val packJson = catalogMap[module.id] ?: return@forEach
            FeatureModuleCard(
                module = module,
                onInstall = { onInstallModule(module.manifest, packJson) },
                onUninstall = { onUninstallModule(module.id) },
                onUpdate = { onInstallModule(module.manifest, packJson) }
            )
        }
    }
}

/**
 * Dialog to import custom offline JSON pack with optional SHA-256 verification.
 */
@Composable
fun ImportGlossaryJsonDialog(
    onDismiss: () -> Unit,
    onImport: (String, String) -> Unit
) {
    var rawJson by remember { mutableStateOf("") }
    var sha256Input by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Glossary Pack JSON") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Paste pure JSON pack content. Data is verified and stored in local Room database. Zero executable code is loaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = rawJson,
                    onValueChange = {
                        rawJson = it
                        errorMessage = null
                    },
                    label = { Text("Pack JSON Content") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    shape = RoundedCornerShape(10.dp)
                )

                OutlinedTextField(
                    value = sha256Input,
                    onValueChange = { sha256Input = it },
                    label = { Text("Expected SHA-256 (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    try {
                        GlossaryModuleManager.parsePackJson(rawJson)
                        if (sha256Input.isNotBlank()) {
                            val computed = GlossaryModuleManager.computeSha256(rawJson)
                            if (!computed.equals(sha256Input.trim(), ignoreCase = true)) {
                                errorMessage = "SHA-256 verification mismatch!"
                                return@Button
                            }
                        }
                        onImport(rawJson, sha256Input)
                    } catch (e: Exception) {
                        errorMessage = e.message ?: "Invalid JSON"
                    }
                },
                enabled = rawJson.isNotBlank()
            ) {
                Text("Verify & Install")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
