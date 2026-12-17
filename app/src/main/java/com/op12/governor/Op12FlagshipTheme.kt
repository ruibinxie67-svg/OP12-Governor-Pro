package com.op12.governor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * OP12 Governor Pro — Global Flagship Material, Texture, Icon & Typography Engine.
 * Actively binds all 6 static Noto Sans SC OTF weights, procedural PNG illustrations,
 * liquid-glass textures (with bounded LRU cache), and generated res/drawable vector
 * icons across the entire application UI.
 */
object Op12FlagshipTheme {
    private val FONT_FILES = mapOf(
        "light" to "fonts/OP12Sans-Light.otf",
        "demilight" to "fonts/OP12Sans-DemiLight.otf",
        "regular" to "fonts/OP12Sans-Regular.otf",
        "medium" to "fonts/OP12Sans-Medium.otf",
        "bold" to "fonts/OP12Sans-Bold.otf",
        "black" to "fonts/OP12Sans-Black.otf",
    )

    @Volatile
    private var cachedTypography: Typography? = null

    private val fontCache = HashMap<String, FontFamily>()

    private val bitmapCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private fun loadTypeface(ctx: Context, key: String): FontFamily {
        synchronized(fontCache) {
            fontCache[key]?.let { return it }
            val path = FONT_FILES[key] ?: FONT_FILES.getValue("regular")
            val family = runCatching {
                val tf = Typeface.createFromAsset(ctx.assets, path)
                FontFamily(tf)
            }.getOrElse { FontFamily.Default }
            fontCache[key] = family
            return family
        }
    }

    fun fontFamily(ctx: Context, weightKey: String): FontFamily = loadTypeface(ctx, weightKey)

    fun loadBitmapCached(ctx: Context, relativePath: String, maxDimPx: Int = 512): Bitmap? {
        val cacheKey = "$relativePath@$maxDimPx"
        synchronized(bitmapCache) {
            bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }
        }
        val bmp = Op12AssetCatalog.loadAssetBitmap(ctx, relativePath, maxDimPx = maxDimPx) ?: return null
        synchronized(bitmapCache) {
            bitmapCache.put(cacheKey, bmp)
        }
        return bmp
    }

    fun resolveIcon(ctx: Context, vararg candidates: String): Int {
        for (name in candidates) {
            val id = Op12AssetCatalog.resolveIconResId(ctx, name)
            if (id != 0) return id
        }
        return 0
    }

    fun typography(ctx: Context): Typography {
        cachedTypography?.let { return it }
        val light = loadTypeface(ctx, "light")
        val demi = loadTypeface(ctx, "demilight")
        val reg = loadTypeface(ctx, "regular")
        val med = loadTypeface(ctx, "medium")
        val bold = loadTypeface(ctx, "bold")
        val black = loadTypeface(ctx, "black")
        val typo = Typography(
            displayLarge = TextStyle(fontFamily = black, fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 36.sp),
            headlineLarge = TextStyle(fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
            headlineMedium = TextStyle(fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
            titleLarge = TextStyle(fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp),
            titleMedium = TextStyle(fontFamily = med, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp),
            titleSmall = TextStyle(fontFamily = demi, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, lineHeight = 19.sp),
            bodyLarge = TextStyle(fontFamily = reg, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
            bodyMedium = TextStyle(fontFamily = reg, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 18.sp),
            bodySmall = TextStyle(fontFamily = light, fontWeight = FontWeight.Light, fontSize = 11.5.sp, lineHeight = 16.sp),
            labelLarge = TextStyle(fontFamily = med, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
            labelMedium = TextStyle(fontFamily = demi, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, lineHeight = 15.sp),
            labelSmall = TextStyle(fontFamily = light, fontWeight = FontWeight.Light, fontSize = 11.sp, lineHeight = 15.sp),
        )
        cachedTypography = typo
        return typo
    }
}

@Composable
fun Op12FlagshipBackdrop(
    sceneIndex: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val ctx = LocalContext.current
    Box(modifier = modifier.fillMaxSize().background(Color(0xFF060B16))) {
        Crossfade(
            targetState = sceneIndex.coerceAtLeast(0),
            animationSpec = tween(durationMillis = 480),
            label = "op12BackdropCrossfade"
        ) { idx ->
            val illusPath = remember(idx) {
                val list = Op12AssetCatalog.ILLUSTRATIONS
                if (list.isEmpty()) null else list[(idx * 7) % list.size]
            }
            val texPath = remember(idx) {
                val list = Op12AssetCatalog.TEXTURES
                if (list.isEmpty()) null else list[(idx * 5) % list.size]
            }
            val illusBmp = remember(illusPath) {
                illusPath?.let { Op12FlagshipTheme.loadBitmapCached(ctx, it, maxDimPx = 1024) }
            }
            val texBmp = remember(texPath) {
                texPath?.let { Op12FlagshipTheme.loadBitmapCached(ctx, it, maxDimPx = 512) }
            }
            Box(modifier = Modifier.fillMaxSize()) {
                if (illusBmp != null) {
                    Image(
                        bitmap = illusBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.34f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (texBmp != null) {
                    Image(
                        bitmap = texBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.18f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x99060B16),
                            Color(0xBA091224),
                            Color(0xDC060B16)
                        )
                    )
                )
        )
        content()
    }
}

@Composable
fun Op12TexturedGlassSurface(
    modifier: Modifier = Modifier,
    textureIndex: Int = 0,
    shape: Shape = RoundedCornerShape(22.dp),
    surfaceColor: Color = Color(0xCC10192B),
    borderWidth: Dp = 0.85.dp,
    borderBrush: Brush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f))
    ),
    textureAlpha: Float = 0.12f,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val ctx = LocalContext.current
    val texPath = remember(textureIndex) {
        val list = Op12AssetCatalog.TEXTURES
        if (list.isEmpty()) null else list[textureIndex.coerceAtLeast(0) % list.size]
    }
    val texBmp = remember(texPath) {
        texPath?.let { Op12FlagshipTheme.loadBitmapCached(ctx, it, maxDimPx = 384) }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surfaceColor)
            .border(width = borderWidth, brush = borderBrush, shape = shape)
    ) {
        if (texBmp != null) {
            Image(
                bitmap = texBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = textureAlpha,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun Op12AssetIcon(
    candidates: List<String>,
    fallback: ImageVector,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val resId = remember(candidates) {
        Op12FlagshipTheme.resolveIcon(ctx, *candidates.toTypedArray())
    }
    if (resId != 0) {
        Icon(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
        )
    } else {
        Icon(
            imageVector = fallback,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier
        )
    }
}
