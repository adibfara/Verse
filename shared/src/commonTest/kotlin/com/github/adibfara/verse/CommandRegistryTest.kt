package com.github.adibfara.verse

import com.github.adibfara.verse.core.command.CommandRegistry
import com.github.adibfara.verse.core.command.Commands
import com.github.adibfara.verse.core.command.KeyBinding
import com.github.adibfara.verse.core.command.ShortcutKey
import com.github.adibfara.verse.core.command.fuzzyMatch
import com.github.adibfara.verse.core.command.fuzzyScore
import com.github.adibfara.verse.core.platform.GlassBackdropKind
import com.github.adibfara.verse.core.platform.LiquidGlassSupport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommandRegistryTest {

    private val registry = CommandRegistry()

    @Test
    fun noDuplicateCommandIds() {
        assertEquals(emptyList(), registry.duplicateIds())
    }

    @Test
    fun noConflictingDefaultBindings() {
        assertEquals(emptyList(), registry.conflictingBindings())
    }

    @Test
    fun resolvesBindingToCommand() {
        val binding = KeyBinding(ShortcutKey.N, control = true)
        assertEquals(Commands.NewNote.id, registry.resolve(binding))
    }

    @Test
    fun shiftVariantsResolveSeparately() {
        assertEquals(
            Commands.NewFolder.id,
            registry.resolve(KeyBinding(ShortcutKey.N, control = true, shift = true)),
        )
        assertEquals(
            Commands.PreviousTab.id,
            registry.resolve(KeyBinding(ShortcutKey.Tab, control = true, shift = true)),
        )
    }

    @Test
    fun unknownBindingResolvesToNothing() {
        assertNull(registry.resolve(KeyBinding(ShortcutKey.Q, control = true, alt = true)))
    }

    @Test
    fun overridesReplaceDefaultBindings() {
        val custom = KeyBinding(ShortcutKey.K, control = true)
        val overridden = CommandRegistry(overrides = mapOf(Commands.NewNote.id to custom))
        assertEquals(Commands.NewNote.id, overridden.resolve(custom))
        assertNull(overridden.resolve(KeyBinding(ShortcutKey.N, control = true)))
    }

    @Test
    fun tabJumpCommandsRoundTripTheirIndex() {
        (0..8).forEach { index ->
            assertEquals(index, Commands.tabIndexOf(Commands.jumpToTabId(index)))
        }
        assertNull(Commands.tabIndexOf(Commands.NewNote.id))
    }

    @Test
    fun searchFindsCommandsByPartialTitle() {
        val results = registry.search("sidebar")
        assertTrue(results.any { it.id == Commands.ToggleSidebar.id })
    }

    @Test
    fun searchWithBlankQueryReturnsEverything() {
        assertEquals(registry.commands.size, registry.search("").size)
    }

    @Test
    fun bindingLabelsAreReadable() {
        assertEquals("Ctrl+N", Commands.NewNote.binding?.label)
        assertEquals("Ctrl+Shift+N", Commands.NewFolder.binding?.label)
        assertEquals("Ctrl+,", Commands.OpenSettings.binding?.label)
        assertEquals("Ctrl+=", Commands.IncreaseFontSize.binding?.label)
        assertEquals("Ctrl+-", Commands.DecreaseFontSize.binding?.label)
    }

    @Test
    fun aliasBindingsResolveToTheirCommand() {
        assertEquals(
            Commands.IncreaseFontSize.id,
            registry.resolve(KeyBinding(ShortcutKey.Equals, control = true, shift = true)),
        )
        assertEquals(
            Commands.IncreaseFontSize.id,
            registry.resolve(KeyBinding(ShortcutKey.Plus, control = true)),
        )
    }

    @Test
    fun setOverridesUpdatesResolvedBindings() {
        val custom = KeyBinding(ShortcutKey.K, control = true)
        registry.setOverrides(mapOf(Commands.NewNote.id to custom))
        assertEquals(Commands.NewNote.id, registry.resolve(custom))
        assertNull(registry.resolve(KeyBinding(ShortcutKey.N, control = true)))
    }

    @Test
    fun nullOverrideUnbindsACommand() {
        registry.setOverrides(mapOf(Commands.NewNote.id to null))
        assertNull(registry.resolve(KeyBinding(ShortcutKey.N, control = true)))
        assertNull(registry.bindingFor(Commands.NewNote.id))
    }

    @Test
    fun overridesDropDefaultAliases() {
        val custom = KeyBinding(ShortcutKey.K, control = true)
        registry.setOverrides(mapOf(Commands.IncreaseFontSize.id to custom))
        assertNull(registry.resolve(KeyBinding(ShortcutKey.Equals, control = true)))
        assertNull(registry.resolve(KeyBinding(ShortcutKey.Plus, control = true)))
        assertEquals(Commands.IncreaseFontSize.id, registry.resolve(custom))
    }

    @Test
    fun overrideClaimsBindingFromAnotherCommandsPrimary() {
        registry.setOverrides(mapOf(Commands.NewNote.id to KeyBinding(ShortcutKey.S, control = true)))
        assertEquals(
            Commands.NewNote.id,
            registry.resolve(KeyBinding(ShortcutKey.S, control = true)),
        )
        assertNull(registry.bindingFor(Commands.Save.id))
        assertEquals(emptyList(), registry.conflictingBindings())
    }

    @Test
    fun overrideClaimsBindingFromAnotherCommandsAliasWithoutUnbindingIt() {
        val plus = KeyBinding(ShortcutKey.Plus, control = true)
        registry.setOverrides(mapOf(Commands.NewNote.id to plus))
        assertEquals(Commands.NewNote.id, registry.resolve(plus))
        assertEquals(
            Commands.IncreaseFontSize.id,
            registry.resolve(KeyBinding(ShortcutKey.Equals, control = true)),
        )
        assertEquals(emptyList(), registry.conflictingBindings())
    }

    @Test
    fun newEditingAndViewCommandsResolveCleanlyWithNoCollisions() {
        assertEquals(emptyList(), registry.duplicateIds())
        assertEquals(emptyList(), registry.conflictingBindings())
        assertEquals(Commands.ToggleSidebar.id, registry.resolve(KeyBinding(ShortcutKey.Backslash, control = true)))
        assertEquals(Commands.ToggleBold.id, registry.resolve(KeyBinding(ShortcutKey.B, control = true)))
        assertEquals(Commands.ToggleInlineCode.id, registry.resolve(KeyBinding(ShortcutKey.Backtick, control = true)))
        assertEquals(Commands.ResetFontSize.id, registry.resolve(KeyBinding(ShortcutKey.Digit0, control = true)))
        assertEquals(Commands.ToggleFocusMode.id, registry.resolve(KeyBinding(ShortcutKey.F11)))
        assertEquals(Commands.MoveLineUp.id, registry.resolve(KeyBinding(ShortcutKey.ArrowUp, alt = true)))
        assertEquals(Commands.MoveLineDown.id, registry.resolve(KeyBinding(ShortcutKey.ArrowDown, alt = true)))
        assertEquals(Commands.OpenDailyNote.id, registry.resolve(KeyBinding(ShortcutKey.D, control = true, alt = true)))
        assertEquals("Ctrl+`", Commands.ToggleInlineCode.binding?.label)
        assertEquals("Ctrl+0", Commands.ResetFontSize.binding?.label)
        assertEquals("F11", Commands.ToggleFocusMode.binding?.label)
        (1..6).forEach { level ->
            assertEquals(level, Commands.headingLevelOf(Commands.headingId(level)))
        }
        assertNull(Commands.headingLevelOf(Commands.NewNote.id))
    }

    @Test
    fun fuzzyMatchReturnsOptimalIndicesAndRanksBoundariesAboveScatteredMatches() {
        val camel = fuzzyMatch("SettingsViewModel.kt", "svm")
        assertNotNull(camel)
        assertEquals(listOf(0, 8, 12), camel.matchedIndices)
        assertEquals(camel.score, fuzzyScore("SettingsViewModel.kt", "svm"))

        val exact = fuzzyScore("note", "note")!!
        val prefix = fuzzyScore("note.md", "note")!!
        val pathStart = fuzzyScore("dir/note.md", "note")!!
        val wordStart = fuzzyScore("my_note.md", "note")!!
        val midWord = fuzzyScore("anote.md", "note")!!
        val scattered = fuzzyScore("n_o_t_e.md", "note")!!

        assertTrue(exact < prefix)
        assertTrue(prefix < pathStart)
        assertTrue(pathStart <= wordStart)
        assertTrue(wordStart < midWord)
        assertTrue(wordStart < scattered)

        val acronym = fuzzyScore("Toggle sidebar", "ts")!!
        val midSuffix = fuzzyScore("artists", "ts")!!
        assertTrue(acronym < midSuffix)

        assertEquals(0, fuzzyScore("anything", ""))
        assertNull(fuzzyMatch("abc", "xyz"))
    }

    @Test
    fun availableCommandsExposeLiquidGlassToggleOnlyWhenSupported() {
        val macSupported = Commands.available(
            LiquidGlassSupport(
                isSupported = true,
                defaultEnabled = true,
                usesNativeLiquidGlass = true,
                kind = GlassBackdropKind.MacOsLiquidGlass,
            ),
        )
        val windowsSupported = Commands.available(
            LiquidGlassSupport(
                isSupported = true,
                defaultEnabled = false,
                usesNativeLiquidGlass = false,
                kind = GlassBackdropKind.WindowsAcrylic,
            ),
        )
        val unsupported = Commands.available(LiquidGlassSupport())

        assertEquals(
            "Toggle Liquid Glass",
            macSupported.first { it.id == Commands.ToggleLiquidGlass.id }.title,
        )
        assertEquals(
            "Toggle glass effect",
            windowsSupported.first { it.id == Commands.ToggleLiquidGlass.id }.title,
        )
        assertFalse(unsupported.any { it.id == Commands.ToggleLiquidGlass.id })
        assertEquals(macSupported.size - 1, unsupported.size)
    }
}
