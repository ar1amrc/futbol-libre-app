package com.futbolencasa.tv.data

import android.content.Context
import com.futbolencasa.tv.domain.MirrorCatalogManager
import com.futbolencasa.tv.domain.MirrorSelector

object MirrorsLoader {

    fun load(context: Context, assetName: String = "mirrors.txt"): List<String> {
        return try {
            val loaded = context.assets.open(assetName).bufferedReader().useLines { lines ->
                MirrorCatalogManager.parseLines(lines)
            }
            loaded.ifEmpty { MirrorSelector.BUILT_IN_MIRRORS.map { it.url } }
        } catch (_: Exception) {
            MirrorSelector.BUILT_IN_MIRRORS.map { it.url }
        }
    }
}
