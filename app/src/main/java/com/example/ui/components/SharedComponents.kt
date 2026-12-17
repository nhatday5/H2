package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LaunchMode
import com.example.data.model.SessionState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors

@Composable
fun StatusPulseDot(
  state: SessionState,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  val baseColor = when (state) {
    SessionState.RUNNING -> semantic.running
    SessionState.PAUSED_WAITING_ATTACH -> semantic.paused
    SessionState.STOPPED -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
  }

  val infinite = rememberInfiniteTransition(label = "status_pulse")
  val pulseAlpha by infinite.animateFloat(
    initialValue = 1f,
    targetValue = if (state == SessionState.STOPPED) 1f else 0.25f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = if (state == SessionState.PAUSED_WAITING_ATTACH) 650 else 1200),
      repeatMode = RepeatMode.Reverse
    ),
    label = "pulse_alpha"
  )

  Box(
    modifier = modifier.size(12.dp),
    contentAlignment = Alignment.Center
  ) {
    if (state != SessionState.STOPPED) {
      Box(
        modifier = Modifier
          .size(12.dp)
          .alpha(pulseAlpha * 0.45f)
          .clip(CircleShape)
          .background(baseColor)
      )
    }
    Box(
      modifier = Modifier
        .size(7.dp)
        .clip(CircleShape)
        .background(baseColor)
    )
  }
}

@Composable
fun TelemetryBadge(
  text: String,
  containerColor: Color,
  contentColor: Color,
  icon: ImageVector? = null,
  monospace: Boolean = false,
  modifier: Modifier = Modifier
) {
  Surface(
    color = containerColor,
    contentColor = contentColor,
    shape = RoundedCornerShape(8.dp),
    modifier = modifier
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          modifier = Modifier.size(13.dp)
        )
      }
      Text(
        text = text,
        style = if (monospace) {
          MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
        } else {
          MaterialTheme.typography.labelMedium
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
fun LaunchModeSegmentedControl(
  selected: LaunchMode,
  onSelect: (LaunchMode) -> Unit,
  packageTag: String,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  Surface(
    color = MaterialTheme.colorScheme.background,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, semantic.cardBorder),
    modifier = modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(3.dp),
      horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
      LaunchMode.entries.forEach { mode ->
        val isSelected = selected == mode
        val bgColor by animateColorAsState(
          targetValue = when {
            !isSelected -> Color.Transparent
            mode == LaunchMode.ON_DEVICE -> MaterialTheme.colorScheme.primaryContainer
            mode == LaunchMode.COMPUTER -> semantic.computerContainer
            else -> MaterialTheme.colorScheme.surfaceVariant
          },
          label = "mode_bg"
        )
        val textColor by animateColorAsState(
          targetValue = when {
            !isSelected -> MaterialTheme.colorScheme.onSurfaceVariant
            mode == LaunchMode.ON_DEVICE -> MaterialTheme.colorScheme.primary
            mode == LaunchMode.COMPUTER -> semantic.computer
            else -> MaterialTheme.colorScheme.onSurface
          },
          label = "mode_fg"
        )

        Box(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(bgColor)
            .clickable { onSelect(mode) }
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("mode_${packageTag}_${mode.name.lowercase()}"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = mode.shortLabel,
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

@Composable
fun CopyableCommandCard(
  label: String,
  command: String,
  onCopy: () -> Unit,
  testTagName: String,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  Surface(
    color = semantic.codeBg,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, semantic.cardBorder),
    modifier = modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = semantic.computer,
          letterSpacing = 0.8.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = command,
          style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp
          ),
          color = Color(0xFFE2E8F0)
        )
      }
      Spacer(Modifier.width(4.dp))
      IconButton(
        onClick = onCopy,
        modifier = Modifier.testTag(testTagName)
      ) {
        Icon(
          imageVector = Icons.Rounded.ContentCopy,
          contentDescription = "Copy $label",
          tint = Color(0xFF94A3B8),
          modifier = Modifier.size(18.dp)
        )
      }
    }
  }
}
