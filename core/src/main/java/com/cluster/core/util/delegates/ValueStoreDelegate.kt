package com.cluster.core.util.delegates

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.util.Log
import androidx.core.content.edit
import com.cluster.core.bitmap.bitMapToString
import com.cluster.core.bitmap.stringToBitMap
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.json.JSONObject
import java.lang.reflect.Type
import javax.annotation.Nonnull
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty


/**
 * Created by Emmanuel Nosakhare <enosakhare@appzonegroup.com> on 8/5/2019.
 * Appzone Ltd
 */

class StringStoreDelegate(
    private val pref: SharedPreferences,
    private val key: String,
    private val defValue: String? = null,
) : ReadWriteProperty<Any, String?> {
    override operator fun getValue(thisRef: Any, property: KProperty<*>): String? {
        return pref.getString(key, defValue)
    }

    override operator fun setValue(thisRef: Any, property: KProperty<*>, value: String?) {
        pref.edit {
            putString(key, value)
        }
    }
}

fun SharedPreferences.stringStore(key: String, defValue: String? = null): StringStoreDelegate {
    return StringStoreDelegate(this, key, defValue)
}

class LongStoreDelegate(
    private val pref: SharedPreferences,
    private val key: String,
    private val defValue: Long,
) : ReadWriteProperty<Any, Long> {
    override operator fun getValue(thisRef: Any, property: KProperty<*>): Long {
        return pref.getLong(key, defValue)
    }

    override operator fun setValue(thisRef: Any, property: KProperty<*>, value: Long) {
        pref.edit {
            putLong(key, value)
        }
    }
}

fun SharedPreferences.longStore(key: String, defValue: Long): LongStoreDelegate {
    return LongStoreDelegate(this, key, defValue)
}

class IntStoreDelegate(
    private val pref: SharedPreferences,
    private val key: String,
    private val defValue: Int,
) : ReadWriteProperty<Any, Int> {
    override operator fun getValue(thisRef: Any, property: KProperty<*>): Int {
        return pref.getInt(key, defValue)
    }

    override operator fun setValue(thisRef: Any, property: KProperty<*>, value: Int) {
        pref.edit {
            putInt(key, value)
        }
    }
}

fun SharedPreferences.intStore(key: String, defValue: Int): IntStoreDelegate {
    return IntStoreDelegate(this, key, defValue)
}

val defaultJson = Json {
    isLenient = true
    ignoreUnknownKeys = true
    allowSpecialFloatingPointValues = true
    useArrayPolymorphism = true
    encodeDefaults = true
}

class JsonStoreDelegate<T : Any>(
    private val prefs: SharedPreferences,
    private val key: String,
    private val serializer: KSerializer<T>,
    private val json: Json,
) {
    private var _value: T? = null

    operator fun getValue(obj: Any?, prop: KProperty<*>): T? {
        if (_value == null) {
            val value = prefs.getString(key, null) ?: return null
            _value = json.decodeFromString(serializer, value)
        }

        return _value
    }

    operator fun setValue(obj: Any?, prop: KProperty<*>, newValue: T?) {
        val serializedValue = if (newValue == null) null
        else json.encodeToString(serializer, newValue)

        prefs.edit {
            putString(key, serializedValue)
        }
        _value = newValue
    }
}

fun SharedPreferences.booleanStore(key: String, defValue: Boolean): BooleanStoreDelegate {
    return BooleanStoreDelegate(this, key, defValue)
}

class BooleanStoreDelegate(
    private val pref: SharedPreferences,
    private val key: String,
    private val defValue: Boolean
) : ReadWriteProperty<Any, Boolean> {

    override fun getValue(thisRef: Any, property: KProperty<*>): Boolean {
        return pref.getBoolean(key, defValue)
    }

    override fun setValue(thisRef: Any, property: KProperty<*>, value: Boolean) {
        pref.edit {
            putBoolean(key, value)
        }
    }
}

class JsonMutableListStoreDelegate<T : Any>(
    private val prefs: SharedPreferences,
    private val key: String,
    private val serializer: KSerializer<List<T>>,
    private val json: Json,
) {
    private var _list: MutableList<T>? = null

    private fun loadList(): MutableList<T> {
        if (_list == null) {
            val value = prefs.getString(key, null)
            _list = if (value != null) {
                json.decodeFromString(serializer, value).toMutableList()
            } else {
                mutableListOf()
            }
        }
        return _list!!
    }

    operator fun getValue(obj: Any?, prop: KProperty<*>): MutableList<T> {
        return loadList()
    }

    operator fun setValue(obj: Any?, prop: KProperty<*>, newValue: MutableList<T>) {
        saveList(newValue)
    }

    private fun saveList(list: MutableList<T>) {
        val serializedValue = json.encodeToString(serializer, list)
        prefs.edit {
            putString(key, serializedValue)
        }
        _list = list
    }
}

