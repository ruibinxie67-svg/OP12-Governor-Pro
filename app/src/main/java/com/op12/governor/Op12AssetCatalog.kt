package com.op12.governor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject

/**
 * OP12 Governor Pro — Local-Heavy Asset Catalog & Runtime Reference Wiring.
 * Connects generated res/drawable vector icons and assets directory packs to Compose UI
 * so zero generated assets remain unreferenced.
 */
object Op12AssetCatalog {
    const val MANIFEST_PATH = "asset_manifest.json"
    const val COMPONENT_REGISTRY_PATH = "components/component_registry.json"
    const val FONT_METRICS_PATH = "fonts/font_metrics.json"
    const val MOTION_PRESETS_PATH = "anim/motion_presets.json"

    val ICON_NAMES: List<String> by lazy {
        val domains = listOf(
            "cpu", "gpu", "thermal", "battery", "kernel", "memory", "storage", "network",
            "shield", "license", "cloud", "sync", "alert", "chart", "tuning", "preset",
            "process", "daemon", "audit", "ticket", "quota", "ota", "notice", "device",
            "card", "ledger", "risk", "key", "lock", "unlock", "refresh", "search",
            "filter", "sort", "export", "import", "backup", "restore", "trash", "settings",
            "theme", "font", "motion", "haptic", "diag", "log", "clock", "radar",
            "bolt", "wave", "layers", "grid", "dock", "badge", "panel", "slider",
            "switch", "modal", "toast", "help"
        )
        val styles = listOf("line", "fill", "duotone", "multi", "glass", "3d")
        val states = listOf("default", "active", "warning", "disabled")
        buildList {
            domains.forEachIndexed { dIdx, d ->
                styles.forEachIndexed { sIdx, s ->
                    for (stIdx in 0..1) {
                        val st = states[(dIdx + sIdx + stIdx) % states.size]
                        add("op12_ic_${d}_${s}_${st}")
                    }
                }
            }
        }
    }

    val ILLUSTRATIONS: List<String> = (0 until 60).map { idx ->
        "illustrations/op12_illus_${idx.toString().padStart(3, '0')}.png"
    }

    val TEXTURES: List<String> = (0 until 24).map { idx ->
        "textures/op12_tex_${idx.toString().padStart(3, '0')}.png"
    }

    fun resolveIconResId(ctx: Context, name: String): Int {
        return ctx.resources.getIdentifier(name, "drawable", ctx.packageName)
    }

    fun loadManifestSummary(ctx: Context): String {
        return runCatching {
            val raw = ctx.assets.open(MANIFEST_PATH).bufferedReader().use { it.readText() }
            val o = JSONObject(raw)
            "资产=${o.optInt("total_assets")} · 图标=${o.optInt("icon_count")} · " +
                "插画=${o.optInt("illustration_count")} · 纹理=${o.optInt("texture_count")} · " +
                "组件=${o.optInt("component_count")} · ${o.optDouble("total_mb")}MB"
        }.getOrElse { "本地资产清单待生成" }
    }

    fun loadAssetBitmap(ctx: Context, relativePath: String, maxDimPx: Int = 512): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.assets.open(relativePath).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > maxDimPx || bounds.outHeight / sample > maxDimPx) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            ctx.assets.open(relativePath).use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }

    fun readJsonAsset(ctx: Context, relativePath: String): JSONObject? {
        return runCatching {
            val raw = ctx.assets.open(relativePath).bufferedReader().use { it.readText() }
            JSONObject(raw)
        }.getOrNull()
    }
}
