package com.talkingalarm.app

import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import com.talkingalarm.ui.RingingScreen
import kotlinx.coroutines.delay

class RingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Back must not leave a ringing alarm behind unnoticed.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })
        setContent {
            val ringing by RingService.ringing.collectAsState()
            val time by produceState(app.notices.clock(app.scheduler.now())) {
                while (true) {
                    delay(1_000)
                    value = app.notices.clock(app.scheduler.now())
                }
            }
            LaunchedEffect(ringing) { if (ringing == null) finish() }
            ringing?.let {
                RingingScreen(
                    time = time,
                    label = it.label,
                    onSnooze = { RingService.send(this, if (it.canSnooze) RingService.ACTION_SNOOZE else RingService.ACTION_STOP) },
                    onStop = { RingService.send(this, RingService.ACTION_STOP) },
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.repeatCount == 0) RingService.send(this, RingService.ACTION_BUTTON)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
