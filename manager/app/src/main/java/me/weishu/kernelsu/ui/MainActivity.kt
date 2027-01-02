package me.weishu.kernelsu.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.pager.PagerDefaults.pageNestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ksuApp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import me.weishu.kernelsu.ui.component.material.LocalBarSource
import me.weishu.kernelsu.ui.component.bottombar.BottomBar
import me.weishu.kernelsu.ui.component.bottombar.MainPagerState
import me.weishu.kernelsu.ui.component.bottombar.NavigationBadgeState
import me.weishu.kernelsu.ui.component.bottombar.NavigationRailMaterial
import me.weishu.kernelsu.ui.component.bottombar.rememberMainPagerState
import me.weishu.kernelsu.ui.component.bottombar.rememberMaterialNavigationRailState
import me.weishu.kernelsu.ui.component.bottombar.useNavigationRail
import me.weishu.kernelsu.ui.navigation3.IntentDispatcher
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Navigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.navigation3.rememberNavigator
import me.weishu.kernelsu.ui.navigation3.swipeToDismiss
import me.weishu.kernelsu.ui.screen.about.AboutScreen
import me.weishu.kernelsu.ui.screen.appprofile.AppProfileScreen
import me.weishu.kernelsu.ui.screen.colorpalette.ColorPaletteScreen
import me.weishu.kernelsu.ui.screen.executemoduleaction.ExecuteModuleActionScreen
import me.weishu.kernelsu.ui.screen.flash.FlashScreen
import me.weishu.kernelsu.ui.screen.home.HomePager
import me.weishu.kernelsu.ui.screen.install.InstallScreen
import me.weishu.kernelsu.ui.screen.module.ModulePager
import me.weishu.kernelsu.ui.screen.modulerepo.ModuleRepoDetailScreen
import me.weishu.kernelsu.ui.screen.modulerepo.ModuleRepoScreen
import me.weishu.kernelsu.ui.screen.scriptrun.ScriptRunScreen
import me.weishu.kernelsu.ui.screen.settings.SettingPager
import me.weishu.kernelsu.ui.screen.sulog.SulogScreen
import me.weishu.kernelsu.ui.screen.superuser.SuperUserPager
import me.weishu.kernelsu.ui.screen.template.AppProfileTemplateScreen
import me.weishu.kernelsu.ui.screen.templateeditor.TemplateEditorScreen
import me.weishu.kernelsu.ui.theme.KernelSUTheme
import me.weishu.kernelsu.ui.theme.LocalColorMode
import me.weishu.kernelsu.ui.theme.LocalEnableNavigationBadge
import me.weishu.kernelsu.ui.theme.LocalModuleDescriptionMaxLines
import me.weishu.kernelsu.ui.util.getSuperuserCount
import me.weishu.kernelsu.ui.util.install
import me.weishu.kernelsu.ui.viewmodel.MainActivityViewModel
import me.weishu.kernelsu.ui.viewmodel.MainPagerConfig
import me.weishu.kernelsu.ui.viewmodel.ModuleViewModel
import me.weishu.kernelsu.ui.viewmodel.SuperUserViewModel

class MainActivity : ComponentActivity() {

