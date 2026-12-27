package com.northfield.coastrunway

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.northfield.coastrunway.ui.CoastRunwayRoot
import com.northfield.coastrunway.ui.CoastRunwayViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: CoastRunwayViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            viewModel.handleShortcutAction(intent?.action)
        }
        setContent {
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
            }
            CoastRunwayRoot(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleShortcutAction(intent.action)
    }
}
