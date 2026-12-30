package com.talkingalarm.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.talkingalarm.core.contract.AppDependencies

// Placeholders for task G1. Keep these two signatures: :app calls them.

@Composable
fun TalkingAlarmApp(dependencies: AppDependencies) {
    Text("Talking Alarm")
}

/** Always dark. [time] is already formatted for the phone's 12/24-hour setting. */
@Composable
fun RingingScreen(time: String, label: String, onSnooze: () -> Unit, onStop: () -> Unit) {
    Text("$time $label")
}
