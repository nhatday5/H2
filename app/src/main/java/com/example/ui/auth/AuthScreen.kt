package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.theme.LocalFridaSemanticColors
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

suspend fun attemptAutoSignIn(context: Context) {
  val activity = context.findActivity() ?: return
  val webClientId = context.getString(R.string.default_web_client_id)
  if (webClientId.isBlank()) return
  val credentialManager = CredentialManager.create(context)
  val googleIdOption = GetGoogleIdOption.Builder()
    .setFilterByAuthorizedAccounts(true)
    .setServerClientId(webClientId)
    .setAutoSelectEnabled(true)
    .build()
  val request = GetCredentialRequest.Builder()
    .addCredentialOption(googleIdOption)
    .build()
  try {
    val result = credentialManager.getCredential(activity, request)
    val credential = result.credential
    if (credential is CustomCredential &&
      credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
      val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
      Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
    }
  } catch (e: CancellationException) {
    throw e
  } catch (_: NoCredentialException) {
    // Expected on first launch before the user signs in interactively
  } catch (e: Exception) {
    Log.d("GemNAuth", "Auto sign-in skipped", e)
  }
}

suspend fun performGoogleSignIn(context: Context): Result<Unit> {
  val activity = context.findActivity()
    ?: return Result.failure(IllegalStateException("Không tìm thấy cửa sổ Activity để đăng nhập."))
  val webClientId = context.getString(R.string.default_web_client_id)
  val credentialManager = CredentialManager.create(context)
  val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
  val request = GetCredentialRequest.Builder()
    .addCredentialOption(signInOption)
    .build()
  return try {
    val result = credentialManager.getCredential(activity, request)
    val credential = result.credential
    if (credential is CustomCredential &&
      credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
      val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
      Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
      Result.success(Unit)
    } else {
      Result.failure(IllegalStateException("Loại thông tin đăng nhập Google không được hỗ trợ."))
    }
  } catch (e: GetCredentialCancellationException) {
    Log.w("GemNAuth", "User cancelled Google sign-in", e)
    Result.failure(e)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    Log.e("GemNAuth", "Google sign-in failed", e)
    Result.failure(e)
  }
}

suspend fun performSignOut(context: Context) {
  withContext(NonCancellable) {
    runCatching {
      CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    }.onFailure { e ->
      Log.w("GemNAuth", "Failed to clear credential state", e)
    }
    Firebase.auth.signOut()
  }
}

@Composable
fun AuthScreen(
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val semantic = LocalFridaSemanticColors.current
  val coroutineScope = rememberCoroutineScope()

  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(context)
  }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = modifier.fillMaxSize()
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .safeDrawingPadding(),
      contentAlignment = Alignment.Center
    ) {
      Column(
        modifier = Modifier
          .widthIn(max = 520.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        // Hero Banner Card
        Surface(
          shape = RoundedCornerShape(24.dp),
          border = BorderStroke(1.dp, semantic.cardBorder),
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_workspace_hero_1797539678443),
                contentDescription = "Không gian làm việc GemN và kết nối CH Play",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
              )
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(
                        Color.Transparent,
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                      )
                    )
                  )
              )
              Column(
                modifier = Modifier
                  .align(Alignment.BottomStart)
                  .padding(16.dp)
              ) {
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer,
                  shape = RoundedCornerShape(8.dp)
                ) {
                  Text(
                    text = "GEMN • FRIDA + CH PLAY",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                  )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                  text = "Chào mừng đến với GemN",
                  style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
              }
            }

            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Text(
                text = "Đăng nhập tài khoản Google / CH Play để kết nối hồ sơ game thủ khi chơi game, tự động đồng bộ danh sách game liên kết và quản lý toàn bộ không gian GemN.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )

              AuthBenefitRow(
                icon = Icons.Rounded.SportsEsports,
                tint = semantic.running,
                title = "Kết nối tài khoản CH Play khi chơi game",
                subtitle = "Tự động liên kết hồ sơ Google Play và ghi nhận phiên chơi mỗi khi khởi chạy game."
              )
              AuthBenefitRow(
                icon = Icons.Rounded.CloudDone,
                tint = semantic.computer,
                title = "Đồng bộ hồ sơ game lên đám mây",
                subtitle = "Lưu trữ an toàn Gamer Tag, danh sách game liên kết và cấu hình tự động kết nối."
              )
              AuthBenefitRow(
                icon = Icons.Rounded.Security,
                tint = MaterialTheme.colorScheme.primary,
                title = "Không gian phân tích GemN chuyên sâu",
                subtitle = "Quản lý APK, kịch bản JS, Gadget 17.x, Runtime Bridge và bảng Console nổi."
              )
            }
          }
        }

        if (errorMessage != null) {
          Surface(
            color = semantic.errorContainer,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = errorMessage ?: "",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(12.dp)
            )
          }
        }

        Button(
          onClick = {
            if (isLoading) return@Button
            errorMessage = null
            isLoading = true
            coroutineScope.launch {
              val result = performGoogleSignIn(context)
              isLoading = false
              result.onFailure { err ->
                if (err !is GetCredentialCancellationException) {
                  errorMessage = "Đăng nhập Google / CH Play chưa thành công: ${err.localizedMessage ?: "Vui lòng thử lại."}"
                }
              }
            }
          },
          enabled = !isLoading,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("google_sign_in_button")
        ) {
          if (isLoading) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.width(10.dp))
            Text("Đang kết nối CH Play…", style = MaterialTheme.typography.titleSmall)
          } else {
            Icon(
              imageVector = Icons.Rounded.VerifiedUser,
              contentDescription = null,
              modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
              text = "Đăng nhập tài khoản Google / CH Play",
              style = MaterialTheme.typography.titleSmall
            )
          }
        }

        Text(
          text = "Sử dụng Google Credential Manager chính thức • Dữ liệu hồ sơ chỉ thuộc quyền truy cập của riêng bạn.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center
        )
      }
    }
  }
}

@Composable
private fun AuthBenefitRow(
  icon: ImageVector,
  tint: Color,
  title: String,
  subtitle: String
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.Top
  ) {
    Box(
      modifier = Modifier
        .size(36.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(tint.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(20.dp)
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}
