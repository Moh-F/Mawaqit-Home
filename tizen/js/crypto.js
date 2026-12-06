/*
 * Mawaqit Home TV - AES-256-GCM for the phone pairing message (taken from FA IPTV's tizen/js/crypto.js):
 * message = 0x01 | 12-byte IV | ciphertext | 16-byte tag, the key comes from the QR code.
 * Pure ES5 on byte arrays: the Tizen 3.0 web engine has no usable WebCrypto for a packaged app.
 * Copyright (c) 2026 Moh-F. All rights reserved.
 */
(function (g) {
  'use strict';
  

  // ---------------------------------------------------------------- SHA-256 on bytes
  var K = [0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
    0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
    0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
    0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
    0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
    0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
    0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
    0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2];
  var IV0 = [0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a, 0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19];
  var W = new Array(64);

  /** One compression of a 16-word block into state H (in place). */
  function compress(H, w16) {
    var i;
    for (i = 0; i < 16; i++) W[i] = w16[i] | 0;
    for (i = 16; i < 64; i++) {
      var x = W[i - 15], y = W[i - 2];
      W[i] = (W[i - 16] + (((x >>> 7) | (x << 25)) ^ ((x >>> 18) | (x << 14)) ^ (x >>> 3)) + W[i - 7] + (((y >>> 17) | (y << 15)) ^ ((y >>> 19) | (y << 13)) ^ (y >>> 10))) | 0;
    }
    var a = H[0], b = H[1], c = H[2], d = H[3], e = H[4], f = H[5], gg = H[6], h = H[7];
    for (i = 0; i < 64; i++) {
      var t1 = (h + (((e >>> 6) | (e << 26)) ^ ((e >>> 11) | (e << 21)) ^ ((e >>> 25) | (e << 7))) + ((e & f) ^ (~e & gg)) + K[i] + W[i]) | 0;
      var t2 = ((((a >>> 2) | (a << 30)) ^ ((a >>> 13) | (a << 19)) ^ ((a >>> 22) | (a << 10))) + ((a & b) ^ (a & c) ^ (b & c))) | 0;
      h = gg; gg = f; f = e; e = (d + t1) | 0; d = c; c = b; b = a; a = (t1 + t2) | 0;
    }
    H[0] = (H[0] + a) | 0; H[1] = (H[1] + b) | 0; H[2] = (H[2] + c) | 0; H[3] = (H[3] + d) | 0;
    H[4] = (H[4] + e) | 0; H[5] = (H[5] + f) | 0; H[6] = (H[6] + gg) | 0; H[7] = (H[7] + h) | 0;
  }

  /** SHA-256 of bytes, continuing from state H0 after prefixLen bytes (for HMAC). Returns 8 words. */
  function sha256Words(bytes, H0, prefixLen) {
    var H = (H0 || IV0).slice();
    var n = bytes.length, total = n + (prefixLen || 0);
    var padded = Math.ceil((n + 9) / 64) * 64;
    var w = new Array(16), i, j;
    for (var off = 0; off < padded; off += 64) {
      for (i = 0; i < 16; i++) {
        var v = 0;
        for (j = 0; j < 4; j++) {
          var p = off + i * 4 + j;
          var by = p < n ? bytes[p] : p === n ? 0x80 : 0;
          v = (v << 8) | by;
        }
        w[i] = v;
      }
      if (off + 64 === padded) { w[14] = Math.floor(total / 0x20000000); w[15] = (total * 8) | 0; }
      compress(H, w);
    }
    return H;
  }
  function wordsToBytes(H) {
    var out = [];
    for (var i = 0; i < H.length; i++) out.push((H[i] >>> 24) & 255, (H[i] >>> 16) & 255, (H[i] >>> 8) & 255, H[i] & 255);
    return out;
  }
  function sha256(bytes) { return wordsToBytes(sha256Words(bytes)); }

  function utf8(s) {
    var out = [];
    for (var i = 0; i < s.length; i++) {
      var c = s.charCodeAt(i);
      if (c >= 0xd800 && c <= 0xdbff && i + 1 < s.length) { c = 0x10000 + ((c - 0xd800) << 10) + (s.charCodeAt(++i) - 0xdc00); }
      if (c < 0x80) out.push(c);
      else if (c < 0x800) out.push(0xc0 | (c >> 6), 0x80 | (c & 63));
      else if (c < 0x10000) out.push(0xe0 | (c >> 12), 0x80 | ((c >> 6) & 63), 0x80 | (c & 63));
      else out.push(0xf0 | (c >> 18), 0x80 | ((c >> 12) & 63), 0x80 | ((c >> 6) & 63), 0x80 | (c & 63));
    }
    return out;
  }

  /** HMAC-SHA256 key states (inner and outer after one block), so every round costs only 2 compressions. */
  function hmacState(key) {
    if (key.length > 64) key = sha256(key);
    var ip = [], op = [], i;
    for (i = 0; i < 64; i++) { var k = key[i] || 0; ip.push(k ^ 0x36); op.push(k ^ 0x5c); }
    var si = IV0.slice(), so = IV0.slice(), w = new Array(16);
    for (i = 0; i < 16; i++) w[i] = (ip[i * 4] << 24) | (ip[i * 4 + 1] << 16) | (ip[i * 4 + 2] << 8) | ip[i * 4 + 3];
    compress(si, w);
    for (i = 0; i < 16; i++) w[i] = (op[i * 4] << 24) | (op[i * 4 + 1] << 16) | (op[i * 4 + 2] << 8) | op[i * 4 + 3];
    compress(so, w);
    return { i: si, o: so };
  }
  function hmac(st, bytes) { return sha256Words(wordsToBytes(sha256Words(bytes, st.i, 64)), st.o, 64); }

  /** Fast HMAC of a 32-byte message given as 8 words (the PBKDF2 inner loop). */
  var M = new Array(16);
  function hmac32(st, u) {
    var H = st.i.slice(), i;
    for (i = 0; i < 8; i++) M[i] = u[i];
    M[8] = 0x80000000; for (i = 9; i < 15; i++) M[i] = 0; M[15] = (64 + 32) * 8;
    compress(H, M);
    var O = st.o.slice();
    for (i = 0; i < 8; i++) M[i] = H[i];
    compress(O, M);
    return O;
  }

  function pbkdf2(pass, salt, iterations, len) {
    var st = hmacState(pass);
    var out = [];
    for (var block = 1; out.length < len; block++) {
      var u = hmac(st, salt.concat([(block >>> 24) & 255, (block >>> 16) & 255, (block >>> 8) & 255, block & 255]));
      var tt = u.slice();
      for (var r = 1; r < iterations; r++) {
        u = hmac32(st, u);
        for (var j = 0; j < 8; j++) tt[j] ^= u[j];
      }
      out = out.concat(wordsToBytes(tt));
    }
    return out.slice(0, len);
  }

  // ---------------------------------------------------------------- AES-256 (encryption direction only; GCM needs no decryption)
  var SBOX = [], MUL2 = [];
  (function () {
    var p = 1, q = 1, i;
    var sb = new Array(256);
    do {
      p = p ^ ((p << 1) & 0xff) ^ (p & 0x80 ? 0x1b : 0);
      q ^= q << 1; q ^= q << 2; q ^= q << 4; q &= 0xff; if (q & 0x80) q ^= 0x09;
      var x = q ^ ((q << 1) | (q >> 7)) ^ ((q << 2) | (q >> 6)) ^ ((q << 3) | (q >> 5)) ^ ((q << 4) | (q >> 4));
      sb[p] = (x ^ 0x63) & 0xff;
    } while (p !== 1);
    sb[0] = 0x63;
    for (i = 0; i < 256; i++) { SBOX[i] = sb[i]; MUL2[i] = ((i << 1) ^ (i & 0x80 ? 0x1b : 0)) & 0xff; }
  })();

  function expandKey(key) {
    var w = key.slice(), rcon = 1;
    for (var i = 32; i < 240; i += 4) {
      var t0 = w[i - 4], t1 = w[i - 3], t2 = w[i - 2], t3 = w[i - 1];
      if (i % 32 === 0) {
        var tmp = t0; t0 = SBOX[t1] ^ rcon; t1 = SBOX[t2]; t2 = SBOX[t3]; t3 = SBOX[tmp];
        rcon = MUL2[rcon];
      } else if (i % 32 === 16) { t0 = SBOX[t0]; t1 = SBOX[t1]; t2 = SBOX[t2]; t3 = SBOX[t3]; }
      w[i] = w[i - 32] ^ t0; w[i + 1] = w[i - 31] ^ t1; w[i + 2] = w[i - 30] ^ t2; w[i + 3] = w[i - 29] ^ t3;
    }
    return w;
  }

  function encryptBlock(rk, inp) {
    var s = new Array(16), i, r, c;
    for (i = 0; i < 16; i++) s[i] = inp[i] ^ rk[i];
    for (r = 1; r <= 14; r++) {
      var t = new Array(16);
      // SubBytes + ShiftRows
      for (c = 0; c < 4; c++) for (i = 0; i < 4; i++) t[c * 4 + i] = SBOX[s[((c + i) % 4) * 4 + i]];
      if (r < 14) {
        for (c = 0; c < 4; c++) {
          var a0 = t[c * 4], a1 = t[c * 4 + 1], a2 = t[c * 4 + 2], a3 = t[c * 4 + 3], all = a0 ^ a1 ^ a2 ^ a3;
          t[c * 4] ^= all ^ MUL2[a0 ^ a1]; t[c * 4 + 1] ^= all ^ MUL2[a1 ^ a2];
          t[c * 4 + 2] ^= all ^ MUL2[a2 ^ a3]; t[c * 4 + 3] ^= all ^ MUL2[a3 ^ a0];
        }
      }
      for (i = 0; i < 16; i++) s[i] = t[i] ^ rk[r * 16 + i];
    }
    return s;
  }

  // ---------------------------------------------------------------- GCM
  /** GF(2^128) multiply of x by h (16-byte arrays), big-endian bit order as in the spec. */
  function gmul(x, hh) {
    var z = [0, 0, 0, 0], v = [], i;
    for (i = 0; i < 4; i++) v[i] = ((hh[i * 4] << 24) | (hh[i * 4 + 1] << 16) | (hh[i * 4 + 2] << 8) | hh[i * 4 + 3]) >>> 0;
    for (i = 0; i < 128; i++) {
      if ((x[i >> 3] >> (7 - (i & 7))) & 1) { z[0] ^= v[0]; z[1] ^= v[1]; z[2] ^= v[2]; z[3] ^= v[3]; }
      var lsb = v[3] & 1;
      v[3] = ((v[3] >>> 1) | ((v[2] & 1) << 31)) >>> 0;
      v[2] = ((v[2] >>> 1) | ((v[1] & 1) << 31)) >>> 0;
      v[1] = ((v[1] >>> 1) | ((v[0] & 1) << 31)) >>> 0;
      v[0] = v[0] >>> 1;
      if (lsb) v[0] = (v[0] ^ 0xe1000000) >>> 0;
    }
    var out = [];
    for (i = 0; i < 4; i++) out.push((z[i] >>> 24) & 255, (z[i] >>> 16) & 255, (z[i] >>> 8) & 255, z[i] & 255);
    return out;
  }

  function ghash(hh, data) {
    var y = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0];
    var n = data.length, blocks = Math.ceil(n / 16), i, j;
    for (i = 0; i < blocks; i++) {
      for (j = 0; j < 16; j++) y[j] ^= (i * 16 + j < n ? data[i * 16 + j] : 0);
      y = gmul(y, hh);
    }
    var bits = n * 8, len = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0];
    len[11] = Math.floor(bits / 0x100000000) & 255;
    len[12] = (bits >>> 24) & 255; len[13] = (bits >>> 16) & 255; len[14] = (bits >>> 8) & 255; len[15] = bits & 255;
    for (j = 0; j < 16; j++) y[j] ^= len[j];
    return gmul(y, hh);
  }

  function ctr(rk, iv, data) {
    var out = new Array(data.length), counter = iv.concat([0, 0, 0, 2]);
    for (var off = 0; off < data.length; off += 16) {
      var ks = encryptBlock(rk, counter);
      for (var j = 0; j < 16 && off + j < data.length; j++) out[off + j] = data[off + j] ^ ks[j];
      for (var k = 15; k >= 12; k--) { counter[k] = (counter[k] + 1) & 255; if (counter[k]) break; }
    }
    return out;
  }

  function tagOf(rk, iv, cipher) {
    var hh = encryptBlock(rk, [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]);
    var s = ghash(hh, cipher);
    var e = encryptBlock(rk, iv.concat([0, 0, 0, 1]));
    for (var i = 0; i < 16; i++) s[i] ^= e[i];
    return s;
  }

  function randomBytes(n) {
    var out = [];
    try {
      var a = new Uint8Array(n);
      (g.crypto || g.msCrypto).getRandomValues(a);
      for (var i = 0; i < n; i++) out.push(a[i]);
      return out;
    } catch (e) {
      for (var j = 0; j < n; j++) out.push(Math.floor(Math.random() * 256));
      return out;
    }
  }

  var C = {};
  var cache = null;
  C.sha256 = sha256;
  C.random = randomBytes;
  C.utf8 = utf8;
  C.pbkdf2 = function (pass, salt, it, len) { return pbkdf2(utf8(pass), utf8(salt), it, len); };
  /** Key from the sync pass phrase (cached: 60 000 rounds take a few seconds on a 2017 TV). */
  C.key = function (pass) {
    if (cache && cache.p === pass) return cache.k;
    var k = pbkdf2(utf8(pass), utf8('fa-iptv-sync-v1'), 60000, 32);
    cache = { p: pass, k: k };
    return k;
  };
  /** Short id so devices with another pass phrase are told apart before decrypting. */
  C.keyId = function (pass) { return sha256(C.key(pass)).slice(0, 8).map(function (b) { return ('0' + b.toString(16)).slice(-2); }).join(''); };

  C.encryptBytes = function (plain, key, iv) {
    var rk = expandKey(key);
    iv = iv || randomBytes(12);
    var c = ctr(rk, iv, plain);
    return [1].concat(iv, c, tagOf(rk, iv, c));
  };
  C.decryptBytes = function (data, key) {
    if (data.length < 29 || data[0] !== 1) throw new Error('unknown format');
    var iv = data.slice(1, 13), c = data.slice(13, data.length - 16), tag = data.slice(data.length - 16);
    var rk = expandKey(key);
    var want = tagOf(rk, iv, c), diff = 0;
    for (var i = 0; i < 16; i++) diff |= want[i] ^ tag[i];
    if (diff) throw new Error('wrong pass phrase or damaged data');
    return ctr(rk, iv, c);
  };

  C.toBase64 = function (bytes) {
    var s = '', CH = 8192;
    for (var i = 0; i < bytes.length; i += CH) s += String.fromCharCode.apply(null, bytes.slice(i, i + CH));
    return g.btoa ? g.btoa(s) : Buffer.from(s, 'binary').toString('base64');
  };
  C.fromBase64 = function (b64) {
    var s = g.atob ? g.atob(String(b64).replace(/\s/g, '')) : Buffer.from(String(b64), 'base64').toString('binary');
    var out = new Array(s.length);
    for (var i = 0; i < s.length; i++) out[i] = s.charCodeAt(i) & 255;
    return out;
  };
  C.fromUtf8 = function (bytes) {
    var s = '';
    for (var i = 0; i < bytes.length; i += 8192) s += String.fromCharCode.apply(null, bytes.slice(i, i + 8192));
    return decodeURIComponent(escape(s));
  };

  g.MHCrypto = C;
})(typeof window !== 'undefined' ? window : global);
