package com.example.ui.scripts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ScriptEntity
import com.example.data.model.ScriptLintResult
import com.example.ui.theme.FridaSemanticColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFridaSemanticColors

private data class QuickSnippet(val label: String, val code: String)

private val FridaSnippets = listOf(
  QuickSnippet("Java.perform", "\nJava.perform(function () {\n  \n});\n"),
  QuickSnippet("Java.use", "const Cls = Java.use('com.target.Class');\n"),
  QuickSnippet("Interceptor.attach", "\nInterceptor.attach(ptr, {\n  onEnter(args) {},\n  onLeave(retval) {}\n});\n"),
  QuickSnippet("Il2Cpp.perform", "\nIl2Cpp.perform(function () {\n  \n});\n"),
  QuickSnippet("console.log", "console.log('[Hook] ');\n")
)

@Composable
fun ScriptEditorScreen(
  script: ScriptEntity,
  hasActiveOnDeviceSession: Boolean,
  validateSyntax: (String) -> ScriptLintResult,
  onSave: (ScriptEntity, Boolean) -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  val semantic = LocalFridaSemanticColors.current
  var content by remember(script.id) { mutableStateOf(script.content) }
  val undoStack = remember(script.id) { mutableStateListOf<String>() }
  val redoStack = remember(script.id) { mutableStateListOf<String>() }
  var showFindBar by remember { mutableStateOf(false) }
  var findQuery by remember { mutableStateOf("") }

  fun applyEdit(newText: String) {
    if (newText == content) return
    if (undoStack.size > 40) undoStack.removeAt(0)
    undoStack.add(content)
    redoStack.clear()
    content = newText
  }

  val isDirty = content != script.content
  val lineCount = remember(content) { content.count { it == '\n' } + 1 }
  val lintResult = remember(content) { validateSyntax(content) }
  val matchCount = remember(content, findQuery) {
    if (findQuery.isBlank()) 0
    else Regex(Regex.escape(findQuery), RegexOption.IGNORE_CASE).findAll(content).count()
  }

  val highlighter = remember(semantic, findQuery) {
    FridaJsVisualTransformation(semantic, findQuery)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .navigationBarsPadding()
      .imePadding()
  ) {
    // Top Toolbar
    Surface(
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = onNavigateBack,
          modifier = Modifier.testTag("editor_back_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Quay lại Kho Kịch bản"
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              text = script.name,
              style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily)
            )
            if (isDirty) {
              Text(
                text = "ĐÃ SỬA",
                style = MaterialTheme.typography.labelSmall,
                color = semantic.paused
              )
            }
          }
          Text(
            text = "$lineCount dòng • ${content.length} ký tự • SHA ${script.sha256.take(10)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        IconButton(
          onClick = {
            if (undoStack.isNotEmpty()) {
              redoStack.add(content)
              content = undoStack.removeAt(undoStack.lastIndex)
            }
          },
          enabled = undoStack.isNotEmpty(),
          modifier = Modifier.testTag("editor_undo_button")
        ) {
          Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Hoàn tác")
        }
        IconButton(
          onClick = {
            if (redoStack.isNotEmpty()) {
              undoStack.add(content)
              content = redoStack.removeAt(redoStack.lastIndex)
            }
          },
          enabled = redoStack.isNotEmpty(),
          modifier = Modifier.testTag("editor_redo_button")
        ) {
          Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Làm lại")
        }
        IconButton(
          onClick = { showFindBar = !showFindBar },
          modifier = Modifier.testTag("editor_find_toggle")
        ) {
          Icon(Icons.Rounded.Search, contentDescription = "Tìm trong mã nguồn")
        }
      }
    }

    // Live JS Syntax & Bridge Sanity Status Strip
    Surface(
      color = when {
        !lintResult.isValid -> semantic.errorContainer
        lintResult.warnings.isNotEmpty() -> semantic.pausedContainer
        else -> semantic.runningContainer.copy(alpha = 0.55f)
      },
      modifier = Modifier
        .fillMaxWidth()
        .testTag("editor_lint_strip")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = when {
            !lintResult.isValid -> Icons.Rounded.ErrorOutline
            lintResult.warnings.isNotEmpty() -> Icons.Rounded.WarningAmber
            else -> Icons.Rounded.CheckCircle
          },
          contentDescription = null,
          tint = when {
            !lintResult.isValid -> semantic.error
            lintResult.warnings.isNotEmpty() -> semantic.paused
            else -> semantic.running
          },
          modifier = Modifier.size(16.dp)
        )
        Text(
          text = if (lintResult.warnings.isNotEmpty()) lintResult.warnings.first() else lintResult.summary,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurface
        )
      }
    }

    // In-editor Find Bar
    AnimatedVisibility(visible = showFindBar) {
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = findQuery,
            onValueChange = { findQuery = it },
            placeholder = { Text("Tìm hàm hoặc chuỗi ký tự…") },
            singleLine = true,
            modifier = Modifier
              .weight(1f)
              .testTag("editor_find_input")
          )
          Text(
            text = if (findQuery.isBlank()) "" else "$matchCount kết quả",
            style = MaterialTheme.typography.labelSmall,
            color = semantic.computer
          )
          IconButton(onClick = {
            findQuery = ""
            showFindBar = false
          }) {
            Icon(Icons.Rounded.Close, contentDescription = "Đóng thanh tìm kiếm")
          }
        }
      }
    }

    // Quick-Insert Frida Snippet Strip
    LazyRow(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = 12.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      items(FridaSnippets) { snippet ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable { applyEdit(content + snippet.code) }
            .testTag("snippet_${snippet.label}")
        ) {
          Text(
            text = "+ ${snippet.label}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = semantic.codeApi,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
          )
        }
      }
    }

    HorizontalDivider(color = semantic.cardBorder)

    // Line-Numbered Code Canvas
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    Row(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .background(semantic.codeBg)
        .verticalScroll(vScroll)
        .padding(vertical = 12.dp)
    ) {
      Column(
        modifier = Modifier.padding(start = 10.dp, end = 10.dp),
        horizontalAlignment = Alignment.End
      ) {
        for (line in 1..lineCount) {
          Text(
            text = line.toString(),
            style = TextStyle(
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 13.sp,
              lineHeight = 20.sp,
              color = Color(0xFF475569)
            )
          )
        }
      }

      Box(
        modifier = Modifier
          .width(1.dp)
          .height((lineCount * 20).dp.coerceAtLeast(360.dp))
          .background(Color(0xFF1E293B))
      )

      BasicTextField(
        value = content,
        onValueChange = { applyEdit(it) },
        textStyle = TextStyle(
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 13.sp,
          lineHeight = 20.sp,
          color = Color(0xFFE2E8F0)
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        visualTransformation = highlighter,
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(hScroll)
          .padding(horizontal = 12.dp)
          .testTag("script_code_field")
      )
    }

    // Bottom Save / Save & Relaunch Action Bar
    Surface(
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, semantic.cardBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = { onSave(script.copy(content = content), false) },
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("editor_save_button")
        ) {
          Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Lưu", style = MaterialTheme.typography.labelLarge)
        }

        Button(
          onClick = { onSave(script.copy(content = content), true) },
          enabled = lintResult.isValid,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1.35f)
            .height(48.dp)
            .testTag("editor_save_relaunch_button")
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            text = if (hasActiveOnDeviceSession) "Lưu & Chạy lại" else "Lưu & Xác thực",
            style = MaterialTheme.typography.labelLarge
          )
        }
      }
    }
  }
}

