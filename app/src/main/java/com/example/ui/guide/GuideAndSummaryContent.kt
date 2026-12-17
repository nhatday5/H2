package com.example.ui.guide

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.FridaBoxUiState
import com.example.ui.components.TelemetryBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors

private data class GuideStep(
  val number: String,
  val title: String,
  val description: String,
  val actionLabel: String
)

private data class FaqEntry(
  val question: String,
  val answer: String
)

private val GuideSteps = listOf(
  GuideStep(
    number = "1",
    title = "Thêm ứng dụng / game vào Không gian GemN",
    description = "Mở tab Không gian, nhấn \"Nhập APK\" để phân tích tệp APK từ bộ nhớ hoặc \"Nhân bản App\" để chọn game/ứng dụng đã cài trên máy. GemN tự động quét sâu cấu trúc APK (DEX, thư viện .so, ABI, Target SDK, quyền).",
    actionLabel = "Mở Không gian"
  ),
  GuideStep(
    number = "2",
    title = "Liên kết tài khoản CH Play cho game của bạn",
    description = "Chuyển sang mục CH Play Game, bấm \"Liên kết Game mới\" và bật \"Tự động kết nối CH Play khi chơi game\". Khi bạn khởi chạy game trong GemN, hồ sơ CH Play sẽ tự động đồng bộ phiên chơi lên đám mây.",
    actionLabel = "Cài đặt CH Play"
  ),
  GuideStep(
    number = "3",
    title = "Chọn hoặc soạn thảo kịch bản JavaScript",
    description = "Vào tab Kịch bản để dùng 6 mẫu phân tích tiếng Việt có sẵn (SSL Pinning, Activity, Cipher, IL2CPP, Native, Debug) hoặc viết script riêng với bộ kiểm lỗi cú pháp trực tiếp, Hoàn tác/Làm lại và gán nhanh cho nhiều app.",
    actionLabel = "Mở Kho Kịch bản"
  ),
  GuideStep(
    number = "4",
    title = "Ghim Frida Gadget 17.x, bật Bridge & theo dõi Console",
    description = "Trong tab Gadget, ghim phiên bản Frida Gadget 17.x phù hợp ABI thiết bị để mở khóa Java & IL2CPP Runtime Bridge. Khi chạy ứng dụng, chạm nút Console nổi bất cứ lúc nào để lọc, tìm kiếm, ping kiểm tra hoặc xuất log.",
    actionLabel = "Mở Tab Gadget"
  )
)

private val FaqEntries = listOf(
  FaqEntry(
    question = "GemN hoạt động có cần quyền Root hay đóng gói lại APK không?",
    answer = "Không. GemN tổ chức không gian nghiên cứu & phân tích động theo từng ứng dụng (per-app workspace) với Frida Gadget, giúp giữ nguyên tệp APK gốc và quản lý cấu hình tách biệt rõ ràng."
  ),
  FaqEntry(
    question = "Có bắt buộc phải đăng nhập tài khoản CH Play để dùng GemN không?",
    answer = "Hoàn toàn KHÔNG bắt buộc. Bạn có thể mở và dùng ngay Không gian APK, Kho Kịch bản JS, Gadget 17.x, Trợ lý AI Gemini và Máy chủ AntiGem No-Root mà không cần đăng nhập. Chỉ đăng nhập Google / CH Play khi bạn muốn đồng bộ hồ sơ game thủ lên đám mây."
  ),
  FaqEntry(
    question = "Làm sao cắm AI & AntiGem (No-Root) sâu vào GemN?",
    answer = "Mở tab AI Bridge → AntiGem: GemN tự chạy sẵn máy chủ MCP cục bộ thuần userland tại http://127.0.0.1:1248/mcp (không cần Root). Bạn chỉ cần sao chép mcp.json hoặc SKILL.md dán vào AntiGem (antigem/antigem) để Antigravity, Claude Code, OpenCode hoặc Codex điều khiển trực tiếp 6 công cụ của GemN, đồng thời GemN có thể quét 3 cổng 1244/1245/1246 của AntiGem và chat trực tiếp với Gemini AI đọc sống toàn bộ APK & Console."
  ),
  FaqEntry(
    question = "Khác biệt giữa 3 chế độ Trên máy, Máy tính và Mở thường là gì?",
    answer = "• Trên máy: Tự động tổng hợp kịch bản JS đã gán kèm Runtime Bridge (Java / IL2CPP) và chạy ngay trên thiết bị.\n• Máy tính: Tạm dừng khi khởi chạy và hiển thị lệnh adb forward + frida -H 127.0.0.1:<port> -n Gadget để kết nối từ PC.\n• Mở thường: Khởi chạy ứng dụng sạch không gắn script để so sánh hành vi gốc."
  ),
  FaqEntry(
    question = "Tại sao mục Runtime Bridge bị khóa khi tôi chọn Frida 16.x?",
    answer = "Runtime Bridges (Java & IL2CPP Bridge tích hợp sẵn) chỉ hỗ trợ từ Frida Gadget 17.0.0 trở lên. Bạn chỉ cần nhấn \"Ghim bản 17.x\" ở tab Gadget để kích hoạt ngay."
  ),
  FaqEntry(
    question = "Cách xuất kịch bản .js hoặc toàn bộ nhật ký Console?",
    answer = "Trong tab Kịch bản, nhấn biểu tượng Tải xuống trên mỗi thẻ để xuất tệp .js. Trong bảng Console nổi, nhấn biểu tượng Xuất log để lưu tệp .txt thông qua trình chọn tệp chuẩn của Android (không cần cấp quyền bộ nhớ rộng)."
  )
)

