package cn.shiti.glass;

import java.io.*;
import java.math.BigDecimal;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

/** File signatures take precedence over the extension returned by a document provider. */
final class Tables {
  static final int MAX = 16 * 1024 * 1024;

  static String excelBreaks(String text) {
    if (text.indexOf('_') < 0) return text;
    return text.replace("_x000D_", "\r")
        .replace("_x000d_", "\r")
        .replace("_x000A_", "\n")
        .replace("_x000a_", "\n");
  }

  static final class Grid {
    final String name;
    int cols, cells, chars;
    final TreeMap<Integer, ArrayList<String>> rows = new TreeMap<>();

    Grid(String n) {
      name = n;
    }

    String at(int r, int c) {
      ArrayList<String> row = rows.get(r);
      return row == null || c < 0 || c >= row.size() ? "" : row.get(c);
    }

    void put(int r, int c, String x) {
      if (x == null || x.trim().isEmpty() || c < 0 || c >= 128) return;
      if (++cells > 350000
          || (chars += x.length()) > 8000000
          || rows.size() > 50000
          || x.length() > 65536) throw new IllegalArgumentException("表格较大，请分成几个文件导入");
      cols = Math.max(cols, c + 1);
      ArrayList<String> row = rows.get(r);
      if (row == null) {
        row = new ArrayList<>();
        rows.put(r, row);
      }
      while (row.size() <= c) row.add("");
      row.set(c, x.replace("\u007f", "").replace("\r\n", "\n").replace('\r', '\n').trim());
    }
  }

  static byte[] bytes(InputStream in, int max) throws IOException {
    try (InputStream s = in;
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      byte[] buf = new byte[16384];
      int n;
      while ((n = s.read(buf)) != -1) {
        if (out.size() + n > max) throw new IOException("文件过大，请拆分后导入");
        out.write(buf, 0, n);
      }
      return out.toByteArray();
    }
  }

  static String num(double v) {
    if (Double.isInfinite(v) || Double.isNaN(v)) return "";
    return BigDecimal.valueOf(v)
        .round(new java.math.MathContext(15))
        .stripTrailingZeros()
        .toPlainString();
  }

  static List<Grid> read(byte[] data) throws Exception {
    if (data.length < 3) throw new IOException("文件为空");
    List<Grid> list;
    try {
      if (data[0] == (byte) 0xd0 && data[1] == (byte) 0xcf) list = new Biff(data).parse();
      else if (data[0] == 'P' && data[1] == 'K') list = xlsx(data);
      else list = new ArrayList<>(Collections.singletonList(csv(data)));
    } catch (IndexOutOfBoundsException | NegativeArraySizeException e) {
      throw new IOException("表格内容不完整，请另存为 XLSX 再导入");
    }
    list.removeIf(g -> g.rows.isEmpty());
    if (list.isEmpty()) throw new IOException("没有读到题目，请选择 XLS、XLSX 或 CSV 表格");
    return list;
  }

  static Grid csv(byte[] data) throws Exception {
    String s;
    if ((data[0] == -1 && data[1] == -2) || (data[0] == -2 && data[1] == -1))
      s = new String(data, StandardCharsets.UTF_16);
    else
      try {
        s = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString();
      } catch (CharacterCodingException e) {
        s = new String(data, Charset.forName("GB18030"));
      }
    s = s.replace("\ufeff", "").replace("\r\n", "\n").replace('\r', '\n');
    if (s.indexOf('\0') >= 0) throw new IOException("请选择可读的 Excel 或 CSV 文件");
    String head = s.substring(0, Math.min(4096, s.length()));
    char sep = ',';
    int count = 0;
    for (char d : new char[] {',', '\t', ';'}) {
      int max = 0;
      for (String line : head.split("\n", 6)) {
        int hits = 0;
        for (int k = 0; k < line.length(); k++) if (line.charAt(k) == d) hits++;
        max = Math.max(hits, max);
      }
      if (max > count) {
        sep = d;
        count = max;
      }
    }
    Grid g = new Grid("题库");
    int r = 1, c = 0;
    StringBuilder cell = new StringBuilder();
    boolean quote = false;
    for (int k = 0; k <= s.length(); k++) {
      char ch = k == s.length() ? '\n' : s.charAt(k);
      if (ch == '"' && (quote || cell.length() == 0)) {
        if (quote && k + 1 < s.length() && s.charAt(k + 1) == '"') {
          cell.append('"');
          k++;
        } else quote = !quote;
      } else if (!quote && (ch == sep || ch == '\n')) {
        g.put(r, c++, cell.toString());
        cell.setLength(0);
        if (ch == '\n') {
          r++;
          c = 0;
        }
      } else cell.append(ch);
    }
    if (quote) throw new IOException("CSV 有未闭合的引号");
    return g;
  }

  static String tag(String local, String q) {
    return local.isEmpty() ? q.substring(q.indexOf(':') + 1) : local;
  }

