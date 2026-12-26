@file:Suppress("MatchingDeclarationName")

package com.kmoji.keyboard.ui.components

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.kmoji.keyboard.R
import com.kmoji.keyboard.ui.theme.KmojiTheme
import okio.Path.Companion.toOkioPath
import java.util.WeakHashMap

@Composable
fun StickerAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    decodeSizePx: Int = KmojiImageLoaderFactory.DEFAULT_DECODE_SIZE_PX,
    contentScale: ContentScale = ContentScale.Fit
) {
    if (model == null) {
        StickerPlaceholderBox(
            contentDescription = contentDescription,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val imageLoader = remember(context) {
        KmojiImageLoaderFactory.getOrCreate(context)
    }
    val safeDecodeSize = decodeSizePx.coerceAtLeast(1)
    val request = remember(context, model, safeDecodeSize) {
        ImageRequest.Builder(context)
            .data(model)
            .size(safeDecodeSize, safeDecodeSize)
            .crossfade(true)
            .build()
    }

    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        imageLoader = imageLoader,
        modifier = modifier,
        contentScale = contentScale
    )
}

@Composable
private fun StickerPlaceholderBox(
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(KmojiTheme.colors.appSurfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_kmoji_sticker),
            contentDescription = contentDescription,
            tint = KmojiTheme.colors.appTextSecondary,
            modifier = Modifier.size(24.dp)
        )
    }
}

object KmojiImageLoaderFactory {
    const val MEMORY_CACHE_MAX_PERCENT = 0.20
    const val DISK_CACHE_MAX_BYTES = 40L * 1024L * 1024L
    const val DISK_CACHE_DIR_NAME = "image_cache"
    const val DEFAULT_DECODE_SIZE_PX = 160

    private val lock = Any()
    private val cachedLoaders = WeakHashMap<Context, ImageLoader>()

    fun create(context: Context): ImageLoader {
        val appContext = context.applicationContext ?: context
        return ImageLoader.Builder(appContext)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(appContext, MEMORY_CACHE_MAX_PERCENT)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(appContext.cacheDir.resolve(DISK_CACHE_DIR_NAME).toOkioPath())
                    .maxSizeBytes(DISK_CACHE_MAX_BYTES)
                    .build()
            }
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    fun getOrCreate(context: Context): ImageLoader {
        val appContext = context.applicationContext ?: context
        return synchronized(lock) {
            cachedLoaders.getOrPut(appContext) {
                create(appContext)
            }
        }
    }
}