    private val intentChannel = Channel<Intent>(capacity = Channel.BUFFERED)
    private var contentReady = false
    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_KernelSU)
        val splashEnd = SystemClock.uptimeMillis() + 500L
        super.onCreate(savedInstanceState)
        val decor = window.decorView
        decor.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!contentReady || SystemClock.uptimeMillis() < splashEnd) return false
                decor.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })

        val isManager = Natives.isManager
        if (isManager && Natives.kernelUAPIVersion == Natives.managerUAPIVersion) install()

        if (savedInstanceState == null) intent?.let { intentChannel.trySend(it) }

        setContent {
            val viewModel = viewModel<MainActivityViewModel>()
            val moduleViewModel = viewModel<ModuleViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val selectedMainPage by viewModel.selectedMainPage.collectAsStateWithLifecycle()
            val appSettings = uiState.appSettings
            val darkMode = appSettings.colorMode.isDark || (appSettings.colorMode.isSystem && isSystemInDarkTheme())

            DisposableEffect(darkMode) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkMode },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkMode },
                )
                window.isNavigationBarContrastEnforced = false
                onDispose { }
            }

            val navigator = rememberNavigator(Route.Main)
            val context = LocalContext.current
            val uriHandler = LocalUriHandler.current
            val systemDensity = LocalDensity.current
            val density = remember(systemDensity, uiState.pageScale) {
                Density(systemDensity.density * uiState.pageScale, systemDensity.fontScale)
            }

            CompositionLocalProvider(
                LocalUriHandler provides object : UriHandler {
                    override fun openUri(uri: String) {
                        try {
                            uriHandler.openUri(uri)
                        } catch (_: IllegalArgumentException) {
                            Toast.makeText(context, R.string.external_link_open_failed, Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                LocalNavigator provides navigator,
                LocalDensity provides density,
                LocalColorMode provides appSettings.colorMode.value,
                LocalEnableNavigationBadge provides uiState.enableNavigationBadge,
                LocalModuleDescriptionMaxLines provides uiState.moduleDescriptionMaxLines,
            ) {
                KernelSUTheme(appSettings = appSettings) {
                    val flashRoute = navigator.current() as? Route.Flash
                    var flashBackEnabled by remember(flashRoute) { mutableStateOf(false) }
                    val scriptRunRoute = navigator.current() as? Route.ScriptRun
                    var scriptRunBackEnabled by remember(scriptRunRoute) { mutableStateOf(true) }
                    val allowSwipeDismiss = uiState.enableSwipeDismiss && navigator.backStackSize() > 1 &&
                        (flashRoute == null || flashBackEnabled) && (scriptRunRoute == null || scriptRunBackEnabled)
                    val motion = rememberBackMotion(navigator)
                    val goBack = {
                        motion.commit(navigator.current())
                        when (val top = navigator.current()) {
                            is Route.TemplateEditor -> {
                                if (top.readOnly) navigator.pop() else navigator.setResult("template_edit", true)
                            }
                            else -> navigator.pop()
                        }
                    }
                    val mainScreenEntry: @Composable (Route) -> Unit = {
                        MainScreen(
                            initialPage = selectedMainPage,
                            moduleViewModel = moduleViewModel,
                            pagerInterceptionMode = uiState.pagerInterceptionMode,
                            onPageChanged = viewModel::setSelectedMainPage,
                        )
                    }

                    val navDisplay = @Composable {
                        val motionScheme = MaterialTheme.motionScheme
                        NavDisplay(
                            backStack = navigator.backStack,
                            entryDecorators = listOf(
                                rememberSaveableStateHolderNavEntryDecorator(),
                                rememberViewModelStoreNavEntryDecorator(),
                                rememberBackDecorator(motion, darkMode),
                            ),
                            modifier = Modifier.swipeToDismiss(allowSwipeDismiss),
                            onBack = goBack,
                            transitionSpec = {
                                slideInHorizontally(
                                    animationSpec = tween(200, easing = EmphasizedBack),
                                    initialOffsetX = { width -> width / 5 },
                                ) togetherWith ExitTransition.None
                            },
                            popTransitionSpec = {
                                if (motion.committed) backLayersOnly() else {
                                    slideInHorizontally(motionScheme.defaultEffectsSpec()) { -it / 5 } togetherWith
                                        slideOutHorizontally(motionScheme.defaultEffectsSpec()) { it }
                                }
                            },
                            predictivePopTransitionSpec = { backLayersOnly() },
                            entryProvider = entryProvider {
                                entry<Route.Main> { mainScreenEntry(it) }
                                entry<Route.About> { AboutScreen() }
                                entry<Route.Sulog> { key ->
                                    SulogScreen()
                                }
                                entry<Route.ColorPalette> { ColorPaletteScreen() }
                                entry<Route.AppProfileTemplate> { AppProfileTemplateScreen() }
                                entry<Route.TemplateEditor> { key -> TemplateEditorScreen(key.template, key.readOnly) }
                                entry<Route.AppProfile> { key -> AppProfileScreen(key) }
                                entry<Route.ModuleRepo> { key ->
                                    ModuleRepoScreen(moduleViewModel)
                                }
                                entry<Route.ModuleRepoDetail> { key ->
                                    ModuleRepoDetailScreen(
                                        key.module,
                                        moduleViewModel
                                    )
                                }
                                entry<Route.Install> { InstallScreen() }
                                entry<Route.Flash> { key ->
                                    FlashScreen(
                                        key.flashIt,
                                        onBackEnabledChange = { enabled ->
                                            if (navigator.current() == key) flashBackEnabled = enabled
                                        },
                                        onModuleFlashFinished = {
                                            moduleViewModel.markNeedRefresh()
                                            moduleViewModel.fetchModuleList()
                                        },
                                    )
                                }
                                entry<Route.ExecuteModuleAction> { key ->
                                    ExecuteModuleActionScreen(
                                        key.moduleId,
                                        key.fromShortcut
                                    )
                                }
                                entry<Route.ScriptRun> { key ->
                                    ScriptRunScreen(
                                        key.arg,
                                        onBackEnabledChange = { enabled ->
                                            if (navigator.current() == key) scriptRunBackEnabled = enabled
                                        },
                                    )
                                }
                                entry<Route.Home> { mainScreenEntry(it) }
                                entry<Route.SuperUser> { mainScreenEntry(it) }
                                entry<Route.Module> { mainScreenEntry(it) }
                                entry<Route.Settings> { mainScreenEntry(it) }
                            },
                        )
                    }

                    androidx.compose.material3.Scaffold(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        IntentDispatcher(intentChannel = intentChannel)
                        navDisplay()
                    }
                    SideEffect { contentReady = true }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intentChannel.trySend(intent)
    }
}

// Keep the stored gesture preference compatible with existing installations.
private const val CrossAxisMode = 1

// Let vertical lists scroll freely while the pager settles. Do not let a nested
// horizontal list fling the pager when it reaches the end of its own content.
private object CrossAxisScroll : NestedScrollConnection {
    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available.copy(y = 0f)
}

val LocalMainPagerState = staticCompositionLocalOf<MainPagerState> { error("LocalMainPagerState not provided") }

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun MainScreen(
    initialPage: Int = 0,
    moduleViewModel: ModuleViewModel,
    pagerInterceptionMode: Int = CrossAxisMode,
    onPageChanged: (Int) -> Unit = {},
) {
    val navController = LocalNavigator.current
    val useNavigationRail = useNavigationRail()
    val isFullFeatured = Natives.isFullFeatured()
    val materialRailState = if (useNavigationRail && isFullFeatured) {
        rememberMaterialNavigationRailState()
    } else {
        null
    }
    val railAnimating = remember(materialRailState) { materialRailState?.let { state -> { state.isAnimating } } }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { MainPagerConfig.PAGE_COUNT })
    val mainPagerState = rememberMainPagerState(
        pagerState = pagerState,
        animatePageChanges = { !useNavigationRail },
    )
    var userScrollEnabled by remember(isFullFeatured) { mutableStateOf(isFullFeatured) }

    val enableNavigationBadge = LocalEnableNavigationBadge.current
    val badgeEnabled = enableNavigationBadge && isFullFeatured
    val moduleUiState by moduleViewModel.uiState.collectAsStateWithLifecycle()

    val superUserViewModel = viewModel<SuperUserViewModel>(viewModelStoreOwner = ksuApp)
    val grantedUidCount by remember(superUserViewModel) {
        superUserViewModel.uiState
            .map { state -> state.groupedApps.count { it.anyAllowSu } }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(0)

    LifecycleResumeEffect(isFullFeatured, moduleViewModel) {
        if (isFullFeatured) {
            val state = moduleViewModel.uiState.value
            if (!state.hasLoaded && !state.isRefreshing) {
                moduleViewModel.fetchModuleList()
            }
        }
        onPauseOrDispose {}
    }

    LaunchedEffect(isFullFeatured, superUserViewModel) {
        if (isFullFeatured) {
            val state = superUserViewModel.uiState.value
            if (!state.hasLoaded && !state.isRefreshing) {
                superUserViewModel.initializePreferences()
                superUserViewModel.loadAppList()
            }
        }
    }

    // Loading the app list just for a badge is too expensive; read the kernel allowlist instead.
    var superuserCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(badgeEnabled, grantedUidCount) {
        superuserCount = if (badgeEnabled) withContext(Dispatchers.IO) { getSuperuserCount() } else 0
    }

    val navigationBadge = if (badgeEnabled) {
        NavigationBadgeState(
            superuserCount = superuserCount,
            moduleEnabledCount = moduleUiState.modules.count { it.enabled },
            moduleUpdatableCount = moduleUiState.updateInfo.count { it.value.downloadUrl.isNotBlank() },
        )
    } else {
        NavigationBadgeState()
    }
    val settledPage = mainPagerState.pagerState.settledPage
    LaunchedEffect(settledPage) {
        onPageChanged(settledPage)
    }

    val currentPage = mainPagerState.pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }

    MainScreenBackHandler(mainPagerState, navController)

    CompositionLocalProvider(
        LocalMainPagerState provides mainPagerState
    ) {
        val pagerContent = @Composable { bottomInnerPadding: Dp ->
            Box {
                HorizontalPager(
                    state = mainPagerState.pagerState,
                    overscrollEffect = null,
                    userScrollEnabled = userScrollEnabled,
                    pageNestedScrollConnection = if (pagerInterceptionMode == CrossAxisMode) {
                        CrossAxisScroll
                    } else {
                        pageNestedScrollConnection(
                            state = mainPagerState.pagerState,
                            orientation = Orientation.Horizontal,
                        )
                    },
                ) { page ->
                    val isCurrentPage = page == settledPage
                    MainPagerPage(page, railAnimating) {
                        when (page) {
                            0 -> HomePager(navController, bottomInnerPadding, isCurrentPage)
                            1 -> SuperUserPager(navController, bottomInnerPadding, isCurrentPage)
                            2 -> ModulePager(bottomInnerPadding, isCurrentPage, moduleViewModel)
                            3 -> SettingPager(navController, bottomInnerPadding, isCurrentPage)
                        }
                    }
                }
            }
        }

        if (useNavigationRail) {
            val startInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Start)
            val navBarBottomPadding = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

            androidx.compose.material3.Scaffold(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row {
                    if (materialRailState != null) {
                        NavigationRailMaterial(navigationBadge, materialRailState)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .consumeWindowInsets(startInsets)
                    ) {
                        pagerContent(navBarBottomPadding)
                    }
                }
            }
        } else {
            val navigationSource = rememberHazeState()
            val bottomBar = @Composable {
                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BottomBar(
                        navigationBadge = navigationBadge,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            androidx.compose.material3.Scaffold(
                bottomBar = { CompositionLocalProvider(LocalBarSource provides navigationSource, content = bottomBar) },
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) { innerPadding ->
                Box(if (isFullFeatured) Modifier.hazeSource(navigationSource) else Modifier) {
                    pagerContent(innerPadding.calculateBottomPadding())
                }
            }
        }
    }
}

@Composable
private fun MainPagerPage(
    page: Int,
    railAnimating: (() -> Boolean)?,
    content: @Composable () -> Unit,
) {
    if (railAnimating == null) {
        content()
        return
    }

    val pagerState = LocalMainPagerState.current.pagerState
    val freeze = remember(pagerState, page, railAnimating) {
        derivedStateOf {
            kotlin.math.abs(page - pagerState.currentPage - pagerState.currentPageOffsetFraction) >= 1f && railAnimating()
        }
    }
    // Update preloaded pages at rest, before the next swipe can expose their old layout.
    val shouldFreeze = remember(freeze) { { freeze.value } }
    Box(remember(shouldFreeze) { Modifier.keepPageWidthWhileFrozen(shouldFreeze) }) { content() }
}

private fun Modifier.keepPageWidthWhileFrozen(freeze: () -> Boolean): Modifier {
    var lastWidth: Constraints? = null
    return clipToBounds().layout { measurable, constraints ->
        val held = lastWidth
        val used = if (freeze() && held != null) {
            constraints.copy(minWidth = held.minWidth, maxWidth = held.maxWidth)
        } else {
            constraints.also { lastWidth = it }
        }
        val placeable = measurable.measure(used)
        layout(constraints.constrainWidth(placeable.width), placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }
}


@Composable
private fun MainScreenBackHandler(
    mainState: MainPagerState,
    navController: Navigator,
) {
    val isPagerBackHandlerEnabled by remember {
        derivedStateOf {
            navController.current() is Route.Main && navController.backStackSize() == 1 && mainState.selectedPage != 0
        }
    }

    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)

    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = isPagerBackHandlerEnabled,
        onBackCompleted = {
            mainState.animateToPage(0)
        }
    )
}

// Adapted from AOSP WM Shell CrossActivityBackAnimation and DefaultCrossActivityBackAnimation.
// NavDisplay owns the seek clock, cancellation and entry lifetime for both layers.
private val GestureCurve = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
private val EmphasizedBack = android.view.animation.PathInterpolator(android.graphics.Path().apply {
    moveTo(0f, 0f)
    cubicTo(0.05f, 0f, 0.133333f, 0.06f, 0.166666f, 0.4f)
    cubicTo(0.208333f, 0.82f, 0.25f, 1f, 1f, 1f)
}).let { curve -> androidx.compose.animation.core.Easing { curve.getInterpolation(it) } }

private fun backLayersOnly() = EnterTransition.None togetherWith ExitTransition.None

private class BackMotion {
    var source: Route? = null
    var destination: Route? = null
    var event by mutableStateOf<NavigationEvent?>(null)
    var active by mutableStateOf(false)
    var originY = 0f
    var committed by mutableStateOf(false)

    fun commit(current: Route?) {
        committed = event != null && current === source
    }
}

@Composable
private fun rememberBackMotion(navigator: Navigator): BackMotion {
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
    val motion = remember(dispatcher, navigator) { BackMotion() }
    LaunchedEffect(navigator.current()) {
        val expected = if (motion.committed) motion.destination else motion.source
        if (navigator.current() !== expected) {
            motion.event = null
            motion.committed = false
            motion.source = null
            motion.destination = null
        }
    }
    LaunchedEffect(dispatcher, navigator) {
        dispatcher?.transitionState?.collect { state ->
            val event = (state as? NavigationEventTransitionState.InProgress)?.latestEvent
            if (event != null) {
                if (!motion.active) {
                    motion.source = navigator.current()
                    motion.destination = navigator.backStack.getOrNull(navigator.backStack.lastIndex - 1)
                    motion.originY = event.touchY
                    motion.committed = false
                }
                motion.event = event
            }
            motion.active = event != null
        }
    }
    return motion
}

@Composable
private fun rememberBackDecorator(motion: BackMotion, dark: Boolean): NavEntryDecorator<Route> = remember(motion, dark) {
    NavEntryDecorator { entry ->
        NavEntry(navEntry = entry) { route ->
            BackLayer(route, motion, dark) { entry.Content() }
        }.Content()
    }
}

@Composable
private fun BackLayer(route: Route, motion: BackMotion, dark: Boolean, content: @Composable () -> Unit) {
    // NavDisplay can retain a popped visit while another profile opens. Retire
    // it permanently so closing the second profile cannot reveal the first.
    if (route is Route.AppProfile) {
        val navigator = LocalNavigator.current
        var retired by remember(route) { mutableStateOf(false) }
        if (retired) return
        if (navigator.current() is Route.AppProfile && route !in navigator.backStack) {
            SideEffect { retired = true }
            return
        }
    }
    val transition = LocalNavAnimatedContentScope.current.transition
    val view = LocalView.current
    val radius = view.rootWindowInsets?.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_LEFT)?.radius
    // An interrupted push can return from PostExit instead of PreEnter.
    val phase by transition.animateFloat(
        transitionSpec = { tween(if (motion.event != null) 240 else 200, easing = LinearEasing) },
        label = "Back layer",
    ) { state ->
        when (state) {
            EnterExitState.PreEnter -> -1f
            EnterExitState.Visible -> 0f
            EnterExitState.PostExit -> 1f
        }
    }
    val settled = transition.currentState == transition.targetState && !transition.isRunning
    LaunchedEffect(settled, motion.active) {
        if (!motion.active && settled && transition.currentState == EnterExitState.Visible &&
            route === (if (motion.committed) motion.destination else motion.source)) {
            motion.event = null
            motion.committed = false
            motion.source = null
            motion.destination = null
        }
    }
    fun completion(clock: Float, release: Float): Float {
        if (!motion.committed) return 0f
        return ((clock - release) / (1f - release).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
    }
    val fadeFraction = 0.2f
    Box(
        Modifier.fillMaxSize().layout { measurable, constraints ->
            val child = measurable.measure(constraints)
            layout(child.width, child.height) {
                // Alpha alone leaves an invisible outgoing screen in the hit-test tree.
                val event = motion.event
                val faded = event != null && route === motion.source && motion.committed &&
                    completion(abs(phase), event.progress.coerceIn(0f, 0.999f)) >= fadeFraction
                if (!faded) child.place(0, 0)
            }
        }.drawWithContent {
            drawContent()
            val event = motion.event
            if (event != null && route === motion.destination && phase != 0f) {
                val finish = completion(1f - abs(phase), event.progress.coerceIn(0f, 0.999f))
                drawRect(Color.Black, alpha = (if (dark) 0.8f else 0.2f) * (1f - finish))
            }
        }.graphicsLayer {
            val event = motion.event ?: return@graphicsLayer
            if (phase == 0f) return@graphicsLayer
            val entering = route === motion.destination
            if (!entering && route !== motion.source) return@graphicsLayer
            val clock = if (entering) 1f - abs(phase) else abs(phase)
            val release = event.progress.coerceIn(0f, 0.999f)
            val finish = completion(clock, release)
            val remaining = 1f - EmphasizedBack.transform(finish)
            val progress = GestureCurve.transform(if (motion.committed) release else clock)
            val scale = 1f - 0.1f * progress * remaining
            scaleX = scale
            scaleY = scale
            val margin = 8.dp.toPx()
            val offset = 96.dp.toPx()
            val shift = if (event.swipeEdge == NavigationEvent.EDGE_RIGHT) 0f
                else (size.width * 0.05f - margin) * progress
            translationX = if (entering) -offset * remaining
                else shift + (size.width * 0.05f * progress + offset) * (1f - remaining)
            val dy = ((event.touchY - motion.originY) * 2f / size.height.coerceAtLeast(1f)).coerceIn(-1f, 1f)
            translationY = dy * (2f - abs(dy)) * (size.height * 0.05f * progress - margin)
                .coerceAtLeast(0f) * remaining
            shape = RoundedCornerShape(radius?.toFloat() ?: 24.dp.toPx())
            clip = true
            if (!entering) alpha = (1f - finish / fadeFraction).coerceAtLeast(0f)
        }
    ) {
        content()
    }
}
