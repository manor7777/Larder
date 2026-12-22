package app.larder

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.larder.platform.openFile
import app.larder.platform.openWeb
import app.larder.platform.say
import app.larder.platform.shareFiles
import app.larder.ui.AppRoot
import app.larder.ui.LarderTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm by viewModels<AppViewModel>()
    private val google = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { vm.googleAnswered(it.data) }
    private val notify = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch {
                    vm.events.collect { e ->
                        when (e) {
                            is Event.Say -> say(this@MainActivity, e.text)
                            is Event.Open -> openFile(this@MainActivity, e.item)
                            is Event.Web -> openWeb(this@MainActivity, e.url)
                            is Event.Share -> shareFiles(this@MainActivity, e.files)
                            is Event.AskGoogle -> google.launch(IntentSenderRequest.Builder(e.ask.intentSender).build())
                        }
                    }
                }
                // Asked only once something takes long enough for a progress notification to be useful. Android asks at most twice, ever.
                vm.jobs.state.map { it != null && !it.finished }.distinctUntilChanged().collectLatest { busy ->
                    if (busy && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        delay(3000); notify.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }
        setContent {
            val look by vm.prefs.look.collectAsStateWithLifecycle()
            LarderTheme(look.accent, look.mode, look.corners) { AppRoot(vm, ::askForAccess) }
        }
    }

    override fun onResume() { super.onResume(); vm.resume() }

    private fun askForAccess() = try {
        startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
    } catch (e: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
    }
}
