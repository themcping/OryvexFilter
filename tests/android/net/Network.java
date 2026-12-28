// JVM-only test double. All sockets terminate on loopback.
package android.net;

import java.io.*;
import java.net.*;
import javax.net.SocketFactory;

public class Network {
  private final int port;

  public Network(int port) {
    this.port = port;
  }

  public InetAddress[] getAllByName(String h) throws Exception {
    return new InetAddress[] {InetAddress.getByName("127.0.0.1"), InetAddress.getByName("::1")};
  }

  public SocketFactory getSocketFactory() {
    return new SocketFactory() {
      public Socket createSocket() {
        return new Socket() {
          public void connect(SocketAddress a, int timeout) throws IOException {
            super.connect(new InetSocketAddress("127.0.0.1", port), timeout);
          }
        };
      }

      public Socket createSocket(String h, int p) {
        throw new UnsupportedOperationException();
      }

      public Socket createSocket(String h, int p, InetAddress l, int x) {
        throw new UnsupportedOperationException();
      }

      public Socket createSocket(InetAddress h, int p) {
        throw new UnsupportedOperationException();
      }

      public Socket createSocket(InetAddress h, int p, InetAddress l, int x) {
        throw new UnsupportedOperationException();
      }
    };
  }
}
