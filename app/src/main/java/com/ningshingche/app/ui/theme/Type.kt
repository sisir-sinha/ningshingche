package com.ningshingche.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import com.ningshingche.app.R
import com.ningshingche.app.data.model.AppFontChoice

/**
 * Every bundled face ships as a single Regular TTF. Motorola (and some other
 * OEMs) will fall back to the system Bengali face whenever a Text asks for
 * Medium/Bold unless every weight is mapped to that same file, so each family
 * below maps all nine weights onto its one file — bold is drawn by the face,
 * not synthesised, and never silently replaced by the system font.
 */
private fun bundledFace(resId: Int, weight: FontWeight) = Font(
    resId = resId,
    weight = weight,
    loadingStrategy = FontLoadingStrategy.Blocking
)

private fun bundledFamily(resId: Int): FontFamily = FontFamily(
    bundledFace(resId, FontWeight.Thin),
    bundledFace(resId, FontWeight.ExtraLight),
    bundledFace(resId, FontWeight.Light),
    bundledFace(resId, FontWeight.Normal),
    bundledFace(resId, FontWeight.Medium),
    bundledFace(resId, FontWeight.SemiBold),
    bundledFace(resId, FontWeight.Bold),
    bundledFace(resId, FontWeight.ExtraBold),
    bundledFace(resId, FontWeight.Black)
)

/** The default face: Mekholi, until the reader picks another in Settings. */
val MekholiFont: FontFamily = bundledFamily(R.font.mekholi_regular)
val HindSiliguriFont: FontFamily = bundledFamily(R.font.hind_siliguri_regular)
val NotoSansBengaliFont: FontFamily = bundledFamily(R.font.noto_sans_bengali_regular)

/**
 * The face every screen draws its text in: the reader's Settings choice,
 * provided once at the app root. Static because the choice changes rarely
 * and every Text in the app reads it.
 */
val LocalAppFont = staticCompositionLocalOf<FontFamily> { MekholiFont }

/** The stored choice → the family it names. */
fun AppFontChoice.family(): FontFamily = when (this) {
    AppFontChoice.MEKHOLI -> MekholiFont
    AppFontChoice.HIND_SILIGURI -> HindSiliguriFont
    AppFontChoice.NOTO_SANS_BENGALI -> NotoSansBengaliFont
}

/** The raw font resource behind a choice (the HTML editor's Typeface). */
fun AppFontChoice.fontRes(): Int = when (this) {
    AppFontChoice.MEKHOLI -> R.font.mekholi_regular
    AppFontChoice.HIND_SILIGURI -> R.font.hind_siliguri_regular
    AppFontChoice.NOTO_SANS_BENGALI -> R.font.noto_sans_bengali_regular
}

/**
 * Bengali must not use Latin tracking or locale line-breaking. Negative
 * letterSpacing and LineBreak.Paragraph split conjuncts onto new lines
 * (e.g. "ফিচারড" → "ফিচা / ড", "সব" stacked vertically).
 */
internal fun bengaliTextStyle(
    fontWeight: FontWeight = FontWeight.Normal,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    lineHeightStyle: LineHeightStyle? = null,
    fontFamily: FontFamily = MekholiFont
): TextStyle = TextStyle(
    fontFamily = fontFamily,
    fontWeight = fontWeight,
    fontSize = fontSize,
    lineHeight = lineHeight,
    letterSpacing = 0.sp,
    lineBreak = LineBreak.Simple,
    hyphens = Hyphens.None,
    lineHeightStyle = lineHeightStyle
)

/** The theme's type scale in one face; [EditorialTypography] is it in the default. */
fun editorialTypography(fontFamily: FontFamily): Typography {
    fun style(weight: FontWeight, size: TextUnit, lineHeight: TextUnit) =
        bengaliTextStyle(weight, size, lineHeight, fontFamily = fontFamily)
    return Typography(
        displayLarge = style(FontWeight.Bold, textSize(34), textSize(42)),
        displayMedium = style(FontWeight.Bold, textSize(30), textSize(38)),
        displaySmall = style(FontWeight.SemiBold, textSize(26), leading(26)),
        headlineLarge = style(FontWeight.Bold, textSize(24), leading(24)),
        headlineMedium = style(FontWeight.SemiBold, textSize(22), leading(22)),
        headlineSmall = style(FontWeight.Medium, textSize(20), leading(20)),
        titleLarge = style(FontWeight.Bold, textSize(20), leading(20)),
        titleMedium = style(FontWeight.SemiBold, textSize(17), textSize(24)),
        titleSmall = style(FontWeight.Medium, textSize(15), textSize(20)),
        bodyLarge = style(FontWeight.Normal, textSize(18), leading(18)),
        bodyMedium = style(FontWeight.Normal, textSize(16), leading(16)),
        bodySmall = style(FontWeight.Normal, textSize(14), textSize(20)),
        labelLarge = style(FontWeight.SemiBold, textSize(15), textSize(20)),
        labelMedium = style(FontWeight.Medium, textSize(13), textSize(18)),
        labelSmall = style(FontWeight.Bold, textSize(12), textSize(16))
    )
}

val EditorialTypography: Typography = editorialTypography(MekholiFont)
