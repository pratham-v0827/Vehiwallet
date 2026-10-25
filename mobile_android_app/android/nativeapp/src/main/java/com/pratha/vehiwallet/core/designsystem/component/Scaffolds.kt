@file:OptIn(ExperimentalMaterial3Api::class)
package com.pratha.vehiwallet.core.designsystem.component

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow

/** App-wide snackbar host, provided once at the navigation root so messages survive screen changes. */
val LocalSnackbarHost = staticCompositionLocalOf<SnackbarHostState?> { null }

/**
 * Standard screen frame. Top-level destinations pass no [onBack]; sub-pages and modes such as editing pass one,
 * which shows a back arrow labelled "Back". The bar tints when content scrolls under it.
 */
@Composable
fun AppScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    titleContent: (@Composable () -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbar = LocalSnackbarHost.current ?: remember { SnackbarHostState() }
    Scaffold(
        modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = titleContent ?: { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                actions = actions,
                scrollBehavior = scroll,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer)
            )
        },
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.surface,
        content = content
    )
}

/**
 * Shows a view-model message once: in the app snackbar when one is provided, otherwise as a toast.
 * Screens that render errors inline pass [showErrors] = false so the same error is not shown twice.
 */
@Composable
fun StatusMessage(message: String?, isError: Boolean, showErrors: Boolean = true) {
    val host = LocalSnackbarHost.current
    val context = LocalContext.current
    var lastShown by remember { mutableStateOf("") }
    LaunchedEffect(message) {
        val text = message?.trim().orEmpty()
        if (text.isBlank() || text == lastShown || (isError && !showErrors)) return@LaunchedEffect
        lastShown = text
        if (host != null) host.showSnackbar(text, withDismissAction = isError,
            duration = if (isError) SnackbarDuration.Long else SnackbarDuration.Short)
        else Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }
}
