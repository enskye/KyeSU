package me.weishu.kernelsu.ui.component.material

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarScrollBehavior
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberContainedSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.SearchStatus

fun PaddingValues.withoutFloatingSearchBar(height: Dp): PaddingValues = object : PaddingValues by this {
    override fun calculateTopPadding() =
        (this@withoutFloatingSearchBar.calculateTopPadding() - height).coerceAtLeast(0.dp)
}

@Composable
fun SearchAppBar(
    title: @Composable () -> Unit,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    onClearClick: () -> Unit,
    snackbarHostState: SnackbarHostState,
    searchBarScrollBehavior: SearchBarScrollBehavior,
    navigationIcon: @Composable (() -> Unit)? = null,
    actions: @Composable (() -> Unit)? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    onFloatingSearchBarHeightChanged: ((Dp) -> Unit)? = null,
    @StringRes placeholder: Int = R.string.search_placeholder,
    belowSearchBar: @Composable () -> Unit = {},
    searchContent: @Composable BoxScope.(bottomPadding: Dp, closeSearch: () -> Unit) -> Unit = { _, _ -> }
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scaledDensity = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }

    val hasFocusReassignBug = Build.VERSION.SDK_INT <= 27

    val scope = rememberCoroutineScope()
    val searchBarState = rememberContainedSearchBarState()
    val floating = onFloatingSearchBarHeightChanged != null
    val colorScheme = MaterialTheme.colorScheme
    val searchBarColor = if (floating) {
        val collapsedColor = lerpColor(colorScheme.surfaceBright, colorScheme.onSurface, 0.10f)
        lerpColor(collapsedColor, colorScheme.surfaceBright, searchBarState.progress.coerceIn(0f, 1f))
    } else {
        colorScheme.surfaceContainerHighest
    }
    val inputFieldColors = SearchBarDefaults.inputFieldColors(
        focusedContainerColor = searchBarColor,
        unfocusedContainerColor = searchBarColor,
        disabledContainerColor = searchBarColor,
    )
    val textFieldState = rememberTextFieldState()
    val currentQuery = textFieldState.text.toString()
    val latestSearchText by rememberUpdatedState(searchText)
    val isSearchExpanded = searchBarState.currentValue != SearchBarValue.Collapsed || searchBarState.targetValue != SearchBarValue.Collapsed
    var previousSearchBarValue by remember { mutableStateOf(searchBarState.currentValue) }
    var shouldClearOnCollapse by remember { mutableStateOf(true) }
    val clearSearchText: () -> Unit = {
        textFieldState.setTextAndPlaceCursorAtEnd("")
        onClearClick()
    }
    val collapseAndClear: () -> Unit = {
        shouldClearOnCollapse = false
        clearSearchText()
        scope.launch { searchBarState.animateToCollapsed() }
        keyboardController?.hide()
    }

    DisposableEffect(Unit) {
        onDispose {
            keyboardController?.hide()
        }
    }

    LaunchedEffect(searchText) {
        val current = textFieldState.text.toString()
        if (current != searchText) {
            textFieldState.setTextAndPlaceCursorAtEnd(searchText)
        }
    }

    LaunchedEffect(textFieldState, latestSearchText) {
        snapshotFlow { textFieldState.text.toString() }
            .distinctUntilChanged()
            .collect { value ->
                if (value != latestSearchText) {
                    onSearchTextChange(value)
                }
            }
    }

    LaunchedEffect(searchBarState) {
        snapshotFlow { searchBarState.currentValue }
            .distinctUntilChanged()
            .collect { value ->
                val collapsedFromExpanded =
                    previousSearchBarValue != SearchBarValue.Collapsed && value == SearchBarValue.Collapsed
                previousSearchBarValue = value
                if (collapsedFromExpanded) {
                    if (shouldClearOnCollapse) {
                        clearSearchText()
                    }
                    shouldClearOnCollapse = true
                    keyboardController?.hide()
                    scope.launch {
                        if (hasFocusReassignBug) delay(100)
                        focusManager.clearFocus()
                    }
                }
            }
    }

    val isInputFieldEnabled = !hasFocusReassignBug || isSearchExpanded

    val inputField: @Composable (Modifier) -> Unit = { fieldModifier ->
        val expandOnTapModifier = if (hasFocusReassignBug && !isSearchExpanded) {
            Modifier.pointerInput(Unit) {
                detectTapGestures {
                    scope.launch { searchBarState.animateToExpanded() }
                }
            }
        } else {
            Modifier
        }
        CompositionLocalProvider(LocalDensity provides scaledDensity) {
            SearchBarDefaults.InputField(
                modifier = expandOnTapModifier.then(fieldModifier),
                enabled = isInputFieldEnabled,
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                onSearch = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                },
                placeholder = { Text(stringResource(placeholder)) },
                colors = inputFieldColors,
                leadingIcon = {
                    if (isSearchExpanded) {
                        val backDescription = stringResource(R.string.navigate_back)
                        IconButton(
                            modifier = Modifier.size(48.dp).semantics { contentDescription = backDescription },
                            onClick = collapseAndClear,
                        ) {
                            SearchNavigationIcon { searchBarState.progress }
                        }
                    } else {
                        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            SearchNavigationIcon { searchBarState.progress }
                        }
                    }
                },
                trailingIcon = {
                    if (isSearchExpanded && currentQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { clearSearchText() },
                            content = { Icon(Icons.Filled.Close, stringResource(R.string.search_clear)) }
                        )
                    }
                },
                interactionSource = interactionSource
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().background(
            if (floating) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        ExpressiveTopAppBar(
            title = title,
            navigationIcon = { if (navigationIcon != null) navigationIcon() },
            actions = { if (actions != null) actions() },
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            scrollBehavior = scrollBehavior
        )

        SearchBar(
            modifier = Modifier
                .onSizeChanged { size ->
                    onFloatingSearchBarHeightChanged?.invoke(with(scaledDensity) { size.height.toDp() })
                }
                .clipToBounds()
                .then(searchBarScrollBehavior.searchBarScrollBehaviorModifier)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp, bottom = 13.dp),
            state = searchBarState,
            inputField = { inputField(Modifier) },
            colors = SearchBarDefaults.colors(containerColor = searchBarColor),
            shadowElevation = if (floating) 6.dp else SearchBarDefaults.ShadowElevation,
        )
        belowSearchBar()
    }

    ExpandedFullScreenContainedSearchBar(
        state = searchBarState,
        inputField = {
            val requester = remember { FocusRequester() }
            val expandedModifier = Modifier.focusRequester(requester)
            val keyboard = LocalSoftwareKeyboardController.current
            val window = LocalWindowInfo.current
            LaunchedEffect(searchBarState.targetValue) {
                if (searchBarState.targetValue == SearchBarValue.Expanded) {
                    // The IME request can be cancelled while the search dialog takes over
                    // from the collapsed field. Wait for its final layout and input session.
                    snapshotFlow {
                        window.isWindowFocused && searchBarState.currentValue == SearchBarValue.Expanded &&
                            searchBarState.progress >= 1f
                    }.first { it }
                    requester.requestFocus()
                    withFrameNanos { }
                    if (window.isWindowFocused && searchBarState.targetValue == SearchBarValue.Expanded) {
                        keyboard?.show()
                    }
                }
            }
            if (floating) {
                // Compose already adds 8 dp per side in the expanded view. Match the lists' 16 dp.
                Box(
                    modifier = Modifier.padding(horizontal = lerp(0.dp, 8.dp, searchBarState.progress.coerceIn(0f, 1f))),
                    propagateMinConstraints = true,
                ) {
                    inputField(expandedModifier)
                }
            } else {
                inputField(expandedModifier)
            }
        },
        colors = SearchBarDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        tonalElevation = 0.dp,
        windowInsets = { SearchBarDefaults.fullScreenWindowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal) },
        content = {
            val bottomPadding = SearchBarDefaults.fullScreenWindowInsets.asPaddingValues().calculateBottomPadding()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars)),
            ) {
                searchContent(bottomPadding, collapseAndClear)
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(bottom = 16.dp)
                ) {
                    SnackBarHost(hostState = snackbarHostState)
                }
            }
        }
    )
}

