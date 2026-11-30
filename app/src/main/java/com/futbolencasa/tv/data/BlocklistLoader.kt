package com.futbolencasa.tv.data

import android.content.Context
import com.futbolencasa.tv.domain.AdBlocklist

object BlocklistLoader {

    fun load(context: Context, assetName: String = "ad_blocklist.txt"): AdBlocklist {
        return try {
            context.assets.open(assetName).bufferedReader().useLines { lines ->
                AdBlocklist.fromLines(lines)
            }
        } catch (_: Exception) {
            AdBlocklist.empty()
        }
    }
}
