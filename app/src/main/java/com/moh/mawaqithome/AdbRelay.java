package com.moh.mawaqithome;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * The network part of the ADB bridge (plain Java, tested in AdbRelayTest).
 *
 * Fire OS hangs up when an app connects to the adbd of its own device, but accepts other devices on the network. So the
 * Fire Stick connects to this relay on another device at home, and the relay connects back to the Fire Stick's adbd.
 *
 * The relay only ever connects back to the device that called it, never to a third one and never to itself, and only
 * for a caller that proves it knows the pairing code (HMAC, the code itself is not sent). The ADB login stays between
 * the two ends: the relay never holds an ADB key, and the "Allow USB debugging?" prompt still appears on the Fire Stick.
 *
 * Handshake: relay "MWQADB1 nonce", caller "nonce mac", relay "OK mac" (or "NO code|adb|wait"), then raw bytes.
 */
final class AdbRelay {
    static final int PORT = 5599;
    private static final String HELLO = "MWQADB1 ";
    private static final int MAX_CONN = 4, MAX_FAILS = 5;
    private static final long FAIL_MS = 10 * 60_000L;

    interface Log {
        void line(String s);
    }

    /** The relay answered but refused; reason is "code" (wrong code), "adb" (caller's adbd is off) or "wait". */
    static final class Refused extends IOException {
        final String reason;

        Refused(String reason) {
            super("bridge refused: " + reason);
            this.reason = reason;
        }
    }

    private final String code;
    private final int adbPort;
    private final boolean testLoopback;
    private final Log log;
    private final AtomicInteger open = new AtomicInteger();
    private final Map<String, long[]> fails = new HashMap<>();         // address -> {count, time of the first}
    private volatile ServerSocket ss;

    AdbRelay(String code, int adbPort, boolean testLoopback, Log log) {
        this.code = code;
        this.adbPort = adbPort;
        this.testLoopback = testLoopback;
        this.log = log;
    }

    // -------------------------------------------------------------- relay side

