package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val ButtonHeight = 52.dp

/** Lime call to action. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = ButtonHeight),
        colors = ButtonDefaults.buttonColors(
            containerColor = VColors.Lime,
            contentColor = VColors.OnLime,
            disabledContainerColor = VColors.Graphite3,
            disabledContentColor = VColors.TextTertiary
        ),
        contentPadding = PaddingValues(horizontal = VSpace.xl)
    ) { Text(text, style = androidx.compose.material3.MaterialTheme.typography.labelLarge) }
}

/** Outlined secondary action on glass or graphite. */
@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = ButtonHeight),
        border = BorderStroke(1.dp, VColors.Line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = VColors.TextPrimary),
        contentPadding = PaddingValues(horizontal = VSpace.l)
    ) { Text(text, style = androidx.compose.material3.MaterialTheme.typography.labelLarge) }
}
