package com.zenkit.gallery

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.gallery.domain.LauncherShortcut
import com.zenkit.gallery.ui.GalleryApp
import com.zenkit.gallery.ui.GalleryViewModel

class MainActivity : FragmentActivity() {

    private val viewModel: GalleryViewModel by viewModels {
        val container = (application as GalleryApplication).container
        viewModelFactory {
            initializer {
                GalleryViewModel(
                    repository = container.mediaRepository,
                    preferences = container.settingsStore,
                    locationProvider = container.locationProvider,
                    trashStore = container.trashStore,
                    privateVault = container.privateVault,
                    vaultLockStore = container.vaultLockStore,
                    fingerprintProvider = container.fingerprintProvider,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyShortcut(intent)
        val imageLoader = (application as GalleryApplication).container.imageLoader
        setContent {
            GalleryApp(viewModel = viewModel, imageLoader = imageLoader)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyShortcut(intent)
    }

    /** 桌面长按快捷方式启动时跳到对应页面；普通启动不受影响。 */
    private fun applyShortcut(intent: Intent?) {
        val shortcut = LauncherShortcut.fromAction(intent?.action) ?: return
        viewModel.applyShortcut(shortcut)
    }
}
