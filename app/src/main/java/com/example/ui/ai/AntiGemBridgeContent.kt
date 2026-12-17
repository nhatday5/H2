package com.example.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.antigem.AntiGemBridgeClient
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ANTIGEM_GITHUB_URL = "https://github.com/antigem/antigem"

@Composable
fun AntiGemBridgeContent(
  aiState: AiAndAntiGemUiState,
  onToggleLocalServer: (Boolean) -> Unit,
  onChangeLocalPort: (String) -> Unit,
  onToggleRequireToken: (Boolean) -> Unit,
  onToggleAllowSqliteWrites: (Boolean) -> Unit,
  onRegenerateToken: () -> Unit,
  onRunSelfTest: () -> Unit,
  onRunDeepProbe: (path: String, label: String) -> Unit,
  onClearNetworkCaptures: () -> Unit,
  onUpdateAntiGemConfig: (host: String, bridgePort: String, hubPort: String, mcpPort: String, token: String) -> Unit,
  onProbeAntiGem: () -> Unit,
  onHandshakeAntiGem: () -> Unit,
  onCopyText: (String, String) -> Unit,
  onOpenExternalUrl: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

  var localPortInput by remember(aiState.localMcpPort) { mutableStateOf(aiState.localMcpPort.toString()) }
  var hostInput by remember(aiState.antiGemHost) { mutableStateOf(aiState.antiGemHost) }
  var bridgePortInput by remember(aiState.antiGemBridgePort) { mutableStateOf(aiState.antiGemBridgePort.toString()) }
  var hubPortInput by remember(aiState.antiGemHubPort) { mutableStateOf(aiState.antiGemHubPort.toString()) }
  var mcpPortInput by remember(aiState.antiGemMcpPort) { mutableStateOf(aiState.antiGemMcpPort.toString()) }
  var tokenInput by remember(aiState.antiGemBearerToken) { mutableStateOf(aiState.antiGemBearerToken) }

  val mcpConfigJson = remember(aiState.localMcpPort, aiState.localMcpToken) {
    AntiGemBridgeClient.buildAntiGemMcpConfigJson(aiState.localMcpPort, aiState.localMcpToken)
  }
  val curlSheet = remember(aiState.localMcpPort, aiState.localMcpToken) {
    AntiGemBridgeClient.buildCurlCheatSheet(aiState.localMcpPort, aiState.localMcpToken)
  }
  val pythonClient = remember(aiState.localMcpPort, aiState.localMcpToken) {
    AntiGemBridgeClient.buildPythonAntiGemClient(aiState.localMcpPort, aiState.localMcpToken)
  }
  val skillMarkdown = remember(aiState.localMcpPort, aiState.localMcpToken) {
    AntiGemBridgeClient.buildAntiGemSkillMarkdown(aiState.localMcpPort, aiState.localMcpToken)
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // 1. On-Board Debug Bridge Server (127.0.0.1 + X-Dev-Token + BuildConfig.DEBUG isolated)
      item(key = "embedded_gemn_debug_bridge") {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(
            1.dp,
            if (aiState.localMcpRunning) semantic.running.copy(alpha = 0.55f) else semantic.cardBorder
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
              ) {
                Box(
                  modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (aiState.localMcpRunning) semantic.runningContainer else MaterialTheme.colorScheme.surfaceVariant),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = if (aiState.localMcpRunning) semantic.running else MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Column {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Text(
                      text = "Cổng Debug nội bộ GemN",
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    TelemetryBadge(
                      text = if (!aiState.isDebugBridgeSupported) "RELEASE LOCK" else if (aiState.localMcpRunning) "ON 127.0.0.1" else "ĐÃ TẮT",
                      containerColor = if (aiState.localMcpRunning) semantic.runningContainer else semantic.pausedContainer,
                      contentColor = if (aiState.localMcpRunning) semantic.running else semantic.paused,
                      monospace = true
                    )
                  }
                  Text(
                    text = "http://127.0.0.1:${aiState.localMcpPort}/mcp • 14 công cụ sâu + REST",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
              Switch(
                checked = aiState.localMcpRunning,
                enabled = aiState.isDebugBridgeSupported,
                onCheckedChange = onToggleLocalServer,
                modifier = Modifier.testTag("local_mcp_server_switch")
              )
            }

            // Build isolation pill
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.Shield,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp)
                )
                Text(
                  text = if (aiState.isDebugBridgeSupported) {
                    "Cách ly tuyệt đối trong src/debug/ (BuildConfig.DEBUG) • Chỉ bind 127.0.0.1 (không mở LAN) • Bản Release 0 byte."
                  } else {
                    "Bản Release: toàn bộ máy chủ Debug Bridge đã được loại bỏ khỏi APK."
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurface
                )
              }
            }

            // X-Dev-Token bar + local port editor
            Surface(
              color = MaterialTheme.colorScheme.background,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.weight(1f)
                ) {
                  Icon(Icons.Rounded.Key, contentDescription = null, tint = semantic.computer, modifier = Modifier.size(16.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Header bắt buộc: X-Dev-Token",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                      text = aiState.localMcpToken,
                      style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
                IconButton(
                  onClick = { onCopyText("X-Dev-Token GemN", aiState.localMcpToken) },
                  modifier = Modifier.testTag("copy_local_mcp_token")
                ) {
                  Icon(Icons.Rounded.ContentCopy, contentDescription = "Sao chép X-Dev-Token", modifier = Modifier.size(18.dp))
                }
                IconButton(
                  onClick = onRegenerateToken,
                  modifier = Modifier.testTag("rotate_local_mcp_token")
                ) {
                  Icon(Icons.Rounded.Refresh, contentDescription = "Đổi X-Dev-Token mới", modifier = Modifier.size(18.dp))
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              OutlinedTextField(
                value = localPortInput,
                onValueChange = {
                  localPortInput = it.filter { c -> c.isDigit() }.take(5)
                  onChangeLocalPort(localPortInput)
                },
                label = { Text("Cổng 127.0.0.1") },
                singleLine = true,
                modifier = Modifier
                  .width(140.dp)
                  .testTag("local_mcp_port_input")
              )
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text("Bắt buộc X-Dev-Token", style = MaterialTheme.typography.bodySmall)
                  Switch(
                    checked = aiState.requireLocalToken,
                    onCheckedChange = onToggleRequireToken,
                    modifier = Modifier.testTag("require_dev_token_switch")
                  )
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text("Cho phép ghi SQLite", style = MaterialTheme.typography.bodySmall)
                  Switch(
                    checked = aiState.allowSqliteWrites,
                    onCheckedChange = onToggleAllowSqliteWrites,
                    modifier = Modifier.testTag("allow_sqlite_writes_switch")
                  )
                }
              }
            }

            if (aiState.localServerError != null) {
              Text(
                text = aiState.localServerError,
                style = MaterialTheme.typography.bodySmall,
                color = semantic.error
              )
            }

            // Primary Self-Test & Copy MCP JSON buttons
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = onRunSelfTest,
                enabled = aiState.localMcpRunning && !aiState.isRunningSelfTest,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .testTag("mcp_self_test_button")
              ) {
                if (aiState.isRunningSelfTest) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                  Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("Test 14 MCP Tools")
              }
              OutlinedButton(
                onClick = { onCopyText("mcp_config.json", mcpConfigJson) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.testTag("copy_antigem_mcp_json")
              ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy mcp.json")
              }
            }

            // 1-Tap Live Deep Hook Probe Chips (calls 127.0.0.1 REST endpoints directly!)
            Text(
              text = "Kiểm tra nhanh các móc kết nối sâu (127.0.0.1 + X-Dev-Token):",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              AssistChip(
                onClick = { onRunDeepProbe("/api/sqlite/tables", "Room SQLite") },
                enabled = aiState.localMcpRunning && !aiState.isRunningQuickProbe,
                leadingIcon = { Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("SQLite") },
                modifier = Modifier.testTag("probe_deep_sqlite")
              )
              AssistChip(
                onClick = { onRunDeepProbe("/api/views?depth=6", "View/Compose Tree") },
                enabled = aiState.localMcpRunning && !aiState.isRunningQuickProbe,
                leadingIcon = { Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("View Tree") },
                modifier = Modifier.testTag("probe_deep_views")
              )
              AssistChip(
                onClick = { onRunDeepProbe("/api/runtime?stacks=false", "Threads & RAM") },
                enabled = aiState.localMcpRunning && !aiState.isRunningQuickProbe,
                leadingIcon = { Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Threads/RAM") },
                modifier = Modifier.testTag("probe_deep_runtime")
              )
              AssistChip(
                onClick = { onRunDeepProbe("/api/fs?root=files", "FilesDir") },
                enabled = aiState.localMcpRunning && !aiState.isRunningQuickProbe,
                leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("FilesDir") },
                modifier = Modifier.testTag("probe_deep_fs")
              )
              AssistChip(
                onClick = { onRunDeepProbe("/api/prefs", "SharedPrefs") },
                enabled = aiState.localMcpRunning && !aiState.isRunningQuickProbe,
                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("SharedPrefs") },
                modifier = Modifier.testTag("probe_deep_prefs")
              )
            }

            aiState.selfTestResult?.let { test ->
              Surface(
                color = if (test.connected) semantic.runningContainer else semantic.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = test.rawDetail,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                  )
                  if (test.discoveredTools.isNotEmpty()) {
                    Text(
                      text = test.discoveredTools.joinToString(" • "),
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                    )
                  }
                }
              }
            }

            if (aiState.quickProbeResult != null) {
              Surface(
                color = semantic.codeBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(
                      text = aiState.quickProbeTitle ?: "Kết quả kiểm tra sâu",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = Color(0xFF93C5FD),
                      modifier = Modifier.weight(1f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    IconButton(
                      onClick = { onCopyText("kết quả JSON Debug Bridge", aiState.quickProbeResult) },
                      modifier = Modifier.testTag("copy_quick_probe_json")
                    ) {
                      Icon(Icons.Rounded.ContentCopy, contentDescription = "Sao chép JSON", tint = Color(0xFFE2E8F0), modifier = Modifier.size(16.dp))
                    }
                  }
                  Text(
                    text = aiState.quickProbeResult,
                    style = MaterialTheme.typography.bodySmall.copy(
                      fontFamily = JetBrainsMonoFontFamily,
                      fontSize = 11.sp,
                      lineHeight = 15.sp
                    ),
                    color = Color(0xFFE2E8F0),
                    maxLines = 18,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
        }
      }

      // 2. Decrypted HTTPS Ring Buffer Card (No Root / No CA Cert Needed!)
      item(key = "decrypted_https_ring_buffer") {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
              ) {
                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = semantic.running)
                Column {
                  Text(
                    text = "HTTPS Ring Buffer (${aiState.networkCaptures.size}/100)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                  )
                  Text(
                    text = "Bắt lưu lượng HTTPS đã giải mã ngay trong OkHttp (không cần cài CA cert)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
              IconButton(
                onClick = onClearNetworkCaptures,
                enabled = aiState.networkCaptures.isNotEmpty(),
                modifier = Modifier.testTag("clear_https_ring_buffer")
              ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Xóa bộ đệm HTTPS")
              }
            }

            if (aiState.networkCaptures.isEmpty()) {
              Text(
                text = "Chưa ghi nhận gói mạng nào. Nhấn \"Test 14 MCP Tools\" hoặc đồng bộ Frida Gadget để xem traffic giải mã xuất hiện tại đây và trên GET /api/network.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            } else {
              aiState.networkCaptures.take(6).forEach { cap ->
                Surface(
                  color = MaterialTheme.colorScheme.background,
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    val isOk = cap.statusCode in 200..399 && cap.error == null
                    TelemetryBadge(
                      text = "${cap.method} ${if (cap.statusCode > 0) cap.statusCode else "ERR"}",
                      containerColor = if (isOk) semantic.runningContainer else semantic.errorContainer,
                      contentColor = if (isOk) semantic.running else semantic.error,
                      monospace = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = cap.url,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      Text(
                        text = "${timeFormatter.format(Date(cap.timestampMs))} • ${cap.latencyMs}ms${cap.error?.let { " • $it" } ?: ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // 3. AntiGem (C4 aarch64) Plug-in Kit: mcp_config.json + curl + python3 + SKILL.md + Dev Fallback Notes
      item(key = "antigem_plugin_kit") {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text(
              text = "Bộ cắm nhanh cho AntiGem (aarch64 • No-Root)",
              style = MaterialTheme.typography.titleMedium
            )
            Text(
              text = "AntiGem trên máy đã có sẵn curl, python3, node và mcp_config.json. Chỉ cần dán đoạn cấu hình dưới đây để nối thẳng vào 127.0.0.1:${aiState.localMcpPort} với header X-Dev-Token.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
              color = semantic.codeBg,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, semantic.cardBorder),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = mcpConfigJson,
                style = MaterialTheme.typography.bodySmall.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 11.sp,
                  lineHeight = 16.sp
                ),
                color = Color(0xFFE2E8F0),
                modifier = Modifier.padding(12.dp)
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              OutlinedButton(
                onClick = { onCopyText("lệnh curl kết nối sâu GemN", curlSheet) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .testTag("copy_antigem_curl_sheet")
              ) {
                Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy curl")
              }
              OutlinedButton(
                onClick = { onCopyText("script python3 AntiGem client", pythonClient) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .testTag("copy_antigem_python_client")
              ) {
                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy python3")
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              OutlinedButton(
                onClick = { onCopyText("AntiGem SKILL.md", skillMarkdown) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .testTag("copy_antigem_skill_md")
              ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy SKILL.md")
              }
              OutlinedButton(
                onClick = {
                  val adbCmd = "adb forward tcp:${aiState.localMcpPort} tcp:${aiState.localMcpPort}"
                  onCopyText("lệnh ADB forward PC", adbCmd)
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .testTag("copy_antigem_adb_forward")
              ) {
                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy ADB PC")
              }
            }

            HorizontalDivider(color = semantic.cardBorder)
            Text(
              text = "Phương án dự phòng cho dev (bản debug nội bộ): có thể dùng Shizuku (`rish`) hoặc `adb shell run-as com.aistudio.fridabox.qxvkzm` để đọc dữ liệu sandbox, hoặc tự nhúng thư viện native debug cục bộ vào `app/src/debug/jniLibs/arm64-v8a/` khi biên dịch riêng ngoài Play.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      // 4. Outbound AntiGem No-Root Bridge Client (1244 Bridge / 1245 Hub / 1246 MCP)
      item(key = "outbound_antigem_card") {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
              ) {
                Icon(Icons.Rounded.Hub, contentDescription = null, tint = semantic.computer)
                Column {
                  Text("Kết nối ngược tới AntiGem (1244/1245/1246)", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "github.com/antigem/antigem • Quét & bắt tay MCP chiều đi",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
              IconButton(
                onClick = { onOpenExternalUrl(ANTIGEM_GITHUB_URL) },
                modifier = Modifier.testTag("open_antigem_github_button")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                  contentDescription = "Mở trang GitHub AntiGem",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            OutlinedTextField(
              value = hostInput,
              onValueChange = {
                hostInput = it
                onUpdateAntiGemConfig(it, bridgePortInput, hubPortInput, mcpPortInput, tokenInput)
              },
              label = { Text("Địa chỉ AntiGem (127.0.0.1 trên máy hoặc IP LAN)") },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("antigem_host_input")
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              OutlinedTextField(
                value = bridgePortInput,
                onValueChange = {
                  bridgePortInput = it.filter { c -> c.isDigit() }.take(5)
                  onUpdateAntiGemConfig(hostInput, bridgePortInput, hubPortInput, mcpPortInput, tokenInput)
                },
                label = { Text("Bridge") },
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
              OutlinedTextField(
                value = hubPortInput,
                onValueChange = {
                  hubPortInput = it.filter { c -> c.isDigit() }.take(5)
                  onUpdateAntiGemConfig(hostInput, bridgePortInput, hubPortInput, mcpPortInput, tokenInput)
                },
                label = { Text("Hub") },
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
              OutlinedTextField(
                value = mcpPortInput,
                onValueChange = {
                  mcpPortInput = it.filter { c -> c.isDigit() }.take(5)
                  onUpdateAntiGemConfig(hostInput, bridgePortInput, hubPortInput, mcpPortInput, tokenInput)
                },
                label = { Text("MCP") },
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
            }

            OutlinedTextField(
              value = tokenInput,
              onValueChange = {
                tokenInput = it
                onUpdateAntiGemConfig(hostInput, bridgePortInput, hubPortInput, mcpPortInput, it)
              },
              label = { Text("Token phía AntiGem (nếu có)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = onProbeAntiGem,
                enabled = !aiState.isProbingAntiGem,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .testTag("probe_antigem_ports_button")
              ) {
                if (aiState.isProbingAntiGem) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                  Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("Quét 3 cổng")
              }
              OutlinedButton(
                onClick = onHandshakeAntiGem,
                enabled = !aiState.isHandshakingAntiGem,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .testTag("handshake_antigem_mcp_button")
              ) {
                if (aiState.isHandshakingAntiGem) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("Bắt tay MCP")
              }
            }

            if (aiState.portProbes.isNotEmpty()) {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                aiState.portProbes.forEach { probe ->
                  Surface(
                    color = MaterialTheme.colorScheme.background,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = "${probe.serviceName} (:${probe.port})",
                          style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                          text = probe.detail,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                      }
                      TelemetryBadge(
                        text = if (probe.reachable) "OK ${probe.latencyMs}ms" else "OFFLINE",
                        containerColor = if (probe.reachable) semantic.runningContainer else semantic.pausedContainer,
                        contentColor = if (probe.reachable) semantic.running else semantic.paused,
                        monospace = true
                      )
                    }
                  }
                }
              }
            }

            aiState.antiGemHandshake?.let { hs ->
              Surface(
                color = if (hs.connected) semantic.runningContainer else semantic.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = hs.rawDetail,
                  style = MaterialTheme.typography.bodySmall,
                  modifier = Modifier.padding(10.dp)
                )
              }
            }
          }
        }
      }

      // 5. Live MCP / REST Traffic Log
      item(key = "mcp_traffic_heading") {
        Text(
          text = "Lưu lượng Debug Bridge trực tiếp (${aiState.mcpTrafficLogs.size})",
          style = MaterialTheme.typography.titleMedium
        )
      }

      if (aiState.mcpTrafficLogs.isEmpty()) {
        item(key = "mcp_traffic_empty") {
          Text(
            text = "Chưa có yêu cầu nào. Nhấn \"Test 14 MCP Tools\" hoặc chip SQLite / View Tree ở trên để kiểm tra ngay.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      } else {
        items(aiState.mcpTrafficLogs.take(18)) { entry ->
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              TelemetryBadge(
                text = entry.direction,
                containerColor = if (entry.success) semantic.runningContainer else semantic.errorContainer,
                contentColor = if (entry.success) semantic.running else semantic.error,
                monospace = true
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${timeFormatter.format(Date(entry.timestampMs))} • ${entry.method}",
                  style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                )
                Text(
                  text = entry.summary,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }
    }
  }
}
