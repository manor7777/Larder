package app.larder

import android.app.Application
import android.content.Intent
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder

class LarderApp : Application(), ImageLoaderFactory {
    /** Lives as long as the app, so work outlasts the screen that started it. */
    val jobs by lazy {
        // Android refuses the service if you've already left the app; the job itself still runs.
        Jobs(onStart = { runCatching { startForegroundService(Intent(this, JobService::class.java)) } })
    }

    override fun newImageLoader() = ImageLoader.Builder(this).components { add(VideoFrameDecoder.Factory()) }.build()
}
