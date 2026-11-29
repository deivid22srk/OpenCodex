package app.opencodex

import android.app.Application

class OpenCodexApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
    }
}
