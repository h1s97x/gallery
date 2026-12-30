package com.zenkit.gallery.data

import android.content.Context

/** 手动依赖注入容器。 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val favoritesStore: FavoritesStore by lazy { FavoritesStore(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val mediaRepository: MediaStoreSource by lazy {
        MediaStoreSource(appContext.contentResolver, favoritesStore)
    }
    val imageLoader: MediaImageLoader by lazy { MediaImageLoader(appContext) }
    val locationProvider: ExifLocationReader by lazy {
        ExifLocationReader(appContext.contentResolver)
    }
    val trashStore: FileTrashStore by lazy {
        FileTrashStore(appContext, appContext.contentResolver)
    }
    val privateVault: FilePrivateVault by lazy {
        FilePrivateVault(appContext, appContext.contentResolver)
    }
    val vaultLockStore: VaultLockStoreImpl by lazy {
        VaultLockStoreImpl(appContext)
    }
    val fingerprintProvider: MediaFingerprintScanner by lazy {
        MediaFingerprintScanner(appContext.contentResolver)
    }
}
