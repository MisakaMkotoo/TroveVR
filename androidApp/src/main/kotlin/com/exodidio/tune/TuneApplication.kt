package com.exodidio.tune

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.exodidio.tune.ui.components.TuneImages
import com.pico.spatial.ui.foundation.dsl.launch

/**
 * 全局 Coil3 配置：纯静态封面解码。
 */
class TuneApplication : Application(), SingletonImageLoader.Factory {
    internal lateinit var appContainer: TuneAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
        appContainer = TuneAppContainer(this)
        // 封面色跨进程持久化：启动即异步加载，命中后列表/详情首帧直接取色。
        com.exodidio.tune.ui.components.DominantColorCache.initialize(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        TuneImages.newFallbackImageLoader(context)
}
