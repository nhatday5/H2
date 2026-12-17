package com.example.ui.play

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.LinkedGameProfile
import com.example.data.local.GuestAppEntity
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors

@Composable
fun PlayAccountTabContent(
  playState: PlayAccountUiState,
  userEmail: String,
  workspaceApps: List<GuestAppEntity>,
  onUpdateProfile: (gamerTag: String, autoConnect: Boolean, syncSaves: Boolean) -> Unit,
  onLinkGame: (gameName: String, packageName: String, notes: String, autoLink: Boolean) -> Unit,
  onToggleGameStatus: (LinkedGameProfile) -> Unit,
  onToggleGameAutoLink: (LinkedGameProfile, Boolean) -> Unit,
  onLaunchLinkedGame: (LinkedGameProfile) -> Unit,
  onUnlinkGame: (LinkedGameProfile) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  var showEditProfileDialog by remember { mutableStateOf(false) }
  var showLinkGameDialog by remember { mutableStateOf(false) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    when (playState) {
      is PlayAccountUiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            CircularProgressIndicator()
            Text(
              text = "Đang đồng bộ hồ sơ tài khoản CH Play…",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      is PlayAccountUiState.Error -> {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
          contentAlignment = Alignment.Center
        ) {
          Surface(
            color = semantic.errorContainer,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
            modifier = Modifier.widthIn(max = 520.dp)
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Text("Lỗi đồng bộ CH Play", style = MaterialTheme.typography.titleMedium)
              Text(playState.message, style = MaterialTheme.typography.bodySmall)
              OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("play_error_sign_out_button")
              ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Đăng xuất & đăng nhập lại")
              }
            }
          }
        }
      }

      is PlayAccountUiState.Ready -> {
        val profile = playState.profile
        val linkedGames = playState.linkedGames

        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          // Connected Google / CH Play Account Card
          item(key = "play_account_card") {
            Surface(
              color = MaterialTheme.colorScheme.surface,
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, semantic.running.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .size(46.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .background(semantic.runningContainer),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.SportsEsports,
                      contentDescription = null,
                      tint = semantic.running,
                      modifier = Modifier.size(26.dp)
                    )
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      Text(
                        text = profile?.gamerTag?.ifBlank { "GemN Player" } ?: "GemN Player",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      TelemetryBadge(
                        text = "CH PLAY",
                        containerColor = semantic.runningContainer,
                        contentColor = semantic.running,
                        icon = Icons.Rounded.VerifiedUser,
                        monospace = true
                      )
                    }
                    Text(
                      text = profile?.email?.ifBlank { userEmail } ?: userEmail,
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  IconButton(
                    onClick = { showEditProfileDialog = true },
                    modifier = Modifier.testTag("edit_gamer_tag_button")
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Edit,
                      contentDescription = "Chỉnh sửa tên người chơi CH Play",
                      tint = MaterialTheme.colorScheme.primary
                    )
                  }
                }

                HorizontalDivider(color = semantic.cardBorder)

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Tự động kết nối CH Play khi chơi game",
                      style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                      text = "Tự động gắn tài khoản và đồng bộ phiên chơi mỗi khi khởi chạy game trong GemN.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  Switch(
                    checked = profile?.autoConnectGames ?: true,
                    onCheckedChange = { checked ->
                      onUpdateProfile(
                        profile?.gamerTag ?: "GemN Player",
                        checked,
                        profile?.syncCloudSaves ?: true
                      )
                    },
                    modifier = Modifier.testTag("auto_connect_games_switch")
                  )
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Đồng bộ tiến trình & hồ sơ đám mây",
                      style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                      text = "Lưu cấu hình liên kết game và bộ đếm phiên chơi an toàn trên đám mây Google.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  Switch(
                    checked = profile?.syncCloudSaves ?: true,
                    onCheckedChange = { checked ->
                      onUpdateProfile(
                        profile?.gamerTag ?: "GemN Player",
                        profile?.autoConnectGames ?: true,
                        checked
                      )
                    },
                    modifier = Modifier.testTag("sync_cloud_saves_switch")
                  )
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Button(
                    onClick = { showLinkGameDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                      .weight(1f)
                      .testTag("link_game_chplay_button")
                  ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Liên kết Game mới")
                  }
                  OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.testTag("sign_out_chplay_button")
                  ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Đăng xuất")
                  }
                }
              }
            }
          }

          // Linked Games Section Header
          item(key = "linked_games_header") {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column {
                Text(
                  text = "Game đã kết nối CH Play (${linkedGames.size})",
                  style = MaterialTheme.typography.titleMedium
                )
                Text(
                  text = "Quản lý từng tựa game và bấm Chơi để đồng bộ tài khoản",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }

          if (linkedGames.isEmpty()) {
            item(key = "empty_linked_games") {
              Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier.padding(18.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.CloudDone,
                      contentDescription = null,
                      tint = semantic.computer
                    )
                    Text(
                      text = "Chưa có tựa game nào được liên kết",
                      style = MaterialTheme.typography.titleSmall
                    )
                  }
                  Text(
                    text = "Nhấn \"Liên kết Game mới\" để chọn game từ Không gian GemN hoặc nhập mã gói (package name) của tựa game bạn chơi để tự động kết nối tài khoản CH Play.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          } else {
            items(linkedGames, key = { it.id }) { game ->
              LinkedGameCard(
                game = game,
                onToggleStatus = { onToggleGameStatus(game) },
                onToggleAutoLink = { enabled -> onToggleGameAutoLink(game, enabled) },
                onLaunch = { onLaunchLinkedGame(game) },
                onUnlink = { onUnlinkGame(game) }
              )
            }
          }
        }

        if (showEditProfileDialog) {
          EditGamerProfileDialog(
            currentTag = profile?.gamerTag ?: "GemN Player",
            onSave = { newTag ->
              onUpdateProfile(
                newTag,
                profile?.autoConnectGames ?: true,
                profile?.syncCloudSaves ?: true
              )
              showEditProfileDialog = false
            },
            onDismiss = { showEditProfileDialog = false }
          )
        }

        if (showLinkGameDialog) {
          LinkGameDialog(
            workspaceApps = workspaceApps,
            alreadyLinkedPackages = linkedGames.map { it.packageName }.toSet(),
            onLink = { name, pkg, notes, autoLink ->
              onLinkGame(name, pkg, notes, autoLink)
              showLinkGameDialog = false
            },
            onDismiss = { showLinkGameDialog = false }
          )
        }
      }
    }
  }
}