  static void xml(byte[] b, DefaultHandler handler) throws Exception {
    if (b == null) return;
    SAXParserFactory f = SAXParserFactory.newInstance();
    f.setNamespaceAware(true);
    try {
      f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    } catch (Exception ignored) {
    }
    String scan = new String(b, StandardCharsets.ISO_8859_1).replace("\0", "");
    if (scan.contains("<!DOCTYPE") || scan.contains("<!ENTITY"))
      throw new IOException("不支持含外部定义的工作表");
    XMLReader x = f.newSAXParser().getXMLReader();
    x.setEntityResolver(
        (a, s) -> {
          throw new SAXException("不加载外部文件");
        });
    x.setContentHandler(handler);
    x.parse(new InputSource(new ByteArrayInputStream(b)));
  }

  static List<Grid> xlsx(byte[] b) throws Exception {
    Map<String, byte[]> data = new TreeMap<>();
    int left = 36 * 1024 * 1024;
    try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(b))) {
      ZipEntry e;
      byte[] buf = new byte[8192];
      int entries = 0;
      while ((e = z.getNextEntry()) != null) {
        if (++entries > 2048) throw new IOException("工作簿文件过多");
        String path = e.getName().replace('\\', '/');
        boolean use =
            path.equals("xl/sharedStrings.xml")
                || path.equals("xl/workbook.xml")
                || path.equals("xl/_rels/workbook.xml.rels")
                || path.matches("xl/worksheets/[^/]+\\.xml");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int n;
        while ((n = z.read(buf)) != -1) {
          if ((left -= n) < 0) throw new IOException("工作簿解压后过大，请移除图片或拆分后导入");
          if (use) out.write(buf, 0, n);
        }
        if (use) data.put(path, out.toByteArray());
      }
    }
    List<String> ss = new ArrayList<>();
    Map<String, String> names = new LinkedHashMap<>(), rels = new HashMap<>();
    xml(
        data.remove("xl/workbook.xml"),
        new DefaultHandler() {
          public void startElement(String u, String l, String q, Attributes a) {
            if (tag(l, q).equals("sheet"))
              for (int i = 0; i < a.getLength(); i++)
                if (a.getLocalName(i).equals("id") || a.getQName(i).endsWith(":id"))
                  names.put(a.getValue(i), a.getValue("name"));
          }
        });
    xml(
        data.remove("xl/_rels/workbook.xml.rels"),
        new DefaultHandler() {
          public void startElement(String u, String l, String q, Attributes a) {
            if (tag(l, q).equals("Relationship")) {
              String path = a.getValue("Target");
              if (path != null)
                rels.put(a.getValue("Id"), path.startsWith("/") ? path.substring(1) : "xl/" + path);
            }
          }
        });
    xml(
        data.remove("xl/sharedStrings.xml"),
        new DefaultHandler() {
          boolean txt;
          StringBuilder value = new StringBuilder();

          public void startElement(String u, String l, String q, Attributes a) {
            String t = tag(l, q);
            if (t.equals("si")) value.setLength(0);
            if (t.equals("t")) txt = true;
          }

          public void characters(char[] a, int i, int n) {
            if (txt) value.append(a, i, n);
          }

          public void endElement(String u, String l, String q) {
            String t = tag(l, q);
            if (t.equals("t")) txt = false;
            if (t.equals("si")) ss.add(value.toString());
          }
        });
    Map<String, String> targets = new LinkedHashMap<>();
    for (String k : names.keySet())
      if (data.containsKey(rels.getOrDefault(k, ""))) targets.put(rels.get(k), names.get(k));
    for (String path : data.keySet())
      if (path.startsWith("xl/worksheets/") && !targets.containsKey(path))
        targets.put(path, "工作表 " + (targets.size() + 1));
    List<Grid> tables = new ArrayList<>();
    for (String path : targets.keySet()) {
      Grid g = new Grid(targets.get(path));
      tables.add(g);
      xml(
          data.remove(path),
          new DefaultHandler() {
            int row, col;
            boolean reading;
            String type;
            StringBuilder value = new StringBuilder();

            public void startElement(String u, String l, String q, Attributes a) {
              String t = tag(l, q);
              if (t.equals("row")) {
                row = a.getValue("r") == null ? row + 1 : Integer.parseInt(a.getValue("r"));
                col = -1;
              }
              if (t.equals("c")) {
                String ref = a.getValue("r");
                type = a.getValue("t");
                value.setLength(0);
                if (ref != null) {
                  col = 0;
                  for (int i = 0;
                      i < ref.length() && ref.charAt(i) >= 'A' && ref.charAt(i) <= 'Z';
                      i++) col = col * 26 + ref.charAt(i) - 64;
                  col--;
                } else col++;
              }
              if (t.equals("v") || t.equals("t")) reading = true;
            }

            public void characters(char[] a, int i, int n) {
              if (reading) value.append(a, i, n);
            }

            public void endElement(String u, String l, String q) {
              String t = tag(l, q);
              if (t.equals("v") || t.equals("t")) reading = false;
              if (t.equals("c") && value.length() > 0) {
                String v = value.toString();
                if ("s".equals(type)) v = ss.get(Integer.parseInt(v));
                else if ("b".equals(type)) v = v.equals("1") ? "TRUE" : "FALSE";
                else if (type == null || type.equals("n"))
                  try {
                    v = num(Double.parseDouble(v));
                  } catch (Exception ignored) {
                  }
                // Decode Excel line-break escapes after resolving the shared-string index.
                g.put(row, col, excelBreaks(v));
              }
            }
          });
    }
    return tables;
  }
}
