// JVM-only test double. All sockets terminate on loopback.
package android.net

import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import javax.net.SocketFactory

class Network(private val targetPort: Int) {
    fun getAllByName(h: String): Array<InetAddress> =
        arrayOf(InetAddress.getByName("127.0.0.1"), InetAddress.getByName("::1"))

    val socketFactory: SocketFactory
        get() = object : SocketFactory() {
            override fun createSocket(): Socket = object : Socket() {
                @Throws(IOException::class)
                override fun connect(a: SocketAddress, timeout: Int) {
                    super.connect(InetSocketAddress("127.0.0.1", targetPort), timeout)
                }
            }

            override fun createSocket(h: String, p: Int): Socket = throw UnsupportedOperationException()
            override fun createSocket(h: String, p: Int, l: InetAddress, x: Int): Socket = throw UnsupportedOperationException()
            override fun createSocket(h: InetAddress, p: Int): Socket = throw UnsupportedOperationException()
            override fun createSocket(h: InetAddress, p: Int, l: InetAddress, x: Int): Socket = throw UnsupportedOperationException()
        }
}
