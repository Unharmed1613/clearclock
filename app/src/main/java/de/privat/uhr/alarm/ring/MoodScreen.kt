package de.privat.uhr.alarm.ring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVeryDissatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.privat.uhr.R

/** Face and spoken name of the answers 1 (very bad) to 5 (very good). */
val MOOD_FACES: List<Pair<ImageVector, Int>> = listOf(
    Icons.Rounded.SentimentVeryDissatisfied to R.string.mood_1,
    Icons.Rounded.SentimentDissatisfied to R.string.mood_2,
    Icons.Rounded.SentimentNeutral to R.string.mood_3,
    Icons.Rounded.SentimentSatisfied to R.string.mood_4,
    Icons.Rounded.SentimentVerySatisfied to R.string.mood_5,
)

/** "How do you feel right now?" after the bedtime alarm was dismissed: one tap answers, Skip closes. */
@Composable
fun MoodScreen(onAnswer: (Int) -> Unit, onSkip: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(colors.surfaceContainerLowest).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            stringResource(R.string.mood_question), style = MaterialTheme.typography.headlineMedium,
            color = colors.onSurface, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(40.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            MOOD_FACES.forEachIndexed { i, (icon, name) ->
                FilledTonalIconButton(onClick = { onAnswer(i + 1) }, modifier = Modifier.size(60.dp)) {
                    Icon(icon, contentDescription = stringResource(name), modifier = Modifier.size(36.dp))
                }
            }
        }
        Spacer(Modifier.height(32.dp))
        TextButton(onClick = onSkip) { Text(stringResource(R.string.mood_skip), style = MaterialTheme.typography.titleMedium) }
    }
}
