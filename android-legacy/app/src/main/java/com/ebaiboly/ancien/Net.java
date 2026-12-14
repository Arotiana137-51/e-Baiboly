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
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * The app's few requests (reports, updates, text fixes). None before Android
 * 4.1, which has no TLS 1.2; up to 4.4 it is there but off, so it is turned on
 * here. The site's certificate comes from Let's Encrypt, whose roots Android
 * only knows since 7.1.1: the app brings them (res/raw/isrg_roots.pem) and a
 * server must still prove itself to the phone's roots or to these. Never on
 * the main thread.
 *
 * Android 4.1 to 4.4 share no cipher with github.io: they read the site's
 * files through the report server, which takes older ones
 * (cloudflare/issue-report-worker, GET /site/...).
 */
final class Net {
    private static final int TIMEOUT_MS = 15000;
    static final String SERVER = "https://smartbaiboly-issue-report.arotianarandria.workers.dev";
    static final String SITE = "https://arotiana137-51.github.io/e-Baiboly";

    /** A file of the site ("patches/bible/index.json"), where this phone can read it. */
    static String site(String file) {
        return (Build.VERSION.SDK_INT < 21 ? SERVER + "/site/" : SITE + "/") + file;
    }

    private static final java.util.regex.Pattern RELEASE = java.util.regex.Pattern.compile(
            "^https://github\\.com/arotiana137-51/e-Baiboly/releases/download/"
                    + "(v\\d+\\.\\d+\\.\\d+)/(e-Baiboly-\\d+\\.\\d+\\.\\d+-finday-taloha\\.apk)$");

    /**
     * A release's APK for old phones, through the report server (GET /apk/...):
     * their browsers and Android 4.1 to 4.4 can't use GitHub. Null for any other link.
     */
    static String apk(String url) {
        java.util.regex.Matcher m = RELEASE.matcher(url == null ? "" : url);
        return m.matches() ? SERVER + "/apk/" + m.group(1) + "/" + m.group(2) : null;
    }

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

    private static HttpURLConnection open(String url) throws IOException {
        if (!available()) throw new IOException("no network before Android 4.1");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        if (c instanceof HttpsURLConnection && Build.VERSION.SDK_INT < 25) {
            ((HttpsURLConnection) c).setSSLSocketFactory(sockets());
        }
        return c;
    }

    interface Progress {
        void at(int percent);

        boolean stopped();
    }

    /** GET a file into out, telling the percent read; its SHA-256 in hex. */
    static String download(String url, OutputStream out, Progress progress) throws IOException {
        HttpURLConnection c = open(url);
        try {
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            int status = c.getResponseCode();
            if (status != 200) throw new IOException("HTTP " + status);
            long total = c.getContentLength();
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            InputStream in = c.getInputStream();
            try {
                byte[] buf = new byte[16384];
                long done = 0;
                int told = -1;
                for (int n; (n = in.read(buf)) > 0; ) {
                    if (progress.stopped()) throw new IOException("stopped");
                    out.write(buf, 0, n);
                    sha.update(buf, 0, n);
                    done += n;
                    int percent = total > 0 ? (int) (done * 100 / total) : -1;
                    if (percent != told) progress.at(told = percent);
                }
            } finally {
                in.close();
            }
            return hex(sha.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e.toString());
        } finally {
            c.disconnect();
        }
    }

    static String hex(byte[] bytes) {
        StringBuilder s = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) s.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
        return s.toString();
    }

    /** GET, or POST of a JSON text when json is not null. */
    static Answer request(String url, String json) throws IOException {
        HttpURLConnection c = open(url);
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

    private static SSLSocketFactory sockets;

    private static synchronized SSLSocketFactory sockets() throws IOException {
        if (sockets == null) sockets = new Tls12();
        return sockets;
    }

    /** The trust of a store of roots; null for the phone's own. */
    private static X509TrustManager trust(KeyStore roots) throws GeneralSecurityException {
        TrustManagerFactory f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        f.init(roots);
        for (TrustManager t : f.getTrustManagers()) if (t instanceof X509TrustManager) return (X509TrustManager) t;
        throw new GeneralSecurityException("no X509 trust manager");
    }

    /** The phone's roots, then Let's Encrypt's. */
    private static final class Roots implements X509TrustManager {
        private final X509TrustManager phone, brought;

        Roots() throws GeneralSecurityException, IOException {
            phone = trust(null);
            KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
            store.load(null, null);
            InputStream in = App.self.getResources().openRawResource(R.raw.isrg_roots);
            try {
                int n = 0;
                for (Certificate c : CertificateFactory.getInstance("X.509").generateCertificates(in)) {
                    store.setCertificateEntry("isrg" + n++, c);
                }
            } finally {
                in.close();
            }
            brought = trust(store);
        }

        public void checkClientTrusted(X509Certificate[] chain, String type) throws CertificateException {
            phone.checkClientTrusted(chain, type);
        }

        public void checkServerTrusted(X509Certificate[] chain, String type) throws CertificateException {
            try {
                phone.checkServerTrusted(chain, type);
            } catch (CertificateException e) {
                brought.checkServerTrusted(chain, type);
            }
        }

        public X509Certificate[] getAcceptedIssuers() {
            return phone.getAcceptedIssuers();
        }
    }

    /** Sockets with TLS 1.2 allowed (Android 4.1 to 4.4 leave it off) and the roots above. */
    private static final class Tls12 extends SSLSocketFactory {
        private final SSLSocketFactory own;

        Tls12() throws IOException {
            try {
                SSLContext context = SSLContext.getInstance("TLSv1.2");
                context.init(null, new TrustManager[]{new Roots()}, null);
                own = context.getSocketFactory();
            } catch (GeneralSecurityException e) {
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
