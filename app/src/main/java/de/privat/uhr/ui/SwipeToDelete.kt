package de.privat.uhr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Swipe a card away in either direction to delete it (the caller offers "Undo" in a snackbar). */
@Composable
fun SwipeToDelete(
    onDelete: () -> Unit,
    deleteLabel: String,
    modifier: Modifier = Modifier,
    corner: Dp = 36.dp,
    content: @Composable () -> Unit,
) {
    // Plain remember, not rememberSaveable: the list keeps saved state per item key, so a card brought back by
    // "Undo" would come back already swiped away and delete itself again.
    val thresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled) { thresholdPx } }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        onDismiss = { onDelete() },
        backgroundContent = {
            val direction = state.dismissDirection
            if (direction == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
            val toStart = direction == SwipeToDismissBoxValue.EndToStart
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(corner))
                    .padding(horizontal = 28.dp),
                contentAlignment = if (toStart) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = deleteLabel, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
        content = { content() },
    )
}
