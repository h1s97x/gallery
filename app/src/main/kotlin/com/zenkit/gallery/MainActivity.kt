package com.zenkit.gallery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.gallery.ui.GalleryApp
import com.zenkit.gallery.ui.GalleryViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: GalleryViewModel by viewModels {
        val container = (application as GalleryApplication).container
        viewModelFactory {
            initializer {
                GalleryViewModel(
                    repository = container.mediaRepository,
                    preferences = container.settingsStore,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val imageLoader = (application as GalleryApplication).container.imageLoader
        setContent {
            GalleryApp(viewModel = viewModel, imageLoader = imageLoader)
        }
    }
}
