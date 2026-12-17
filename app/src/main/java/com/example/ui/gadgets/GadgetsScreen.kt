package com.example.ui.gadgets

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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GadgetReleaseEntity
import com.example.data.model.SemVer
import com.example.ui.FridaBoxUiState
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors

private val JavaBridgeVersions = listOf("7.0.5", "7.0.2", "6.5.3")
private val Il2cppBridgeVersions = listOf("0.12.2", "0.11.4")

@Composable
fun GadgetsScreen(
  uiState: FridaBoxUiState,
  onSyncReleases: () -> Unit,
  onPinRelease: (String) -> Unit,
  onPinLatest17: () -> Unit,
  onOpenReleaseUrl: (String) -> Unit,
  onJavaBridgeToggle: (Boolean) -> Unit,
  onJavaBridgeVersionSelect: (String) -> Unit,
  onIl2cppBridgeToggle: (Boolean) -> Unit,
  onIl2cppBridgeVersionSelect: (String) -> Unit,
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
      item(key = "gadgets_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Gadget & Bridge",
              style = MaterialTheme.typography.headlineMedium
            )
            Text(
              text = "Kho phát hành chính thức frida/frida • Kiến trúc ${uiState.deviceAbi}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          OutlinedButton(
            onClick = onSyncReleases,
            enabled = !uiState.isSyncingGadgets,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.testTag("sync_frida_releases_button")
          ) {
            if (uiState.isSyncingGadgets) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
              )
            } else {
              Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text("Đồng bộ")
          }
        }
      }

      // Active Pinned Gadget Card
      item(key = "active_gadget_card") {
        val pinned = uiState.pinnedGadget
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Rounded.Memory,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = pinned?.let { "Đang ghim: Frida ${it.tagName}" } ?: "Chưa ghim phiên bản Gadget",
                  style = MaterialTheme.typography.titleMedium
                )
                Text(
                  text = pinned?.assetName ?: "Chọn một phiên bản bên dưới để ghim cho không gian GemN",
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              TelemetryBadge(
                text = uiState.deviceAbi,
                containerColor = semantic.computerContainer,
                contentColor = semantic.computer,
                monospace = true
              )
            }
          }
        }
      }

      // Contextual Runtime Bridges Card (Frida >= 17.0.0)
      item(key = "runtime_bridges_card") {
        val supported = uiState.bridgesSupportedByGadget
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Runtime Bridges (4.2)",
                  style = MaterialTheme.typography.titleMedium
                )
                Text(
                  text = "Tự động đóng gói vào Agent nội bộ cho kịch bản Java / Unity IL2CPP",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              TelemetryBadge(
                text = if (supported) "17+ SẴN SÀNG" else "ĐANG KHÓA",
                containerColor = if (supported) semantic.runningContainer else semantic.pausedContainer,
                contentColor = if (supported) semantic.running else semantic.paused,
                monospace = true
              )
            }

            if (!supported) {
              Surface(
                color = semantic.pausedContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.paused.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = semantic.paused,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = "Cần Frida Gadget ≥ 17.0.0 (đang ghim: ${uiState.pinnedGadget?.tagName ?: "chưa có"}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                  )
                  TextButton(
                    onClick = onPinLatest17,
                    modifier = Modifier.testTag("switch_to_frida_17_button")
                  ) {
                    Text("Ghim 17.x", color = semantic.paused)
                  }
                }
              }
            }

            // Contextual scope banner
            Surface(
              color = MaterialTheme.colorScheme.background,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
              ) {
                Icon(
                  imageVector = Icons.Rounded.Info,
                  contentDescription = null,
                  tint = semantic.computer,
                  modifier = Modifier.size(16.dp)
                )
                Text(
                  text = "Chỉ áp dụng cho chế độ Trên máy ở lần khởi chạy tiếp theo (không làm thay đổi tệp .js gốc hay phiên Máy tính đang mở).",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            // Java Bridge Row
            BridgeToggleRow(
              title = "Java Runtime Bridge",
              subtitle = "Cung cấp đối tượng Java toàn cục không cần import thủ công",
              enabled = uiState.bridgeConfig.javaBridgeEnabled,
              controlsEnabled = supported,
              selectedVersion = uiState.bridgeConfig.javaBridgeVersion,
              versions = JavaBridgeVersions,
              testTagPrefix = "java_bridge",
              onToggle = onJavaBridgeToggle,
              onSelectVersion = onJavaBridgeVersionSelect
            )

            HorizontalDivider(color = semantic.cardBorder)

            // IL2CPP Bridge Row
            BridgeToggleRow(
              title = "IL2CPP Runtime Bridge",
              subtitle = "Cung cấp đối tượng Il2Cpp toàn cục chuyên phân tích game Unity",
              enabled = uiState.bridgeConfig.il2cppBridgeEnabled,
              controlsEnabled = supported,
              selectedVersion = uiState.bridgeConfig.il2cppBridgeVersion,
              versions = Il2cppBridgeVersions,
              testTagPrefix = "il2cpp_bridge",
              onToggle = onIl2cppBridgeToggle,
              onSelectVersion = onIl2cppBridgeVersionSelect
            )
          }
        }
      }

      item(key = "catalog_heading") {
        Text(
          text = "Danh sách phiên bản frida/frida chính thức",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.padding(top = 4.dp)
        )
      }

      items(uiState.gadgetReleases, key = { it.tagName }) { release ->
        GadgetReleaseCard(
          release = release,
          onPin = { onPinRelease(release.tagName) },
          onOpenUrl = { onOpenReleaseUrl(release.htmlUrl) }
        )
      }
    }
  }
}