private class FridaJsVisualTransformation(
  private val semantic: FridaSemanticColors,
  private val highlightQuery: String
) : VisualTransformation {
  private val keywordRegex = Regex("""\b(const|let|var|function|return|if|else|for|while|try|catch|new|this|true|false|null)\b""")
  private val fridaApiRegex = Regex("""\b(Java|Il2Cpp|Interceptor|Module|Memory|NativePointer|Process|console)\b""")
  private val stringRegex = Regex("""('([^'\\]|\\.)*'|"([^"\\]|\\.)*"|`([^`\\]|\\.)*`)""")
  private val commentRegex = Regex("""//[^\n]*""")

  override fun filter(text: AnnotatedString): TransformedText {
    val raw = text.text
    val styled = buildAnnotatedString {
      append(raw)
      keywordRegex.findAll(raw).forEach {
        addStyle(SpanStyle(color = semantic.codeKeyword, fontWeight = FontWeight.Medium), it.range.first, it.range.last + 1)
      }
      fridaApiRegex.findAll(raw).forEach {
        addStyle(SpanStyle(color = semantic.codeApi, fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1)
      }
      stringRegex.findAll(raw).forEach {
        addStyle(SpanStyle(color = semantic.codeString), it.range.first, it.range.last + 1)
      }
      commentRegex.findAll(raw).forEach {
        addStyle(SpanStyle(color = semantic.codeComment), it.range.first, it.range.last + 1)
      }
      if (highlightQuery.isNotBlank()) {
        Regex(Regex.escape(highlightQuery), RegexOption.IGNORE_CASE).findAll(raw).forEach {
          addStyle(
            SpanStyle(background = Color(0x66F59E0B), color = Color.White),
            it.range.first,
            it.range.last + 1
          )
        }
      }
    }
    return TransformedText(styled, OffsetMapping.Identity)
  }
}
