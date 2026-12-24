// Copyright (c) 2026 Moh-F. All rights reserved. Proprietary source-available license, see LICENSE.
package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.util.Arrays;

/** Same file in all Android apps, like ExitReports. */
public class ExitReportsTest {
    private static final int SCREEN = 100, SERVICE = 125, BACKGROUND_SERVICE = 300, CACHED = 400;

    private static String kind(int reason, int status, int importance, boolean known) {
        ExitReports.Ending e = ExitReports.classify(reason, status, importance, null, known);
        return e == null ? null : e.level + " " + e.tag;
    }

    @Test public void normalEndingsAreNotReported() {
        // unknown, self, java crash (has its own report), permission change, closed by the person, user stopped, dependency, other, freezer, package
        for (int reason : new int[]{0, 1, 4, 8, 10, 11, 12, 13, 14, 15, 16}) assertNull("reason " + reason, kind(reason, 0, SCREEN, true));
    }

    @Test public void onlyKillsThatSomebodyNoticesAreReported() {
        assertEquals("warn memory", kind(3, 0, SCREEN, true));
        assertEquals("warn memory", kind(3, 0, SERVICE, true));
        assertNull(kind(3, 0, BACKGROUND_SERVICE, true));
        assertNull(kind(3, 0, CACHED, true));
        assertNull(kind(2, 9, CACHED, true));
        assertEquals("warn killed", kind(2, 9, SCREEN, true));
        assertEquals("warn memory", kind(2, 9, SCREEN, false));
        assertEquals("warn killed", kind(2, 15, SCREEN, false));
    }

    @Test public void freezeAndNativeCrash() {
        assertEquals("error freeze", kind(6, 0, CACHED, true));
        assertEquals("fatal native-crash", kind(5, 11, SCREEN, true));
        assertEquals("Crash in native code: signal 11", ExitReports.classify(5, 11, SCREEN, "crash", true).message);
        assertEquals("Crash in native code: signal not named by the system", ExitReports.classify(5, 0, SCREEN, "crash", true).message);
        assertEquals("App froze on screen: no answer to touch or remote control",
                ExitReports.classify(6, 0, SCREEN, "Input dispatching timed out (a1b2c3 x/.MainActivity (server) is not responding. Waited 5001ms)", true).message);
    }

    @Test public void whatFroze() {
        assertEquals("service .core.Agent", ExitReports.frozenBy("executing service com.x.y/.core.Agent"));
        assertEquals("broadcast android.intent.action.BOOT_COMPLETED",
                ExitReports.frozenBy("Broadcast of Intent { act=android.intent.action.BOOT_COMPLETED dat=http://a.b/c?user=x flg=0x10 cmp=x/.R }"));
        assertEquals("cause not named by the system", ExitReports.frozenBy(null));
        assertFalse(ExitReports.describe("Broadcast of Intent { act=VIEW dat=http://a.b/c?user=x flg=0x1 }").contains("user"));
    }

    @Test public void stackOfTheMainThreadAndTheLockHolderOnly() {
        String s = ExitReports.frozenStack("----- pid 1 at 2026-12-24 -----\nCmd line: com.x\n\nDALVIK THREADS (3):\n"
                + "\"OkHttp secret.server.tv\" daemon prio=5 tid=12 Native\n  | group=\"main\" sCount=1\n"
                + "  native: #00 pc 000000000009ca68  /data/app/~~Ab==/com.x-1/lib/arm64/libvlc.so (read+8)\n  at com.x.Net.read(Net.java:9)\n  - locked <0x0a> (a com.x.Net)\n\n"
                + "\"main\" prio=5 tid=1 Blocked\n  | group=\"main\"\n  at com.x.Net.state(Net.java:5)\n"
                + "  - waiting to lock <0x0a> (a com.x.Net) held by thread 12\n  at com.x.Main.onCreate(Main.java:7)\n\n"
                + "\"other.server.tv\" prio=5 tid=13 Waiting\n  at com.x.Other.run(Other.java:1)\n\n");
        assertEquals("main thread 1 (Blocked)\n  at com.x.Net.state(Net.java:5)\n  - waiting to lock <0x0a> (a com.x.Net) held by thread 12\n"
                + "  at com.x.Main.onCreate(Main.java:7)\nlock held by thread 12 (Native)\n  native: read+8 (libvlc.so)\n"
                + "  at com.x.Net.read(Net.java:9)\n  - locked <0x0a> (a com.x.Net)\n", s);
        assertEquals("", ExitReports.frozenStack(""));
    }

    // ---- native crash file
    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        for (byte[] p : parts) b.write(p, 0, p.length);
        return b.toByteArray();
    }

    private static byte[] varint(long v) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        while ((v & ~0x7fL) != 0) { b.write((int) (v & 0x7f | 0x80)); v >>>= 7; }
        b.write((int) v);
        return b.toByteArray();
    }

    private static byte[] num(int field, long v) { return join(varint(field << 3), varint(v)); }
    private static byte[] msg(int field, byte[] v) { return join(varint(field << 3 | 2), varint(v.length), v); }
    private static byte[] str(int field, String v) { return msg(field, v.getBytes(Charset.forName("UTF-8"))); }

    private static byte[] tombstone() {
        byte[] frame = join(num(1, 0x1a2b), num(2, 0xffffffffffL), str(4, "vout_Request"), str(6, "/data/app/~~Q==/com.x-2/base.apk!libvlc.so"));
        byte[] crashed = join(num(1, 77), str(2, "secret.server.tv"), msg(4, frame), msg(4, join(num(1, 1), str(6, "/system/lib64/libc.so"))));
        byte[] other = join(num(1, 76), msg(4, str(4, "elsewhere")));
        return join(num(5, 76), num(6, 77), msg(10, join(num(1, 11), str(2, "SIGSEGV"), num(3, 1), str(4, "SEGV_MAPERR"))),
                str(14, "assert failed"), msg(16, join(num(1, 76), msg(2, other))), msg(16, join(num(1, 77), msg(2, crashed))), str(18, "device log"));
    }

    @Test public void nativeCrash() {
        ExitReports.Tombstone t = ExitReports.Tombstone.parse(tombstone());
        assertEquals("SIGSEGV SEGV_MAPERR", t.signal);
        assertEquals("assert failed", t.abort);
        assertEquals("at vout_Request (libvlc.so 0x1a2b)\nat ? (libc.so 0x1)\n", t.stack);
    }

    @Test public void damagedNativeCrashFile() {
        byte[] whole = tombstone();
        for (int n = 0; n < whole.length; n++) ExitReports.Tombstone.parse(Arrays.copyOf(whole, n));
        byte[] noise = new byte[500];
        new java.util.Random(4).nextBytes(noise);
        assertTrue(ExitReports.Tombstone.parse(noise).stack.length() < 100_000);
    }
}
