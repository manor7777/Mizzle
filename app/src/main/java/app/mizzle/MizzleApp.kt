package app.mizzle

import android.app.Application
import app.mizzle.work.AlertWorker
import app.mizzle.work.Notifier

class MizzleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannel(this)
        AlertWorker.schedule(this)
    }
}
