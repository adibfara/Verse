package com.github.adibfara.verse

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import com.github.adibfara.verse.app.DesktopMenuState
import com.github.adibfara.verse.core.command.Commands
import com.github.adibfara.verse.core.command.KeyBinding
import com.github.adibfara.verse.core.command.ShortcutKey
import java.awt.Panel
import java.awt.event.KeyEvent as AwtKeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MacMenuBarTest {

    @Test
    fun detectsMacOsVariantsOnly() {
        assertTrue(isMacOs("Mac OS X"))
        assertTrue(isMacOs("macOS"))
        assertTrue(isMacOs("Darwin"))
        assertFalse(isMacOs("Windows 11"))
        assertFalse(isMacOs("Linux"))
        assertFalse(isMacOs(""))
    }

    @Test
    fun mapsEveryShortcutKeyToComposeKey() {
        val mapped = ShortcutKey.entries.map { it.toComposeKey() }
        assertEquals(ShortcutKey.entries.size, mapped.toSet().size)
    }

    @Test
    fun mapsBindingsToMacMenuShortcutsAndAvoidsSystemCollisions() {
        assertEquals(
            KeyShortcut(Key.N, meta = true),
            KeyBinding(ShortcutKey.N, control = true).toMacKeyShortcut(),
        )
        assertEquals(
            KeyShortcut(Key.N, meta = true, shift = true),
            KeyBinding(ShortcutKey.N, control = true, shift = true).toMacKeyShortcut(),
        )
        assertEquals(
            KeyShortcut(Key.Tab, ctrl = true),
            KeyBinding(ShortcutKey.Tab, control = true).toMacKeyShortcut(),
        )
        assertEquals(
            KeyShortcut(Key.Tab, ctrl = true, shift = true),
            KeyBinding(ShortcutKey.Tab, control = true, shift = true).toMacKeyShortcut(),
        )
        assertEquals(
            KeyShortcut(Key.F11),
            KeyBinding(ShortcutKey.F11).toMacKeyShortcut(),
        )

        assertNull(KeyBinding(ShortcutKey.H, control = true).toMacKeyShortcut())
        assertNull(KeyBinding(ShortcutKey.Q, control = true).toMacKeyShortcut())
        assertNull(KeyBinding(ShortcutKey.M, control = true).toMacKeyShortcut())
        assertNull(KeyBinding(ShortcutKey.Comma, control = true).toMacKeyShortcut())
        assertNull(KeyBinding(ShortcutKey.H, control = true, alt = true).toMacKeyShortcut())

        assertEquals(
            KeyShortcut(Key.H, meta = true, shift = true),
            KeyBinding(ShortcutKey.H, control = true, shift = true).toMacKeyShortcut(),
        )
        assertEquals(
            KeyShortcut(Key.F, meta = true, alt = true),
            KeyBinding(ShortcutKey.F, control = true, alt = true).toMacKeyShortcut(),
        )
    }

    @Test
    fun respectsShortcutOverridesAndSuppressesWhileSettingsAreOpen() {
        val customBinding = KeyBinding(ShortcutKey.F, control = true, alt = true)
        val state = DesktopMenuState(
            settingsOpen = false,
            shortcuts = mapOf(Commands.Replace.id to customBinding),
        )
        assertEquals(
            KeyShortcut(Key.F, meta = true, alt = true),
            macMenuShortcutFor(state, Commands.Replace.id),
        )
        assertNull(macMenuShortcutFor(state.copy(settingsOpen = true), Commands.Replace.id))
        assertNull(macMenuShortcutFor(state.copy(shortcuts = emptyMap()), Commands.Replace.id))
    }

    @Test
    fun createsMetaPressedAndReleasedEditKeyEvents() {
        val target = Panel()
        val (pressed, released) = createMacEditKeyEvents(
            target = target,
            keyCode = AwtKeyEvent.VK_C,
            keyChar = 'c',
            timestamp = 1234L,
        )

        assertNotNull(pressed)
        assertEquals(AwtKeyEvent.KEY_PRESSED, pressed.id)
        assertEquals(AwtKeyEvent.VK_C, pressed.keyCode)
        assertEquals('c', pressed.keyChar)
        assertEquals(AwtKeyEvent.KEY_LOCATION_STANDARD, pressed.keyLocation)
        assertTrue(pressed.isMetaDown)

        assertEquals(AwtKeyEvent.KEY_RELEASED, released.id)
        assertEquals(AwtKeyEvent.VK_C, released.keyCode)
        assertEquals('c', released.keyChar)
        assertEquals(AwtKeyEvent.KEY_LOCATION_STANDARD, released.keyLocation)
        assertTrue(released.isMetaDown)
    }
}
