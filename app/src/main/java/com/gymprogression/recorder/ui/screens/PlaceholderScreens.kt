package com.gymprogression.recorder.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gymprogression.recorder.ui.theme.GymProgressionTheme

// Placeholder screens for Milestone 1. Each one is replaced by its real screen in a later milestone.

@Composable
fun HomeScreen() = Placeholder(
    title = "Welcome",
    body = "Your recent sessions and quick stats will show up here.",
)

@Composable
fun LogWorkoutScreen() = Placeholder(
    title = "Log a workout",
    body = "Pick a muscle group (Chest, Back, Legs, Other), choose an exercise, then enter each set's weight and reps.",
)

@Composable
fun ProgressScreen() = Placeholder(
    title = "Progress",
    body = "Charts of total volume and estimated max for each exercise, plus overall strength across chest, back and legs. Filter by week, month, year or all time.",
)

@Composable
fun BodyScreen() = Placeholder(
    title = "Body",
    body = "Log your body weight over time and keep your height and age up to date.",
)

@Composable
private fun Placeholder(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(
            body,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Coming soon",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PlaceholderPreview() {
    GymProgressionTheme { LogWorkoutScreen() }
}
