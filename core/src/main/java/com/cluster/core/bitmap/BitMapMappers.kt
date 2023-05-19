package com.cluster.core.bitmap

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream

fun bitMapToString(bitmap: Bitmap) : String {
    val byteArrayOutputStream = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream)
    val byteArray = byteArrayOutputStream.toByteArray()
    return Base64.encodeToString(byteArray, Base64.DEFAULT)
}

fun stringToBitMap(encodeString: String) : Bitmap{
    val decodeBytes = Base64.decode(encodeString, Base64.DEFAULT)
    return BitmapFactory.decodeByteArray(decodeBytes, 0, decodeBytes.size)
}