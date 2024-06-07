package com.cluster.pos.util

import android.accounts.NetworkErrorException
import android.util.Log
import com.cluster.pos.RemoteConnectionInfo
import com.cluster.pos.network.TrustSelfSignedX509TrustManager
import com.google.firebase.crashlytics.FirebaseCrashlytics
import okio.*
import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.security.KeyManagementException
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

private var trustManagers: Array<TrustManager?>? = null

/**
 * @param remoteConnectionInfo
 * @param timeout in seconds
 */
class TcpClient(
    private val remoteConnectionInfo: RemoteConnectionInfo,
    private val timeout: Int = remoteConnectionInfo.timeout,
) : Closeable {
    private val isConnected: Boolean
        get() = socket?.isConnected == true

    private var socket: Socket? = null
    private var source: BufferedSource? = null
    private var sink: BufferedSink? = null

    @Throws(
        NoSuchAlgorithmException::class,
        KeyManagementException::class,
        IOException::class
    )
    fun sendAndReceive(
        data: ByteArray,
    ): ByteArray? {
        if (!isConnected) {
            connect()
        }

        val outputInfo = withPrependedLength(data)
        sink!!.write(outputInfo).flush()

        val sourceLength = source!!.readByteArray(2)
        val byteBuffer = ByteBuffer.wrap(sourceLength, 0, 2)
        val bytesToRead = byteBuffer.short.toLong()
        if (bytesToRead <= 1) {
            return null
        }

        val response = source!!.readByteArray(bytesToRead)
        recycle()
        return response
    }

    private fun recycle() {
        socket?.apply {
            close()
            source = null
            sink = null
        }
        socket = null
    }

    private fun connect() {
        if (isConnected) return

        socket = getSocket(
            remoteConnectionInfo = remoteConnectionInfo,
            timeout = timeout,
        )
        source = socket!!.source().buffer()
        sink = socket!!.sink().buffer()
    }

    override fun close() {
        socket?.apply {
            close()
            source = null
            sink = null
        }
    }
}

object SocketJob {
    @Throws(
        NoSuchAlgorithmException::class,
        KeyManagementException::class,
        IOException::class
    )
    fun execute(
        connectionInfo: RemoteConnectionInfo,
        data: ByteArray,
        timeout: Int = connectionInfo.timeout,
    ): ByteArray? = connectionInfo.tcp(timeout = timeout).use {
        it.sendAndReceive(data = data)
    }

//    fun setTrustManagers(tManagers: Array<TrustManager?>) {
//        trustManagers = tManagers
//    }
}

fun RemoteConnectionInfo.tcp(
    timeout: Int = this.timeout,
) = TcpClient(
    remoteConnectionInfo = this,
    timeout = timeout,
)

private fun withPrependedLength(data: ByteArray): ByteArray {
    val dataLength = data.size.toShort()
    val destination = ByteArray(2 + dataLength)
    destination[0] = (dataLength.toInt() shr 8).toByte()
    destination[1] = dataLength.toByte()
    System.arraycopy(data, 0, destination, 2, dataLength.toInt())
    return destination
}

//private fun getSocket(
//    remoteConnectionInfo: RemoteConnectionInfo,
//    timeout: Int,
//): Socket {
//    val timeoutInMilliSeconds = timeout * 1000
//    Log.d("SocketConnection", "Check socket connection host: ${remoteConnectionInfo.host}")
//    Log.d("SocketConnection", "Check socket connection port: ${remoteConnectionInfo.port.toInt()}")
//    Log.d("SocketConnection", "Check socket connection remote : $remoteConnectionInfo")
//
//    if (!remoteConnectionInfo.sslEnabled) {
//        return Socket(remoteConnectionInfo.host, remoteConnectionInfo.port.toInt()).apply {
//            soTimeout = timeoutInMilliSeconds
//            keepAlive = true
//        }
//    }
//
//    val x509 : X509TrustManager? = null
//    val trustAllCerts = TrustSelfSignedX509TrustManager.wrap(x509)
//    val sc = SSLContext.getInstance("TLSv1.2")
//    sc.init(null, trustAllCerts, SecureRandom())
//    val sslSocket = sc.socketFactory.createSocket() as SSLSocket
//    sslSocket.soTimeout = timeoutInMilliSeconds
//    sslSocket.keepAlive = true
//    val address = InetSocketAddress(remoteConnectionInfo.host, remoteConnectionInfo.port.toInt())
//    sslSocket.connect(address, timeoutInMilliSeconds)
//    sslSocket.startHandshake()
//    return sslSocket
//}


private fun getSocket(
    remoteConnectionInfo: RemoteConnectionInfo,
    timeout: Int
): Socket {
    val timeoutInMilliSeconds = timeout * 1000
    Log.d("SocketConnection", "Connecting to ${remoteConnectionInfo.host}:${remoteConnectionInfo.port}")
    val firebaseCrashlytics by lazy { FirebaseCrashlytics.getInstance() }

    return try {
        if (!remoteConnectionInfo.sslEnabled) {
            Socket(remoteConnectionInfo.host, remoteConnectionInfo.port.toInt()).apply {
                soTimeout = timeoutInMilliSeconds
                keepAlive = true
            }
        }
        else {
            val x509 : X509TrustManager? = null
            val trustAllCerts = TrustSelfSignedX509TrustManager.wrap(x509)
            val sc = SSLContext.getInstance("TLSv1.2")
            sc.init(null, trustAllCerts, SecureRandom())
            val sslSocket = sc.socketFactory.createSocket() as SSLSocket
            sslSocket.soTimeout = timeoutInMilliSeconds
            sslSocket.keepAlive = true
            val address = InetSocketAddress(remoteConnectionInfo.host, remoteConnectionInfo.port.toInt())
            sslSocket.connect(address, timeoutInMilliSeconds)
            sslSocket.startHandshake()
            return sslSocket
        }
    } catch (e: SocketTimeoutException) {
        firebaseCrashlytics.recordException(e)
//        Log.e("SocketConnection", "Connection timed out", e)
        throw e
    } catch (e: IOException) {
        firebaseCrashlytics.recordException(e)
//        Log.e("SocketConnection", "IO error occurred", e)
        throw e
    }   catch (e: NetworkErrorException){
        firebaseCrashlytics.recordException(e)
//        Log.e("SocketConnection", "Network error occurred", e)
        throw e
    } catch (e: Exception) {
        firebaseCrashlytics.recordException(e)
//        Log.e("SocketConnection", "Unexpected error occurred", e)
        throw e
    }
}