    /** Starts listening (port 0 = any free one) and returns the port. */
    int start(int port) throws IOException {
        final ServerSocket s = new ServerSocket();
        try {
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(port));
        } catch (IOException e) {
            close(s);
            throw e;
        }
        ss = s;
        thread("adb-relay", () -> {
            while (!s.isClosed()) {
                try {
                    final Socket c = s.accept();
                    if (open.incrementAndGet() > MAX_CONN) {
                        open.decrementAndGet();
                        close(c);
                        continue;
                    }
                    thread("adb-relay-c", () -> {
                        try {
                            serve(c);
                        } catch (Exception ignored) {
                            // a scan, or the caller left
                        } finally {
                            close(c);
                            open.decrementAndGet();
                        }
                    });
                } catch (IOException e) {
                    if (s.isClosed()) return;
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException ie) {
                        return;
                    }
                }
            }
        });
        return s.getLocalPort();
    }

    void stop() {
        ServerSocket s = ss;
        ss = null;
        if (s != null) close(s);
    }

    boolean running() {
        ServerSocket s = ss;
        return s != null && !s.isClosed();
    }

    /** Only another device in the home network: not this device itself, not the internet. */
    static boolean allowed(InetAddress peer, InetAddress self) {
        return peer instanceof Inet4Address && peer.isSiteLocalAddress() && !peer.equals(self);
    }

    private void serve(Socket c) throws Exception {
        InetAddress peer = c.getInetAddress();
        if (!testLoopback && !allowed(peer, c.getLocalAddress())) return;
        c.setTcpNoDelay(true);
        c.setSoTimeout(5000);
        InputStream in = c.getInputStream();
        OutputStream out = c.getOutputStream();
        String sn = nonce();
        send(out, HELLO + sn);
        String[] p = readLine(in).split(" ");
        String who = peer.getHostAddress();
        if (tooManyFails(who)) {
            send(out, "NO wait");
            return;
        }
        if (p.length != 2 || p[0].length() < 16 || !same(p[1], mac(code, "caller", sn, p[0]))) {
            failed(who);
            log.line("a device was refused: wrong pairing code");
            send(out, "NO code");
            return;
        }
        synchronized (fails) {
            fails.remove(who);
        }
        Socket a = new Socket();
        try {
            a.setTcpNoDelay(true);
            try {
                a.connect(new InetSocketAddress(peer, adbPort), 4000);
            } catch (IOException e) {
                log.line("the caller's adbd does not answer: " + e);
                send(out, "NO adb");
                return;
            }
            send(out, "OK " + mac(code, "relay", sn, p[0]));
            c.setSoTimeout(0);
            c.setKeepAlive(true);
            a.setKeepAlive(true);
            log.line("connection passed on");
            final Socket fa = a;
            final long t0 = System.nanoTime();
            final long[] answered = new long[1];
            Thread back = thread("adb-relay-b", () -> answered[0] = pipe(fa, c));
            pipe(c, a);
            back.join(2000);
            log.line("connection ended: " + answered[0] + " bytes from adbd in " + (System.nanoTime() - t0) / 1_000_000L + " ms");
        } finally {
            close(a);
        }
    }

    /** Copies until one side ends, then closes both so that the other direction ends too. Returns the number of bytes. */
    private static long pipe(Socket from, Socket to) {
        long sum = 0;
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            byte[] b = new byte[16384];
            int n;
            while ((n = in.read(b)) > 0) {
                out.write(b, 0, n);
                out.flush();
                sum += n;
            }
        } catch (IOException ignored) {
        } finally {
            close(from);
            close(to);
        }
        return sum;
    }

    private boolean tooManyFails(String who) {
        synchronized (fails) {
            long[] f = fails.get(who);
            if (f == null) return false;
            if (System.nanoTime() / 1_000_000L - f[1] > FAIL_MS) {
                fails.remove(who);
                return false;
            }
            return f[0] >= MAX_FAILS;
        }
    }

    private void failed(String who) {
        synchronized (fails) {
            long[] f = fails.get(who);
            if (f == null) fails.put(who, new long[]{1, System.nanoTime() / 1_000_000L});
            else f[0]++;
        }
    }

    // ------------------------------------------------------------- caller side

    /** Opens a connection to this device's own adbd through the relay at host. */
    static Socket open(String host, int port, String code) throws IOException {
        Socket s = new Socket();
        try {
            s.setTcpNoDelay(true);
            s.connect(new InetSocketAddress(host, port), 4000);
            s.setSoTimeout(8000);
            InputStream in = s.getInputStream();
            String h = readLine(in);
            if (!h.startsWith(HELLO)) throw new IOException("not a bridge");
            String sn = h.substring(HELLO.length()), cn = nonce();
            send(s.getOutputStream(), cn + " " + mac(code, "caller", sn, cn));
            String r = readLine(in);
            if (r.startsWith("NO ")) throw new Refused(r.substring(3));
            if (!r.startsWith("OK ") || !same(r.substring(3), mac(code, "relay", sn, cn))) throw new Refused("code");
            return s;
        } catch (IOException e) {
            close(s);
            throw e;
        }
    }

    /** Looks for relays among the 254 addresses around self (takes about 5 s). */
    static List<String> find(String self, final int port) {
        final List<String> found = Collections.synchronizedList(new ArrayList<String>());
        int dot = self == null ? -1 : self.lastIndexOf('.');
        if (dot < 0) return found;
        ExecutorService ex = Executors.newFixedThreadPool(32);
        for (int i = 1; i < 255; i++) {
            final String h = self.substring(0, dot + 1) + i;
            if (h.equals(self)) continue;
            ex.execute(() -> {
                Socket s = new Socket();
                try {
                    s.connect(new InetSocketAddress(h, port), 600);
                    s.setSoTimeout(1500);
                    if (readLine(s.getInputStream()).startsWith(HELLO)) found.add(h);
                } catch (IOException ignored) {
                } finally {
                    close(s);
                }
            });
        }
        ex.shutdown();
        try {
            ex.awaitTermination(15, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        ex.shutdownNow();
        return new ArrayList<>(found);
    }

    // ------------------------------------------------------------------ pieces

    static String newCode() {
        return String.format(java.util.Locale.US, "%08d", new SecureRandom().nextInt(100_000_000));
    }

    /** The eight digits of a typed code (any digit script, spaces allowed), or "" when it is not a code. */
    static String cleanCode(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; s != null && i < s.length(); i++) {
            int d = Character.digit(s.charAt(i), 10);
            if (d >= 0) b.append(d);
        }
        return b.length() == 8 ? b.toString() : "";
    }

    private static String nonce() {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        return hex(b);
    }

    private static String mac(String code, String side, String sn, String cn) throws IOException {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(code.getBytes("UTF-8"), "HmacSHA256"));
            return hex(m.doFinal((side + " " + sn + " " + cn).getBytes("UTF-8")));
        } catch (java.security.GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    private static boolean same(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(), b.getBytes());
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
        return s.toString();
    }

    private static void send(OutputStream out, String line) throws IOException {
        out.write((line + "\n").getBytes("UTF-8"));
        out.flush();
    }

    /** Byte by byte on purpose: what follows the line belongs to ADB and must stay in the stream. */
    private static String readLine(InputStream in) throws IOException {
        StringBuilder s = new StringBuilder();
        int b;
        while ((b = in.read()) != '\n') {
            if (b < 0 || s.length() > 200) throw new IOException("no answer");
            s.append((char) b);
        }
        return s.toString();
    }

    private static Thread thread(String name, Runnable r) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static void close(java.io.Closeable c) {
        try {
            c.close();
        } catch (IOException ignored) {
        }
    }
}
