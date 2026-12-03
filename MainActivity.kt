package uz.dinov.auralis

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import uz.dinov.auralis.ui.AuralisRoot

class MainActivity : ComponentActivity() {
    private val container: AppContainer get() = (application as AuralisApp).container
    private val openPlayer = Channel<Unit>(Channel.CONFLATED)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        splash.setKeepOnScreenCondition { !container.settings.settings.value.loaded }
        if (savedInstanceState == null) {
            handleIntent(intent)
            // Ilova yopiq paytida qo'shilgan/o'chirilgan fayllarni aniqlash (faqat o'zgarganlar yoziladi)
            val s = container.settings.settings.value
            if (container.library.hasAudioPermission() || s.safTrees.isNotEmpty()) container.library.requestRescan()
        }
        setContent { AuralisRoot(container, openPlayer.receiveAsFlow()) }
    }

    override fun onStart() {
        super.onStart()
        container.player.connect()
        container.library.startObserving()
    }

    override fun onStop() {
        container.player.disconnect()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_OPEN_PLAYER, false)) openPlayer.trySend(Unit)
        val data = intent.data
        if (intent.action == Intent.ACTION_VIEW && data != null) {
            val name = runCatching {
                contentResolver.query(data, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: data.lastPathSegment ?: "Audio"
            container.player.playUri(data, name.substringBeforeLast('.'))
            openPlayer.trySend(Unit)
        }
    }

    companion object {
        const val EXTRA_OPEN_PLAYER = "uz.dinov.auralis.OPEN_PLAYER"
    }
}
