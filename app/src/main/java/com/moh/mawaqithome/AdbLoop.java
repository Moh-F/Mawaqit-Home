package com.moh.mawaqithome;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;

import java.io.FileDescriptor;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * Reaches this device's own adbd without a second device. Fire OS hangs up when the caller's address belongs to the
 * device itself, so for the length of one command a private VPN with two addresses exists: ours (ME) and an imaginary
 * neighbour (PEER). Whatever is sent to PEER is handed back with both addresses swapped, so adbd sees a caller at PEER,
 * which is not an address of this device. Only packets between ME and PEER enter this VPN and nothing leaves the device.
 *
 * The idea is known from the open source projects Stickman and Glass Pro Launcher; this is our own, smaller version.
 */
public class AdbLoop extends VpnService {
    static final String ME = "10.77.55.1", PEER = "10.77.55.2";
    private static final Object LOCK = new Object();
    private static volatile ParcelFileDescriptor tun;
    private static volatile String error;
    private static volatile boolean everyApp;
    private static volatile long endedAt;

    /** Another app's VPN is on: starting ours would switch it off. */
    static boolean otherVpn(Context c) {
        if (tun != null) return false;
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        try {
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities k = cm.getNetworkCapabilities(n);
                if (k != null && k.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    /**
     * Opens a connection to the own adbd. adbd's answers only find their way back when
     * the VPN counts for it too. all = false: for this app and the shell user, under which adbd runs; true: for every app. Blocking; {@link #end} must follow when the connection is done.
     */
    static Socket open(Context c, int port, boolean all) throws IOException {
        end(c);
        // our own last one takes a moment to disappear from the system's list
        while (otherVpn(c) && endedAt > 0 && System.nanoTime() - endedAt < 5_000_000_000L) pause(200);
        if (otherVpn(c)) throw new IOException("another VPN is on");
        if (prepare(c) != null) throw new IOException("the VPN is not allowed");
        synchronized (LOCK) {
            error = null;
            everyApp = all;
            c.startService(new Intent(c, AdbLoop.class));
            long until = System.nanoTime() + 6_000_000_000L;
            while (tun == null && error == null && System.nanoTime() < until) {
                try {
                    LOCK.wait(200);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            if (tun == null) throw new IOException("the VPN did not start: " + error);
        }
        IOException last = null;
        for (int i = 0; i < 6; i++) {                                 // the route appears a moment after the VPN itself
            Socket s = new Socket();
            try {
                s.setTcpNoDelay(true);
                s.connect(new InetSocketAddress(PEER, port), 1500);
                if (!ME.equals(s.getLocalAddress().getHostAddress())) throw new IOException("not through the VPN");
                return s;
            } catch (IOException e) {
                last = e;
                s.close();
                pause(400);
            }
        }
        end(c);
        throw last;
    }

    private static void pause(long ms) throws IOException {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted");
        }
    }

    /** Switches the VPN off again, a moment later: the last packets of the closed connection still go through it. */
    static void end(Context c) {
        if (tun != null) {
            try {
                pause(500);
            } catch (IOException ignored) {                               // interrupted: end it now
            }
        }
        ParcelFileDescriptor t;
        synchronized (LOCK) {
            t = tun;
            tun = null;
        }
        if (t == null) return;
        endedAt = System.nanoTime();
        c.stopService(new Intent(c, AdbLoop.class));
        // the packet thread closes the descriptor: closing it here could hit a number that is already used again
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        synchronized (LOCK) {
            if (tun == null) {
                try {
                    Builder b = new Builder().setSession("Mawaqit Home ADB").setMtu(1500)
                            .addAddress(ME, 32).addRoute(PEER, 32);
                    if (!everyApp) b.addAllowedApplication(getPackageName()).addAllowedApplication("com.android.shell");
                    final ParcelFileDescriptor t = b.establish();
                    if (t == null) throw new IOException("not allowed");
                    tun = t;
                    Thread th = new Thread(() -> pump(t), "adb-loop");
                    th.setDaemon(true);
                    th.start();
                } catch (Exception e) {
                    error = String.valueOf(e);
                    stopSelf();
                }
            }
            LOCK.notifyAll();
        }
        return Service.START_NOT_STICKY;
    }

    @Override public void onRevoke() {
        synchronized (LOCK) {
            tun = null;
        }
        stopSelf();
    }

    private static void pump(ParcelFileDescriptor t) {
        FileDescriptor fd = t.getFileDescriptor();
        byte[] p = new byte[2048];
        StructPollfd w = new StructPollfd();
        w.fd = fd;
        w.events = (short) OsConstants.POLLIN;
        try {
            while (tun == t) {
                w.revents = 0;
                if (Os.poll(new StructPollfd[]{w}, 300) <= 0) continue;
                try {
                    int n = Os.read(fd, p, 0, p.length);
                    if (n <= 0) break;
                    if (mirror(p, n)) Os.write(fd, p, 0, n);
                } catch (ErrnoException e) {
                    if (e.errno != OsConstants.EAGAIN && e.errno != OsConstants.EINTR) throw e;
                }
            }
        } catch (Exception e) {
            AppLog.info("BRIDGE", "own way: VPN ended: " + e);
        } finally {
            try {
                t.close();
            } catch (IOException ignored) {
            }
        }
    }

    /** Swaps source and destination of a TCP packet from ME to PEER (the checksums stay right); false = drop it. */
    static boolean mirror(byte[] p, int n) {
        if (n < 40 || (p[0] >> 4 & 15) != 4 || p[9] != 6) return false;
        byte[] me = {10, 77, 55, 1}, peer = {10, 77, 55, 2};
        for (int i = 0; i < 4; i++) if (p[12 + i] != me[i] || p[16 + i] != peer[i]) return false;
        System.arraycopy(peer, 0, p, 12, 4);
        System.arraycopy(me, 0, p, 16, 4);
        return true;
    }
}
