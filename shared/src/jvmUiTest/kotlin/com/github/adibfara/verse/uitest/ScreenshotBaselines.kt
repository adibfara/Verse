package com.github.adibfara.verse.uitest

import java.awt.image.BufferedImage
import java.io.File
import java.util.Locale
import javax.imageio.ImageIO

fun VerseUiDriver.assertScreenshot(
    label: String,
    channelTolerance: Int = 4,
    maxMismatchFraction: Double = 0.002,
) {
    val snapshot = step(label)
    val actualFile = File(captureDir, snapshot.imageFile)
    val baselineFile = File(
        File(resolveBaselinesRoot(), sanitizeSegment(scenarioName)),
        "${sanitizeSegment(label)}.png",
    )
    val update = updateBaselinesEnabled()
    if (update) {
        baselineFile.parentFile.mkdirs()
        actualFile.copyTo(baselineFile, overwrite = true)
        println("[VerseUiTest] updated baseline ${baselineFile.absolutePath}")
        return
    }
    if (!baselineFile.isFile) {
        throw AssertionError(
            "Missing baseline screenshot for '$scenarioName' / '$label'.\n" +
                "Expected: ${baselineFile.absolutePath}\n" +
                "Actual capture: ${actualFile.absolutePath}\n" +
                "Generate/update baselines with: ./gradlew :shared:uiTest --tests \"*<YourScenario>*\" -Pverse.updateBaselines=true",
        )
    }

    val baseline = ImageIO.read(baselineFile)
        ?: error("Could not decode baseline PNG: ${baselineFile.absolutePath}")
    val actual = ImageIO.read(actualFile)
        ?: error("Could not decode captured PNG: ${actualFile.absolutePath}")

    if (baseline.width != actual.width || baseline.height != actual.height) {
        throw AssertionError(
            "Screenshot size mismatch for '$scenarioName' / '$label': " +
                "baseline ${baseline.width}x${baseline.height}, actual ${actual.width}x${actual.height}.\n" +
                "Baseline: ${baselineFile.absolutePath}\n" +
                "Actual: ${actualFile.absolutePath}\n" +
                "Regenerate with -Pverse.updateBaselines=true if the viewport intentionally changed.",
        )
    }

    val totalPixels = baseline.width.toLong() * baseline.height.toLong()
    var mismatchedPixels = 0L
    val diff = BufferedImage(baseline.width, baseline.height, BufferedImage.TYPE_INT_RGB)
    for (y in 0 until baseline.height) {
        for (x in 0 until baseline.width) {
            val expected = baseline.getRGB(x, y)
            val observed = actual.getRGB(x, y)
            val differs = maxChannelDifference(expected, observed) > channelTolerance
            if (differs) {
                mismatchedPixels++
                diff.setRGB(x, y, MismatchColor)
            } else {
                val r = (observed shr 16) and 0xFF
                val g = (observed shr 8) and 0xFF
                val b = observed and 0xFF
                val gray = (((r * 299 + g * 587 + b * 114) / 1000) * 0.25).toInt().coerceIn(0, 255)
                diff.setRGB(x, y, (gray shl 16) or (gray shl 8) or gray)
            }
        }
    }

    val mismatchFraction = mismatchedPixels.toDouble() / totalPixels.toDouble()
    if (mismatchFraction > maxMismatchFraction) {
        val diffFile = File(captureDir, "${snapshot.imageFile.removeSuffix(".png")}.diff.png")
        ImageIO.write(diff, "png", diffFile)
        val percent = String.format(Locale.ROOT, "%.4f%%", mismatchFraction * 100.0)
        val allowed = String.format(Locale.ROOT, "%.4f%%", maxMismatchFraction * 100.0)
        throw AssertionError(
            "Screenshot mismatch for '$scenarioName' / '$label': $percent of pixels differ " +
                "($mismatchedPixels / $totalPixels, channelTolerance=$channelTolerance, allowed=$allowed).\n" +
                "Baseline: ${baselineFile.absolutePath}\n" +
                "Actual: ${actualFile.absolutePath}\n" +
                "Diff (red = mismatched): ${diffFile.absolutePath}\n" +
                "If this change is expected, update with -Pverse.updateBaselines=true.",
        )
    }
    println(
        "[VerseUiTest] screenshot matched '$label' ($mismatchedPixels mismatched pixels, " +
            String.format(Locale.ROOT, "%.4f%%", mismatchFraction * 100.0) + ")",
    )
}

private fun maxChannelDifference(first: Int, second: Int): Int {
    val alpha = kotlin.math.abs(((first shr 24) and 0xFF) - ((second shr 24) and 0xFF))
    val red = kotlin.math.abs(((first shr 16) and 0xFF) - ((second shr 16) and 0xFF))
    val green = kotlin.math.abs(((first shr 8) and 0xFF) - ((second shr 8) and 0xFF))
    val blue = kotlin.math.abs((first and 0xFF) - (second and 0xFF))
    return maxOf(alpha, red, green, blue)
}

private fun updateBaselinesEnabled(): Boolean {
    if (System.getProperty("verse.updateBaselines")?.equals("true", ignoreCase = true) == true) return true
    val env = System.getenv("VERSE_UPDATE_BASELINES") ?: return false
    return env == "1" || env.equals("true", ignoreCase = true)
}

private fun resolveBaselinesRoot(): File {
    val configured = System.getProperty("verse.uiBaselinesDir")?.takeIf { it.isNotBlank() }
    if (configured != null) return File(configured)
    var directory: File? = File("").absoluteFile
    while (directory != null) {
        val candidate = File(directory, "shared/src/jvmUiTest/baselines")
        if (candidate.isDirectory) return candidate
        if (File(directory, "settings.gradle.kts").isFile) return candidate
        directory = directory.parentFile
    }
    return File("src/jvmUiTest/baselines")
}

private const val MismatchColor = 0xFFFF0000.toInt()
