package shree.office

import android.app.Application
import android.content.ComponentCallbacks2
import coil.Coil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import shree.office.engine.CrashLogger

// Application entry point that initializes CrashLogger early and trims image caches under memory pressure.
class ShreeOfficeApplication : Application() {

    companion object {
        // Shared application-scoped IO dispatcher for safe teardown saves without leaking ViewModels or UI dialogs.
        val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    // Initializes global crash capture before any UI or ViewModel starts.
    override fun onCreate() {
        super.onCreate()
        // Install global crash handler before any Activity, ViewModel, or Compose frame runs.
        CrashLogger.install(this)
    }

    // Releases Coil's in-memory bitmap cache progressively when the OS signals background or low-RAM pressure.
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            runCatching { Coil.imageLoader(this).memoryCache?.trimMemory(level) }
        }
    }

    // Aggressively clears cached image bitmaps when the system reports critically low memory.
    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { Coil.imageLoader(this).memoryCache?.clear() }
    }
}
