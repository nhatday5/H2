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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.GuestAppEntity
import com.example.ui.FridaBoxUiState
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors

private val QuickAiPrompts = listOf(
  "Phân tích các APK hiện có & đề xuất kịch bản tối ưu",
  "Đọc nhật ký Console gần nhất và chẩn đoán vấn đề",
  "Hướng dẫn cắm AntiGem No-Root vào GemN MCP 1248",
  "Nên bật Java Bridge hay IL2CPP Bridge cho game Unity?"
)

@Composable
fun GemNAiChatContent(
  aiState: AiAndAntiGemUiState,
  workspaceState: FridaBoxUiState,
  onSendChat: (String) -> Unit,
  onGenerateScript: (String) -> Unit,
  onSaveDraft: (messageId: Long, attachPkg: String?) -> Unit,
  onToggleContext: (Boolean) -> Unit,
  onClearChat: () -> Unit,
  onCopyText: (String, String) -> Unit,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  var inputText by remember { mutableStateOf("") }
  var showScriptGenDialog by remember { mutableStateOf(false) }
  var attachPickerForMessageId by remember { mutableStateOf<Long?>(null) }
  val listState = rememberLazyListState()

  val isBusy = aiState.turnState is AiTurnState.Loading ||
    aiState.turnState is AiTurnState.Streaming ||
    aiState.isGeneratingScript

  LaunchedEffect(aiState.messages.size, aiState.turnState) {
    val count = aiState.messages.size + if (aiState.turnState is AiTurnState.Streaming) 1 else 0
    if (count > 0) {
      listState.animateScrollToItem(count)
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .widthIn(max = 760.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // Live Context & Action Bar
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, semantic.cardBorder),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
      Column(
        modifier = Modifier.padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp)
            )
            Column {
              Text(
                text = "Cắm ngữ cảnh GemN trực tiếp",
                style = MaterialTheme.typography.labelLarge
              )
              Text(
                text = "${workspaceState.guestApps.size} app • ${workspaceState.scripts.size} script • ${workspaceState.consoleLogs.size} log",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          Switch(
            checked = aiState.includeWorkspaceContext,
            onCheckedChange = onToggleContext,
            modifier = Modifier.testTag("ai_context_switch")
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = { showScriptGenDialog = true },
            enabled = !isBusy,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("ai_generate_script_button")
          ) {
            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("AI viết & nạp Script JS")
          }
          OutlinedButton(
            onClick = onClearChat,
            enabled = aiState.messages.isNotEmpty() && !isBusy,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.testTag("ai_clear_chat_button")
          ) {
            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Xóa hội thoại AI", modifier = Modifier.size(18.dp))
          }
        }
      }
    }

    // Chat Stream
    LazyColumn(
      state = listState,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      if (aiState.messages.isEmpty() && aiState.turnState is AiTurnState.Idle) {
        item(key = "ai_welcome") {
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.SmartToy,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary
                )
                Text("Trợ lý AI Gemini cắm sâu vào GemN", style = MaterialTheme.typography.titleMedium)
              }
              Text(
                text = "Gemini đọc trực tiếp dữ liệu APK, Gadget 17.x, cầu nối Runtime Bridge, log Console và trạng thái AntiGem No-Root của bạn. Hỏi ngay hoặc bấm \"AI viết & nạp Script JS\" để sinh mã và lưu thẳng vào GemN!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(QuickAiPrompts) { prompt ->
                  FilterChip(
                    selected = false,
                    onClick = { onSendChat(prompt) },
                    label = { Text(prompt, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                  )
                }
              }
            }
          }
        }
      }

      items(aiState.messages, key = { it.id }) { msg ->
        AiMessageBubble(
          message = msg,
          workspaceApps = workspaceState.guestApps,
          onCopyText = onCopyText,
          onSaveOnly = { onSaveDraft(msg.id, null) },
          onSaveAndAttach = {
            if (workspaceState.guestApps.isEmpty()) {
              onSaveDraft(msg.id, null)
            } else {
              attachPickerForMessageId = msg.id
            }
          }
        )
      }

      when (val turn = aiState.turnState) {
        is AiTurnState.Loading -> {
          item(key = "ai_loading") {
            AiStatusRow(label = "Gemini đang phân tích dữ liệu GemN…")
          }
        }

        is AiTurnState.Streaming -> {
          item(key = "ai_streaming") {
            AiMessageBubble(
              message = AiChatMessage(id = -1L, isUser = false, text = turn.partialText),
              workspaceApps = emptyList(),
              onCopyText = onCopyText,
              onSaveOnly = {},
              onSaveAndAttach = {}
            )
          }
        }

        is AiTurnState.Error -> {
          item(key = "ai_error") {
            Surface(
              color = semantic.errorContainer,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = "Lỗi AI: ${turn.message}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(12.dp)
              )
            }
          }
        }

        AiTurnState.Idle -> Unit
      }

      if (aiState.isGeneratingScript) {
        item(key = "ai_gen_script_loading") {
          AiStatusRow(label = "Đang sinh kịch bản JS cấu trúc JSON từ Gemini…")
        }
      }

      if (aiState.lastScriptError != null) {
        item(key = "ai_script_error") {
          Surface(
            color = semantic.errorContainer,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "Lỗi tạo kịch bản: ${aiState.lastScriptError}",
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(12.dp)
            )
          }
        }
      }
    }

    // Input Bar
    Surface(
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, semantic.cardBorder),
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = inputText,
          onValueChange = { inputText = it },
          placeholder = { Text("Hỏi Gemini về APK, Frida, AntiGem…", style = MaterialTheme.typography.bodySmall) },
          maxLines = 3,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("ai_chat_input")
        )
        IconButton(
          onClick = {
            if (inputText.isNotBlank() && !isBusy) {
              val prompt = inputText
              inputText = ""
              onSendChat(prompt)
            }
          },
          enabled = inputText.isNotBlank() && !isBusy,
          modifier = Modifier.testTag("ai_chat_send_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Send,
            contentDescription = "Gửi tin nhắn cho Gemini AI",
            tint = if (inputText.isNotBlank() && !isBusy) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            }
          )
        }
      }
    }
  }

  if (showScriptGenDialog) {
    GenerateScriptDialog(
      onGenerate = { goal ->
        showScriptGenDialog = false
        onGenerateScript(goal)
      },
      onDismiss = { showScriptGenDialog = false }
    )
  }

  val attachMsgId = attachPickerForMessageId
  if (attachMsgId != null) {
    AttachDraftToAppDialog(
      apps = workspaceState.guestApps,
      onPick = { pkg ->
        attachPickerForMessageId = null
        onSaveDraft(attachMsgId, pkg)
      },
      onSaveOnly = {
        attachPickerForMessageId = null
        onSaveDraft(attachMsgId, null)
      },
      onDismiss = { attachPickerForMessageId = null }
    )
  }
}

