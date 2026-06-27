package org.neiam.scropple.app

import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import org.neiam.scropple.app.backend.BackendRegistry
import org.neiam.scropple.app.backend.Dispatcher
import org.neiam.scropple.app.data.AppPrefsStore
import org.neiam.scropple.app.data.BackendConfigStore
import org.neiam.scropple.app.data.db.ScroppleDb
import org.neiam.scropple.app.engine.Track
import java.util.concurrent.TimeUnit

class ScroppleApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Tiny manual DI container — process-wide singletons. */
class AppContainer(app: Application) {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    val db = ScroppleDb.get(app)
    val configStore = BackendConfigStore(app)
    val prefsStore = AppPrefsStore(app)
    val registry = BackendRegistry(configStore, httpClient)
    val dispatcher = Dispatcher(db.dispatchDao(), registry, app)

    /** Live "now playing" surfaced to the UI; updated by the watcher. */
    private val _nowPlaying = MutableStateFlow<Track?>(null)
    val nowPlaying: StateFlow<Track?> = _nowPlaying
    fun setNowPlaying(track: Track?) { _nowPlaying.value = track }
}
