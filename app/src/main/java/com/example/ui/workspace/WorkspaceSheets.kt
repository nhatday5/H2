package com.example.ui.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.GuestAppEntity
import com.example.data.local.ScriptEntity
import com.example.data.model.ActiveSessionInfo
import com.example.data.model.InstalledAppCandidate
import com.example.data.model.SessionState
import com.example.ui.components.AppIconAvatar
import com.example.ui.components.CopyableCommandCard
import com.example.ui.components.StatusPulseDot
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloneInstalledAppSheet(
  candidates: List<InstalledAppCandidate>,
  isLoading: Boolean,
  onClone: (InstalledAppCandidate) -> Unit,
  onDismiss: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var query by remember { mutableStateOf("") }
  var arm64Only by remember { mutableStateOf(false) }

  val filtered = remember(candidates, query, arm64Only) {
    candidates.filter { app ->
      val matchesQuery = query.isBlank() ||
        app.appName.contains(query, ignoreCase = true) ||
        app.packageName.contains(query, ignoreCase = true)
      val matchesAbi = !arm64Only || app.isArm64Supported
      matchesQuery && matchesAbi
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        text = "Nhân bản ứng dụng đã cài",
        style = MaterialTheme.typography.headlineSmall
      )
      Text(
        text = "Quét các ứng dụng đang có trên máy, đọc số lượng DEX/.so và tạo bản sao lưu riêng kèm xác thực SHA-256.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Lọc theo tên ứng dụng hoặc package ID…") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("clone_search_input")
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Checkbox(
          checked = arm64Only,
          onCheckedChange = { arm64Only = it }
        )
        Text(
          text = "Chỉ hiện ứng dụng tương thích ARM64 / DEX thuần",
          style = MaterialTheme.typography.bodySmall
        )
      }

      if (isLoading) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
          contentAlignment = Alignment.Center
        ) {
          CircularProgressIndicator()
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(filtered, key = { it.packageName }) { item ->
            Surface(
              color = MaterialTheme.colorScheme.background,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, semantic.cardBorder),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                AppIconAvatar(
                  packageName = item.packageName,
                  appName = item.appName,
                  apkPath = item.sourceApkPath,
                  size = 44.dp,
                  cornerRadius = 11.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Text(
                    text = item.appName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = item.packageName,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TelemetryBadge(
                      text = if (item.isArm64Supported) "ARM64" else "Khác ARM64",
                      containerColor = if (item.isArm64Supported) semantic.runningContainer else semantic.pausedContainer,
                      contentColor = if (item.isArm64Supported) semantic.running else semantic.paused,
                      monospace = true
                    )
                    TelemetryBadge(
                      text = "${item.dexCount} DEX • ${item.nativeLibCount} .so",
                      containerColor = MaterialTheme.colorScheme.surfaceVariant,
                      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                      monospace = true
                    )
                  }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                  onClick = { onClone(item) },
                  enabled = !item.alreadyImported,
                  shape = RoundedCornerShape(10.dp),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                  modifier = Modifier.testTag("clone_item_${item.packageName}")
                ) {
                  Text(
                    text = if (item.alreadyImported) "Đã thêm" else "Nhân bản",
                    maxLines = 1
                  )
                }
              }
            }
          }
        }
      }
      Spacer(Modifier.height(10.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestDetailSheet(
  app: GuestAppEntity,
  scripts: List<ScriptEntity>,
  onToggleScript: (Long) -> Unit,
  onUpdatePort: (Int) -> Unit,
  onInspectComposedAgent: () -> Unit,
  onCopyText: (String, String) -> Unit,
  onRemoveGuest: () -> Unit,
  onDismiss: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var portInput by remember(app.loopbackPort) { mutableStateOf(app.loopbackPort.toString()) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        AppIconAvatar(
          packageName = app.packageName,
          appName = app.appName,
          apkPath = app.privateStoragePath,
          size = 48.dp,
          cornerRadius = 12.dp
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = app.appName,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "${app.packageName} • v${app.versionName}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      // Deep APK Inspector Metrics Grid
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Phân tích cấu trúc APK",
          style = MaterialTheme.typography.titleSmall
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          ApkMetricTile("Dung lượng", app.formattedSizeMb, Modifier.weight(1f))
          ApkMetricTile("Tệp DEX", "${app.dexCount}", Modifier.weight(1f))
          ApkMetricTile("Thư viện .so", "${app.nativeLibCount}", Modifier.weight(1f))
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          ApkMetricTile("Quyền khai báo", "${app.permissionCount}", Modifier.weight(1f))
          ApkMetricTile("Target SDK", if (app.targetSdk > 0) "API ${app.targetSdk}" else "—", Modifier.weight(1f))
          ApkMetricTile(
            label = "Debuggable",
            value = if (app.isDebuggable) "Bật" else "Tắt",
            modifier = Modifier.weight(1f),
            highlightColor = if (app.isDebuggable) semantic.running else null
          )
        }
      }

      HorizontalDivider(color = semantic.cardBorder)

      // Attached Scripts multi-select
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Kịch bản gán cho chế độ Tại máy",
            style = MaterialTheme.typography.titleSmall
          )
          TextButton(onClick = onInspectComposedAgent) {
            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Xem Agent ghép")
          }
        }

        scripts.forEach { script ->
          val checked = script.id in app.scriptIdSet
          Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
              1.dp,
              if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else semantic.cardBorder
            ),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Checkbox(
                checked = checked,
                onCheckedChange = { onToggleScript(script.id) }
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = script.name,
                  style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                )
                Text(
                  text = "${script.category} • ${script.sourceLabel}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }

      HorizontalDivider(color = semantic.cardBorder)

      // Computer Mode loopback port config
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "Cổng Loopback cho chế độ Máy tính", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
          value = portInput,
          onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(5)
            portInput = digits
            digits.toIntOrNull()?.let { port ->
              if (port in 1024..65535) onUpdatePort(port)
            }
          },
          label = { Text("Cổng TCP (1024–65535)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }

      HorizontalDivider(color = semantic.cardBorder)

      // Progressive Disclosure: Integrity & Storage Metadata
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.VerifiedUser,
            contentDescription = null,
            tint = semantic.running,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = "Toàn vẹn APK & Bộ nhớ riêng",
            style = MaterialTheme.typography.titleSmall
          )
        }

        CopyableCommandCard(
          label = "Mã băm SHA-256 (Khớp byte-for-byte)",
          command = app.sha256After,
          onCopy = { onCopyText("mã băm SHA-256", app.sha256After) },
          testTagName = "copy_sha256_${app.packageName}"
        )

        Surface(
          color = MaterialTheme.colorScheme.background,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Text(
              text = "Nguồn: ${app.parsedSource.label} • Gói tách (Split): ${app.splitCount}",
              style = MaterialTheme.typography.bodySmall
            )
            Text(
              text = "Kiến trúc ABI: ${app.detectedAbis}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
              text = "Lưu tại: ${app.privateStoragePath}",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      OutlinedButton(
        onClick = {
          onRemoveGuest()
          onDismiss()
        },
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.error),
        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("remove_guest_button")
      ) {
        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Gỡ ứng dụng khỏi Không gian")
      }
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
private fun ApkMetricTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  highlightColor: Color? = null
) {
  val semantic = LocalFridaSemanticColors.current
  Surface(
    color = MaterialTheme.colorScheme.background,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, semantic.cardBorder),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall.copy(
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold
        ),
        color = highlightColor ?: MaterialTheme.colorScheme.onSurface,
        maxLines = 1
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComputerAttachSheet(
  session: ActiveSessionInfo,
  onCopyCommand: (String, String) -> Unit,
  onMarkAttached: () -> Unit,
  onStopSession: () -> Unit,
  onDismiss: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var elapsedSec by remember(session.startedAtMillis) {
    mutableLongStateOf(((System.currentTimeMillis() - session.startedAtMillis) / 1000L).coerceAtLeast(0L))
  }

  LaunchedEffect(session.startedAtMillis, session.state) {
    while (session.state == SessionState.PAUSED_WAITING_ATTACH) {
      elapsedSec = ((System.currentTimeMillis() - session.startedAtMillis) / 1000L).coerceAtLeast(0L)
      delay(1000L)
    }
  }

  val formattedTimer = "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
  val adbForwardCmd = "adb forward tcp:${session.loopbackPort} tcp:${session.loopbackPort}"
  val fridaAttachCmd = "frida -H 127.0.0.1:${session.loopbackPort} -n Gadget"
  val fridaScriptCmd = "frida -H 127.0.0.1:${session.loopbackPort} -n Gadget -l agent.js"

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          StatusPulseDot(state = session.state)
          Text(
            text = if (session.state == SessionState.PAUSED_WAITING_ATTACH) {
              "Đang chờ Máy tính kết nối"
            } else {
              "Máy tính đã kết nối Frida"
            },
            style = MaterialTheme.typography.titleLarge
          )
        }
        TelemetryBadge(
          text = formattedTimer,
          containerColor = if (session.state == SessionState.PAUSED_WAITING_ATTACH) {
            semantic.pausedContainer
          } else {
            semantic.runningContainer
          },
          contentColor = if (session.state == SessionState.PAUSED_WAITING_ATTACH) {
            semantic.paused
          } else {
            semantic.running
          },
          monospace = true
        )
      }

      Surface(
        color = semantic.pausedContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, semantic.paused.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top
        ) {
          Icon(
            imageVector = if (session.state == SessionState.RUNNING) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (session.state == SessionState.RUNNING) semantic.running else semantic.paused,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = "${session.appName} đang chủ động tạm dừng trước Application.onCreate() — ứng dụng KHÔNG bị treo. Hãy chuyển tiếp cổng ${session.loopbackPort} qua ADB rồi chạy lệnh Frida trên máy tính.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
      }

      CopyableCommandCard(
        label = "Bước 1 • Chuyển tiếp cổng ADB",
        command = adbForwardCmd,
        onCopy = { onCopyCommand("lệnh adb forward", adbForwardCmd) },
        testTagName = "copy_adb_forward"
      )

      CopyableCommandCard(
        label = "Bước 2 • Gắn phiên Frida tương tác",
        command = fridaAttachCmd,
        onCopy = { onCopyCommand("lệnh kết nối frida", fridaAttachCmd) },
        testTagName = "copy_frida_attach"
      )

      CopyableCommandCard(
        label = "Bước 2 (Tùy chọn) • Gắn kèm tệp kịch bản",
        command = fridaScriptCmd,
        onCopy = { onCopyCommand("lệnh frida kèm script", fridaScriptCmd) },
        testTagName = "copy_frida_script"
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (session.state == SessionState.PAUSED_WAITING_ATTACH) {
          Button(
            onClick = onMarkAttached,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = semantic.running,
              contentColor = MaterialTheme.colorScheme.onTertiary
            ),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("mark_attached_button")
          ) {
            Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Đã kết nối")
          }
        }
        OutlinedButton(
          onClick = onStopSession,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.error),
          border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("stop_computer_session_button")
        ) {
          Text("Dừng phiên")
        }
      }

      Spacer(Modifier.height(10.dp))
    }
  }
}

