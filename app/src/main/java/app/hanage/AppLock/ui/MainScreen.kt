package app.hanage.AppLock.ui

import android.Manifest
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hanage.AppLock.data.BlockRule
import app.hanage.AppLock.ui.miuix.MiuixCard
import app.hanage.AppLock.ui.miuix.MiuixCheckbox
import app.hanage.AppLock.ui.miuix.MiuixChip
import app.hanage.AppLock.ui.miuix.MiuixFloatingPillButton
import app.hanage.AppLock.ui.miuix.MiuixNavItem
import app.hanage.AppLock.ui.miuix.MiuixNavigationBar
import app.hanage.AppLock.ui.miuix.MiuixSearchField
import app.hanage.AppLock.ui.miuix.MiuixSecondaryButton
import app.hanage.AppLock.ui.miuix.MiuixSectionHeader
import app.hanage.AppLock.ui.miuix.MiuixTheme
import app.hanage.AppLock.ui.miuix.MiuixTopAppBar
import app.hanage.AppLock.ui.miuix.miuixGroupedItemShape
import app.hanage.AppLock.util.PermissionHelper
import app.hanage.AppLock.util.PermissionItemInfo
import app.hanage.AppLock.util.PermissionStatus
import app.hanage.AppLock.util.TimeFormatter
import kotlinx.coroutines.delay

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val colors = MiuixTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    var showDurationDialog by remember { mutableStateOf(false) }

    val apps by viewModel.installedApps.collectAsState()
    val isLoading by viewModel.isLoadingApps.collectAsState()
    val selectedPackages by viewModel.selectedPackages.collectAsState()
    val rules by viewModel.rules.collectAsState()
    val permissions by viewModel.permissions.collectAsState()

    val ruleByPackage = remember(rules) { rules.associateBy { it.packageName } }
    val titles = listOf("アプリ選択", "ブロック中", "権限・設定")

    Scaffold(
        containerColor = colors.background,
        topBar = {
            MiuixTopAppBar(title = titles[selectedTab])
        },
        floatingActionButton = {
            if (selectedTab == 0 && selectedPackages.isNotEmpty()) {
                MiuixFloatingPillButton(
                    icon = Icons.Outlined.Lock,
                    text = "${selectedPackages.size}件をブロック",
                    onClick = { showDurationDialog = true }
                )
            }
        },
        bottomBar = {
            MiuixNavigationBar(
                items = listOf(
                    MiuixNavItem("アプリ", Icons.Outlined.Apps),
                    MiuixNavItem("ブロック中", Icons.Outlined.Lock),
                    MiuixNavItem(
                        "権限 (${permissions.grantedCount}/${permissions.totalCount})",
                        Icons.Outlined.Shield
                    )
                ),
                selectedIndex = selectedTab,
                onSelect = { index ->
                    when (index) {
                        1 -> viewModel.refreshRules()
                        2 -> viewModel.refreshPermissions()
                    }
                    selectedTab = index
                }
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> AppsTab(
                    apps = apps,
                    isLoading = isLoading,
                    selectedPackages = selectedPackages,
                    ruleByPackage = ruleByPackage,
                    onToggle = viewModel::toggleAppSelection
                )
                1 -> ActiveBlocksTab(
                    rules = rules,
                    onRemove = viewModel::removeRule,
                    onRefreshRules = viewModel::refreshRules
                )
                2 -> PermissionsTab(
                    permissions = permissions,
                    onRefreshPermissions = viewModel::refreshPermissions,
                    onOpenSetupGuide = viewModel::reopenOnboarding
                )
            }
        }
    }

    if (showDurationDialog) {
        BlockDurationDialog(
            selectedCount = selectedPackages.size,
            onDismiss = { showDurationDialog = false },
            onConfirm = { startMillis, endMillis, isStrict ->
                viewModel.applyBlockRules(startMillis, endMillis, isStrict)
                showDurationDialog = false
                selectedTab = 1
            }
        )
    }
}

