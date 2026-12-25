package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

public class AdbRelayTest {
    private static final String CODE = "12345678";
    private ServerSocket adbd;                       // stands in for the Fire Stick's adbd: sends every byte back + 1
    private AdbRelay relay;
    private int port;

    @Before public void start() throws Exception {
        adbd = new ServerSocket();
        adbd.bind(new InetSocketAddress("127.0.0.1", 0));
        Thread t = new Thread(() -> {
            while (!adbd.isClosed()) {
                try {
                    final Socket s = adbd.accept();
                    Thread e = new Thread(() -> {
                        try {
                            int b;
                            while ((b = s.getInputStream().read()) >= 0) s.getOutputStream().write(b + 1);
                            s.close();
                        } catch (IOException ignored) {
                        }
                    });
                    e.setDaemon(true);
                    e.start();
                } catch (IOException ignored) {
                }
            }
        });
        t.setDaemon(true);
        t.start();
        relay = new AdbRelay(CODE, adbd.getLocalPort(), true, s -> { });
        port = relay.start(0);
    }

    @After public void stop() throws Exception {
        relay.stop();
        adbd.close();
    }

    private static String refusal(int port, String code) throws Exception {
        try {
            AdbRelay.open("127.0.0.1", port, code).close();
            return "accepted";
        } catch (AdbRelay.Refused e) {
            return e.reason;
        }
    }

    @Test(timeout = 20_000) public void passesBytesBothWays() throws Exception {
        for (int round = 0; round < 6; round++) {                    // more than MAX_CONN: closed ones must be freed
            Socket s = AdbRelay.open("127.0.0.1", port, CODE);
            for (int i = 0; i < 200; i++) {
                s.getOutputStream().write(i);
                assertEquals(i + 1, s.getInputStream().read());
            }
            s.close();
            Thread.sleep(150);
        }
    }

    @Test(timeout = 20_000) public void wrongCodeIsRefusedAndGuessingIsStopped() throws Exception {
        for (int i = 0; i < 5; i++) assertEquals("code", refusal(port, "87654321"));
        assertEquals("wait", refusal(port, "87654321"));
        assertEquals("wait", refusal(port, CODE));
    }

    @Test(timeout = 20_000) public void saysWhenAdbIsOff() throws Exception {
        adbd.close();
        assertEquals("adb", refusal(port, CODE));
    }

    @Test(timeout = 20_000) public void callersFromThisDeviceItselfAreDropped() throws Exception {
        AdbRelay real = new AdbRelay(CODE, adbd.getLocalPort(), false, s -> { });
        int p = real.start(0);
        try {
            AdbRelay.open("127.0.0.1", p, CODE);
            fail("accepted a local caller");
        } catch (AdbRelay.Refused e) {
            fail("should hang up without a word");
        } catch (IOException expected) {
            // dropped
        } finally {
            real.stop();
        }
    }

    @Test public void onlyOtherDevicesAtHome() throws Exception {
        InetAddress me = InetAddress.getByName("192.168.1.5");
        assertTrue(AdbRelay.allowed(InetAddress.getByName("192.168.1.9"), me));
        assertFalse(AdbRelay.allowed(me, me));
        assertFalse(AdbRelay.allowed(InetAddress.getByName("127.0.0.1"), me));
        assertFalse(AdbRelay.allowed(InetAddress.getByName("8.8.8.8"), me));
    }

    @Test public void codes() {
        assertTrue(AdbRelay.newCode().matches("\\d{8}"));
        assertEquals("12345678", AdbRelay.cleanCode(" 1234 5678 "));
        assertEquals("12345678", AdbRelay.cleanCode("١٢٣٤٥٦٧٨"));
        assertEquals("", AdbRelay.cleanCode("1234567"));
        assertEquals("", AdbRelay.cleanCode(null));
    }
}
