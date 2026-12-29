// A stand-in for the adbd of Fire OS, for tools/adb/loop.sh (an emulator's own adbd does not listen on TCP).
// Like Amazon's, it hangs up when the caller's address belongs to this device: it tries to bind to that address, and if
// that works the caller is local. Everybody else gets the ADB greeting and an answer to one shell command.
//   fakeadbd         listens on 5555
//   fakeadbd probe   calls 127.0.0.1:5555 like an app would and says whether it was cut off
package main

import (
	"encoding/binary"
	"fmt"
	"io"
	"net"
	"os"
	"sync/atomic"
	"time"
)

var count int32

func packet(cmd string, a0, a1 uint32, data []byte) []byte {
	b := make([]byte, 24, 24+len(data))
	copy(b, cmd)
	c := binary.LittleEndian.Uint32(b)
	var sum uint32
	for _, x := range data {
		sum += uint32(x)
	}
	for i, v := range []uint32{c, a0, a1, uint32(len(data)), sum, ^c} {
		binary.LittleEndian.PutUint32(b[4*i:], v)
	}
	return append(b, data...)
}

func local(ip net.IP) bool {
	l, err := net.ListenTCP("tcp", &net.TCPAddr{IP: ip})
	if err == nil {
		l.Close()
	}
	return err == nil
}

func serve(c *net.TCPConn) {
	defer c.Close()
	peer := c.RemoteAddr().(*net.TCPAddr).IP
	cut := local(peer)
	fmt.Println("caller", peer, "local:", cut)
	n := atomic.AddInt32(&count, 1)
	end := "hung up on"
	if !cut {
		fmt.Println("open", n)
		// a caller that vanishes without a goodbye keeps the real adbd busy with a dead connection
		defer func() { fmt.Println("closed", n, end) }()
	}
	h := make([]byte, 24)
	for {
		if _, err := io.ReadFull(c, h); err != nil {
			end = "cleanly"
			if err != io.EOF {
				end = "broken: " + err.Error()
			}
			return
		}
		data := make([]byte, binary.LittleEndian.Uint32(h[12:]))
		if _, err := io.ReadFull(c, data); err != nil || cut {
			return
		}
		id := binary.LittleEndian.Uint32(h[4:])
		switch string(h[:4]) {
		case "CNXN":
			c.Write(packet("CNXN", 0x01000000, 4096, []byte("device::fake")))
		case "OPEN":
			c.Write(packet("OKAY", 7, id, nil))
			c.Write(packet("WRTE", 7, id, []byte("connected\n__rc=0\n")))
			c.Write(packet("CLSE", 7, id, nil))
		}
	}
}

func main() {
	if len(os.Args) > 1 {
		c, err := net.DialTimeout("tcp", "127.0.0.1:5555", 3*time.Second)
		if err != nil {
			fmt.Println("no answer:", err)
			os.Exit(1)
		}
		c.SetDeadline(time.Now().Add(3 * time.Second))
		c.Write(packet("CNXN", 0x01000000, 4096, []byte("host::\x00")))
		n, err := c.Read(make([]byte, 24))
		if n == 0 && err == io.EOF {
			fmt.Println("cut off")
			return
		}
		fmt.Println("not cut off:", n, err)
		os.Exit(1)
	}
	l, err := net.ListenTCP("tcp4", &net.TCPAddr{Port: 5555})
	if err != nil {
		fmt.Println(err)
		os.Exit(1)
	}
	for {
		if c, err := l.AcceptTCP(); err == nil {
			go serve(c)
		}
	}
}
