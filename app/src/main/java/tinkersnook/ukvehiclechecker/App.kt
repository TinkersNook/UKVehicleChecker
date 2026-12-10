package tinkersnook.ukvehiclechecker

import android.app.Application
import android.content.Context

class App : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        tinkersnook.ukvehiclechecker.reminders.Notifications.ensureChannel(this)
    }
}

val Context.container: AppContainer
    get() = (applicationContext as App).container
