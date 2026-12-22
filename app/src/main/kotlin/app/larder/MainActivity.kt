package app.larder

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.larder.data.Item
import app.larder.platform.openFile
import app.larder.ui.AccessScreen
import app.larder.ui.HomeScreen
import app.larder.ui.LarderTheme
import app.larder.ui.ListScreen
import app.larder.ui.tapHaptics
import coil.Coil
import coil.ImageLoader
import coil.decode.VideoFrameDecoder

class MainActivity : ComponentActivity() {
    private val vm by viewModels<AppViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Coil.setImageLoader { ImageLoader.Builder(applicationContext).components { add(VideoFrameDecoder.Factory()) }.build() }
        setContent {
            LarderTheme {
                val allowed by vm.allowed.collectAsStateWithLifecycle()
                val home by vm.home.collectAsStateWithLifecycle()
                val stack by vm.stack.collectAsStateWithLifecycle()
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).tapHaptics(LocalView.current)) {
                    val top = stack.lastOrNull()
                    when {
                        !allowed -> AccessScreen(::askForAccess)
                        top == null -> HomeScreen(home, vm::open, ::open)
                        else -> {
                            BackHandler(onBack = vm::back)
                            ListScreen(top, vm::back, ::open)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() { super.onResume(); vm.resume() }

    private fun open(item: Item) = if (item.isDir) vm.open(Place.InFolder(item.path, item.name)) else openFile(this, item)

    private fun askForAccess() = try {
        startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
    } catch (e: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
    }
}
