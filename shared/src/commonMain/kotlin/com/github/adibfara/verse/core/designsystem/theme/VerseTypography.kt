package com.github.adibfara.verse.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@Immutable
data class VerseTypography(
    val brandTitle: TextStyle,
    val uiTitle: TextStyle,
    val uiBody: TextStyle,
    val uiLabel: TextStyle,
    val uiSmall: TextStyle,
    val noteTitle: TextStyle,
    val tabTitle: TextStyle,
    val treeItem: TextStyle,
    val editorBody: TextStyle,
    val editorHeading1: TextStyle,
    val editorHeading2: TextStyle,
    val editorHeading3: TextStyle,
    val editorHeading4: TextStyle,
    val editorHeading5: TextStyle,
    val editorHeading6: TextStyle,
    val editorCode: TextStyle,
    val editorTable: TextStyle,
    val editorRaw: TextStyle,
) {
    fun headingFor(level: Int): TextStyle = when (level) {
        1 -> editorHeading1
        2 -> editorHeading2
        3 -> editorHeading3
        4 -> editorHeading4
        5 -> editorHeading5
        else -> editorHeading6
    }
}

fun VerseTypography(
    editorFontSize: Float = 13.5f,
    uiScale: Float = 1f,
    appFontFamily: FontFamily = FontFamily.SansSerif,
    documentFontFamily: FontFamily = FontFamily.SansSerif,
    codeFontFamily: FontFamily = FontFamily.Monospace,
): VerseTypography {
    val body = editorFontSize.sp
    return VerseTypography(
        brandTitle = TextStyle(
            fontFamily = appFontFamily,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.025).em,
        ),
        uiTitle = TextStyle(
            fontFamily = appFontFamily,
            fontSize = 15.sp * uiScale,
            fontWeight = FontWeight.SemiBold,
        ),
        uiBody = TextStyle(
            fontFamily = appFontFamily,
            fontSize = 13.5.sp * uiScale,
            fontWeight = FontWeight.Normal,
        ),
        uiLabel = TextStyle(
            fontFamily = appFontFamily,
            fontSize = 12.5.sp * uiScale,
            fontWeight = FontWeight.Medium,
        ),
        uiSmall = TextStyle(
            fontFamily = appFontFamily,
            fontSize = 11.5.sp * uiScale,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.015.em,
        ),
        noteTitle = TextStyle(
            fontFamily = documentFontFamily,
            fontSize = body * 2.05f,
            fontWeight = FontWeight.Bold,
            lineHeight = 1.25.em,
            letterSpacing = (-0.025).em,
        ),
        tabTitle = TextStyle(
            fontFamily = appFontFamily,
            fontSize = 13.sp * uiScale,
            fontWeight = FontWeight.Medium,
        ),
        treeItem = TextStyle(
            fontFamily = appFontFamily,
            fontSize = 13.5.sp * uiScale,
            fontWeight = FontWeight.Normal,
        ),
        editorBody = TextStyle(
            fontFamily = documentFontFamily,
            fontSize = body,
            lineHeight = TextUnit.Unspecified,
            textDirection = TextDirection.Content,
        ),
        editorHeading1 = TextStyle(
            fontFamily = documentFontFamily,
            fontSize = body * 1.875f,
            fontWeight = FontWeight.Bold,
            lineHeight = 1.25.em,
            letterSpacing = (-0.02).em,
        ),
        editorHeading2 = TextStyle(
            fontFamily = documentFontFamily,
            fontSize = body * 1.45f,
            fontWeight = FontWeight.Bold,
            lineHeight = 1.3.em,
            letterSpacing = (-0.015).em,
        ),
        editorHeading3 = TextStyle(
            fontFamily = documentFontFamily,
            fontSize = body * 1.22f,
            fontWeight = FontWeight.Bold,
            lineHeight = 1.35.em,
            letterSpacing = (-0.01).em,
        ),
        editorHeading4 = TextStyle(
            fontFamily = documentFontFamily,
            fontSize = body * 1.08f,
            fontWeight = FontWeight.Bold,
            lineHeight = 1.4.em,
        ),
        editorHeading5 = TextStyle(
            fontFamily = documentFontFamily,
            fontSize = body * 0.96f,
            fontWeight = FontWeight.Bold,
            lineHeight = 1.45.em,
        ),
        editorHeading6 = TextStyle(
            fontFamily = documentFontFamily,
            fontSize = body * 0.92f,
            fontWeight = FontWeight.Bold,
            lineHeight = 1.45.em,
        ),
        editorCode = TextStyle(
            fontFamily = codeFontFamily,
            fontSize = body * 0.85f,
            lineHeight = 1.45.em,
        ),
        editorTable = TextStyle(
            fontFamily = documentFontFamily,
            fontSize = body * 0.90f,
            lineHeight = 1.4.em,
        ),
        editorRaw = TextStyle(
            fontFamily = codeFontFamily,
            fontSize = body * 0.95f,
            lineHeight = 1.8.em,
            textDirection = TextDirection.Content,
        ),
    )
}
