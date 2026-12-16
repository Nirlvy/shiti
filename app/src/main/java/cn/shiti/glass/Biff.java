package cn.shiti.glass;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Read only the Workbook stream of an OLE2/BIFF8 file. Never executes formulas or macros. */
final class Biff {
  static int u(byte[] a, int p) {
    return (a[p] & 255) | ((a[p + 1] & 255) << 8);
  }

  static int i(byte[] a, int p) {
    return u(a, p) | (u(a, p + 2) << 16);
  }

  static double number(byte[] a, int p) {
    return Double.longBitsToDouble((i(a, p) & 0xffffffffL) | ((long) i(a, p + 4) << 32));
  }

  static double rk(int v) {
    double x = (v & 2) != 0 ? v >> 2 : Double.longBitsToDouble(((long) v & ~3L) << 32);
    return (v & 1) != 0 ? x / 100 : x;
  }

  static void check(boolean ok) throws IOException {
    if (!ok) throw new IOException("无法读取此 XLS，请用 Excel 另存为 XLSX 后重试");
  }

  private final byte[] bytes;
  int size;
  int[] fat;

  Biff(byte[] data) {
    bytes = data;
  }

  int sector(int n) throws IOException {
    check(n >= 0 && n < bytes.length / size - 1);
    return (n + 1) * size;
  }

