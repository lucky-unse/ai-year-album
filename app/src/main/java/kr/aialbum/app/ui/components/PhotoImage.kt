package kr.aialbum.app.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kr.aialbum.app.ai.Enhance
import kr.aialbum.app.data.BitmapOps
import kr.aialbum.app.ui.theme.Line

private object BitmapCache {
    private val cache = LruCache<String, Bitmap>(16)

    suspend fun load(resolver: android.content.ContentResolver, uri: String, target: Int): ImageBitmap? {
        val key = "$uri@$target"
        cache.get(key)?.let { return it.asImageBitmap() }
        val decoded = withContext(Dispatchers.IO) {
            BitmapOps.decode(resolver, Uri.parse(uri), target)
        } ?: return null
        cache.put(key, decoded)
        return decoded.asImageBitmap()
    }
}

@Composable
fun PhotoImage(
    uri: String,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
    enhance: Boolean = false,
    shape: Shape = RoundedCornerShape(8.dp),
    description: String = "사진",
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = BitmapCache.load(context.contentResolver, uri, 720)
    }
    Box(
        modifier
            .clip(shape)
            .background(Line),
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = description,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                colorFilter = if (enhance) ColorFilter.colorMatrix(Enhance.composeMatrix(dark)) else null,
            )
        }
    }
}
