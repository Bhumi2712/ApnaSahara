package com.apnasahara.app.ui.screens

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.apnasahara.app.domain.model.ReminderKind
import com.apnasahara.app.service.notification.ReminderRingingService
import com.apnasahara.app.service.notification.ReminderScheduler

class AlarmRingingActivity : ComponentActivity() {
    private var reminderId: Long = 0L
    private var isDeviceLocked by mutableStateOf(true)
    private val closeAlarmReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, 0L) == reminderId) finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, 0L)
        refreshLockState()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val kindLabel = if (
                            intent.getStringExtra(EXTRA_REMINDER_KIND) == ReminderKind.ALARM.name
                        ) "Alarm" else "Reminder"
                        Text("$kindLabel is ringing", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(24.dp))
                        Text(
                            text = if (isDeviceLocked) {
                                "Unlock your phone to view reminder details"
                            } else {
                                intent.getStringExtra(EXTRA_REMINDER_TITLE).orEmpty().ifBlank { "Please check your reminder" }
                            },
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(40.dp))
                        Button(
                            onClick = { finishReminder(ReminderRingingService.ACTION_DONE) },
                            modifier = Modifier.fillMaxWidth().height(76.dp)
                        ) {
                            Text("DONE", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = { finishReminder(ReminderRingingService.ACTION_SNOOZE) },
                            modifier = Modifier.fillMaxWidth().height(76.dp)
                        ) {
                            Text("SNOOZE — 10 MINUTES", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            closeAlarmReceiver,
            IntentFilter(ACTION_CLOSE_ALARM_SCREEN),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onResume() {
        super.onResume()
        refreshLockState()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refreshLockState()
    }

    override fun onStop() {
        runCatching { unregisterReceiver(closeAlarmReceiver) }
        super.onStop()
    }

    private fun refreshLockState() {
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        isDeviceLocked = keyguard.isKeyguardLocked
    }

    private fun finishReminder(action: String) {
        val serviceIntent = Intent(this, ReminderRingingService::class.java).apply {
            this.action = action
            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
        }
        ContextCompat.startForegroundService(this, serviceIntent)
        setResult(Activity.RESULT_OK)
        finish()
    }

    companion object {
        const val EXTRA_REMINDER_TITLE = "reminder_title"
        const val EXTRA_REMINDER_KIND = "reminder_kind"
        const val ACTION_CLOSE_ALARM_SCREEN = "com.apnasahara.app.ACTION_CLOSE_ALARM_SCREEN"
    }
}
