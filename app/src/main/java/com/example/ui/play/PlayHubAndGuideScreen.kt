package com.example.ui.play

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.data.firebase.LinkedGameProfile
import com.example.ui.FridaBoxUiState
import com.example.ui.auth.performGoogleSignIn
import com.example.ui.components.TelemetryBadge
import com.example.ui.guide.GuideAndSummaryContent
import com.example.ui.theme.LocalFridaSemanticColors
import kotlinx.coroutines.launch

enum class HubSubTab {
  CH_PLAY,
  GUIDE_SUMMARY
}

@Composable
fun PlayHubAndGuideScreen(
  selectedSubTab: HubSubTab,
  onSelectSubTab: (HubSubTab) -> Unit,
  isSignedIn: Boolean,
  uiState: FridaBoxUiState,
  playState: PlayAccountUiState?,
  userEmail: String,
  onUpdateProfile: (gamerTag: String, autoConnect: Boolean, syncSaves: Boolean) -> Unit,
  onLinkGame: (gameName: String, packageName: String, notes: String, autoLink: Boolean) -> Unit,
  onToggleGameStatus: (LinkedGameProfile) -> Unit,
  onToggleGameAutoLink: (LinkedGameProfile, Boolean) -> Unit,
  onLaunchLinkedGame: (LinkedGameProfile) -> Unit,
  onUnlinkGame: (LinkedGameProfile) -> Unit,
  onSignOut: () -> Unit,
  onJumpToWorkspace: () -> Unit,
  onJumpToScripts: () -> Unit,
  onJumpToGadgets: () -> Unit,
  onToggleTheme: () -> Unit,
  onReplayOnboarding: () -> Unit,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  val linkedCount = (playState as? PlayAccountUiState.Ready)?.linkedGames?.size ?: 0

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
          text = if (selectedSubTab == HubSubTab.CH_PLAY) "Tài khoản CH Play (Tùy chọn)" else "Hướng dẫn & Tóm tắt",
          style = MaterialTheme.typography.headlineMedium
        )
        Text(
          text = if (selectedSubTab == HubSubTab.CH_PLAY) {
            if (isSignedIn) "Đã kết nối Google / CH Play để đồng bộ game khi chơi"
            else "Không bắt buộc đăng nhập — chỉ kết nối khi bạn cần đồng bộ tài khoản CH Play"
          } else {
            "Tóm tắt toàn bộ tính năng GemN, AI AntiGem No-Root và quy trình sử dụng"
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
            selected = selectedSubTab == HubSubTab.CH_PLAY,
            onClick = { onSelectSubTab(HubSubTab.CH_PLAY) },
            leadingIcon = {
              Icon(Icons.Rounded.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            label = {
              Text(if (isSignedIn) "CH Play ($linkedCount)" else "CH Play (Tùy chọn)")
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("subtab_ch_play")
          )
          FilterChip(
            selected = selectedSubTab == HubSubTab.GUIDE_SUMMARY,
            onClick = { onSelectSubTab(HubSubTab.GUIDE_SUMMARY) },
            leadingIcon = {
              Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            label = { Text("Tóm tắt & Hướng dẫn") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("subtab_guide_summary")
          )
        }
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (selectedSubTab) {
        HubSubTab.CH_PLAY -> {
          if (!isSignedIn || playState == null) {
            OptionalChPlaySignInCard()
          } else {
            PlayAccountTabContent(
              playState = playState,
              userEmail = userEmail,
              workspaceApps = uiState.guestApps,
              onUpdateProfile = onUpdateProfile,
              onLinkGame = onLinkGame,
              onToggleGameStatus = onToggleGameStatus,
              onToggleGameAutoLink = onToggleGameAutoLink,
              onLaunchLinkedGame = onLaunchLinkedGame,
              onUnlinkGame = onUnlinkGame,
              onSignOut = onSignOut
            )
          }
        }

        HubSubTab.GUIDE_SUMMARY -> {
          GuideAndSummaryContent(
            uiState = uiState,
            linkedGamesCount = linkedCount,
            onJumpToWorkspace = onJumpToWorkspace,
            onJumpToPlayTab = { onSelectSubTab(HubSubTab.CH_PLAY) },
            onJumpToScripts = onJumpToScripts,
            onJumpToGadgets = onJumpToGadgets,
            onToggleTheme = onToggleTheme,
            onReplayOnboarding = onReplayOnboarding
          )
        }
      }
    }
  }
}

@Composable
private fun OptionalChPlaySignInCard() {
  val context = LocalContext.current
  val semantic = LocalFridaSemanticColors.current
  val coroutineScope = rememberCoroutineScope()
  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      item(key = "optional_chplay_card") {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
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
                TelemetryBadge(
                  text = "KHÔNG BẮT BUỘC",
                  containerColor = semantic.computerContainer,
                  contentColor = semantic.computer,
                  monospace = true
                )
                Spacer(Modifier.height(4.dp))
                Text(
                  text = "Kết nối tài khoản CH Play khi chơi game",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
              }
            }

            Text(
              text = "Bạn vẫn dùng toàn bộ tính năng GemN (Không gian APK, Kịch bản JS, Gadget 17.x, Trợ lý AI Gemini và Máy chủ AntiGem No-Root) bình thường mà không cần đăng nhập. Chỉ cần đăng nhập Google / CH Play tại đây nếu muốn lưu hồ sơ Gamer Tag và tự động liên kết game trên đám mây.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = semantic.running, modifier = Modifier.size(18.dp))
              Text(
                text = "Tự động gắn hồ sơ & đếm phiên chơi mỗi khi khởi chạy game đã liên kết",
                style = MaterialTheme.typography.labelMedium
              )
            }

            if (errorMessage != null) {
              Surface(
                color = semantic.errorContainer,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = errorMessage ?: "",
                  style = MaterialTheme.typography.bodySmall,
                  modifier = Modifier.padding(10.dp)
                )
              }
            }

            Button(
              onClick = {
                if (isLoading) return@Button
                errorMessage = null
                isLoading = true
                coroutineScope.launch {
                  val res = performGoogleSignIn(context)
                  isLoading = false
                  res.onFailure { err ->
                    if (err !is GetCredentialCancellationException) {
                      errorMessage = "Đăng nhập Google / CH Play chưa thành công: ${err.localizedMessage ?: "Vui lòng thử lại."}"
                    }
                  }
                }
              },
              enabled = !isLoading,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("optional_google_sign_in_button")
            ) {
              if (isLoading) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text("Đang kết nối CH Play…")
              } else {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Đăng nhập Google / CH Play (Tùy chọn)")
              }
            }
          }
        }
      }
    }
  }
}
