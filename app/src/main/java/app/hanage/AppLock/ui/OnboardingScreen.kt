package app.hanage.AppLock.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.hanage.AppLock.ui.miuix.MiuixCard
import app.hanage.AppLock.ui.miuix.MiuixPrimaryButton
import app.hanage.AppLock.ui.miuix.MiuixProgressBar
import app.hanage.AppLock.ui.miuix.MiuixSecondaryButton
import app.hanage.AppLock.ui.miuix.MiuixTheme
import app.hanage.AppLock.ui.miuix.miuixGroupedItemShape
import app.hanage.AppLock.util.PermissionHelper
import app.hanage.AppLock.util.PermissionItemInfo
import app.hanage.AppLock.util.PermissionStatus

@Composable
fun OnboardingScreen(
    permissions: PermissionStatus,
    onRefreshPermissions: () -> Unit,
    onFinish: () -> Unit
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

    val openSetting: (PermissionItemInfo) -> Unit = { item ->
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

    val progress = if (permissions.totalCount > 0) {
        permissions.grantedCount.toFloat() / permissions.totalCount.toFloat()
    } else {
        1f
    }

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceElevated)
            ) {
                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val nextMissing = permissions.firstMissing
                    if (nextMissing != null) {
                        Text(
                            text = "次: ${nextMissing.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        MiuixPrimaryButton(
                            text = "次の権限を設定する (残り${permissions.remainingCount}件)",
                            onClick = { openSetting(nextMissing) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        MiuixSecondaryButton(
                            text = "あとで設定してはじめる",
                            onClick = onFinish,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        MiuixPrimaryButton(
                            text = "すべての準備が整いました・はじめる",
                            onClick = onFinish,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.primaryContainer,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Text(
                        text = "AppLock の初期設定",
                        color = colors.onBackground,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "選択したアプリを確実に制限するため、以下の権限を順番に許可してください。設定画面から戻ると自動で状態が更新されます。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceSecondary
                    )

                    MiuixCard(
                        containerColor = if (permissions.allGranted) {
                            colors.primaryContainer
                        } else {
                            colors.surface
                        },
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (permissions.allGranted) "セットアップ完了" else "権限の許可状況",
                                color = colors.onSurface,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${permissions.grantedCount} / ${permissions.totalCount}",
                                color = colors.primary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        MiuixProgressBar(progress = progress)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            itemsIndexed(permissionItems, key = { _, item -> item.type.name }) { index, item ->
                val shape = miuixGroupedItemShape(index, permissionItems.size)
                Surface(
                    shape = shape,
                    color = colors.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .clickable { openSetting(item) }
                ) {
                    Column {
                        PermissionStepRowContent(
                            stepNumber = index + 1,
                            item = item
                        )
                        if (index < permissionItems.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.divider,
                                modifier = Modifier.padding(start = 58.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
                val isXiaomi = remember { PermissionHelper.isXiaomi() }
                MiuixCard(contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Outlined.Autorenew,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "自動起動の許可（タスクキル対策・任意）",
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "タスクキル後の自動再起動が端末の省電力制御で止められる場合は、メーカー独自の「自動起動」を許可してください（OS標準で自動判定できないため、スキップ可能です）。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MiuixSecondaryButton(
                        text = "自動起動の設定を開く",
                        onClick = { PermissionHelper.openAutoStartSettings(context) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isXiaomi) {
                        Spacer(modifier = Modifier.height(8.dp))
                        MiuixSecondaryButton(
                            text = "Xiaomi の追加権限を開く",
                            onClick = { PermissionHelper.openXiaomiPermissionSettings(context) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                MiuixCard(contentPadding = PaddingValues(14.dp)) {
                    InfoFooterRow()
                }
            }
        }
    }
}

@Composable
private fun PermissionStepRowContent(
    stepNumber: Int,
    item: PermissionItemInfo
) {
    val colors = MiuixTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (item.granted) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = "許可済",
                tint = colors.success,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(28.dp)
            )
        } else {
            Surface(
                shape = CircleShape,
                color = colors.primaryContainer,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = stepNumber.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onPrimaryContainer
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.title,
                    color = colors.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (item.granted) "許可済" else "設定へ",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (item.granted) colors.success else colors.primary
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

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
    }
}

@Composable
private fun InfoFooterRow() {
    val colors = MiuixTheme.colors
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = colors.onSurfaceSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "インストール済みアプリ一覧の取得権限（QUERY_ALL_PACKAGES）はマニフェストで宣言済みのため、追加の許可操作は不要です。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceSecondary
        )
    }
}