@Composable
private fun LinkedGameCard(
  game: LinkedGameProfile,
  onToggleStatus: () -> Unit,
  onToggleAutoLink: (Boolean) -> Unit,
  onLaunch: () -> Unit,
  onUnlink: () -> Unit
) {
  val semantic = LocalFridaSemanticColors.current
  val isConnected = game.status == LinkedGameProfile.STATUS_CONNECTED

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(
      1.dp,
      if (isConnected) semantic.running.copy(alpha = 0.45f) else semantic.cardBorder
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("linked_game_card_${game.id}")
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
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
              text = game.gameName,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            TelemetryBadge(
              text = if (isConnected) "ĐANG KẾT NỐI" else "TẠM NGẮT",
              containerColor = if (isConnected) semantic.runningContainer else semantic.pausedContainer,
              contentColor = if (isConnected) semantic.running else semantic.paused,
              monospace = true
            )
          }
          Spacer(Modifier.height(2.dp))
          Text(
            text = "${game.packageName} • ${game.sessionCount} phiên chơi",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(
          onClick = onUnlink,
          modifier = Modifier.testTag("unlink_game_${game.id}")
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Hủy liên kết ${game.gameName}",
            tint = semantic.error
          )
        }
      }

      if (game.notes.isNotBlank()) {
        Text(
          text = game.notes,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "Tự động gắn CH Play khi mở game",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Switch(
          checked = game.autoLinkEnabled,
          onCheckedChange = onToggleAutoLink
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Button(
          onClick = onLaunch,
          enabled = isConnected,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("launch_linked_game_${game.id}")
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("Chơi & Đồng bộ")
        }
        OutlinedButton(
          onClick = onToggleStatus,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.testTag("toggle_linked_game_${game.id}")
        ) {
          Icon(
            imageVector = if (isConnected) Icons.Rounded.LinkOff else Icons.Rounded.Link,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
          )
          Spacer(Modifier.width(4.dp))
          Text(if (isConnected) "Tạm ngắt" else "Kết nối lại")
        }
      }
    }
  }
}

@Composable
private fun EditGamerProfileDialog(
  currentTag: String,
  onSave: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var tag by remember { mutableStateOf(currentTag) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Tên người chơi CH Play", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Tên hiển thị (Gamer Tag) gắn với hồ sơ Google Play trong GemN (2–32 ký tự).",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
          value = tag,
          onValueChange = { if (it.length <= 32) tag = it },
          label = { Text("Gamer Tag") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("gamer_tag_input")
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(tag) },
        enabled = tag.trim().length >= 2,
        modifier = Modifier.testTag("save_gamer_tag_button")
      ) {
        Text("Lưu tên")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Hủy") }
    }
  )
}

@Composable
private fun LinkGameDialog(
  workspaceApps: List<GuestAppEntity>,
  alreadyLinkedPackages: Set<String>,
  onLink: (gameName: String, packageName: String, notes: String, autoLink: Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  var gameName by remember { mutableStateOf("") }
  var packageName by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }
  var autoLink by remember { mutableStateOf(true) }

  val availableGuests = remember(workspaceApps, alreadyLinkedPackages) {
    workspaceApps.filter { it.packageName !in alreadyLinkedPackages }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Liên kết Game với CH Play", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (availableGuests.isNotEmpty()) {
          Text(
            text = "Chọn nhanh từ Không gian GemN:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            availableGuests.take(4).forEach { guest ->
              Surface(
                color = MaterialTheme.colorScheme.background,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    gameName = guest.appName
                    packageName = guest.packageName
                  }
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(guest.appName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                      guest.packageName,
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  FilterChip(
                    selected = packageName == guest.packageName,
                    onClick = {
                      gameName = guest.appName
                      packageName = guest.packageName
                    },
                    label = { Text("Chọn") }
                  )
                }
              }
            }
          }
        }

        OutlinedTextField(
          value = gameName,
          onValueChange = { if (it.length <= 80) gameName = it },
          label = { Text("Tên game (VD: Liên Quân Mobile)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("link_game_name_input")
        )
        OutlinedTextField(
          value = packageName,
          onValueChange = { if (it.length <= 140) packageName = it },
          label = { Text("Mã gói APK (VD: com.garena.game.kgvn)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("link_game_package_input")
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { if (it.length <= 300) notes = it },
          label = { Text("Ghi chú (tùy chọn — server, cấu hình...)") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text("Tự động kết nối khi khởi chạy", style = MaterialTheme.typography.bodySmall)
          Switch(checked = autoLink, onCheckedChange = { autoLink = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onLink(gameName, packageName, notes, autoLink) },
        enabled = gameName.trim().isNotEmpty() && packageName.trim().length >= 3,
        modifier = Modifier.testTag("confirm_link_game_button")
      ) {
        Text("Liên kết ngay")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Hủy") }
    }
  )
}
