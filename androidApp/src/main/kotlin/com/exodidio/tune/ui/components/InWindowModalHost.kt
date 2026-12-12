package com.exodidio.tune.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import com.exodidio.tune.ui.theme.LocalTuneColors
import com.pico.spatial.ui.foundation.layout.zOffset

/**
 * Window-scoped modal host so sheets and dialogs triggered inside an Augment subwindow
 * stay rendered inside that subwindow instead of escaping to the main Activity window.
 */
@Stable
internal class InWindowModalHostState {
    private val order = mutableStateListOf<Any>()
    private val entries = mutableStateMapOf<Any, @Composable () -> Unit>()

    val activeKeys: List<Any> get() = order

    fun put(key: Any, content: @Composable () -> Unit) {
        if (key !in entries) {
            order += key
        }
        entries[key] = content
    }

    fun remove(key: Any) {
        entries.remove(key)
        order.remove(key)
    }

    fun render(key: Any): (@Composable () -> Unit)? = entries[key]
}

internal val LocalInWindowModalHost = staticCompositionLocalOf<InWindowModalHostState?> { null }

@Composable
internal fun InWindowModalHost(
    dismissKey: Any? = Unit,
    modalZOffsetDp: Dp = 40.dp,
    modalShape: Shape = RoundedCornerShape(28.dp),
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val host = remember(dismissKey) { InWindowModalHostState() }
    val hasActiveModal = host.activeKeys.isNotEmpty()
    val underlyingLiftEnabled = LocalSpatialLiftEnabled.current && !hasActiveModal
    CompositionLocalProvider(LocalInWindowModalHost provides host) {
        Box(modifier = modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalSpatialLiftEnabled provides underlyingLiftEnabled) {
                content()
            }
            if (hasActiveModal) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(60f)
                        .zOffset { modalZOffsetDp.toPx() }
                        .clip(modalShape),
                ) {
                    CompositionLocalProvider(LocalSpatialLiftEnabled provides true) {
                        host.activeKeys.forEach { entryKey ->
                            key(entryKey) {
                                host.render(entryKey)?.invoke()
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Renders [modalContent] inside the enclosing [InWindowModalHost] when present,
 * falling back to a platform [Dialog] otherwise.
 */
@Composable
internal fun InWindowModalSlot(
    onDismissRequest: () -> Unit,
    dismissOnBackPress: Boolean = true,
    usePlatformDefaultWidth: Boolean = false,
    decorFitsSystemWindows: Boolean = false,
    clearDialogDim: Boolean = false,
    modalContent: @Composable () -> Unit,
) {
    val host = LocalInWindowModalHost.current
    if (host != null) {
        val slotKey = remember { Any() }
        val latestContent by rememberUpdatedState(modalContent)
        val latestOnDismiss by rememberUpdatedState(onDismissRequest)
        BackHandler(enabled = dismissOnBackPress) {
            latestOnDismiss()
        }
        DisposableEffect(host, slotKey) {
            host.put(slotKey) { latestContent() }
            onDispose { host.remove(slotKey) }
        }
    } else {
        Dialog(
            onDismissRequest = onDismissRequest,
            properties = DialogProperties(
                usePlatformDefaultWidth = usePlatformDefaultWidth,
                dismissOnBackPress = dismissOnBackPress,
                dismissOnClickOutside = false,
                decorFitsSystemWindows = decorFitsSystemWindows,
            ),
        ) {
            if (clearDialogDim) {
                val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
                SideEffect { dialogWindow?.setDimAmount(0f) }
            }
            modalContent()
        }
    }
}

/**
 * Centered modal scrim + bounded card wrapper shared by compact dialogs inside either
 * the in-window modal host or a platform Dialog.
 */
@Composable
internal fun InWindowCenteredDialogScrim(
    onDismissRequest: () -> Unit,
    dismissOnClickOutside: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalTuneColors.current
    val useScrim = LocalInWindowModalHost.current != null
    Box(
        modifier = if (useScrim) {
            Modifier
                .fillMaxSize()
                .background(colors.playerBackdrop.copy(alpha = 0.54f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = dismissOnClickOutside,
                    onClick = onDismissRequest,
                )
        } else {
            Modifier
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .padding(horizontal = if (useScrim) 20.dp else 0.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
