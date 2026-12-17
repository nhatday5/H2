package com.example.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.FridaBoxUiState
import com.example.ui.theme.LocalFridaSemanticColors

enum class AiBridgeSubTab {
  GEMINI_AGENT,
  ANTIGEM_SERVER
}

@Composable
fun AiAndAntiGemScreen(
  selectedSubTab: AiBridgeSubTab,
  onSelectSubTab: (AiBridgeSubTab) -> Unit,
  aiState: AiAndAntiGemUiState,
  workspaceState: FridaBoxUiState,
  onSendChat: (String) -> Unit,
  onGenerateScript: (String) -> Unit,
  onSaveDraft: (messageId: Long, attachPkg: String?) -> Unit,
  onToggleContext: (Boolean) -> Unit,
  onClearChat: () -> Unit,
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

  Column(
    modifier = modifier.fillMaxSize(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 760.dp)
        .fillMaxWidth()
        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Column {
        Text(
          text = if (selectedSubTab == AiBridgeSubTab.GEMINI_AGENT) "AI cắm sâu GemN" else "AntiGem No-Root Bridge",
          style = MaterialTheme.typography.headlineMedium
        )
        Text(
          text = if (selectedSubTab == AiBridgeSubTab.GEMINI_AGENT) {
            "Gemini đọc trực tiếp APK, Console và viết script JS nạp thẳng vào GemN"
          } else {
            "Máy chủ MCP cục bộ 127.0.0.1:${aiState.localMcpPort} & cầu nối AntiGem không cần Root"
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          FilterChip(
            selected = selectedSubTab == AiBridgeSubTab.GEMINI_AGENT,
            onClick = { onSelectSubTab(AiBridgeSubTab.GEMINI_AGENT) },
            leadingIcon = {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            label = { Text("Trợ lý AI GemN") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("subtab_gemini_agent")
          )
          FilterChip(
            selected = selectedSubTab == AiBridgeSubTab.ANTIGEM_SERVER,
            onClick = { onSelectSubTab(AiBridgeSubTab.ANTIGEM_SERVER) },
            leadingIcon = {
              Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            label = {
              val statusDot = if (aiState.localMcpRunning) "ON" else "OFF"
              Text("AntiGem ($statusDot)")
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("subtab_antigem_server")
          )
        }
      }
    }

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentAlignment = Alignment.TopCenter
    ) {
      when (selectedSubTab) {
        AiBridgeSubTab.GEMINI_AGENT -> {
          GemNAiChatContent(
            aiState = aiState,
            workspaceState = workspaceState,
            onSendChat = onSendChat,
            onGenerateScript = onGenerateScript,
            onSaveDraft = onSaveDraft,
            onToggleContext = onToggleContext,
            onClearChat = onClearChat,
            onCopyText = onCopyText
          )
        }

        AiBridgeSubTab.ANTIGEM_SERVER -> {
          AntiGemBridgeContent(
            aiState = aiState,
            onToggleLocalServer = onToggleLocalServer,
            onChangeLocalPort = onChangeLocalPort,
            onToggleRequireToken = onToggleRequireToken,
            onToggleAllowSqliteWrites = onToggleAllowSqliteWrites,
            onRegenerateToken = onRegenerateToken,
            onRunSelfTest = onRunSelfTest,
            onRunDeepProbe = onRunDeepProbe,
            onClearNetworkCaptures = onClearNetworkCaptures,
            onUpdateAntiGemConfig = onUpdateAntiGemConfig,
            onProbeAntiGem = onProbeAntiGem,
            onHandshakeAntiGem = onHandshakeAntiGem,
            onCopyText = onCopyText,
            onOpenExternalUrl = onOpenExternalUrl
          )
        }
      }
    }
  }
}