  byte[] chain(int first, int length, int block, int[] map, byte[] pool) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    BitSet used = new BitSet();
    for (int n = first; n >= 0 && out.size() < length; n = map[n]) {
      check(n < map.length && n < pool.length / block && !used.get(n));
      used.set(n);
      int p = pool == bytes ? sector(n) : n * block;
      out.write(pool, p, Math.min(block, length - out.size()));
    }
    check(length == Integer.MAX_VALUE || out.size() == length);
    return out.toByteArray();
  }

  byte[] workbook() throws IOException {
    check(bytes.length >= 512 && i(bytes, 0) == 0xe011cfd0 && i(bytes, 4) == 0xe11ab1a1);
    size = 1 << u(bytes, 30);
    check(size == 512 || size == 4096);
    int count = i(bytes, 44), per = size / 4;
    check(count > 0 && count <= bytes.length / size);
    int[] fatSectors = new int[count];
    int found = 0;
    for (int j = 0; j < 109 && found < count; j++) fatSectors[found++] = i(bytes, 76 + j * 4);
    for (int sec = i(bytes, 68); sec >= 0 && found < count; ) {
      int p = sector(sec);
      for (int j = 0; j < per - 1 && found < count; j++) fatSectors[found++] = i(bytes, p + j * 4);
      sec = i(bytes, p + size - 4);
    }
    check(found == count);
    fat = new int[Math.min(bytes.length / size, count * per)];
    for (int j = 0; j < fat.length; j++)
      fat[j] = i(bytes, sector(fatSectors[j / per]) + 4 * (j % per));
    byte[] dir = chain(i(bytes, 48), Integer.MAX_VALUE, size, fat, bytes);
    int root = -1, rs = 0, start = -1, len = 0;
    for (int p = 0; p + 128 <= dir.length; p += 128) {
      if (dir[p + 66] == 5) {
        root = i(dir, p + 116);
        rs = i(dir, p + 120);
      }
      if (dir[p + 66] != 2) continue;
      int n = u(dir, p + 64) - 2;
      if (n < 0 || n > 62) continue;
      String name = new String(dir, p, n, StandardCharsets.UTF_16LE);
      if (name.equalsIgnoreCase("Workbook") || name.equalsIgnoreCase("Book")) {
        start = i(dir, p + 116);
        len = i(dir, p + 120);
      }
    }
    check(start >= 0 && len > 0 && len <= bytes.length);
    if (len >= i(bytes, 56)) return chain(start, len, size, fat, bytes);
    check(rs > 0 && rs <= bytes.length);
    byte[] small = chain(root, rs, size, fat, bytes),
        mf = chain(i(bytes, 60), Integer.MAX_VALUE, size, fat, bytes);
    int[] map = new int[mf.length / 4];
    for (int j = 0; j < map.length; j++) map[j] = i(mf, j * 4);
    return chain(start, len, 64, map, small);
  }

  // SST strings may switch encodings at a CONTINUE boundary.
  static class Strings {
    final byte[] b;
    int p, end;

    Strings(byte[] data, int start, int until) {
      b = data;
      p = start;
      end = until;
    }

    void more() throws IOException {
      check(p == end && p + 4 <= b.length && u(b, p) == 0x3c);
      end = p + 4 + u(b, p + 2);
      p += 4;
      check(end <= b.length && p < end);
    }

    int next() throws IOException {
      if (p == end) more();
      return b[p++] & 255;
    }

    int word() throws IOException {
      return next() | (next() << 8);
    }

    String read(boolean shortLen) throws IOException {
      int n = shortLen ? next() : word(),
          flags = next(),
          rich = (flags & 8) != 0 ? word() : 0,
          ext = (flags & 4) != 0 ? word() | (word() << 16) : 0;
      check(ext >= 0 && ext <= b.length);
      boolean wide = (flags & 1) != 0;
      StringBuilder s = new StringBuilder(n);
      for (int j = 0; j < n; j++) {
        if (p == end) {
          more();
          wide = (next() & 1) != 0;
        }
        s.append((char) (wide ? word() : next()));
      }
      for (int j = 0; j < rich * 4 + ext; j++) next();
      return s.toString();
    }
  }

  List<Tables.Grid> parse() throws IOException {
    byte[] b = workbook();
    List<Tables.Grid> sheets = new ArrayList<>();
    List<Integer> offsets = new ArrayList<>();
    ArrayList<String> texts = new ArrayList<>();
    for (int at = 0; at + 4 <= b.length; ) {
      int id = u(b, at), len = u(b, at + 2), p = at + 4;
      at = p + len;
      check(at <= b.length);
      if (id == 0xa) break;
      if (id == 0x2f) throw new IOException("请先移除 Excel 文件密码");
      if (id == 0x85 && len >= 8 && b[p + 5] == 0) {
        check(sheets.size() < 100);
        offsets.add(i(b, p));
        sheets.add(new Tables.Grid(new Strings(b, p + 6, at).read(true)));
      }
      if (id == 0xfc) {
        int count = i(b, p + 4);
        check(count >= 0 && count <= 400000);
        Strings ss = new Strings(b, p + 8, at);
        for (int k = 0; k < count; k++) texts.add(ss.read(false));
      }
    }
    for (int k = 0; k < sheets.size(); k++) {
      Tables.Grid g = sheets.get(k);
      int sr = -1, sc = 0;
      for (int at = offsets.get(k); at >= 0 && at + 4 <= b.length; ) {
        int id = u(b, at), len = u(b, at + 2), p = at + 4;
        at = p + len;
        check(at <= b.length);
        if (id == 0xa) break;
        if (id == 0x207 && sr >= 0) {
          g.put(sr, sc, new Strings(b, p, at).read(false));
          sr = -1;
          continue;
        }
        if (len < 6) continue;
        int r = u(b, p) + 1, c = u(b, p + 2);
        switch (id) {
          case 0xfd:
            g.put(r, c, texts.get(i(b, p + 6)));
            break;
          case 0x204:
            g.put(r, c, new Strings(b, p + 6, at).read(false));
            break;
          case 0x203:
            g.put(r, c, Tables.num(number(b, p + 6)));
            break;
          case 0x27e:
            g.put(r, c, Tables.num(rk(i(b, p + 6))));
            break;
          case 0xbd:
            for (int j = p + 4; j + 6 <= at - 2; j += 6) g.put(r, c++, Tables.num(rk(i(b, j + 2))));
            break;
          case 0x205:
            if (b[p + 7] == 0) g.put(r, c, b[p + 6] == 0 ? "FALSE" : "TRUE");
            break;
          case 6:
            if (u(b, p + 12) != 65535) g.put(r, c, Tables.num(number(b, p + 6)));
            else if (b[p + 6] == 0) {
              sr = r;
              sc = c;
            } else if (b[p + 6] == 1) g.put(r, c, b[p + 8] == 0 ? "FALSE" : "TRUE");
        }
      }
    }
    return sheets;
  }
}
