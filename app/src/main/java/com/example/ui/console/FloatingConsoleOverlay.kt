package com.example.ui.console

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ConsoleLogEntity
import com.example.data.model.LaunchMode
import com.example.data.model.LogLevel
import com.example.data.model.SessionState
import com.example.ui.FridaBoxUiState
import com.example.ui.components.AppIconAvatar
import com.example.ui.components.StatusPulseDot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun FloatingConsoleOverlay(
  uiState: FridaBoxUiState,
  onToggleOpen: (Boolean) -> Unit,
  onClearLogs: () -> Unit,
  onExportLogs: () -> Unit,
  onDiagnosticPing: () -> Unit,
  onCopyText: (String, String) -> Unit,
  onOpenApp: (String) -> Unit,
  onRestartSession: (String) -> Unit,
  onStopSession: (String) -> Unit,
  onOpenConnectSheet: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  val density = LocalDensity.current

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val maxWidthPx = with(density) { maxWidth.toPx() }
    val maxHeightPx = with(density) { maxHeight.toPx() }
    val pillWidthPx = with(density) { 154.dp.toPx() }
    val pillHeightPx = with(density) { 52.dp.toPx() }
    val bottomSafePx = with(density) { 104.dp.toPx() }
    val topSafePx = with(density) { 72.dp.toPx() }

    var offsetX by remember(maxWidthPx) {
      mutableFloatStateOf((maxWidthPx - pillWidthPx - 24f).coerceAtLeast(16f))
    }
    var offsetY by remember(maxHeightPx) {
      mutableFloatStateOf((maxHeightPx - pillHeightPx - bottomSafePx).coerceAtLeast(topSafePx))
    }

    // Draggable Floating Dev Pill (collapsed state)
    AnimatedVisibility(
      visible = !uiState.isConsoleOpen,
      enter = fadeIn(),
      exit = fadeOut()
    ) {
      val primarySession = uiState.primaryActiveSession
      val pillState = primarySession?.state ?: SessionState.STOPPED

      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(26.dp),
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(
          1.2.dp,
          when (pillState) {
            SessionState.RUNNING -> semantic.running.copy(alpha = 0.7f)
            SessionState.PAUSED_WAITING_ATTACH -> semantic.paused.copy(alpha = 0.85f)
            SessionState.STOPPED -> semantic.cardBorder
          }
        ),
        modifier = Modifier
          .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
          .pointerInput(maxWidthPx, maxHeightPx) {
            detectDragGestures(
              onDragEnd = {
                val center = offsetX + pillWidthPx / 2f
                offsetX = if (center < maxWidthPx / 2f) {
                  16f
                } else {
                  (maxWidthPx - pillWidthPx - 16f).coerceAtLeast(16f)
                }
              },
              onDrag = { change, dragAmount ->
                change.consume()
                offsetX = (offsetX + dragAmount.x).coerceIn(12f, (maxWidthPx - pillWidthPx - 12f).coerceAtLeast(12f))
                offsetY = (offsetY + dragAmount.y).coerceIn(topSafePx, (maxHeightPx - pillHeightPx - bottomSafePx).coerceAtLeast(topSafePx))
              }
            )
          }
          .minimumInteractiveComponentSize()
          .clickable { onToggleOpen(true) }
          .testTag("floating_console_pill")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          StatusPulseDot(state = pillState)
          Icon(
            imageVector = Icons.Rounded.Terminal,
            contentDescription = "Mở bảng Nhật ký Console",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = when (pillState) {
              SessionState.PAUSED_WAITING_ATTACH -> "Chờ gắn"
              SessionState.RUNNING -> "Nhật ký"
              SessionState.STOPPED -> "Console"
            },
            style = MaterialTheme.typography.labelLarge
          )
          if (uiState.unreadLogCount > 0) {
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 6.dp, vertical = 2.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = uiState.unreadLogCount.coerceAtMost(99).toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onPrimary
              )
            }
          }
        }
      }
    }

    // Half-Screen / Expandable Dev Console Drawer
    AnimatedVisibility(
      visible = uiState.isConsoleOpen,
      enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
      exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
      modifier = Modifier.align(Alignment.BottomCenter)
    ) {
      DevConsoleDrawer(
        uiState = uiState,
        onClose = { onToggleOpen(false) },
        onClearLogs = onClearLogs,
        onExportLogs = onExportLogs,
        onDiagnosticPing = onDiagnosticPing,
        onCopyText = onCopyText,
        onOpenApp = onOpenApp,
        onRestartSession = onRestartSession,
        onStopSession = onStopSession,
        onOpenConnectSheet = onOpenConnectSheet
      )
    }
  }
}

