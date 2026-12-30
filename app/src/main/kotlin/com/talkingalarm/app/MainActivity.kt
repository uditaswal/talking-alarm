package com.talkingalarm.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.talkingalarm.ui.TalkingAlarmApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        val dependencies = app.dependencies
        setContent { TalkingAlarmApp(dependencies) }
    }

    override fun onResume() {
        super.onResume()
        // Repairs the schedule after a force stop.
        app.scope.launch { app.scheduler.rescheduleAll() }
    }

    override fun onStop() {
        super.onStop()
        app.dependencies.alarmActions.stopPreview()
    }
}
