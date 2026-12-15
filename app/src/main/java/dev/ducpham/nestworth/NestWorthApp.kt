package dev.ducpham.nestworth

import android.app.Application
import dev.ducpham.nestworth.sync.SyncScheduler

class NestWorthApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SyncScheduler.ensurePeriodicSweep(this)
    }
}
