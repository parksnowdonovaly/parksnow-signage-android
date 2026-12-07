package sk.parksnow.signage.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp

@Composable
internal fun TvButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    primary: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val highlighted = focused || primary
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp).onFocusChanged { focused = it.isFocused },
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            if (focused) 2.dp else 1.dp,
            if (focused || selected) colors.primary else colors.outlineVariant,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = when {
                highlighted -> colors.primary
                selected -> colors.surfaceVariant
                else -> colors.surface
            },
            contentColor = if (highlighted) colors.onPrimary else colors.onSurface,
        ),
        content = content,
    )
}
