package shree.office.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import shree.office.data.local.OfficeRecordEntity
import shree.office.data.local.OfficeTaskEntity
import shree.office.data.local.RecordCategory
import shree.office.data.local.RecordStatus
import shree.office.data.local.TaskPriority
import shree.office.model.FileEntry
import shree.office.model.OfficeFileType
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.rememberAdaptiveAccent
import shree.office.viewmodel.DashboardTaskFilter
import shree.office.viewmodel.DashboardUiState
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatInr(amount: Double): String {
    val nf = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    nf.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    return nf.format(amount)
}

private fun formatShortDate(millis: Long): String =
    SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(millis))

// Modern Material 3 Dashboard screen powered by Room local database persistence:
// - ModalNavigationDrawer with quick suite navigation & create actions
// - Statistics overview KPI cards + animated Task Progress + Workspace file counts
// - Reactive Office Records & Office Tasks lists with add/filter/status/complete/delete controls
@Composable
fun DashboardScreen(
    dashboardState: DashboardUiState,
    recentFiles: List<FileEntry>,
    openWindowCount: Int,
    onNavigateHome: () -> Unit,
    onNavigateTools: () -> Unit,
    onQuickCreate: (OfficeFileType) -> Unit,
    onImportFile: () -> Unit,
    onSetTaskFilter: (DashboardTaskFilter) -> Unit,
    onSetCategoryFilter: (RecordCategory?) -> Unit,
    onAddRecord: (String, RecordCategory, RecordStatus, Double, String) -> Unit,
    onCycleRecordStatus: (OfficeRecordEntity) -> Unit,
    onDeleteRecord: (Long) -> Unit,
    onAddTask: (String, String, TaskPriority, Int?) -> Unit,
    onToggleTask: (OfficeTaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    var showAddRecordDialog by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    val filteredRecords = remember(dashboardState.records, dashboardState.selectedCategory) {
        val cat = dashboardState.selectedCategory
        if (cat == null) dashboardState.records
        else dashboardState.records.filter { RecordCategory.fromName(it.category) == cat }
    }
    val filteredTasks = remember(dashboardState.tasks, dashboardState.taskFilter) {
        when (dashboardState.taskFilter) {
            DashboardTaskFilter.ALL -> dashboardState.tasks
            DashboardTaskFilter.PENDING -> dashboardState.tasks.filter { !it.isCompleted }
            DashboardTaskFilter.DONE -> dashboardState.tasks.filter { it.isCompleted }
        }
    }

    val fileCounts = remember(recentFiles) {
        mapOf(
            OfficeFileType.DOC to recentFiles.count { it.type == OfficeFileType.DOC },
            OfficeFileType.SHEET to recentFiles.count { it.type == OfficeFileType.SHEET },
            OfficeFileType.SLIDE to recentFiles.count { it.type == OfficeFileType.SLIDE },
            OfficeFileType.PDF to recentFiles.count { it.type == OfficeFileType.PDF }
        )
    }
    val animatedProgress by animateFloatAsState(
        targetValue = dashboardState.completionRatio,
        label = "dashboard_task_progress"
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = colors.surface,
                modifier = Modifier.widthIn(max = 310.dp).testTag("dashboard_nav_drawer")
            ) {
                // Branded gradient drawer header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.primary,
                                    colors.tertiary.copy(alpha = 0.85f)
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Shree Office",
                            color = colors.onPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${dashboardState.recordCount} records • ${dashboardState.pendingTasks} pending • ${recentFiles.size} files",
                            color = colors.onPrimary.copy(alpha = 0.88f),
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                NavigationDrawerItem(
                    label = { Text("Dashboard Overview") },
                    selected = true,
                    onClick = { scope.launch { drawerState.close() } },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding).testTag("drawer_dashboard")
                )
                NavigationDrawerItem(
                    label = { Text("Workspace Files") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onNavigateHome()
                    },
                    icon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                    badge = { Text("${recentFiles.size}", fontSize = 11.sp) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding).testTag("drawer_files")
                )
                NavigationDrawerItem(
                    label = { Text("Tools & Settings") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onNavigateTools()
                    },
                    icon = { Icon(Icons.Default.Build, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding).testTag("drawer_tools")
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))
                Text(
                    text = "Quick Create",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )

                NavigationDrawerItem(
                    label = { Text("New Word Document") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onQuickCreate(OfficeFileType.DOC)
                    },
                    icon = { Icon(Icons.Default.Description, contentDescription = null, tint = OfficeTokens.DocBlue) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("New Excel Sheet") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onQuickCreate(OfficeFileType.SHEET)
                    },
                    icon = { Icon(Icons.Default.TableChart, contentDescription = null, tint = OfficeTokens.SheetGreen) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("New Presentation") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onQuickCreate(OfficeFileType.SLIDE)
                    },
                    icon = { Icon(Icons.Default.Slideshow, contentDescription = null, tint = OfficeTokens.SlideOrange) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Import Office / PDF") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onImportFile()
                    },
                    icon = { Icon(Icons.Default.UploadFile, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))
                Text(
                    text = "Local Records",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Add Office Record") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        showAddRecordDialog = true
                    },
                    icon = { Icon(Icons.Default.NoteAdd, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Add Office Task") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        showAddTaskDialog = true
                    },
                    icon = { Icon(Icons.Default.AddTask, contentDescription = null) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .crystalBackground()
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val hPad = (maxWidth * 0.04f).coerceIn(12.dp, 24.dp)

            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                // Top Header Bar with Navigation Drawer toggle and quick Record/Task creators
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { scope.launch { drawerState.open() } },
                        modifier = Modifier.testTag("dashboard_menu_btn")
                    ) {
                        Icon(Icons.Default.Menu, contentDescription = "Open Navigation Drawer", tint = colors.onBackground)
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = "Dashboard",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                        Text(
                            text = "Offline Room Database • $openWindowCount open tab${if (openWindowCount == 1) "" else "s"}",
                            fontSize = 11.5.sp,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { showAddRecordDialog = true },
                        modifier = Modifier.testTag("dashboard_add_record_btn")
                    ) {
                        Icon(Icons.Default.NoteAdd, contentDescription = "Add Office Record", tint = colors.onBackground)
                    }
                    IconButton(
                        onClick = { showAddTaskDialog = true },
                        modifier = Modifier.testTag("dashboard_add_task_btn")
                    ) {
                        Icon(Icons.Default.AddTask, contentDescription = "Add Office Task", tint = colors.primary)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = hPad, end = hPad, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 2x2 Statistics Overview KPI Cards
                    item(key = "stats_grid") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatKpiCard(
                                    label = "Records",
                                    value = "${dashboardState.recordCount}",
                                    icon = Icons.Default.Assignment,
                                    accent = OfficeTokens.DocBlue,
                                    modifier = Modifier.weight(1f)
                                )
                                StatKpiCard(
                                    label = "Pending Tasks",
                                    value = "${dashboardState.pendingTasks}",
                                    icon = Icons.Default.PendingActions,
                                    accent = OfficeTokens.SlideOrange,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatKpiCard(
                                    label = "Completed",
                                    value = "${dashboardState.completedTasks}",
                                    icon = Icons.Default.CheckCircle,
                                    accent = OfficeTokens.SheetGreen,
                                    modifier = Modifier.weight(1f)
                                )
                                StatKpiCard(
                                    label = "Total Value",
                                    value = formatInr(dashboardState.totalAmount),
                                    icon = Icons.Default.TrendingUp,
                                    accent = colors.primary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Animated Task Completion & Workspace File Breakdown Card
                    item(key = "progress_and_files") {
                        ElevatedCard(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.elevatedCardColors(containerColor = crystal.cardBg),
                            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Task Completion",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = "${(dashboardState.completionRatio * 100).toInt()}%",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape),
                                    color = rememberAdaptiveAccent(OfficeTokens.SheetGreen),
                                    trackColor = colors.surfaceVariant
                                )
                                HorizontalDivider(color = colors.outline.copy(alpha = 0.25f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SuiteCountPill("Word", fileCounts[OfficeFileType.DOC] ?: 0, Icons.Default.Description, OfficeTokens.DocBlue)
                                    SuiteCountPill("Excel", fileCounts[OfficeFileType.SHEET] ?: 0, Icons.Default.TableChart, OfficeTokens.SheetGreen)
                                    SuiteCountPill("Slides", fileCounts[OfficeFileType.SLIDE] ?: 0, Icons.Default.Slideshow, OfficeTokens.SlideOrange)
                                    SuiteCountPill("PDF", fileCounts[OfficeFileType.PDF] ?: 0, Icons.Default.PictureAsPdf, OfficeTokens.DangerRed)
                                }
                            }
                        }
                    }

                    // Office Records Section Header + Category Filters
                    item(key = "records_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Office Records",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onBackground
                                )
                                TextButton(onClick = { showAddRecordDialog = true }) {
                                    Text("+ New Record")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = dashboardState.selectedCategory == null,
                                    onClick = { onSetCategoryFilter(null) },
                                    label = { Text("All", fontSize = 12.sp) }
                                )
                                RecordCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = dashboardState.selectedCategory == cat,
                                        onClick = {
                                            onSetCategoryFilter(if (dashboardState.selectedCategory == cat) null else cat)
                                        },
                                        label = { Text(cat.label, fontSize = 12.sp) }
                                    )
                                }
                            }
                        }
                    }

                    if (filteredRecords.isEmpty()) {
                        item(key = "records_empty") {
                            EmptySectionCard(
                                icon = Icons.Default.Assignment,
                                message = "No office records yet in this view.",
                                actionLabel = "Add Record",
                                onAction = { showAddRecordDialog = true }
                            )
                        }
                    } else {
                        items(filteredRecords, key = { "rec_${it.id}" }) { record ->
                            OfficeRecordCard(
                                record = record,
                                onCycleStatus = { onCycleRecordStatus(record) },
                                onDelete = { onDeleteRecord(record.id) }
                            )
                        }
                    }

                    // Office Tasks Section Header + Filters
                    item(key = "tasks_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Office Tasks",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onBackground
                                )
                                TextButton(onClick = { showAddTaskDialog = true }) {
                                    Text("+ New Task")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DashboardTaskFilter.entries.forEach { f ->
                                    FilterChip(
                                        selected = dashboardState.taskFilter == f,
                                        onClick = { onSetTaskFilter(f) },
                                        label = { Text(f.label, fontSize = 12.sp) },
                                        modifier = Modifier.testTag("task_filter_${f.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    if (filteredTasks.isEmpty()) {
                        item(key = "tasks_empty") {
                            EmptySectionCard(
                                icon = Icons.Default.AddTask,
                                message = "All clear — no tasks match this filter.",
                                actionLabel = "Add Task",
                                onAction = { showAddTaskDialog = true }
                            )
                        }
                    } else {
                        items(filteredTasks, key = { "task_${it.id}" }) { task ->
                            OfficeTaskCard(
                                task = task,
                                onToggleComplete = { onToggleTask(task) },
                                onDelete = { onDeleteTask(task.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddRecordDialog) {
        AddOfficeRecordDialog(
            onDismiss = { showAddRecordDialog = false },
            onSave = { title, cat, status, amount, notes ->
                onAddRecord(title, cat, status, amount, notes)
                showAddRecordDialog = false
            }
        )
    }

    if (showAddTaskDialog) {
        AddOfficeTaskDialog(
            onDismiss = { showAddTaskDialog = false },
            onSave = { title, desc, priority, dueDays ->
                onAddTask(title, desc, priority, dueDays)
                showAddTaskDialog = false
            }
        )
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val resolvedAccent = rememberAdaptiveAccent(accent)

    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = crystal.cardBg),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(resolvedAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = resolvedAccent, modifier = Modifier.size(19.dp))
            }
            Text(
                text = value,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                fontSize = 11.5.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SuiteCountPill(
    label: String,
    count: Int,
    icon: ImageVector,
    accent: Color
) {
    val resolvedAccent = rememberAdaptiveAccent(accent)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, contentDescription = label, tint = resolvedAccent, modifier = Modifier.size(18.dp))
        Text("$count", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun OfficeRecordCard(
    record: OfficeRecordEntity,
    onCycleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val category = RecordCategory.fromName(record.category)
    val status = RecordStatus.fromName(record.status)
    val statusColor = rememberAdaptiveAccent(
        when (status) {
            RecordStatus.ACTIVE -> OfficeTokens.DocBlue
            RecordStatus.PENDING -> OfficeTokens.SlideOrange
            RecordStatus.COMPLETED -> OfficeTokens.SheetGreen
            RecordStatus.ARCHIVED -> colors.onSurfaceVariant
        }
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = crystal.cardBg),
        border = BorderStroke(0.6.dp, colors.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth().testTag("record_card_${record.id}")
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${category.label} • ${formatShortDate(record.updatedAt)}",
                        fontSize = 11.5.sp,
                        color = colors.onSurfaceVariant
                    )
                }
                if (record.amount > 0.0) {
                    Text(
                        text = formatInr(record.amount),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("record_delete_${record.id}")
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete Record",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            if (record.notes.isNotBlank()) {
                Text(
                    text = record.notes,
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 10.dp, bottom = 6.dp)
                )
            }
            Surface(
                color = statusColor.copy(alpha = 0.14f),
                shape = CircleShape,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onCycleStatus)
                    .testTag("record_status_${record.id}")
            ) {
                Text(
                    text = status.label,
                    color = statusColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun OfficeTaskCard(
    task: OfficeTaskEntity,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val priority = TaskPriority.fromName(task.priority)
    val priorityColor = rememberAdaptiveAccent(
        when (priority) {
            TaskPriority.HIGH -> OfficeTokens.DangerRed
            TaskPriority.MEDIUM -> OfficeTokens.SlideOrange
            TaskPriority.LOW -> OfficeTokens.SheetGreen
        }
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = crystal.cardBg),
        border = BorderStroke(0.6.dp, colors.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth().testTag("task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.isCompleted,
                onCheckedChange = { onToggleComplete() },
                modifier = Modifier.testTag("task_check_${task.id}")
            )
            Column(modifier = Modifier.weight(1f).padding(vertical = 4.dp)) {
                Text(
                    text = task.title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (task.isCompleted) colors.onSurfaceVariant else colors.onSurface,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        fontSize = 11.5.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = priorityColor.copy(alpha = 0.14f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = priority.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = priorityColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    task.dueDateMillis?.let { due ->
                        Text(
                            text = "Due ${formatShortDate(due)}",
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("task_delete_${task.id}")
            ) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Delete Task",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptySectionCard(
    icon: ImageVector,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(28.dp))
            Text(message, fontSize = 13.sp, color = colors.onSurfaceVariant)
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
