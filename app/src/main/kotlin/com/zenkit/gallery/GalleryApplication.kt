package com.zenkit.gallery

import android.app.Application
import com.zenkit.gallery.data.AppContainer

class GalleryApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
