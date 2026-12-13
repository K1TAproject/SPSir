package com.spsir.ledger

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LedgerTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(
            primary = Color(0xFFFF997E), onPrimary = Color(0xFF30170E),
            primaryContainer = Color(0xFF472821), onPrimaryContainer = Color(0xFFFF997E),
            secondary = Color(0xFFF8F2E8), onSecondary = Color(0xFF171614),
            secondaryContainer = Color(0xFF472821), onSecondaryContainer = Color(0xFFFF997E),
            tertiary = Color(0xFF86CDB9), onTertiary = Color(0xFF171614),
            background = Color(0xFF171614), onBackground = Color(0xFFF8F2E8),
            surface = Color(0xFF171614), onSurface = Color(0xFFF8F2E8),
            surfaceVariant = Color(0xFF363330), onSurfaceVariant = Color(0xFFC6BFB5),
            surfaceContainerLowest = Color(0xFF171614), surfaceContainerLow = Color(0xFF23211F),
            surfaceContainer = Color(0xFF23211F), surfaceContainerHigh = Color(0xFF23211F),
            surfaceContainerHighest = Color(0xFF363330), surfaceTint = Color.Transparent,
            outline = Color(0xFF9F988F), outlineVariant = Color(0xFF403D38),
            error = Color(0xFFFF9AAF), onError = Color(0xFF171614),
        ) else lightColorScheme(
            primary = Color(0xFFAD3521), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFF7E3DC), onPrimaryContainer = Color(0xFFAD3521),
            secondary = Color(0xFF211E1A), onSecondary = Color(0xFFFCFAF5),
            secondaryContainer = Color(0xFFF7E3DC), onSecondaryContainer = Color(0xFFAD3521),
            tertiary = Color(0xFF226657), onTertiary = Color(0xFFFCFAF5),
            background = Color(0xFFFCFAF5), onBackground = Color(0xFF211E1A),
            surface = Color(0xFFFCFAF5), onSurface = Color(0xFF211E1A),
            surfaceVariant = Color(0xFFEAE6DF), onSurfaceVariant = Color(0xFF655F58),
            surfaceContainerLowest = Color(0xFFFCFAF5), surfaceContainerLow = Color(0xFFFFFEFB),
            surfaceContainer = Color(0xFFFFFEFB), surfaceContainerHigh = Color(0xFFFFFEFB),
            surfaceContainerHighest = Color(0xFFEAE6DF), surfaceTint = Color.Transparent,
            outline = Color(0xFF827B72), outlineVariant = Color(0xFFDDD7CD),
            error = Color(0xFF951B37), onError = Color(0xFFFCFAF5),
        ),
        typography = Typography(
            headlineLarge = TextStyle(fontSize = 36.sp, lineHeight = 44.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
            headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
            titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
            titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
            bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
            bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
            labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
            labelMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        ),
        shapes = Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(10.dp),
            large = RoundedCornerShape(12.dp), extraLarge = RoundedCornerShape(16.dp)),
        content = content,
    )
}

@Composable
fun LedgerIcon(key: String, size: Dp = 24.dp, tint: Color = LocalContentColor.current) {
    val path = remember(key) {
        val data = when (key) {
            "check" -> "M4 12l5 5L20 6"
            "search" -> "M16 16L21 21M18 10.5a7.5 7.5 0 1 1-15 0a7.5 7.5 0 1 1 15 0"
            "settings" -> "M10 2h4l.6 2.6 2 .9 2.4-1.3 2.3 3.4-2 2 .3 2.4-.3 2.4 2 2-2.3 3.4-2.4-1.3-2 .9L14 22h-4l-.6-2.6-2-.9-2.4 1.3-2.3-3.4 2-2-.3-2.4.3-2.4-2-2L5 4.2l2.4 1.3 2-.9zM15.3 12a3.3 3.3 0 1 0-6.6 0a3.3 3.3 0 1 0 6.6 0"
            "back" -> "M21 12H3m8-8-8 8 8 8"
            "next" -> "M9 5l7 7-7 7"
            "down" -> "M5 9l7 7 7-7"
            "close" -> "M5 5l14 14M5 19L19 5"
            "calendar" -> "M5 5h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V7q0-2 2-2M7 3v4m10-4v4M3 10h18"
            "stats" -> "M3 21h18M4 18v-6h3v6m3 0V8h3v10m3 0V3h3v15"
            "person" -> "M4 21a8 8 0 0 1 16 0M16 7a4 4 0 1 1-8 0a4 4 0 1 1 8 0"
            "food.coffee", "food.tea", "food.drinks" -> "M3 10h14v3a7 7 0 0 1-14 0zM17 11h2a2.5 2.5 0 0 1 0 5h-2M2 21h17M7 7c2-2-2-3 0-5m5 5c2-2-2-3 0-5"
            "food.breakfast" -> "M5 11C0 10 1 3 12 3s12 7 7 8v8q0 2-2 2H7q-2 0-2-2zM9 8v1m4-2v1"
            "food.dinner" -> "M2 17h20M4 17a8 8 0 0 1 16 0M12 9V6m-1-1h2M4 20h16"
            "transport.subway", "transport.train" -> "M5 7Q5 3 9 3h6q4 0 4 4v9q0 2-2 2H7q-2 0-2-2zM8 7h8v4H8zM8 15h.2M16 15h.2M8 18l-3 3m11-3 3 3"
            else -> when (key.substringBefore('.')) {
                "food" -> "M2 12h20q-1 8-10 8T2 12M9 12 19 2M13 12l8-7M8 21h8"
                "transport" -> "M3 12l3-6h12l3 6v6H3zM3 12h18M6 15h1m10 0h1M5 18v2m14-2v2"
                "stay" -> "M2 4v16m20 0v-7q0-4-4-4h-6v5M2 14h20M2 18h20M5 10a2 2 0 1 1 4 0a2 2 0 1 1-4 0"
                "photo" -> "M3 7h4l2-3h6l2 3h4v13H3zM16 13a4 4 0 1 0-8 0a4 4 0 1 0 8 0"
                "daily" -> "M5 8h14l2 13H3zM9 10V6a3 3 0 0 1 6 0v4"
                "income" -> "M12 2v13m-5-5 5 5 5-5M3 14v6h18v-6"
                "health" -> "M9 3h6v6h6v6h-6v6H9v-6H3V9h6z"
                "housing" -> "M2 11 12 3l10 8M5 9v12h14V9M10 21v-7h4v7"
                "learning" -> "M2 5q5-2 10 1 5-3 10-1v15q-5-2-10 1-5-3-10-1zM12 6v15"
                "travel" -> "M3 7h18v13H3zM8 7V4h8v3M7 7v13M17 7v13"
                "social" -> "M3 9h18v4H3zM5 13v8h14v-8M12 9v12M12 9C-2 8 8-5 12 9 16-5 26 8 12 9"
                "leisure" -> "M2 12h20M3 9v6m4-9v12m10-12v12m4-9v6"
                "routine" -> "M4 11a8 8 0 1 0 8-8M4 4v7h6M12 8v5l3 2"
                else -> "M6 3h12q2 0 2 2v14q0 2-2 2H6q-2 0-2-2V5q0-2 2-2M8 8h8M8 12h8M8 16h5"
            }
        }
        PathParser().parsePathString(data).toPath()
    }
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(path, tint, style = Stroke(1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
