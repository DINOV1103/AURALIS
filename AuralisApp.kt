package uz.dinov.auralis

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import uz.dinov.auralis.data.ArtworkFetcher
import uz.dinov.auralis.data.ArtworkKeyer

class AuralisApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
    }

    /** Coil: faqat mahalliy muqovalar (internet ruxsati yo'q). Xotira keshi ilova xotirasining 20%. */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(ArtworkKeyer())
            add(ArtworkFetcher.Factory(this@AuralisApp))
        }
        .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizePercent(0.20).build() }
        .crossfade(true)
        .respectCacheHeaders(false)
        .build()
}
