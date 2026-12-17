package com.example.ui.scripts

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GuestAppEntity
import com.example.data.local.ScriptEntity
import com.example.ui.FridaBoxUiState
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors

private val ScriptCategories = listOf("Tất cả", "Mạng", "Vòng đời", "Mã hóa", "IL2CPP", "Native", "Bảo mật", "Tùy chỉnh")

@Composable
fun ScriptsScreen(
  uiState: FridaBoxUiState,
  onOpenEditor: (Long) -> Unit,
  onImportScriptSaf: () -> Unit,
  onCreateScript: (name: String, category: String, template: String) -> Unit,
  onDuplicateScript: (ScriptEntity) -> Unit,
  onExportScript: (ScriptEntity) -> Unit,
  onToggleScriptForGuest: (GuestAppEntity, Long) -> Unit,
  onDeleteScript: (ScriptEntity) -> Unit,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  var selectedCategory by remember { mutableStateOf("Tất cả") }
  var showCreateDialog by remember { mutableStateOf(false) }
  var assignDialogScript by remember { mutableStateOf<ScriptEntity?>(null) }

  val filteredScripts = remember(uiState.scripts, selectedCategory) {
    if (selectedCategory == "Tất cả") uiState.scripts
    else uiState.scripts.filter { it.category.equals(selectedCategory, ignoreCase = true) }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      item(key = "scripts_header") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Column {
            Text(
              text = "Kho Kịch bản JS",
              style = MaterialTheme.typography.headlineMedium
            )
            Text(
              text = "Soạn thảo trực tiếp, kiểm tra cú pháp, xác thực SHA-256 và gán nhiều kịch bản cùng lúc.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Button(
              onClick = { showCreateDialog = true },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("new_script_button")
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Tạo mới", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
              onClick = onImportScriptSaf,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, semantic.cardBorder),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("import_script_saf_button")
            ) {
              Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Nhập .js", style = MaterialTheme.typography.labelLarge)
            }
          }

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ScriptCategories) { category ->
              FilterChip(
                selected = selectedCategory == category,
                onClick = { selectedCategory = category },
                label = { Text(category, style = MaterialTheme.typography.labelMedium) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("script_cat_${category.lowercase()}")
              )
            }
          }
        }
      }

      items(filteredScripts, key = { it.id }) { script ->
        val assignedCount = uiState.guestApps.count { script.id in it.scriptIdSet }
        ScriptLibraryCard(
          script = script,
          assignedGuestCount = assignedCount,
          hasGuests = uiState.guestApps.isNotEmpty(),
          onOpenEditor = { onOpenEditor(script.id) },
          onAssignGuests = { assignDialogScript = script },
          onDuplicate = { onDuplicateScript(script) },
          onExport = { onExportScript(script) },
          onDelete = { onDeleteScript(script) }
        )
      }
    }
  }

  if (showCreateDialog) {
    CreateScriptDialog(
      onCreate = { name, category, template ->
        showCreateDialog = false
        onCreateScript(name, category, template)
      },
      onDismiss = { showCreateDialog = false }
    )
  }

  val targetScript = assignDialogScript
  if (targetScript != null) {
    QuickAssignScriptDialog(
      script = targetScript,
      guests = uiState.guestApps,
      onToggle = { app -> onToggleScriptForGuest(app, targetScript.id) },
      onDismiss = { assignDialogScript = null }
    )
  }
}