@Composable
fun GuideAndSummaryContent(
  uiState: FridaBoxUiState,
  linkedGamesCount: Int,
  onJumpToWorkspace: () -> Unit,
  onJumpToPlayTab: () -> Unit,
  onJumpToScripts: () -> Unit,
  onJumpToGadgets: () -> Unit,
  onToggleTheme: () -> Unit,
  onReplayOnboarding: () -> Unit,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  var expandedFaqIndex by remember { mutableStateOf<Int?>(0) }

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
      // Hero Summary Card
      item(key = "app_summary_hero") {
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
                .height(148.dp)
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_workspace_hero_1797539678443),
                contentDescription = "Tổng quan ứng dụng GemN",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
              )
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(Color.Transparent, MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                    )
                  )
              )
              Column(
                modifier = Modifier
                  .align(Alignment.BottomStart)
                  .padding(14.dp)
              ) {
                TelemetryBadge(
                  text = "TÓM TẮT ỨNG DỤNG • GEMN 4.2",
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.primary,
                  monospace = true
                )
                Spacer(Modifier.height(4.dp))
                Text(
                  text = "GemN — Phân tích ứng dụng & Kết nối CH Play",
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
              }
            }

            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Text(
                text = "GemN là không gian làm việc tiếng Việt thế hệ mới tích hợp hai sức mạnh trong một ứng dụng: (1) quản lý phân tích động ứng dụng & game với Frida Gadget, Runtime Bridge 17.x, trình soạn thảo JS kiểm lỗi trực tiếp, phân tích sâu APK và Console nổi; (2) kết nối & đồng bộ tài khoản Google / CH Play khi chơi game trên đám mây.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )

              // Live 4-stat summary grid
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                SummaryMetricTile(
                  icon = Icons.Rounded.Apps,
                  label = "Ứng dụng",
                  value = uiState.guestApps.size.toString(),
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                  icon = Icons.Rounded.SportsEsports,
                  label = "Game CH Play",
                  value = linkedGamesCount.toString(),
                  tint = semantic.running,
                  modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                  icon = Icons.Rounded.Code,
                  label = "Kịch bản JS",
                  value = uiState.scripts.size.toString(),
                  tint = semantic.computer,
                  modifier = Modifier.weight(1f)
                )
                SummaryMetricTile(
                  icon = Icons.Rounded.Memory,
                  label = "Gadget",
                  value = uiState.pinnedGadget?.tagName ?: "--",
                  tint = semantic.paused,
                  modifier = Modifier.weight(1f)
                )
              }
            }
          }
        }
      }

      // 4-Step Interactive User Guide
      item(key = "guide_steps_heading") {
        Text(
          text = "Hướng dẫn sử dụng nhanh (4 bước)",
          style = MaterialTheme.typography.titleMedium
        )
      }

      itemsIndexed(GuideSteps, key = { _, step -> step.number }) { index, step ->
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
          ) {
            Box(
              modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = step.number,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
              )
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Text(text = step.title, style = MaterialTheme.typography.titleSmall)
              Text(
                text = step.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                  onClick = {
                    when (index) {
                      0 -> onJumpToWorkspace()
                      1 -> onJumpToPlayTab()
                      2 -> onJumpToScripts()
                      else -> onJumpToGadgets()
                    }
                  },
                  modifier = Modifier.testTag("guide_step_action_${step.number}")
                ) {
                  Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(step.actionLabel)
                }
              }
            }
          }
        }
      }

      // 3-Mode Comparison Card
      item(key = "modes_comparison") {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text("So sánh 3 chế độ khởi chạy", style = MaterialTheme.typography.titleMedium)
            ModeCompareRow(
              badge = "TRÊN MÁY",
              badgeColor = semantic.running,
              badgeBg = semantic.runningContainer,
              detail = "Tự động nạp kịch bản JS + Runtime Bridge ngay trên thiết bị, lý tưởng để kiểm thử nhanh."
            )
            HorizontalDivider(color = semantic.cardBorder)
            ModeCompareRow(
              badge = "MÁY TÍNH",
              badgeColor = semantic.computer,
              badgeBg = semantic.computerContainer,
              detail = "Tạm dừng chờ gắn từ máy tính qua ADB port forward (frida -H 127.0.0.1:<port> -n Gadget)."
            )
            HorizontalDivider(color = semantic.cardBorder)
            ModeCompareRow(
              badge = "MỞ THƯỜNG",
              badgeColor = MaterialTheme.colorScheme.onSurfaceVariant,
              badgeBg = MaterialTheme.colorScheme.surfaceVariant,
              detail = "Chạy ứng dụng sạch không gắn script để đối chiếu hiệu năng và hành vi nguyên bản."
            )
          }
        }
      }

      // Expandable FAQ Accordion
      item(key = "faq_heading") {
        Text("Câu hỏi thường gặp (FAQ)", style = MaterialTheme.typography.titleMedium)
      }

      itemsIndexed(FaqEntries, key = { idx, _ -> "faq_$idx" }) { index, faq ->
        val expanded = expandedFaqIndex == index
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { expandedFaqIndex = if (expanded) null else index }
            .testTag("faq_item_$index")
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = faq.question,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
              )
              Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Thu gọn" else "Mở rộng",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            AnimatedVisibility(visible = expanded) {
              Text(
                text = faq.answer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
              )
            }
          }
        }
      }

      // Quick Preferences Footer
      item(key = "guide_quick_prefs") {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = onToggleTheme,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, semantic.cardBorder),
              modifier = Modifier
                .weight(1f)
                .testTag("guide_theme_toggle_button")
            ) {
              Icon(
                imageVector = if (uiState.darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Spacer(Modifier.width(6.dp))
              Text(if (uiState.darkTheme) "Giao diện Sáng" else "Giao diện Tối")
            }
            OutlinedButton(
              onClick = onReplayOnboarding,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, semantic.cardBorder),
              modifier = Modifier
                .weight(1f)
                .testTag("guide_replay_onboarding_button")
            ) {
              Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Xem lại mở đầu")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryMetricTile(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  value: String,
  tint: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    color = MaterialTheme.colorScheme.background,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall.copy(
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold
        ),
        maxLines = 1
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun ModeCompareRow(
  badge: String,
  badgeColor: Color,
  badgeBg: Color,
  detail: String
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.Top
  ) {
    TelemetryBadge(
      text = badge,
      containerColor = badgeBg,
      contentColor = badgeColor,
      monospace = true
    )
    Text(
      text = detail,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f)
    )
  }
}
