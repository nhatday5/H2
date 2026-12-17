package com.example.ui.workspace

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.GuestAppEntity
import com.example.data.model.ActiveSessionInfo
import com.example.data.model.LaunchMode
import com.example.data.model.PreFlightFixType
import com.example.data.model.PreFlightIssue
import com.example.data.model.SessionState
import com.example.ui.FridaBoxUiState
import com.example.ui.WorkspaceFilter
import com.example.ui.components.LaunchModeSegmentedControl
import com.example.ui.components.StatusPulseDot
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors

@Composable
fun WorkspaceScreen(
  uiState: FridaBoxUiState,
  evaluatePreFlight: (GuestAppEntity) -> List<PreFlightIssue>,
  onSearchChange: (String) -> Unit,
  onFilterSelect: (WorkspaceFilter) -> Unit,
  onImportApkClick: () -> Unit,
  onCloneAppClick: () -> Unit,
  onModeChange: (GuestAppEntity, LaunchMode) -> Unit,
  onLaunchGuest: (GuestAppEntity) -> Unit,
  onStopGuest: (String) -> Unit,
  onStopAllSessions: () -> Unit,
  onRestartGuest: (String) -> Unit,
  onOpenDetails: (GuestAppEntity) -> Unit,
  onOpenConnectSheet: (String) -> Unit,
  onOpenConsole: () -> Unit,
  onPreFlightFix: (PreFlightFixType, GuestAppEntity) -> Unit,
  onJumpToGadgets: () -> Unit,
  onJumpToGuide: () -> Unit,
  onJumpToPlayHub: () -> Unit,
  onJumpToAiBridge: () -> Unit,
  onToggleTheme: () -> Unit,
  isChPlaySignedIn: Boolean = false,
  playGamerTag: String? = null,
  linkedGamePackages: Set<String> = emptySet(),
  mcpServerRunning: Boolean = false,
  mcpServerPort: Int = 1248,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Header + Telemetry Strip
      item(key = "header") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "GemN",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
              )
              Text(
                text = "Không gian phân tích động & kết nối CH Play",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = onJumpToGuide,
                modifier = Modifier.testTag("workspace_guide_button")
              ) {
                Icon(
                  imageVector = Icons.Outlined.HelpOutline,
                  contentDescription = "Mở hướng dẫn sử dụng",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("theme_toggle_button")
              ) {
                Icon(
                  imageVector = if (uiState.darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                  contentDescription = "Chuyển giao diện sáng/tối",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }

          // Runtime Telemetry Strip
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier
              .fillMaxWidth()
              .clickable(onClick = onJumpToGadgets)
              .testTag("telemetry_strip")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
              ) {
                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                  )
                }
                Column {
                  Text(
                    text = uiState.pinnedGadget?.let { "Gadget ${it.tagName}" } ?: "Chưa ghim Gadget",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  val bridgeLabel = buildList {
                    if (uiState.bridgesSupportedByGadget && uiState.bridgeConfig.javaBridgeEnabled) add("Java")
                    if (uiState.bridgesSupportedByGadget && uiState.bridgeConfig.il2cppBridgeEnabled) add("IL2CPP")
                  }.ifEmpty { listOf("Không bật cầu nối") }.joinToString(" + ")
                  Text(
                    text = "${uiState.deviceAbi} • $bridgeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }

              TelemetryBadge(
                text = if (uiState.runningSessionCount > 0) "${uiState.runningSessionCount} ĐANG CHẠY" else "CHỜ LỆNH",
                containerColor = if (uiState.runningSessionCount > 0) semantic.runningContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (uiState.runningSessionCount > 0) semantic.running else MaterialTheme.colorScheme.onSurfaceVariant,
                monospace = true
              )
            }
          }

          // AI Gemini + AntiGem No-Root Bridge Quick Strip
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
              1.dp,
              if (mcpServerRunning) semantic.computer.copy(alpha = 0.5f) else semantic.cardBorder
            ),
            modifier = Modifier
              .fillMaxWidth()
              .clickable(onClick = onJumpToAiBridge)
              .testTag("ai_antigem_status_strip")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
              ) {
                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(semantic.computerContainer),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = semantic.computer,
                    modifier = Modifier.size(18.dp)
                  )
                }
                Column {
                  Text(
                    text = "AI Gemini & AntiGem No-Root",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = if (mcpServerRunning) "MCP Server bật • 127.0.0.1:$mcpServerPort" else "Bấm để chat AI hoặc bật cầu nối AntiGem",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }

              TelemetryBadge(
                text = if (mcpServerRunning) "MCP ON" else "MỞ AI",
                containerColor = if (mcpServerRunning) semantic.runningContainer else semantic.computerContainer,
                contentColor = if (mcpServerRunning) semantic.running else semantic.computer,
                monospace = true
              )
            }
          }

          // Optional CH Play Status Strip
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
              1.dp,
              if (isChPlaySignedIn) semantic.running.copy(alpha = 0.4f) else semantic.cardBorder
            ),
            modifier = Modifier
              .fillMaxWidth()
              .clickable(onClick = onJumpToPlayHub)
              .testTag("chplay_status_strip")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
              ) {
                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isChPlaySignedIn) semantic.runningContainer else MaterialTheme.colorScheme.surfaceVariant),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = if (isChPlaySignedIn) semantic.running else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                  )
                }
                Column {
                  Text(
                    text = if (isChPlaySignedIn) {
                      "CH Play: ${playGamerTag?.ifBlank { "Đã kết nối" } ?: "Đã kết nối"}"
                    } else {
                      "CH Play: Chưa đăng nhập (Tùy chọn)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = if (isChPlaySignedIn) {
                      "${linkedGamePackages.size} game đang liên kết tự động khi chơi"
                    } else {
                      "Không bắt buộc — bấm để kết nối khi chơi game"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }

              TelemetryBadge(
                text = if (isChPlaySignedIn) "QUẢN LÝ" else "ĐĂNG NHẬP",
                containerColor = if (isChPlaySignedIn) semantic.runningContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (isChPlaySignedIn) semantic.running else MaterialTheme.colorScheme.onSurfaceVariant,
                monospace = true
              )
            }
          }

          // Active Batch Session Control Bar
          AnimatedVisibility(visible = uiState.runningSessionCount > 0) {
            Surface(
              color = semantic.runningContainer.copy(alpha = 0.72f),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, semantic.running.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.weight(1f)
                ) {
                  StatusPulseDot(state = uiState.primaryActiveSession?.state ?: SessionState.RUNNING)
                  Text(
                    text = "${uiState.runningSessionCount} phiên đang hoạt động",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  TextButton(onClick = onOpenConsole) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Console")
                  }
                  TextButton(
                    onClick = onStopAllSessions,
                    modifier = Modifier.testTag("stop_all_sessions_button")
                  ) {
                    Text("Dừng hết", color = semantic.error)
                  }
                }
              }
            }
          }
        }
      }

      if (uiState.guestApps.isNotEmpty()) {
        item(key = "search_and_filters") {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = uiState.searchQuery,
              onValueChange = onSearchChange,
              placeholder = {
                Text(
                  text = "Tìm ứng dụng hoặc tên gói (package ID)…",
                  style = MaterialTheme.typography.bodyMedium
                )
              },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Search,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
              },
              trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                  IconButton(onClick = { onSearchChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Xóa từ khóa tìm kiếm")
                  }
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = semantic.cardBorder
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("workspace_search_input")
            )

            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              items(WorkspaceFilter.entries) { filter ->
                val selected = uiState.activeFilter == filter
                FilterChip(
                  selected = selected,
                  onClick = { onFilterSelect(filter) },
                  label = { Text(text = filter.label, style = MaterialTheme.typography.labelMedium) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.primary
                  ),
                  modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              OutlinedButton(
                onClick = onCloneAppClick,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .testTag("quick_clone_button")
              ) {
                Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nhân bản app", style = MaterialTheme.typography.labelLarge)
              }
              OutlinedButton(
                onClick = onImportApkClick,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .testTag("quick_import_apk_button")
              ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nhập APK", style = MaterialTheme.typography.labelLarge)
              }
            }
          }
        }
      }

      if (uiState.guestApps.isEmpty()) {
        item(key = "empty_workspace") {
          EmptyWorkspaceHeroCard(
            onCloneAppClick = onCloneAppClick,
            onImportApkClick = onImportApkClick,
            onJumpToGuide = onJumpToGuide
          )
        }
      } else if (uiState.filteredGuests.isEmpty()) {
        item(key = "no_matches") {
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                text = "Không có ứng dụng nào khớp bộ lọc",
                style = MaterialTheme.typography.titleMedium
              )
              TextButton(onClick = {
                onSearchChange("")
                onFilterSelect(WorkspaceFilter.ALL)
              }) {
                Text("Đặt lại bộ lọc")
              }
            }
          }
        }
      } else {
        items(uiState.filteredGuests, key = { it.packageName }) { app ->
          val session = uiState.activeSessions[app.packageName]
          val preFlight = evaluatePreFlight(app)
          val attachedScriptNames = uiState.scripts
            .filter { it.id in app.scriptIdSet }
            .map { it.name }

          GuestAppCard(
            app = app,
            session = session,
            attachedScriptNames = attachedScriptNames,
            preFlightIssues = preFlight,
            bridgesSupported = uiState.bridgesSupportedByGadget,
            javaBridgeEnabled = uiState.bridgeConfig.javaBridgeEnabled,
            il2cppBridgeEnabled = uiState.bridgeConfig.il2cppBridgeEnabled,
            isLinkedToChPlay = app.packageName in linkedGamePackages,
            onModeSelect = { mode -> onModeChange(app, mode) },
            onLaunch = { onLaunchGuest(app) },
            onStop = { onStopGuest(app.packageName) },
            onRestart = { onRestartGuest(app.packageName) },
            onOpenDetails = { onOpenDetails(app) },
            onOpenConnectSheet = { onOpenConnectSheet(app.packageName) },
            onPreFlightFix = { fix -> onPreFlightFix(fix, app) }
          )
        }
      }
    }
  }
}

