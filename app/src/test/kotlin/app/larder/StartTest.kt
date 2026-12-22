package app.larder

import android.app.AppOpsManager
import android.os.Looper
import android.os.Process
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowEnvironment

/** Opens the real app, not just its screens, so a crash on launch can't get through. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = LarderApp::class)
class StartTest {
    private fun open(allowed: Boolean) {
        ShadowEnvironment.addExternalDir("storage")
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(AppOpsManager::class.java))
            .setMode("android:manage_external_storage", Process.myUid(), app.packageName, if (allowed) AppOpsManager.MODE_ALLOWED else AppOpsManager.MODE_ERRORED)
        Robolectric.buildActivity(MainActivity::class.java).use { c ->
            c.setup()
            repeat(10) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(50) }
            val vm = ViewModelProvider(c.get())[AppViewModel::class.java]
            assertEquals(allowed, vm.allowed.value)
            vm.open(Place.Settings)
            shadowOf(Looper.getMainLooper()).idle()
            c.pause().resume()
        }
    }

    @Test fun opensBeforeAccessIsGiven() = open(allowed = false)
    @Test fun opensWithAccess() = open(allowed = true)
}
