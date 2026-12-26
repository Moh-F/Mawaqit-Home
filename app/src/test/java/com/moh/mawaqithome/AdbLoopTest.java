package com.moh.mawaqithome;

import static org.junit.Assert.*;

import org.junit.Test;

public class AdbLoopTest {
    private static byte[] packet(int proto, int srcEnd, int dstEnd) {
        byte[] p = new byte[60];
        p[0] = 0x45;
        p[9] = (byte) proto;
        byte[] a = {10, 77, 55, (byte) srcEnd, 10, 77, 55, (byte) dstEnd};
        System.arraycopy(a, 0, p, 12, 8);
        p[20] = 1;
        p[59] = 9;
        return p;
    }

    @Test public void answersComeFromTheNeighbour() {
        byte[] p = packet(6, 1, 2);
        assertTrue(AdbLoop.mirror(p, 60));
        assertArrayEquals(packet(6, 2, 1), p);
    }

    @Test public void everythingElseIsDropped() {
        assertFalse(AdbLoop.mirror(packet(17, 1, 2), 60));       // not TCP
        assertFalse(AdbLoop.mirror(packet(6, 1, 3), 60));        // another address
        assertFalse(AdbLoop.mirror(packet(6, 2, 1), 60));
        assertFalse(AdbLoop.mirror(packet(6, 1, 2), 30));        // cut off
        byte[] v6 = packet(6, 1, 2);
        v6[0] = 0x60;
        assertFalse(AdbLoop.mirror(v6, 60));
    }
}