@Composable
private fun EmptyWorkspaceHeroCard(
  onCloneAppClick: () -> Unit,
  onImportApkClick: () -> Unit,
  onJumpToGuide: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, semantic.cardBorder),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(175.dp)
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_workspace_hero_1797539678443),
          contentDescription = "Hình minh họa không gian nghiên cứu bảo mật GemN",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(Color.Transparent, MaterialTheme.colorScheme.surface)
              )
            )
        )
        Column(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(16.dp)
        ) {
          TelemetryBadge(
            text = "KHÔNG ROOT • KHÔNG SỬA APK GỐC",
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
            contentColor = MaterialTheme.colorScheme.primary,
            monospace = true
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = "Thêm ứng dụng đích đầu tiên",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
      }

      Column(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "Nhân bản ứng dụng đã cài sẵn trên máy hoặc nhập tệp .APK nguyên bản qua Storage Access Framework kèm kiểm tra toàn vẹn SHA-256 và phân tích sâu DEX / thư viện .so.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
          onClick = onCloneAppClick,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("empty_clone_app_button")
        ) {
          Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Nhân bản ứng dụng đã cài", style = MaterialTheme.typography.labelLarge)
        }

        OutlinedButton(
          onClick = onImportApkClick,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("empty_import_apk_button")
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Nhập tệp APK gốc (SAF)", style = MaterialTheme.typography.labelLarge)
        }

        TextButton(
          onClick = onJumpToGuide,
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .testTag("empty_open_guide_button")
        ) {
          Icon(Icons.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Xem tóm tắt & hướng dẫn sử dụng nhanh")
        }
      }
    }
  }
}

