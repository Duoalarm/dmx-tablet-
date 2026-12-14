package cz.linka.lightdeck

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import cz.linka.lightdeck.dmx.Controller
import cz.linka.lightdeck.ui.LightDeckApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var outputJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Controller.init(applicationContext)
        outputJob = lifecycleScope.launch(Dispatchers.IO) { Controller.runOutput() }
        setContent { LightDeckApp() }
    }

    override fun onPause() {
        super.onPause()
        // Safety: release hold buttons when leaving the app.
        Controller.fireHeld[0] = false
        Controller.fireHeld[1] = false
        Controller.fogHeld = false
        Controller.saveLiveState()
    }

    override fun onDestroy() {
        outputJob?.cancel()
        super.onDestroy()
    }
}
