package de.privat.uhr.bedtime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.privat.uhr.R
import de.privat.uhr.alarm.ring.MOOD_FACES
import de.privat.uhr.core.bedtime.WeekReview
import java.time.format.TextStyle

/** The faces of the last seven mornings, oldest first (mirrored in right-to-left languages), and their average. */
@Composable
fun MoodReviewCard(review: WeekReview) {
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            review.days.zip(review.values).forEach { (day, value) ->
                val dayName = day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                val answer = value?.let { stringResource(MOOD_FACES[it - 1].second) }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = if (answer != null) "$dayName: $answer" else dayName
                    },
                ) {
                    Text(dayName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box(Modifier.size(32.dp).padding(top = 4.dp), contentAlignment = Alignment.Center) {
                        if (value != null) {
                            Icon(MOOD_FACES[value - 1].first, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        } else {
                            Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
                        }
                    }
                }
            }
        }
        review.average?.let { avg ->
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp, start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.mood_average), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.width(12.dp))
                Icon(
                    MOOD_FACES[avg - 1].first, contentDescription = stringResource(MOOD_FACES[avg - 1].second),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