@Composable
fun OnboardingDialog(
  onComplete: () -> Unit,
  onOpenFullGuide: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  AlertDialog(
    onDismissRequest = onComplete,
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Image(
          painter = painterResource(id = R.drawable.img_workspace_hero_1797539678443),
          contentDescription = "Hình minh họa chào mừng GemN",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(12.dp))
        )
        Text(
          text = "Chào mừng đến với GemN",
          style = MaterialTheme.typography.headlineSmall
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "Không gian nghiên cứu bảo mật Android hỗ trợ phân tích động bằng Frida Gadget không cần Root hay đóng gói lại APK.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ModeExplainerRow(
          badge = "Tại máy",
          badgeBg = MaterialTheme.colorScheme.primaryContainer,
          badgeFg = MaterialTheme.colorScheme.primary,
          desc = "Soạn thảo & ghép nhiều kịch bản JS + cầu nối Java/IL2CPP ngay trên điện thoại."
        )
        ModeExplainerRow(
          badge = "Máy tính",
          badgeBg = semantic.computerContainer,
          badgeFg = semantic.computer,
          desc = "Tạm dừng trước Application.onCreate() với lệnh ADB & Frida sao chép 1 chạm."
        )
        ModeExplainerRow(
          badge = "Sạch",
          badgeBg = MaterialTheme.colorScheme.surfaceVariant,
          badgeFg = MaterialTheme.colorScheme.onSurface,
          desc = "Khởi chạy ứng dụng gốc không gắn hook để đối chiếu hành vi chuẩn."
        )
        Text(
          text = "Phạm vi: Chỉ sử dụng cho nghiên cứu bảo mật được ủy quyền trên ứng dụng và thiết bị bạn sở hữu.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    },
    dismissButton = {
      TextButton(onClick = {
        onComplete()
        onOpenFullGuide()
      }) {
        Text("Xem hướng dẫn")
      }
    },
    confirmButton = {
      Button(
        onClick = onComplete,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag("onboarding_continue_button")
      ) {
        Text("Bắt đầu ngay")
      }
    }
  )
}

@Composable
private fun ModeExplainerRow(
  badge: String,
  badgeBg: Color,
  badgeFg: Color,
  desc: String
) {
  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    TelemetryBadge(
      text = badge,
      containerColor = badgeBg,
      contentColor = badgeFg,
      monospace = true
    )
    Text(
      text = desc,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
}
