package com.codegrid.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.codegrid.app.settings.AppSettings
import com.codegrid.app.settings.ThemeMode

/** 当前是否透明玻璃模式，供卡片 / 组件加玻璃描边等细节使用。 */
val LocalIsGlassTheme = staticCompositionLocalOf { false }

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F4E79),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E4F5),
    onPrimaryContainer = Color(0xFF0B2740),
    secondary = Color(0xFF4E6E8E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8F4),
    onSecondaryContainer = Color(0xFF17324A),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFEDF0F4),
    onSurfaceVariant = Color(0xFF43474E),
    surfaceContainer = Color(0xFFF1F3F6),
    surfaceContainerHigh = Color(0xFFEAEDF1),
    surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE4E8ED),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFFB4BAC2),
    outlineVariant = Color(0xFFDDE1E6)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CC7F0),
    onPrimary = Color(0xFF06304F),
    primaryContainer = Color(0xFF1B4466),
    onPrimaryContainer = Color(0xFFD3E4F5),
    secondary = Color(0xFFB4C8DD),
    onSecondary = Color(0xFF1E3348),
    secondaryContainer = Color(0xFF33495F),
    onSecondaryContainer = Color(0xFFDCE8F4),
    background = Color(0xFF111417),
    onBackground = Color(0xFFE2E3E5),
    surface = Color(0xFF1A1D20),
    onSurface = Color(0xFFE2E3E5),
    surfaceVariant = Color(0xFF272B2F),
    onSurfaceVariant = Color(0xFFC1C7CE),
    surfaceContainer = Color(0xFF191C1F),
    surfaceContainerHigh = Color(0xFF23272B),
    surfaceContainerLow = Color(0xFF141719),
    surfaceContainerLowest = Color(0xFF0E1113),
    surfaceContainerHighest = Color(0xFF2D3135),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8B9198),
    outlineVariant = Color(0xFF3A3F44)
)

/**
 * 透明玻璃配色：所有表面都是半透明白色，透明度由 [transparency] 控制（0 = 不透明，80 = 很透）。
 * 文字固定为深色，保证在彩色渐变背景上清晰可读。
 */
private fun glassColors(transparency: Int) = run {
    val alpha = 1f - transparency / 100f
    val surface = Color.White.copy(alpha = alpha)
    val surfaceLow = Color.White.copy(alpha = (alpha - 0.06f).coerceAtLeast(0.12f))
    val surfaceHigh = Color.White.copy(alpha = (alpha + 0.12f).coerceAtMost(0.96f))
    lightColorScheme(
        primary = Color(0xFF1F4E79),
        onPrimary = Color.White,
        primaryContainer = Color(0xFF4E86B8).copy(alpha = (alpha * 0.85f).coerceAtLeast(0.25f)),
        onPrimaryContainer = Color(0xFF08253C),
        secondary = Color(0xFF35627F),
        onSecondary = Color.White,
        secondaryContainer = Color.White.copy(alpha = alpha),
        onSecondaryContainer = Color(0xFF123247),
        background = Color.Transparent,
        onBackground = Color(0xFF16212B),
        surface = surface,
        onSurface = Color(0xFF16212B),
        surfaceVariant = Color.White.copy(alpha = (alpha - 0.08f).coerceAtLeast(0.12f)),
        onSurfaceVariant = Color(0xFF33414E),
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerLow = surfaceLow,
        surfaceContainerLowest = surfaceHigh,
        surfaceContainerHighest = surfaceHigh,
        error = Color(0xFFB3261E),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6).copy(alpha = (alpha + 0.1f).coerceAtMost(0.95f)),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF5B6B7A),
        outlineVariant = Color.White.copy(alpha = 0.55f)
    )
}

private val CodeGridTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp)
)

/** 玻璃模式下卡片用的细描边，非玻璃模式无效果。 */
@Composable
fun Modifier.glassBorder(shape: Shape): Modifier {
    if (!LocalIsGlassTheme.current) return this
    return this.border(1.dp, Color.White.copy(alpha = 0.6f), shape)
}

/**
 * 应用主题。
 *
 * @param mode 外观模式：跟随系统 / 浅色 / 深色 / 透明玻璃
 * @param glassTransparency 透明玻璃模式下的透明度百分比（0–80）
 */
@Composable
fun CodeGridTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    glassTransparency: Int = AppSettings.DEFAULT_GLASS_TRANSPARENCY,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val glass = mode == ThemeMode.GLASS
    val dark = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.GLASS -> false
    }
    val transparency = glassTransparency.coerceIn(
        AppSettings.MIN_GLASS_TRANSPARENCY,
        AppSettings.MAX_GLASS_TRANSPARENCY
    )
    val colors = when {
        glass -> glassColors(transparency)
        dark -> DarkColors
        else -> LightColors
    }

    // 状态栏 / 导航栏图标随主题深浅切换，避免浅底白字看不清。
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(LocalIsGlassTheme provides glass) {
        MaterialTheme(colorScheme = colors, typography = CodeGridTypography) {
            // 固定「背景层 + Surface」两层结构：切换外观模式时不重建页面内容，
            // 避免导航栈被重置回货架首页。
            Box(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (glass) GlassBackdrop()
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = if (glass) Color.Transparent else colors.background,
                    contentColor = colors.onBackground
                ) {
                    content()
                }
            }
        }
    }
}

/** 透明玻璃模式下的彩色渐变背景（不依赖 API 31 模糊，兼容 minSdk 26）。 */
@Composable
private fun GlassBackdrop() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFDCEBFA),
                    Color(0xFFE8E4FA),
                    Color(0xFFD8F1EE),
                    Color(0xFFF6E9F5)
                )
            )
        )
        val w = size.width
        val h = size.height
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF7FB6F0).copy(alpha = 0.65f), Color.Transparent),
                center = Offset(w * 0.12f, h * 0.16f),
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.12f, h * 0.16f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFB49BF2).copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.9f, h * 0.42f),
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = Offset(w * 0.9f, h * 0.42f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF6FD8CC).copy(alpha = 0.5f), Color.Transparent),
                center = Offset(w * 0.28f, h * 0.86f),
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = Offset(w * 0.28f, h * 0.86f)
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
