package com.ebaiboly.ancien;

import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URL;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * The app's few requests (reports, updates, text fixes). None before Android
 * 4.1, which has no TLS 1.2; up to 4.4 it is there but off, so it is turned on
 * here. Never on the main thread.
 */
final class Net {
    private static final int TIMEOUT_MS = 15000;

    static boolean available() {
        return Build.VERSION.SDK_INT >= 16;
    }

    static final class Answer {
        final int status;
        final String type, body;

        Answer(int status, String type, String body) {
            this.status = status;
            this.type = type == null ? "" : type;
            this.body = body;
        }
    }

    /** GET, or POST of a JSON text when json is not null. */
    static Answer request(String url, String json) throws IOException {
        if (!available()) throw new IOException("no network before Android 4.1");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        if (c instanceof HttpsURLConnection && Build.VERSION.SDK_INT < 20) {
            ((HttpsURLConnection) c).setSSLSocketFactory(new Tls12());
        }
        try {
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            c.setUseCaches(false);
            if (json != null) {
                byte[] body = json.getBytes("UTF-8");
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                c.setFixedLengthStreamingMode(body.length);
                OutputStream out = c.getOutputStream();
                out.write(body);
                out.close();
            }
            int status = c.getResponseCode();
            InputStream in = status >= 400 ? c.getErrorStream() : c.getInputStream();
            return new Answer(status, c.getContentType(), in == null ? "" : read(in));
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            in.close();
        }
    }

    /** The phone's own sockets, with TLS 1.2 allowed (Android 4.1 to 4.4 leave it off). */
    private static final class Tls12 extends SSLSocketFactory {
        private final SSLSocketFactory own;

        Tls12() throws IOException {
            try {
                SSLContext context = SSLContext.getInstance("TLSv1.2");
                context.init(null, null, null);
                own = context.getSocketFactory();
            } catch (java.security.GeneralSecurityException e) {
                throw new IOException(e.toString());
            }
        }

        private static Socket on(Socket s) {
            if (s instanceof SSLSocket) ((SSLSocket) s).setEnabledProtocols(new String[]{"TLSv1.2"});
            return s;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return own.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return own.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket() throws IOException {
            return on(own.createSocket());
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
            return on(own.createSocket(s, host, port, autoClose));
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            return on(own.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress local, int localPort) throws IOException {
            return on(own.createSocket(host, port, local, localPort));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            return on(own.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress host, int port, InetAddress local, int localPort) throws IOException {
            return on(own.createSocket(host, port, local, localPort));
        }
    }

    private Net() {}
}
