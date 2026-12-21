package shree.office

import android.app.Application
import shree.office.engine.CrashLogger

// Application entry point ensuring CrashLogger is armed before any Activity, ViewModel, or Compose frame runs.
class ShreeOfficeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
    }
}