@Composable
private fun AppsTab(
    apps: List<InstalledAppItem>,
    isLoading: Boolean,
    selectedPackages: Set<String>,
    ruleByPackage: Map<String, BlockRule>,
    onToggle: (String) -> Unit
) {
    val colors = MiuixTheme.colors
    var query by remember { mutableStateOf("") }
    var showSystemApps by remember { mutableStateOf(false) }

    val filtered = remember(apps, query, showSystemApps) {
        apps.filter { app ->
            (showSystemApps || !app.isSystemApp) &&
                (query.isBlank() ||
                    app.label.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MiuixSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "アプリ名・パッケージ名で検索",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${filtered.size}件のアプリ",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceSecondary
            )
            MiuixChip(
                label = "システムアプリも表示",
                selected = showSystemApps,
                onClick = { showSystemApps = !showSystemApps }
            )
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                itemsIndexed(filtered, key = { _, app -> app.packageName }) { index, app ->
                    val existingRule = ruleByPackage[app.packageName]
                    val isStrictBlocked = existingRule?.isStrict == true
                    val checked = !isStrictBlocked && app.packageName in selectedPackages
                    val shape = miuixGroupedItemShape(index, filtered.size)

                    Surface(
                        shape = shape,
                        color = if (checked) colors.primaryContainer else colors.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable { onToggle(app.packageName) }
                    ) {
                        Column {
                            AppRowContent(
                                app = app,
                                checked = checked,
                                existingRule = existingRule,
                                onToggle = { onToggle(app.packageName) }
                            )
                            if (index < filtered.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = colors.divider,
                                    modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRowContent(
    app: InstalledAppItem,
    checked: Boolean,
    existingRule: BlockRule?,
    onToggle: () -> Unit
) {
    val colors = MiuixTheme.colors
    val isStrictBlocked = existingRule?.isStrict == true

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconImage(drawable = app.icon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = app.label,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (existingRule != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isStrictBlocked) colors.errorContainer else colors.warningContainer
                    ) {
                        Text(
                            text = if (isStrictBlocked) "厳格制限中" else "制限中",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isStrictBlocked) colors.onErrorContainer else colors.onWarningContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (isStrictBlocked) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = "厳格制限中",
                tint = colors.error,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(20.dp)
            )
        } else {
            MiuixCheckbox(
                checked = checked,
                onCheckedChange = onToggle,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
    }
}

@Composable
private fun ActiveBlocksTab(
    rules: List<BlockRule>,
    onRemove: (String) -> Unit,
    onRefreshRules: () -> Unit
) {
    val context = LocalContext.current
    val colors = MiuixTheme.colors
    val bootCount = remember { BlockRule.readBootCount(context) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var elapsedNow by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            elapsedNow = SystemClock.elapsedRealtime()
            delay(1_000L)
        }
    }

    LaunchedEffect(now, elapsedNow, rules) {
        if (rules.any { it.isExpired(now, bootCount, elapsedNow) }) {
            onRefreshRules()
        }
    }

    if (rules.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = colors.onSurfaceSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "現在ブロック中のアプリはありません",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceSecondary
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(rules, key = { it.packageName }) { rule ->
                val isActive = rule.isActive(now, bootCount, elapsedNow)
                val containerColor = when {
                    isActive -> colors.errorContainer
                    rule.isStrict -> colors.warningContainer
                    else -> colors.surface
                }
                MiuixCard(
                    containerColor = containerColor,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    ActiveBlockRow(
                        rule = rule,
                        now = now,
                        bootCount = bootCount,
                        elapsedNow = elapsedNow,
                        isActive = isActive,
                        onRemove = onRemove
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveBlockRow(
    rule: BlockRule,
    now: Long,
    bootCount: Int,
    elapsedNow: Long,
    isActive: Boolean,
    onRemove: (String) -> Unit
) {
    val colors = MiuixTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = rule.appName,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (rule.isStrict) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.error.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "厳格",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.error
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${TimeFormatter.formatDateTime(rule.startTimeMillis)} 〜 ${TimeFormatter.formatDateTime(rule.endTimeMillis)}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isActive) {
                    "残り ${TimeFormatter.formatRemaining(rule.remainingMillis(now, bootCount, elapsedNow))}"
                } else {
                    "開始まで ${TimeFormatter.formatRemaining(rule.millisUntilStart(now, bootCount, elapsedNow))}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (isActive) colors.error else colors.primary
            )
            if (rule.isStrict) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "終了時刻まで解除・変更できません",
                    fontSize = 11.sp,
                    color = colors.onSurfaceSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (rule.isStrict) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.error.copy(alpha = 0.14f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "解除不可",
                        tint = colors.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "解除不可",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.error
                    )
                }
            }
        } else {
            IconButton(onClick = { onRemove(rule.packageName) }) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "解除",
                    tint = colors.onSurfaceSecondary
                )
            }
        }
    }
}

@Composable
private fun PermissionsTab(
    permissions: PermissionStatus,
    onRefreshPermissions: () -> Unit,
    onOpenSetupGuide: () -> Unit
) {
    val context = LocalContext.current
    val colors = MiuixTheme.colors
    val permissionItems = permissions.toItemList()

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (!granted) {
            PermissionHelper.openNotificationSettings(context)
        }
    }

    val openItem: (PermissionItemInfo) -> Unit = { item ->
        PermissionHelper.openPermissionSetting(
            context = context,
            type = item.type,
            onRequestNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            } else {
                null
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            MiuixSectionHeader("権限ステータス")
            MiuixCard(
                containerColor = if (permissions.allGranted) {
                    colors.successContainer
                } else {
                    colors.warningContainer
                },
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (permissions.allGranted) {
                            Icons.Outlined.CheckCircle
                        } else {
                            Icons.Outlined.WarningAmber
                        },
                        contentDescription = null,
                        tint = if (permissions.allGranted) {
                            colors.onSuccessContainer
                        } else {
                            colors.onWarningContainer
                        }
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (permissions.allGranted) {
                            "すべての権限が有効です"
                        } else {
                            "確実なブロック動作のため、下の権限を有効にしてください (${permissions.grantedCount}/${permissions.totalCount})"
                        },
                        color = if (permissions.allGranted) {
                            colors.onSuccessContainer
                        } else {
                            colors.onWarningContainer
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            MiuixSectionHeader("必要な権限")
        }

        itemsIndexed(permissionItems, key = { _, item -> item.type.name }) { index, item ->
            val shape = miuixGroupedItemShape(index, permissionItems.size)
            Surface(
                shape = shape,
                color = colors.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .clickable { openItem(item) }
            ) {
                Column {
                    PermissionCardContent(item = item)
                    if (index < permissionItems.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = colors.divider,
                            modifier = Modifier.padding(start = 52.dp, end = 16.dp)
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
            MiuixSectionHeader("タスクキル対策（推奨）")
            val isXiaomi = remember { PermissionHelper.isXiaomi() }
            val extraCount = if (isXiaomi) 2 else 1

            Surface(
                shape = miuixGroupedItemShape(0, extraCount),
                color = colors.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(miuixGroupedItemShape(0, extraCount))
                    .clickable { PermissionHelper.openAutoStartSettings(context) }
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Autorenew,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "自動起動・バックグラウンド許可",
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "タスクキル後の自動再起動を確実にするため、端末メーカー独自の設定画面で自動起動を許可してください。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "※OS標準で許可状態を取得できないため、手動で確認してください。",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "設定",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary
                        )
                    }
                    if (isXiaomi) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = colors.divider,
                            modifier = Modifier.padding(start = 52.dp, end = 16.dp)
                        )
                    }
                }
            }

            if (isXiaomi) {
                Surface(
                    shape = miuixGroupedItemShape(1, extraCount),
                    color = colors.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(miuixGroupedItemShape(1, extraCount))
                        .clickable { PermissionHelper.openXiaomiPermissionSettings(context) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Xiaomi の追加設定",
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "「その他の権限」から「バックグラウンドでポップアップを表示」等を許可すると動作が安定します。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "設定",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            MiuixSecondaryButton(
                text = "初期セットアップ画面を開く",
                onClick = onOpenSetupGuide,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PermissionCardContent(item: PermissionItemInfo) {
    val colors = MiuixTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (item.granted) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = if (item.granted) colors.success else colors.error,
            modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = colors.onSurface,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceSecondary
            )
            if (!item.note.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (item.granted) "許可済" else "設定",
            style = MaterialTheme.typography.labelLarge,
            color = if (item.granted) colors.success else colors.primary
        )
    }
}

@Composable
private fun AppIconImage(drawable: Drawable?) {
    val colors = MiuixTheme.colors
    val bitmap = remember(drawable) {
        drawable?.let {
            val width = it.intrinsicWidth.coerceAtLeast(1)
            val height = it.intrinsicHeight.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            it.setBounds(0, 0, canvas.width, canvas.height)
            it.draw(canvas)
            bmp.asImageBitmap()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.surfaceVariant,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Apps,
                    contentDescription = null,
                    tint = colors.onSurfaceSecondary
                )
            }
        }
    }
}
