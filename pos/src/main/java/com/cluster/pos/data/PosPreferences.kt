package com.cluster.pos.data

import android.content.SharedPreferences
import com.cluster.core.util.delegates.defaultJson
import com.cluster.core.util.delegates.jsonStore
import com.cluster.pos.model.BinRoutesConfig
import kotlinx.serialization.builtins.ListSerializer

class PosPreferences(private val prefs: SharedPreferences) : SharedPreferences by prefs {
    var binCardRoutes: List<BinRoutesConfig>? by prefs.jsonStore(
        "BIN_ROUTES",
        ListSerializer(BinRoutesConfig.serializer())
    )
    val hasCardRoutes get() = prefs.contains("BIN_ROUTES")
    fun clearCardRoutes() = prefs.edit().remove("BIN_ROUTES").apply()
}