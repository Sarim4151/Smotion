package com.sarim.smotion

import android.content.ComponentCallbacks2
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.sarim.smotion.storage.SmotionLogStore
import com.sarim.smotion.storage.YouTubeDirectUploader
import com.sarim.smotion.ui.SmotionApp
import com.sarim.smotion.ui.SmotionTheme
import com.sarim.smotion.viewmodel.SmotionViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: SmotionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        SmotionLogStore.init(applicationContext)
        super.onCreate(savedInstanceState)
        handleOAuthIntentIfPresent(intent)
        setContent {
            SmotionTheme {
                SmotionApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntentIfPresent(intent)
    }

    private fun handleOAuthIntentIfPresent(incoming: Intent?) {
        val data = incoming?.data ?: return
        if (data.scheme == "com.sarim.smotion") {
            lifecycleScope.launch {
                YouTubeDirectUploader.handleOAuthRedirectUri(applicationContext, data)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // v10.26.1 6 GB RAM Background Guard: auto-save & unload heavy AI/TTS engines when switching apps
        // (e.g., going to Chrome/Gallery/NekoSpeak to download assets) so Android LMK never kills Smotion!
        viewModel.onAppBackgrounded(lowMemory = false)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            viewModel.onAppBackgrounded(lowMemory = true)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppForegrounded()
    }
}
