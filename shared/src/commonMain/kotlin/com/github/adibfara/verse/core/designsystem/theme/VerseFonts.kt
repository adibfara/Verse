package com.github.adibfara.verse.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.github.adibfara.verse.resources.Res
import com.github.adibfara.verse.resources.inter_bold
import com.github.adibfara.verse.resources.inter_bold_italic
import com.github.adibfara.verse.resources.inter_italic
import com.github.adibfara.verse.resources.inter_medium
import com.github.adibfara.verse.resources.inter_regular
import com.github.adibfara.verse.resources.inter_semibold
import com.github.adibfara.verse.resources.jetbrains_mono_bold
import com.github.adibfara.verse.resources.jetbrains_mono_bold_italic
import com.github.adibfara.verse.resources.jetbrains_mono_italic
import com.github.adibfara.verse.resources.jetbrains_mono_medium
import com.github.adibfara.verse.resources.jetbrains_mono_regular
import com.github.adibfara.verse.resources.jetbrains_mono_semibold
import com.github.adibfara.verse.resources.lora_bold
import com.github.adibfara.verse.resources.lora_bold_italic
import com.github.adibfara.verse.resources.lora_italic
import com.github.adibfara.verse.resources.lora_medium
import com.github.adibfara.verse.resources.lora_regular
import com.github.adibfara.verse.resources.lora_semibold
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.FontResource

private data class FontResourceSet(
    val regular: FontResource,
    val medium: FontResource,
    val semiBold: FontResource,
    val bold: FontResource,
    val italic: FontResource,
    val boldItalic: FontResource,
)

private val InterResources = FontResourceSet(
    regular = Res.font.inter_regular,
    medium = Res.font.inter_medium,
    semiBold = Res.font.inter_semibold,
    bold = Res.font.inter_bold,
    italic = Res.font.inter_italic,
    boldItalic = Res.font.inter_bold_italic,
)

private val LoraResources = FontResourceSet(
    regular = Res.font.lora_regular,
    medium = Res.font.lora_medium,
    semiBold = Res.font.lora_semibold,
    bold = Res.font.lora_bold,
    italic = Res.font.lora_italic,
    boldItalic = Res.font.lora_bold_italic,
)

private val JetBrainsMonoResources = FontResourceSet(
    regular = Res.font.jetbrains_mono_regular,
    medium = Res.font.jetbrains_mono_medium,
    semiBold = Res.font.jetbrains_mono_semibold,
    bold = Res.font.jetbrains_mono_bold,
    italic = Res.font.jetbrains_mono_italic,
    boldItalic = Res.font.jetbrains_mono_bold_italic,
)

@Composable
fun rememberVerseFontFamily(font: VerseFont): FontFamily {
    val resources = when (font) {
        VerseFont.Inter -> InterResources
        VerseFont.Lora -> LoraResources
        VerseFont.JetBrainsMono -> JetBrainsMonoResources
    }
    val regular = Font(resources.regular, FontWeight.Normal, FontStyle.Normal)
    val medium = Font(resources.medium, FontWeight.Medium, FontStyle.Normal)
    val semiBold = Font(resources.semiBold, FontWeight.SemiBold, FontStyle.Normal)
    val bold = Font(resources.bold, FontWeight.Bold, FontStyle.Normal)
    val italic = Font(resources.italic, FontWeight.Normal, FontStyle.Italic)
    val boldItalic = Font(resources.boldItalic, FontWeight.Bold, FontStyle.Italic)
    return remember(regular, medium, semiBold, bold, italic, boldItalic) {
        FontFamily(regular, medium, semiBold, bold, italic, boldItalic)
    }
}
