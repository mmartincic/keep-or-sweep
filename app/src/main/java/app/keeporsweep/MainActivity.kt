package app.keeporsweep

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.keeporsweep.ui.AppRoot
import app.keeporsweep.ui.KeepOrSweepTheme
import app.keeporsweep.ui.MainViewModel

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { KeepOrSweepTheme { AppRoot(vm) } }
    }
}