@OptIn(InternalSerializationApi::class)
inline fun <reified T : Any> SharedPreferences.jsonMutableListStore(
    key: String,
    json: Json = defaultJson,
): JsonMutableListStoreDelegate<T> {
    val serializer = ListSerializer(T::class.serializer())
    return JsonMutableListStoreDelegate(this, key, serializer, json)
}

inline fun <reified T : Any> SharedPreferences.jsonStore(
    key: String,
    serializer: KSerializer<T>,
    json: Json = defaultJson,
): JsonStoreDelegate<T> {
    return JsonStoreDelegate(this, key, serializer, json)
}

@Suppress("UNCHECKED_CAST")
inline fun <reified T> SharedPreferences.valueStore(key: String): ReadWriteProperty<Any, T?> {
    return when (T::class) {
        String::class -> StringStoreDelegate(this, key, null)
        Int::class -> IntStoreDelegate(this, key, 0)
        Long::class -> LongStoreDelegate(this, key, 0L)
        else -> throw IllegalArgumentException("${T::class.java.name} is not supported")
    } as ReadWriteProperty<Any, T?>
}

@Suppress("UNCHECKED_CAST")
inline fun <reified T> SharedPreferences.valueStore(
    key: String,
    @Nonnull defValue: T,
): ReadWriteProperty<Any, T> {
    return when (T::class) {
        String::class -> StringStoreDelegate(this, key, defValue as String)
        Int::class -> IntStoreDelegate(this, key, defValue as Int)
        Long::class -> LongStoreDelegate(this, key, defValue as Long)
        else -> throw IllegalArgumentException("type ${T::class.java.name} is not supported in valueStore")
    } as ReadWriteProperty<Any, T>
}

@Suppress("UNCHECKED_CAST")
inline fun <reified T> SharedPreferences.addItemToList(
    spListKey: String ,
    item: T
){
    val savedList = getList<T>(spListKey).toMutableList()
    savedList.add(item)
    val listJson = Gson().toJson(savedList)
    edit { putString(spListKey, listJson) }
}

@Suppress("UNCHECKED_CAST")
inline fun <reified T> SharedPreferences.getList(
    spListKey: String
): List<T>{
    val listJson = getString(spListKey, "")
    if(!listJson.isNullOrBlank()){
        val type = object : TypeToken<List<T>>() {}.type
        return Gson().fromJson(listJson, type)
    }
    return listOf()
}

fun deleteArrayList(key: String?, pref: SharedPreferences): Boolean {
    return pref.edit().remove(key).commit()
}

fun getArrayList(key: String?, prefs: SharedPreferences): java.util.ArrayList<String?>? {
    val gson = Gson()
    val json: String? = prefs.getString(key, null)
    val type: Type = object : TypeToken<java.util.ArrayList<String?>?>() {}.type
    return gson.fromJson(json, type)
}

fun SharedPreferences.storeBitMap(bitmap: Bitmap, key: String?){
    val encodedString = bitMapToString(bitmap)
    edit { putString(key, encodedString) }
}

fun retrieveBitMap(key: String?, pref: SharedPreferences, isRetryFail : Boolean = false): Bitmap {
    var encodedString = pref.getString(key, null)
    if(encodedString == null && isRetryFail){
        encodedString = pref.getString("INSTITUTION_LOGO_BITMAP", null)
    }
    return stringToBitMap(encodedString.orEmpty())
}

fun saveHashMap(pref: SharedPreferences, map: HashMap<String, Int>, prefKey: String) {
    val editor = pref.edit()
    val jsonObject = JSONObject(map as Map<String, Int>)
    editor.putString(prefKey, jsonObject.toString())
    editor.apply()
}

fun retrieveHashMap(pref: SharedPreferences,  prefKey: String): HashMap<String, Int> {
    val jsonString = pref.getString(prefKey, null)
    val map = HashMap<String, Int>()
    if (!jsonString.isNullOrEmpty()) {
        val jsonObject = JSONObject(jsonString)
        jsonObject.keys().forEach {
            map[it] = jsonObject.getInt(it)
        }
    }
    return map
}

fun Int?.toUserTypeName() : String {
    return when(this) {
        0 -> "PURCHASE"
        1 -> "CARD WITHDRAWAL"
        else -> "CARD PURCHASE"
    }
}

fun Int?.toReportUserTypeName() : String {
    return when(this) {
        0 -> "Purchase"
        1 -> "Card Withdrawal"
        else -> "Card Purchase"
    }
}