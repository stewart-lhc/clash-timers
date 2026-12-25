package com.kuswa.clashtimer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kuswa.clashtimer.R

val ClashDisplayFont = FontFamily(
    Font(R.font.lilita_one, FontWeight.Normal),
    Font(R.font.lilita_one, FontWeight.Medium),
    Font(R.font.lilita_one, FontWeight.SemiBold),
    Font(R.font.lilita_one, FontWeight.Bold),
    Font(R.font.lilita_one, FontWeight.ExtraBold),
    Font(R.font.lilita_one, FontWeight.Black),
)

val ClashBodyFont = FontFamily.SansSerif

val ClashDisplayTextStyle = TextStyle(
    fontFamily = ClashDisplayFont,
    fontWeight = FontWeight.Bold,
    fontSize = 17.sp,
    lineHeight = 21.sp,
    letterSpacing = 0.1.sp,
)

val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = ClashDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.1.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = ClashBodyFont,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = ClashBodyFont,
        fontWeight = FontWeight.Bold,
        fontSize = 15.5.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = ClashBodyFont,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = ClashBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 17.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = ClashBodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = ClashBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = ClashBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 15.5.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = ClashBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = ClashBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = ClashBodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
    ),
)