@Composable
private fun DevConsoleDrawer(
  uiState: FridaBoxUiState,
  onClose: () -> Unit,
  onClearLogs: () -> Unit,
  onExportLogs: () -> Unit,
  onDiagnosticPing: () -> Unit,
  onCopyText: (String, String) -> Unit,
  onOpenApp: (String) -> Unit,
  onRestartSession: (String) -> Unit,
  onStopSession: (String) -> Unit,
  onOpenConnectSheet: (String) -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  var isExpandedFull by remember { mutableStateOf(false) }
  var selectedLevel by remember { mutableStateOf<LogLevel?>(null) }
  var selectedPackage by remember { mutableStateOf<String?>(null) }
  var searchQuery by remember { mutableStateOf("") }
  var autoScrollPaused by remember { mutableStateOf(false) }
  val listState = rememberLazyListState()
  val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

  val logPackages = remember(uiState.consoleLogs) {
    uiState.consoleLogs.map { it.packageName }.filter { it.isNotBlank() && it != "workspace" }.distinct().take(6)
  }

  val filteredLogs = remember(uiState.consoleLogs, selectedLevel, selectedPackage, searchQuery) {
    uiState.consoleLogs.filter { entry ->
      val levelOk = selectedLevel == null || LogLevel.fromString(entry.level) == selectedLevel
      val pkgOk = selectedPackage == null || entry.packageName == selectedPackage
      val queryOk = searchQuery.isBlank() ||
        entry.message.contains(searchQuery, ignoreCase = true) ||
        entry.tag.contains(searchQuery, ignoreCase = true) ||
        entry.packageName.contains(searchQuery, ignoreCase = true)
      levelOk && pkgOk && queryOk
    }
  }

  LaunchedEffect(filteredLogs.size, autoScrollPaused) {
    if (!autoScrollPaused && filteredLogs.isNotEmpty()) {
      listState.animateScrollToItem(0)
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    border = BorderStroke(1.dp, semantic.cardBorder),
    shadowElevation = 16.dp,
    modifier = Modifier
      .fillMaxWidth()
      .fillMaxHeight(if (isExpandedFull) 0.88f else 0.56f)
      .navigationBarsPadding()
      .testTag("dev_console_drawer")
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Subtle top sheet handle pill
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 8.dp, bottom = 2.dp),
        contentAlignment = Alignment.Center
      ) {
        Box(
          modifier = Modifier
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f))
        )
      }

      // Row 1: Clean single-line Title Bar + Expand / Close only (zero vertical text squashing!)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          imageVector = Icons.Rounded.Terminal,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "Nhật ký phiên (${filteredLogs.size})",
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        IconButton(
          onClick = { isExpandedFull = !isExpandedFull },
          modifier = Modifier.testTag("console_resize_button")
        ) {
          Icon(
            imageVector = if (isExpandedFull) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
            contentDescription = "Đổi kích thước bảng nhật ký",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier.testTag("console_close_button")
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "Thu gọn bảng nhật ký")
        }
      }

      // Row 2: Dedicated Scrollable Action Toolbar (crisp labels, zero crowding)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        AssistChip(
          onClick = onDiagnosticPing,
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.BugReport,
              contentDescription = null,
              tint = semantic.computer,
              modifier = Modifier.size(16.dp)
            )
          },
          label = { Text("Chẩn đoán", style = MaterialTheme.typography.labelSmall) },
          modifier = Modifier.testTag("console_ping_button")
        )
        AssistChip(
          onClick = {
            if (filteredLogs.isNotEmpty()) {
              val allText = filteredLogs.joinToString("\n") {
                "${timeFormatter.format(Date(it.timestamp))} [${it.level}] [${it.tag}] ${it.message}"
              }
              onCopyText("toàn bộ nhật ký", allText)
            }
          },
          leadingIcon = {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
          },
          label = { Text("Sao chép", style = MaterialTheme.typography.labelSmall) },
          modifier = Modifier.testTag("console_copy_all_button")
        )
        AssistChip(
          onClick = { autoScrollPaused = !autoScrollPaused },
          leadingIcon = {
            Icon(
              imageVector = if (autoScrollPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
              contentDescription = null,
              tint = if (autoScrollPaused) semantic.paused else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp)
            )
          },
          label = {
            Text(
              text = if (autoScrollPaused) "Tiếp tục" else "Tạm dừng",
              style = MaterialTheme.typography.labelSmall
            )
          },
          modifier = Modifier.testTag("console_pause_scroll_button")
        )
        AssistChip(
          onClick = onExportLogs,
          leadingIcon = {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          label = { Text("Xuất tệp", style = MaterialTheme.typography.labelSmall) },
          modifier = Modifier.testTag("console_export_button")
        )
        AssistChip(
          onClick = onClearLogs,
          leadingIcon = {
            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          label = { Text("Xóa log", style = MaterialTheme.typography.labelSmall) },
          modifier = Modifier.testTag("console_clear_button")
        )
      }

      // In-Overlay Active Session Quick Controls with real App Icon + Open App action
      val activeSession = uiState.primaryActiveSession
      if (activeSession != null) {
        val matchingGuest = uiState.guestApps.firstOrNull { it.packageName == activeSession.packageName }
        Surface(
          color = MaterialTheme.colorScheme.background,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, semantic.cardBorder)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            AppIconAvatar(
              packageName = activeSession.packageName,
              appName = activeSession.appName,
              apkPath = matchingGuest?.privateStoragePath,
              size = 28.dp,
              cornerRadius = 7.dp
            )
            Spacer(Modifier.width(8.dp))
            StatusPulseDot(state = activeSession.state)
            Spacer(Modifier.width(6.dp))
            Text(
              text = activeSession.appName,
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            IconButton(
              onClick = { onOpenApp(activeSession.packageName) },
              modifier = Modifier.testTag("console_open_app_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Mở ứng dụng ${activeSession.appName}",
                tint = semantic.running,
                modifier = Modifier.size(18.dp)
              )
            }
            if (activeSession.mode == LaunchMode.COMPUTER) {
              IconButton(onClick = { onOpenConnectSheet(activeSession.packageName) }) {
                Icon(
                  imageVector = Icons.Rounded.Computer,
                  contentDescription = "Xem lệnh kết nối ADB",
                  tint = semantic.computer,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
            IconButton(onClick = { onRestartSession(activeSession.packageName) }) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Khởi động lại phiên đang chạy",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
              )
            }
            IconButton(onClick = { onStopSession(activeSession.packageName) }) {
              Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = "Dừng phiên đang chạy",
                tint = semantic.error,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }
      }

      // Search & Edge-to-Edge Scrollable Level Filter Row
      Column(
        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = {
            Text(
              text = "Lọc log theo thẻ, tên gói hoặc từ khóa…",
              style = MaterialTheme.typography.bodySmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
          singleLine = true,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("console_search_input")
        )

        LazyRow(
          contentPadding = PaddingValues(horizontal = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          item {
            FilterChip(
              selected = selectedLevel == null && selectedPackage == null,
              onClick = {
                selectedLevel = null
                selectedPackage = null
              },
              label = { Text("TẤT CẢ", style = MaterialTheme.typography.labelSmall) }
            )
          }
          items(LogLevel.entries) { level ->
            FilterChip(
              selected = selectedLevel == level,
              onClick = { selectedLevel = if (selectedLevel == level) null else level },
              label = { Text(level.label, style = MaterialTheme.typography.labelSmall) }
            )
          }
          items(logPackages) { pkg ->
            FilterChip(
              selected = selectedPackage == pkg,
              onClick = { selectedPackage = if (selectedPackage == pkg) null else pkg },
              label = {
                Text(
                  text = pkg.substringAfterLast('.'),
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                )
              }
            )
          }
        }
      }

      HorizontalDivider(color = semantic.cardBorder)

      // Monospace Log Stream
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .background(semantic.codeBg)
      ) {
        if (filteredLogs.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Chưa có nhật ký phiên nào. Hãy khởi chạy ứng dụng hoặc nhấn nút Chẩn đoán để kiểm tra luồng log.",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFF64748B),
              modifier = Modifier.padding(24.dp)
            )
          }
        } else {
          LazyColumn(
            state = listState,
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize()
          ) {
            items(filteredLogs, key = { it.id }) { log ->
              ConsoleLogRow(
                log = log,
                formattedTime = timeFormatter.format(Date(log.timestamp)),
                onCopy = {
                  onCopyText("dòng nhật ký", "[${log.level}] [${log.tag}] ${log.message}")
                }
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ConsoleLogRow(
  log: ConsoleLogEntity,
  formattedTime: String,
  onCopy: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  val levelColor = when (LogLevel.fromString(log.level)) {
    LogLevel.INFO -> Color(0xFF94A3B8)
    LogLevel.HOOK -> semantic.computer
    LogLevel.WARN -> semantic.paused
    LogLevel.ERROR -> semantic.error
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(6.dp))
      .clickable(onClick = onCopy)
      .padding(horizontal = 6.dp, vertical = 4.dp),
    verticalAlignment = Alignment.Top
  ) {
    Text(
      text = formattedTime,
      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp),
      color = Color(0xFF64748B)
    )
    Spacer(Modifier.width(6.dp))
    Text(
      text = log.level.take(4),
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp
      ),
      color = levelColor,
      modifier = Modifier.width(34.dp)
    )
    Spacer(Modifier.width(4.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "[${log.tag}] ${log.message}",
        style = MaterialTheme.typography.bodySmall.copy(
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 11.5.sp,
          lineHeight = 16.sp
        ),
        color = Color(0xFFE2E8F0)
      )
    }
  }
}

@Composable
fun ComposedAgentPreviewDialog(
  composedCode: String,
  sha256: String,
  onCopy: () -> Unit,
  onDismiss: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Column {
        Text("Tệp Agent Tổng Hợp Nội Bộ", style = MaterialTheme.typography.titleLarge)
        Text(
          text = "SHA-256: ${sha256.take(24)}…",
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
          color = semantic.running
        )
      }
    },
    text = {
      Surface(
        color = semantic.codeBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier
          .fillMaxWidth()
          .height(280.dp)
      ) {
        Text(
          text = composedCode,
          style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            lineHeight = 16.sp
          ),
          color = Color(0xFFE2E8F0),
          modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(10.dp)
        )
      }
    },
    confirmButton = {
      TextButton(onClick = onCopy) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Sao chép Agent")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Đóng")
      }
    }
  )
}
