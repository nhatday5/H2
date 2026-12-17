package com.example.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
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
  onRegenerateToken: () -> Unit,
  onRunSelfTest: () -> Unit,
  onUpdateAntiGemConfig: (host: String, bridgePort: String, hubPort: String, mcpPort: String, token: String) -> Unit,
  onProbeAntiGem: () -> Unit,
  onHandshakeAntiGem: () -> Unit,
  onCopyText: (String, String) -> Unit,
  onOpenExternalUrl: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

  var hostInput by remember(aiState.antiGemHost) { mutableStateOf(aiState.antiGemHost) }
  var bridgePortInput by remember(aiState.antiGemBridgePort) { mutableStateOf(aiState.antiGemBridgePort.toString()) }
  var hubPortInput by remember(aiState.antiGemHubPort) { mutableStateOf(aiState.antiGemHubPort.toString()) }
  var mcpPortInput by remember(aiState.antiGemMcpPort) { mutableStateOf(aiState.antiGemMcpPort.toString()) }
  var tokenInput by remember(aiState.antiGemBearerToken) { mutableStateOf(aiState.antiGemBearerToken) }

  val mcpConfigJson = remember(aiState.localMcpPort, aiState.localMcpToken) {
    AntiGemBridgeClient.buildAntiGemMcpConfigJson(aiState.localMcpPort, aiState.localMcpToken)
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
      // 1. Embedded GemN MCP Server (Inbound — lets AntiGem / Antigravity / Claude Code / Codex plug INTO GemN No-Root!)
      item(key = "embedded_gemn_mcp_server") {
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
                      text = "GemN MCP Server (No-Root)",
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    TelemetryBadge(
                      text = if (aiState.localMcpRunning) "ĐANG CHẠY" else "ĐÃ TẮT",
                      containerColor = if (aiState.localMcpRunning) semantic.runningContainer else semantic.pausedContainer,
                      contentColor = if (aiState.localMcpRunning) semantic.running else semantic.paused,
                      monospace = true
                    )
                  }
                  Text(
                    text = "http://127.0.0.1:${aiState.localMcpPort}/mcp • 6 công cụ AI",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
              Switch(
                checked = aiState.localMcpRunning,
                onCheckedChange = onToggleLocalServer,
                modifier = Modifier.testTag("local_mcp_server_switch")
              )
            }

            Text(
              text = "Máy chủ HTTP + JSON-RPC 2.0 MCP chạy thuần userland trên 127.0.0.1 (không cần Root). Cho phép AntiGem, Antigravity, Claude Code, OpenCode hoặc Codex trên cùng máy cắm trực tiếp vào GemN để đọc APK, xem Console, bật Bridge và nạp kịch bản JS tự động.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Token & Port row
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
                  Text(
                    text = aiState.localMcpToken,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                IconButton(
                  onClick = { onCopyText("Token MCP GemN", aiState.localMcpToken) },
                  modifier = Modifier.testTag("copy_local_mcp_token")
                ) {
                  Icon(Icons.Rounded.ContentCopy, contentDescription = "Sao chép Token MCP", modifier = Modifier.size(18.dp))
                }
                IconButton(
                  onClick = onRegenerateToken,
                  modifier = Modifier.testTag("rotate_local_mcp_token")
                ) {
                  Icon(Icons.Rounded.Refresh, contentDescription = "Đổi Token MCP mới", modifier = Modifier.size(18.dp))
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text("Yêu cầu Bearer Token cục bộ", style = MaterialTheme.typography.bodySmall)
              Switch(checked = aiState.requireLocalToken, onCheckedChange = onToggleRequireToken)
            }

            if (aiState.localServerError != null) {
              Text(
                text = aiState.localServerError,
                style = MaterialTheme.typography.bodySmall,
                color = semantic.error
              )
            }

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
                Text("Tự kiểm tra MCP")
              }
              OutlinedButton(
                onClick = { onCopyText("cấu hình antigem-mcp.json", mcpConfigJson) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.testTag("copy_antigem_mcp_json")
              ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy mcp.json")
              }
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
                      text = "Công cụ sẵn sàng: ${test.discoveredTools.joinToString(", ")}",
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 2. Outbound AntiGem No-Root Bridge Client (1244 Bridge / 1245 Hub / 1246 MCP)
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
                  Text("Kết nối máy chủ AntiGem (No-Root)", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "github.com/antigem/antigem • Cổng 1244 / 1245 / 1246",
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
              label = { Text("Địa chỉ máy chủ AntiGem (127.0.0.1 trên máy hoặc IP LAN PC)") },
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
              label = { Text("AntiGem Local Token (nếu có)") },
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

      // 3. One-Tap AntiGem Plug-in Kit (mcp.json + SKILL.md + ADB/Curl no-root guide)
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
              text = "Bộ cấu hình cắm AntiGem vào GemN (No-Root)",
              style = MaterialTheme.typography.titleMedium
            )
            Text(
              text = "Dán cấu hình MCP này vào AntiGem (hoặc lưu SKILL.md vào ~/.antigem/skills/gemn-bridge/SKILL.md) để Antigravity, Claude Code, OpenCode và Codex điều khiển trực tiếp GemN mà không cần Root.",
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
                  onCopyText("lệnh ADB forward AntiGem PC", adbCmd)
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .testTag("copy_antigem_adb_forward")
              ) {
                Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy ADB PC")
              }
            }
          }
        }
      }

      // 4. Live MCP Traffic Log
      item(key = "mcp_traffic_heading") {
        Text(
          text = "Lưu lượng máy chủ MCP trực tiếp (${aiState.mcpTrafficLogs.size})",
          style = MaterialTheme.typography.titleMedium
        )
      }

      if (aiState.mcpTrafficLogs.isEmpty()) {
        item(key = "mcp_traffic_empty") {
          Text(
            text = "Chưa có yêu cầu MCP nào. Nhấn \"Tự kiểm tra MCP\" để thử kết nối trực tiếp tới 127.0.0.1:${aiState.localMcpPort}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      } else {
        items(aiState.mcpTrafficLogs.take(15)) { entry ->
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
