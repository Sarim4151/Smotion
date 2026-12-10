package com.sarim.smotion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.sarim.smotion.storage.SmotionLogStore
import com.sarim.smotion.ui.SmotionApp
import com.sarim.smotion.ui.SmotionTheme
import com.sarim.smotion.viewmodel.SmotionViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: SmotionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        SmotionLogStore.init(applicationContext)
        super.onCreate(savedInstanceState)
        setContent {
            SmotionTheme {
                SmotionApp(viewModel = viewModel)
            }
        }
    }
}