@Composable
private fun BridgeToggleRow(
  title: String,
  subtitle: String,
  enabled: Boolean,
  controlsEnabled: Boolean,
  selectedVersion: String,
  versions: List<String>,
  testTagPrefix: String,
  onToggle: (Boolean) -> Unit,
  onSelectVersion: (String) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .alpha(if (controlsEnabled) 1f else 0.5f),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall)
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Switch(
        checked = enabled && controlsEnabled,
        onCheckedChange = onToggle,
        enabled = controlsEnabled,
        modifier = Modifier.testTag("${testTagPrefix}_switch")
      )
    }

    if (enabled && controlsEnabled) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Bản ghim:",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        versions.forEach { ver ->
          FilterChip(
            selected = selectedVersion == ver,
            onClick = { onSelectVersion(ver) },
            label = {
              Text(
                text = "v$ver",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
              )
            }
          )
        }
      }
    }
  }
}

@Composable
private fun GadgetReleaseCard(
  release: GadgetReleaseEntity,
  onPin: () -> Unit,
  onOpenUrl: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  val supportsBridges = SemVer.parse(release.tagName)?.supportsRuntimeBridges() == true
  val sizeMb = "%.1f MB".format(release.assetSizeBytes / (1024.0 * 1024.0))

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(
      1.dp,
      if (release.isPinned) MaterialTheme.colorScheme.primary else semantic.cardBorder
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("gadget_release_${release.tagName}")
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
              text = release.releaseName,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            TelemetryBadge(
              text = if (supportsBridges) "Hỗ trợ Bridge 17+" else "Bản cũ 16.x",
              containerColor = if (supportsBridges) semantic.runningContainer else MaterialTheme.colorScheme.surfaceVariant,
              contentColor = if (supportsBridges) semantic.running else MaterialTheme.colorScheme.onSurfaceVariant,
              monospace = true
            )
          }
          Spacer(Modifier.height(2.dp))
          Text(
            text = "${release.assetName} • $sizeMb",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        IconButton(
          onClick = onOpenUrl,
          modifier = Modifier.testTag("open_release_${release.tagName}")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = "Mở trang phát hành GitHub ${release.tagName}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
      ) {
        if (release.isPinned) {
          TelemetryBadge(
            text = "ĐANG GHIM SỬ DỤNG",
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
            icon = Icons.Rounded.CheckCircle,
            monospace = true
          )
        } else {
          Button(
            onClick = onPin,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .height(40.dp)
              .testTag("pin_gadget_${release.tagName}")
          ) {
            Text("Ghim bản này", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}
