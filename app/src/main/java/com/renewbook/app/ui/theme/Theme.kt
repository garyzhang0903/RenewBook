package com.renewbook.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BrandNavy = Color(0xFF2F4B66)
val BrandNavyDeep = Color(0xFF1B3149)
val BrandTeal = Color(0xFF3E9B8C)

private val LightColors = lightColorScheme(
    primary = BrandNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7F3),
    onPrimaryContainer = BrandNavyDeep,
    secondary = BrandTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9EFEA),
    onSecondaryContainer = Color(0xFF215A51),
    tertiary = Color(0xFFB07A22),
    background = Color(0xFFF6F8FB),
    onBackground = Color(0xFF1C2430),
    surface = Color.White,
    onSurface = Color(0xFF1C2430),
    surfaceVariant = Color(0xFFEFF2F6),
    onSurfaceVariant = Color(0xFF6B7380),
    outline = Color(0xFFD7DCE5),
    outlineVariant = Color(0xFFE6EAF1),
    // 过期提醒用的红：压白字仍然清楚，玻璃胶囊里也不发灰
    error = Color(0xFFC4443C),
    onError = Color.White,
    errorContainer = Color(0xFFFBE9E7),
    onErrorContainer = Color(0xFF8F2E2C)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9C7E5),
    onPrimary = Color(0xFF13243A),
    primaryContainer = Color(0xFF24405C),
    onPrimaryContainer = Color(0xFFDCE7F3),
    secondary = Color(0xFF7FCCBC),
    onSecondary = Color(0xFF0D2B25),
    tertiary = Color(0xFFE2C089),
    background = Color(0xFF11161D),
    onBackground = Color(0xFFE7EBF2),
    surface = Color(0xFF18202A),
    onSurface = Color(0xFFE7EBF2),
    surfaceVariant = Color(0xFF232D39),
    onSurfaceVariant = Color(0xFFA9B3C2),
    outline = Color(0xFF3A4655),
    outlineVariant = Color(0xFF2A3542),
    // 深色下玻璃胶囊要压得住：亮一点的红，配深红字
    error = Color(0xFF9E4A45),
    onError = Color(0xFFFDF2F0),
    errorContainer = Color(0xFF4A2322),
    onErrorContainer = Color(0xFFF7DAD9)
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelSmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp
    )
)

/**
 * @param dynamicColor 打开后 Android 12+ 会跟随系统壁纸取色（Material You），
 *                     默认关闭，保持设计稿里的黛蓝主色。
 */
@Composable
fun RenewBookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colorScheme.background,
            contentColor = colorScheme.onBackground
        ) {
            content()
        }
    }
}
