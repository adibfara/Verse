# core/designsystem

## Layout

- `theme/` — `VerseTheme.colors` / `.typography` / `.spacing` / `.shapes` / `.sizes` / `.motion` / `.elevation`, plus `ThemeDefinition.kt` (5 curated `BuiltInThemes`: `Cream`, `Paper`, `Sepia`, `Charcoal`, `Obsidian`, resolved via `resolveTheme(mode, themeId)`), `VerseColors.kt` (including `codeKeyword`/`codeString`/`codeComment`/`codeNumber`/`statusSaved`/`shadow`), `VerseTypography.kt` (optical `letterSpacing` + `brandTitle` decoupled from `editorFontSize`).
- `component/VersePrimitives.kt` — `VerseText`, `VerseIcon`, `VerseIconButton` (with optional delayed `tooltip` + `shortcut` badge), `VerseListRow`, `VerseFloatingBar`, `VerseDivider`.
- `component/VerseControls.kt` — `VerseTextField`, `VerseButton`, `VerseDialog`, `VerseStepper`, `VerseSplitter` (density-scaled dp drag with `dragDivisor` + `onDoubleClick` reset), `VerseSegmentedControl`, `VerseSwitch`, `VerseKeycap`.
- `component/VerseScrollbar.kt` — KMP-safe auto-fading overlay scrollbars (`VerseVerticalScrollbar`, `VerseLazyVerticalScrollbar`) backed by `VerseTheme.colors.scrollbar`.
- `component/VerseMenu.kt` — `MenuEntry` (`Action` / `Stepper` / `Separator`) and `VerseContextMenu`; a `Stepper` row keeps the menu open while its `-` / `+` are pressed.
- `component/VerseMorphMenu.kt` — morphing anchored overflow menu.
- `component/VerseBottomSheet.kt` — `VerseBottomSheet` (top-only rounded corners, centered drag handle, `navigationBarsPadding()`, entrance animation) and `VerseMenuSheetList` (the mobile equivalent of a context menu).
- `component/VerseIcons.kt` — every icon in the app, as hand-built Lucide-style stroke paths.
- `component/PointerInteractions.kt` — `onSecondaryClick`, `onBackgroundSecondaryClick`, `onTertiaryClick`, `itemActions` (expect/actual).

## Rules

- Zero hard-coded colours or dimensions outside `theme/`; read `VerseTheme.*`. That is what makes a new theme free. `HouseStyleTest` fails a colour literal anywhere else.
- **No default Material ripples:** Every custom clickable element passes `indication = null` and uses `animateColorAsState(tween(VerseTheme.motion.fastMillis))` + `collectIsHoveredAsState()` / `collectIsPressedAsState()` for tactile feedback.
- **No `Color.Transparent` in `animateColorAsState`:** `Color.Transparent` is transparent black (`0x00000000`), so Oklab interpolation between it and a lighter hover/border/accent color flashes dark mid-transition. Always use `<targetColor>.copy(alpha = 0f)` for the transparent resting state (`HouseStyleTest` enforces this).
- Floating surfaces (`VerseDialog`, `VerseContextMenu`, `VerseMorphMenu`, `VerseFloatingBar`, `VerseBottomSheet`, `SearchOverlay`, `FormatPopup`) pair `shadow(VerseTheme.elevation.*, shape, ambientColor = colors.shadow, spotColor = colors.shadow)` with a 1 dp `colors.border` / `borderStrong`.
- `material-icons-extended` does not exist for Compose MP 1.12 (it stopped at 1.7.3). Add a path to `VerseIcons` instead; `ImageVector.Builder.path` needs `import androidx.compose.ui.graphics.vector.path`.
- Never use `PointerButton` or `PointerEvent.button` — desktop-only, breaks the Android build. Use `onSecondaryClick` on the target itself, and `onBackgroundSecondaryClick` on a container whose children handle their own secondary clicks: it skips events a descendant already consumed, so a row menu cannot also open the container menu.
- Menus are hand-built, never Material `DropdownMenu` — that API is used nowhere in the repo. Desktop: `VerseContextMenu`; mobile: `VerseMenuSheetList` inside `VerseBottomSheet`.
- `MenuEntry.Action` rows are plain `clickable` on purpose (no `VerseIconButton`), so opening a menu never steals focus.