internal data class SearchSections<T>(
    @StringRes val title: Int?,
    val recent: List<T>,
    val query: String,
    val status: SearchStatus.ResultStatus? = null,
)

private fun LazyListScope.searchHeading(@StringRes title: Int) {
    item {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp).semantics { heading() },
        )
    }
}

internal fun <T> LazyListScope.searchItems(
    results: List<T>,
    sections: SearchSections<T>?,
    key: (Int, T) -> Any,
    contentType: String? = null,
    content: @Composable LazyItemScope.(Int, T, Int) -> Unit,
) {
    if (sections != null) {
        val searching = sections.query.isNotBlank()
        // Leave space for matches above the keyboard.
        val recent = sections.recent.take(if (searching) 1 else 3)
        if (sections.title != null && recent.isNotEmpty()) {
            searchHeading(sections.title)
            itemsIndexed(
                recent,
                key = { index, item -> "recent:${key(index, item)}" },
                contentType = { _, _ -> contentType },
            ) { index, item ->
                content(index, item, recent.size)
            }
        }
        if (!searching) {
            if (sections.title != null && recent.isEmpty()) {
                searchHeading(sections.title)
                item {
                    Text(stringResource(R.string.search_no_recent), Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            return
        }
        searchHeading(R.string.search_results)
        if (sections.status == SearchStatus.ResultStatus.LOAD) {
            item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { LoadingIndicator() } }
            return
        }
        if (results.isEmpty() || sections.status == SearchStatus.ResultStatus.EMPTY) {
            item {
                Text(stringResource(R.string.search_no_results), Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }
    }
    itemsIndexed(results, key = key, contentType = { _, _ -> contentType }) { index, item ->
        content(index, item, results.size)
    }
}
