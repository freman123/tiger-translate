package com.tigertranslate.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.tigertranslate.app.CrashLogger

class MainActivity : ComponentActivity() {
    private val vm: TranslateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HyMtTheme { TranslateScreen(vm) } }
    }

    override fun onStart() {
        super.onStart()
        CrashLogger.mark(this, "running")
    }

    override fun onStop() {
        super.onStop()
        // Lets the next launch tell a foreground crash apart from a normal background kill.
        CrashLogger.mark(this, "background")
    }
}
