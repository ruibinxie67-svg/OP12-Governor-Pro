package com.op12.governor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * OP12 Governor Pro — Global Flagship Material, Texture & Typography Engine.
 * Actively binds the bundled 6-weight Noto Sans SC OTF fonts, procedural PNG
 * illustrations, and liquid-glass textures directly into the entire app root.
 */
object Op12FlagshipTheme {
    private val FONT_FILES = mapOf(
        "regular" to "fonts/OP12Sans-Regular.otf",
        "medium" to "fonts/OP12Sans-Medium.otf",
        "bold" to "fonts/OP12Sans-Bold.otf",
        "black" to "fonts/OP12Sans-Black.otf",
    )

    @Volatile
    private var cachedTypography: Typography? = null

    private fun loadTypeface(ctx: Context, assetPath: String): FontFamily {
        return runCatching {
            val tf = Typeface.createFromAsset(ctx.assets, assetPath)
            FontFamily(tf)
        }.getOrElse { FontFamily.Default }
    }

    fun typography(ctx: Context): Typography {
        cachedTypography?.let { return it }
        val reg = loadTypeface(ctx, FONT_FILES.getValue("regular"))
        val med = loadTypeface(ctx, FONT_FILES.getValue("medium"))
        val bold = loadTypeface(ctx, FONT_FILES.getValue("bold"))
        val black = loadTypeface(ctx, FONT_FILES.getValue("black"))
        val typo = Typography(
            displayLarge = TextStyle(fontFamily = black, fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 36.sp),
            headlineMedium = TextStyle(fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
            titleLarge = TextStyle(fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp),
            titleMedium = TextStyle(fontFamily = med, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp),
            bodyLarge = TextStyle(fontFamily = reg, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
            bodyMedium = TextStyle(fontFamily = reg, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 18.sp),
            labelLarge = TextStyle(fontFamily = med, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
            labelSmall = TextStyle(fontFamily = reg, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 15.sp),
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
    val illusPath = remember(sceneIndex) {
        val list = Op12AssetCatalog.ILLUSTRATIONS
        if (list.isEmpty()) null else list[sceneIndex.coerceAtLeast(0) % list.size]
    }
    val texPath = remember(sceneIndex) {
        val list = Op12AssetCatalog.TEXTURES
        if (list.isEmpty()) null else list[(sceneIndex * 3).coerceAtLeast(0) % list.size]
    }
    val illusBmp: Bitmap? = remember(illusPath) {
        illusPath?.let { Op12AssetCatalog.loadAssetBitmap(ctx, it, maxDimPx = 1024) }
    }
    val texBmp: Bitmap? = remember(texPath) {
        texPath?.let { Op12AssetCatalog.loadAssetBitmap(ctx, it, maxDimPx = 512) }
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF060B16))) {
        if (illusBmp != null) {
            Image(
                bitmap = illusBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.28f,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (texBmp != null) {
            Image(
                bitmap = texBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.16f,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xAA060B16),
                            Color(0xC8091224),
                            Color(0xE0060B16)
                        )
                    )
                )
        )
        content()
    }
}