@Composable
private fun GuestAppCard(
  app: GuestAppEntity,
  session: ActiveSessionInfo?,
  attachedScriptNames: List<String>,
  preFlightIssues: List<PreFlightIssue>,
  bridgesSupported: Boolean,
  javaBridgeEnabled: Boolean,
  il2cppBridgeEnabled: Boolean,
  isLinkedToChPlay: Boolean,
  onModeSelect: (LaunchMode) -> Unit,
  onLaunch: () -> Unit,
  onStop: () -> Unit,
  onRestart: () -> Unit,
  onOpenDetails: () -> Unit,
  onOpenConnectSheet: () -> Unit,
  onPreFlightFix: (PreFlightFixType) -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  val sessionState = session?.state ?: SessionState.STOPPED
  val isActive = sessionState != SessionState.STOPPED
  val borderColor = when (sessionState) {
    SessionState.RUNNING -> semantic.running.copy(alpha = 0.6f)
    SessionState.PAUSED_WAITING_ATTACH -> semantic.paused.copy(alpha = 0.75f)
    SessionState.STOPPED -> semantic.cardBorder
  }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("guest_card_${app.packageName}")
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
              Brush.linearGradient(
                listOf(
                  MaterialTheme.colorScheme.primaryContainer,
                  semantic.computerContainer
                )
              )
            ),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = app.appName.take(2).uppercase(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer
          )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            StatusPulseDot(state = sessionState)
            Text(
              text = app.appName,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Text(
            text = "${app.packageName} • ${app.dexCount} DEX • ${app.nativeLibCount} .so",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        IconButton(
          onClick = onOpenDetails,
          modifier = Modifier.testTag("details_${app.packageName}")
        ) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = "Chi tiết & cấu hình ${app.appName}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      // Contextual Telemetry Chips
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (isLinkedToChPlay) {
          item {
            TelemetryBadge(
              text = "CH PLAY",
              containerColor = semantic.runningContainer,
              contentColor = semantic.running,
              icon = Icons.Rounded.SportsEsports,
              monospace = true
            )
          }
        }
        if (app.sha256Verified) {
          item {
            TelemetryBadge(
              text = "SHA-256 OK",
              containerColor = semantic.runningContainer,
              contentColor = semantic.running,
              icon = Icons.Rounded.VerifiedUser,
              monospace = true
            )
          }
        }

        when (app.parsedMode) {
          LaunchMode.ON_DEVICE -> {
            item {
              val scriptLabel = when (attachedScriptNames.size) {
                0 -> "Chưa gán kịch bản"
                1 -> attachedScriptNames.first()
                else -> "${attachedScriptNames.size} kịch bản"
              }
              TelemetryBadge(
                text = scriptLabel,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                icon = Icons.Rounded.Code,
                monospace = true
              )
            }
            if (bridgesSupported && (javaBridgeEnabled || il2cppBridgeEnabled)) {
              item {
                val bridgeText = buildList {
                  if (javaBridgeEnabled) add("Java")
                  if (il2cppBridgeEnabled) add("IL2CPP")
                }.joinToString("+")
                TelemetryBadge(
                  text = "Cầu $bridgeText",
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.primary,
                  monospace = true
                )
              }
            }
          }

          LaunchMode.COMPUTER -> {
            item {
              TelemetryBadge(
                text = "127.0.0.1:${app.loopbackPort}",
                containerColor = semantic.computerContainer,
                contentColor = semantic.computer,
                icon = Icons.Rounded.Computer,
                monospace = true
              )
            }
          }

          LaunchMode.CLEAN -> {
            item {
              TelemetryBadge(
                text = "Chạy gốc • Không nạp Gadget",
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }

      // Inline 3-Mode Segmented Control
      LaunchModeSegmentedControl(
        selected = app.parsedMode,
        onSelect = onModeSelect,
        packageTag = app.packageName
      )

      // Waiting-for-Attach Live Banner (Computer Mode)
      AnimatedVisibility(visible = sessionState == SessionState.PAUSED_WAITING_ATTACH) {
        Surface(
          color = semantic.pausedContainer,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, semantic.paused.copy(alpha = 0.5f)),
          modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenConnectSheet)
            .testTag("waiting_attach_banner_${app.packageName}")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "TẠM DỪNG TRƯỚC Application.onCreate()",
                style = MaterialTheme.typography.labelSmall,
                color = semantic.paused
              )
              Text(
                text = "Chạm để lấy lệnh ADB forward & kết nối Frida",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
              )
            }
            Text(
              text = "KẾT NỐI",
              style = MaterialTheme.typography.labelLarge,
              color = semantic.paused
            )
          }
        }
      }

      // Restart Required Banner when config changed while running
      AnimatedVisibility(visible = session?.configDirtySinceLaunch == true) {
        Surface(
          color = semantic.pausedContainer.copy(alpha = 0.7f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "Cấu hình đã thay đổi — chạy lại để áp dụng",
              style = MaterialTheme.typography.bodySmall,
              color = semantic.paused,
              modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRestart) {
              Text("Chạy lại", color = semantic.paused)
            }
          }
        }
      }

      // Pre-flight Diagnostics Inline Bar
      val topIssue = preFlightIssues.firstOrNull()
      AnimatedVisibility(visible = topIssue != null && !isActive) {
        if (topIssue != null) {
          Surface(
            color = if (topIssue.isBlocking) semantic.errorContainer else semantic.pausedContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (topIssue.isBlocking) semantic.error else semantic.paused,
                modifier = Modifier.size(18.dp)
              )
              Spacer(Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = topIssue.title,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = if (topIssue.isBlocking) semantic.error else semantic.paused
                )
                Text(
                  text = topIssue.detail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
              }
              TextButton(
                onClick = { onPreFlightFix(topIssue.fixType) },
                modifier = Modifier.testTag("preflight_fix_${app.packageName}")
              ) {
                Text(
                  text = topIssue.fixLabel,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (topIssue.isBlocking) semantic.error else semantic.paused
                )
              }
            }
          }
        }
      }

      // Primary Action Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (isActive) {
          OutlinedButton(
            onClick = onRestart,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("restart_${app.packageName}")
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Chạy lại", style = MaterialTheme.typography.labelLarge)
          }

          Button(
            onClick = onStop,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = semantic.errorContainer,
              contentColor = semantic.error
            ),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("stop_${app.packageName}")
          ) {
            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Dừng", style = MaterialTheme.typography.labelLarge)
          }
        } else {
          Button(
            onClick = onLaunch,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = when (app.parsedMode) {
                LaunchMode.ON_DEVICE -> MaterialTheme.colorScheme.primary
                LaunchMode.COMPUTER -> semantic.computer
                LaunchMode.CLEAN -> MaterialTheme.colorScheme.surfaceVariant
              },
              contentColor = when (app.parsedMode) {
                LaunchMode.CLEAN -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onPrimary
              }
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("launch_${app.packageName}")
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              text = when (app.parsedMode) {
                LaunchMode.ON_DEVICE -> "Khởi chạy Tại máy"
                LaunchMode.COMPUTER -> "Chạy & Dừng chờ Máy tính"
                LaunchMode.CLEAN -> "Khởi chạy Chế độ Sạch"
              },
              style = MaterialTheme.typography.labelLarge
            )
          }
        }
      }
    }
  }
}