@Composable
private fun ScriptLibraryCard(
  script: ScriptEntity,
  assignedGuestCount: Int,
  hasGuests: Boolean,
  onOpenEditor: () -> Unit,
  onAssignGuests: () -> Unit,
  onDuplicate: () -> Unit,
  onExport: () -> Unit,
  onDelete: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, semantic.cardBorder),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onOpenEditor)
      .testTag("script_card_${script.id}")
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          imageVector = Icons.Rounded.Code,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = script.name,
          style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        IconButton(
          onClick = onOpenEditor,
          modifier = Modifier.testTag("edit_script_${script.id}")
        ) {
          Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = "Chỉnh sửa ${script.name}",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
          )
        }
      }

      Text(
        text = script.description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )

      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        item {
          TelemetryBadge(
            text = script.category,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
          )
        }
        item {
          if (script.isModifiedLocally) {
            TelemetryBadge(
              text = "Đã sửa tại máy",
              containerColor = semantic.pausedContainer,
              contentColor = semantic.paused,
              monospace = true
            )
          } else {
            TelemetryBadge(
              text = "SHA ${script.sha256.take(8)}",
              containerColor = semantic.runningContainer,
              contentColor = semantic.running,
              icon = Icons.Rounded.Verified,
              monospace = true
            )
          }
        }
        if (assignedGuestCount > 0) {
          item {
            TelemetryBadge(
              text = "Gán cho $assignedGuestCount app",
              containerColor = semantic.computerContainer,
              contentColor = semantic.computer,
              monospace = true
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (hasGuests) {
          TextButton(
            onClick = onAssignGuests,
            modifier = Modifier.testTag("assign_script_${script.id}")
          ) {
            Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Gán vào app")
          }
        }
        IconButton(
          onClick = onDuplicate,
          modifier = Modifier.testTag("duplicate_script_${script.id}")
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = "Nhân bản ${script.name}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
        }
        IconButton(
          onClick = onExport,
          modifier = Modifier.testTag("export_script_${script.id}")
        ) {
          Icon(
            imageVector = Icons.Rounded.Download,
            contentDescription = "Xuất tệp ${script.name}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier.testTag("delete_script_${script.id}")
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Xóa ${script.name}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun QuickAssignScriptDialog(
  script: ScriptEntity,
  guests: List<GuestAppEntity>,
  onToggle: (GuestAppEntity) -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Column {
        Text("Gán kịch bản vào ứng dụng", style = MaterialTheme.typography.titleLarge)
        Text(
          text = script.name,
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
          color = MaterialTheme.colorScheme.primary
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        guests.forEach { app ->
          val checked = script.id in app.scriptIdSet
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onToggle(app) }
              .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Checkbox(checked = checked, onCheckedChange = { onToggle(app) })
            Column(modifier = Modifier.weight(1f)) {
              Text(app.appName, style = MaterialTheme.typography.titleSmall)
              Text(
                app.packageName,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) {
        Text("Xong")
      }
    }
  )
}

@Composable
private fun CreateScriptDialog(
  onCreate: (String, String, String) -> Unit,
  onDismiss: () -> Unit
) {
  var name by remember { mutableStateOf("hook_tuy_chinh.js") }
  var selectedTemplate by remember { mutableStateOf("Java Hook") }

  val templates = remember {
    mapOf(
      "Java Hook" to """
        Java.perform(function () {
          console.log('[Hook] Môi trường Java đã sẵn sàng');
          // const Target = Java.use('com.example.TargetClass');
        });
      """.trimIndent(),
      "Native C/C++" to """
        const sym = Module.findExportByName('libc.so', 'openat');
        if (sym) {
          Interceptor.attach(sym, {
            onEnter(args) {
              console.log('[Native] openat -> ' + args[1].readUtf8String());
            }
          });
        }
      """.trimIndent(),
      "IL2CPP Unity" to """
        Il2Cpp.perform(function () {
          console.log('[IL2CPP] Unity ' + Il2Cpp.unityVersion);
        });
      """.trimIndent()
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Tạo kịch bản JS mới", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Tên tệp (.js)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("create_script_name_input")
        )
        Text("Khung mẫu khởi đầu", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          templates.keys.forEach { key ->
            FilterChip(
              selected = selectedTemplate == key,
              onClick = { selectedTemplate = key },
              label = { Text(key, style = MaterialTheme.typography.labelSmall) }
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val category = when (selectedTemplate) {
            "IL2CPP Unity" -> "IL2CPP"
            "Native C/C++" -> "Native"
            else -> "Tùy chỉnh"
          }
          onCreate(name.ifBlank { "kich_ban_moi.js" }, category, templates[selectedTemplate].orEmpty())
        },
        modifier = Modifier.testTag("confirm_create_script_button")
      ) {
        Text("Tạo & Soạn thảo")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Hủy")
      }
    }
  )
}