@Composable
private fun AiStatusRow(label: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

@Composable
private fun AiMessageBubble(
  message: AiChatMessage,
  workspaceApps: List<GuestAppEntity>,
  onCopyText: (String, String) -> Unit,
  onSaveOnly: () -> Unit,
  onSaveAndAttach: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  val bg = if (message.isUser) {
    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
  } else {
    MaterialTheme.colorScheme.surface
  }

  Surface(
    color = bg,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(
      1.dp,
      if (message.isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else semantic.cardBorder
    ),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = if (message.isUser) "Bạn" else "GemN Gemini AI",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = if (message.isUser) MaterialTheme.colorScheme.primary else semantic.computer
        )
        if (!message.isUser && message.text.isNotBlank()) {
          IconButton(
            onClick = { onCopyText("phản hồi AI", message.text) }
          ) {
            Icon(
              imageVector = Icons.Rounded.ContentCopy,
              contentDescription = "Sao chép phản hồi AI",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp)
            )
          }
        }
      }

      Text(
        text = message.text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface
      )

      val draft = message.scriptDraft
      if (draft != null) {
        Surface(
          color = semantic.codeBg,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = draft.name,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  fontWeight = FontWeight.Bold
                ),
                color = Color(0xFF38BDF8)
              )
              TelemetryBadge(
                text = draft.category,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary
              )
            }
            Text(
              text = draft.content.take(420) + if (draft.content.length > 420) "\n…" else "",
              style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 16.sp
              ),
              color = Color(0xFFE2E8F0)
            )
          }
        }

        if (message.isSavedToLibrary) {
          TelemetryBadge(
            text = "ĐÃ LƯU VÀO KHO KỊCH BẢN GEMN",
            containerColor = semantic.runningContainer,
            contentColor = semantic.running,
            icon = Icons.Rounded.CheckCircle,
            monospace = true
          )
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = onSaveOnly,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .weight(1f)
                .testTag("ai_save_script_${message.id}")
            ) {
              Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Lưu vào GemN")
            }
            if (workspaceApps.isNotEmpty()) {
              OutlinedButton(
                onClick = onSaveAndAttach,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.testTag("ai_save_attach_${message.id}")
              ) {
                Text("Lưu & Gán App")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun GenerateScriptDialog(
  onGenerate: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var goal by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("AI tự viết & nạp Script JS", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Mô tả hành vi bạn muốn quan sát (VD: theo dõi OkHttp URL, ghi nhật ký SharedPreferences, kiểm tra Unity IL2CPP version...). Gemini sẽ tạo tệp .js hoàn chỉnh để lưu trực tiếp vào GemN.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
          value = goal,
          onValueChange = { goal = it },
          label = { Text("Mục tiêu kịch bản JS") },
          maxLines = 3,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_script_goal_input")
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onGenerate(goal) },
        enabled = goal.trim().length >= 4,
        modifier = Modifier.testTag("ai_confirm_generate_script")
      ) {
        Text("Tạo kịch bản")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Hủy") }
    }
  )
}

@Composable
private fun AttachDraftToAppDialog(
  apps: List<GuestAppEntity>,
  onPick: (String) -> Unit,
  onSaveOnly: () -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Chọn ứng dụng đích để gán", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        apps.take(6).forEach { app ->
          Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(app.appName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                  app.packageName,
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              TextButton(onClick = { onPick(app.packageName) }) {
                Text("Gán")
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onSaveOnly) { Text("Chỉ lưu kho") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Đóng") }
    }
  )
}
