package com.github.adibfara.verse.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class VerseSpacing(
    val none: Dp = 0.dp,
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

@Immutable
data class VerseShapes(
    val small: Shape = RoundedCornerShape(4.dp),
    val medium: Shape = RoundedCornerShape(6.dp),
    val tab: Shape = RoundedCornerShape(8.dp),
    val pill: Shape = RoundedCornerShape(10.dp),
    val large: Shape = RoundedCornerShape(12.dp),
    val card: Shape = RoundedCornerShape(12.dp),
    val round: Shape = RoundedCornerShape(50),
    val window: Shape = RoundedCornerShape(12.dp),
    val windowWindows: Shape = RoundedCornerShape(8.dp),
    val bottomSheet: Shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
)

@Immutable
data class VerseMotion(
    val fastMillis: Int = 110,
    val standardMillis: Int = 190,
    val emphasizedMillis: Int = 250,
)

@Immutable
data class VerseElevation(
    val none: Dp = 0.dp,
    val subtle: Dp = 4.dp,
    val popup: Dp = 10.dp,
    val overlay: Dp = 18.dp,
    val dialog: Dp = 24.dp,
)

@Immutable
data class VerseSizes(
    val iconSmall: Dp = 14.dp,
    val icon: Dp = 16.dp,
    val iconLarge: Dp = 20.dp,
    val iconButton: Dp = 26.dp,
    val iconButtonSmall: Dp = 22.dp,
    val rowHeight: Dp = 30.dp,
    val sidebarHeaderHeight: Dp = 36.dp,
    val tabBarHeight: Dp = 42.dp,
    val tabHeight: Dp = 30.dp,
    val tabMinWidth: Dp = 148.dp,
    val tabMaxWidth: Dp = 236.dp,
    val toolbarHeight: Dp = 38.dp,
    val pillToolbarHeight: Dp = 32.dp,
    val actionCircleSize: Dp = 30.dp,
    val statusBarHeight: Dp = 24.dp,
    val sidebarMinWidth: Dp = 160.dp,
    val sidebarMaxWidth: Dp = 520.dp,
    val sidebarDefaultWidth: Dp = 260.dp,
    val editorMaxWidth: Dp = 828.dp,
    val editorHorizontalPadding: Dp = 48.dp,
    val splitterWidth: Dp = 6.dp,
    val splitterActiveWidth: Dp = 2.dp,
    val borderWidth: Dp = 1.dp,
    val indentStep: Dp = 16.dp,
    val touchTarget: Dp = 48.dp,
    val bottomBarHeight: Dp = 56.dp,
    val mobileTopBarHeight: Dp = 56.dp,
    val editorBottomPadding: Dp = 160.dp,
    val floatingBarHeight: Dp = 44.dp,
    val floatingBarInset: Dp = 10.dp,
    val badgeMinWidth: Dp = 24.dp,
    val stepperValueWidth: Dp = 40.dp,
    val dialogMinWidth: Dp = 380.dp,
    val dialogMaxWidth: Dp = 560.dp,
    val dialogMaxListHeight: Dp = 360.dp,
    val pickerMaxWidth: Dp = 560.dp,
    val pickerRecentMaxHeight: Dp = 340.dp,
    val searchPanelWidth: Dp = 720.dp,
    val searchResultsHeight: Dp = 420.dp,
    val outlinePanelWidth: Dp = 260.dp,
    val menuPanelWidth: Dp = 240.dp,
    val menuMinWidth: Dp = 210.dp,
    val menuMaxWidth: Dp = 320.dp,
    val outlinePanelMaxHeight: Dp = 380.dp,
    val scrollbarWidth: Dp = 4.dp,
    val scrollbarHoverWidth: Dp = 6.dp,
    val scrollbarTrackWidth: Dp = 12.dp,
    val scrollbarHitPadding: Dp = 4.dp,
    val scrollbarMinThumbLength: Dp = 28.dp,
    val sheetHandleWidth: Dp = 40.dp,
    val sheetHandleHeight: Dp = 4.dp,
    val switchWidth: Dp = 36.dp,
    val switchHeight: Dp = 20.dp,
    val switchThumbSize: Dp = 16.dp,
    val switchPadding: Dp = 2.dp,
    val tooltipOffset: Dp = 6.dp,
    val explorerActiveIndicatorWidth: Dp = 2.5.dp,
    val tableCellMinWidth: Dp = 72.dp,
    val tableCellMaxWidth: Dp = 280.dp,
    val tableImageMinWidth: Dp = 160.dp,
    val tableImageMaxHeight: Dp = 180.dp,
    val tableControlSize: Dp = 22.dp,
    val tableCornerRadius: Dp = 8.dp,
    val codeBlockCornerRadius: Dp = 8.dp,
    val imageCornerRadius: Dp = 8.dp,
    val imageMaxHeight: Dp = 420.dp,
    val macTrafficLightSize: Dp = 12.dp,
    val macTrafficLightSpacing: Dp = 8.dp,
    val macTrafficLightBorderWidth: Dp = 0.5.dp,
    val slideshowMaxWidth: Dp = 1120.dp,
    val slideshowHorizontalPadding: Dp = 64.dp,
    val slideshowVerticalPadding: Dp = 44.dp,
    val slideshowProgressHeight: Dp = 3.dp,
    val slideshowCalloutBarWidth: Dp = 4.dp,
    val slideshowOverviewCardMinWidth: Dp = 220.dp,
)

const val MobileUiScale: Float = 1.2f

const val UnsupportedFileAlpha: Float = 0.6f

fun mobileSpacing(): VerseSpacing = VerseSpacing(
    xxs = 3.dp,
    xs = 6.dp,
    sm = 10.dp,
    md = 14.dp,
    lg = 18.dp,
    xl = 24.dp,
    xxl = 32.dp,
)

fun mobileSizes(): VerseSizes = VerseSizes(
    iconSmall = 16.dp,
    icon = 20.dp,
    iconLarge = 24.dp,
    iconButton = 40.dp,
    iconButtonSmall = 34.dp,
    rowHeight = 44.dp,
    tabHeight = 40.dp,
    toolbarHeight = 52.dp,
    statusBarHeight = 30.dp,
    indentStep = 18.dp,
    bottomBarHeight = 56.dp,
    mobileTopBarHeight = 64.dp,
    editorBottomPadding = 148.dp,
    editorHorizontalPadding = 18.dp,
    floatingBarHeight = 52.dp,
    floatingBarInset = 12.dp,
    badgeMinWidth = 28.dp,
    dialogMinWidth = 260.dp,
    switchWidth = 44.dp,
    switchHeight = 24.dp,
    switchThumbSize = 20.dp,
    tableCellMinWidth = 104.dp,
    tableCellMaxWidth = 220.dp,
    tableImageMinWidth = 120.dp,
    tableImageMaxHeight = 140.dp,
    tableControlSize = 28.dp,
    slideshowHorizontalPadding = 22.dp,
    slideshowVerticalPadding = 24.dp,
    slideshowOverviewCardMinWidth = 152.dp,
)
