package com.servicescout.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.servicescout.app.R

val InstrumentSans = FontFamily(
    Font(R.font.instrument_sans_regular, FontWeight.Normal),
    Font(R.font.instrument_sans_medium, FontWeight.Medium),
    Font(R.font.instrument_sans_semibold, FontWeight.SemiBold),
    Font(R.font.instrument_sans_bold, FontWeight.Bold),
)

val Newsreader = FontFamily(
    Font(R.font.newsreader_semibold, FontWeight.SemiBold),
)

/** Type scale from CLAUDE_CODE_UI_HANDOFF.md §3.3. Instrument Sans has no ExtraBold, so ScoreXL is Bold. */
object SsType {
    val ScoreXL = TextStyle(
        fontFamily = InstrumentSans, fontWeight = FontWeight.Bold,
        fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.01).em,
    )
    /** ScoreXL sized for the inside of a HeroRing. */
    val ScoreRing = ScoreXL.copy(fontSize = 36.sp, lineHeight = 40.sp)
    val SerifHeadline = TextStyle(
        fontFamily = Newsreader, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, lineHeight = 28.sp,
    )
    val SerifName = SerifHeadline.copy(fontSize = 26.sp, lineHeight = 32.sp)
    val Quote = TextStyle(
        fontFamily = InstrumentSans, fontWeight = FontWeight.Bold,
        fontSize = 20.sp, lineHeight = 26.sp, textAlign = TextAlign.Center,
    )
    val Title = TextStyle(
        fontFamily = InstrumentSans, fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp, lineHeight = 22.sp,
    )
    val RowTitle = Title.copy(fontSize = 16.sp, lineHeight = 21.sp)
    val Body = TextStyle(
        fontFamily = InstrumentSans, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 21.sp,
    )
    val BodyMuted = Body.copy(fontSize = 14.sp, lineHeight = 20.sp, color = SsColors.InkSecondary)
    val SphereValue = TextStyle(
        fontFamily = InstrumentSans, fontWeight = FontWeight.Bold,
        fontSize = 20.sp, lineHeight = 22.sp,
    )
    val SphereUnit = TextStyle(
        fontFamily = InstrumentSans, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 14.sp,
    )
    val Label = TextStyle(
        fontFamily = InstrumentSans, fontWeight = FontWeight.Medium,
        fontSize = 13.sp, lineHeight = 16.sp,
    )
    val Micro = Label.copy(fontSize = 11.sp, lineHeight = 14.sp)
}

/**
 * Material3 typography mapped onto the ServiceScout scale so stock components
 * (and screens not yet migrated) render in Instrument Sans.
 */
val Typography = Typography(
    displayLarge = SsType.ScoreXL,
    displayMedium = SsType.ScoreXL.copy(fontSize = 36.sp, lineHeight = 40.sp),
    displaySmall = SsType.ScoreXL.copy(fontSize = 30.sp, lineHeight = 36.sp),
    headlineLarge = SsType.Title.copy(fontSize = 28.sp, lineHeight = 34.sp),
    headlineMedium = SsType.Title.copy(fontSize = 24.sp, lineHeight = 30.sp),
    headlineSmall = SsType.Title.copy(fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = SsType.Title.copy(fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = SsType.Title,
    titleSmall = SsType.RowTitle.copy(fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = SsType.Body,
    bodyMedium = SsType.Body.copy(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = SsType.Label.copy(fontWeight = FontWeight.Normal),
    labelLarge = SsType.Label.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = SsType.Label,
    labelSmall = SsType.Micro,
)
