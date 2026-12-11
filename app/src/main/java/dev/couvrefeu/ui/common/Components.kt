package dev.couvrefeu.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.couvrefeu.R
import dev.couvrefeu.ui.theme.Tokens

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Tokens.TextMuted,
        modifier = modifier.padding(top = 20.dp, bottom = 8.dp)
    )
}

/** Carte principale (rayon 20) ou ligne de liste (rayon 16, surface-2). */
@Composable
fun CfCard(
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(if (primary) 20.dp else 16.dp)
    Surface(
        shape = shape,
        color = if (primary) Tokens.Surface else Tokens.Surface2,
        border = BorderStroke(if (highlighted) 2.dp else 1.dp, if (highlighted) Tokens.Accent else Tokens.Border),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Tokens.Accent, contentColor = Tokens.OnAccent),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

/** Bandeau d'avertissement « … non autorisées — Autoriser ». */
@Composable
fun WarningBanner(text: String, action: String, modifier: Modifier = Modifier, onAction: () -> Unit) {
    CfCard(modifier = modifier.padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Tokens.Text, modifier = Modifier.weight(1f))
            TextButton(onClick = onAction) { Text(action, color = Tokens.Accent, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun accentSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = androidx.compose.ui.graphics.Color.White,
    checkedTrackColor = Tokens.Accent,
    uncheckedThumbColor = Tokens.TextMuted,
    uncheckedTrackColor = Tokens.Surface2,
    uncheckedBorderColor = Tokens.Border
)

/** Pastilles L M M J V S D : ambre plein = sélectionné, contour = non. */
@Composable
fun DayChips(mask: Int, onToggle: (Int) -> Unit, modifier: Modifier = Modifier) {
    val letters = stringArrayResource(R.array.day_letters)
    val names = stringArrayResource(R.array.day_names)
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        letters.forEachIndexed { index, letter ->
            val selected = mask and (1 shl index) != 0
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (selected) Tokens.Accent else Tokens.Surface2)
                    .border(1.dp, if (selected) Tokens.Accent else Tokens.TextMuted, CircleShape)
                    .clickable { onToggle(index) }
                    .semantics {
                        role = Role.Checkbox
                        this.selected = selected
                        contentDescription = names[index]
                    }
            ) {
                Text(
                    letter,
                    color = if (selected) Tokens.OnAccent else Tokens.TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
