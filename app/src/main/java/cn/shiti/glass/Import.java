package cn.shiti.glass;

import static cn.shiti.glass.Question.*;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;

final class Import {
  static final String[] LABELS = {
    "题干", "题型", "分类", "答案", "合并选项", "解析", "题库名", "选项 A", "选项 B", "选项 C", "选项 D", "选项 E", "选项 F",
    "选项 G", "选项 H"
  };
  static final String[] HEADERS = {
    "试题内容|题目内容|试题题干|题目|题干|问题|内容|试题|题干内容|question|stem|title",
    "类型|试题类型|题目类型|题型|type|题型名称",
    "业务分类|知识点|分类|章节|科目|类别|试题分类|category|章|所属章节",
    "正确选项|正确答案|标准答案|答案|参考答案|正确|answer|答案选项|key",
    "选项|试题选项|所有选项|合并选项|备选答案|options|选项内容",
    "解析|答案解析|试题解析|题目解析|说明|备注|explanation",
    "试题目录|题库|题库名|题库名称|目录|bank"
  };
  static final Pattern spaces = Pattern.compile("[\\s\\p{Z}\\u200b\\uFEFF\\u007f]+");

  private static final Pattern hardBreak =
      Pattern.compile("[\\r\\n\\x0B\\f\\u0085\\u2028\\u2029]+");

  // Only run on a stem or a single, already separated choice. The original answer,
  // explanation and choice separators may contain meaningful line breaks.
  static String continuous(String text) {
    String source = Tables.excelBreaks(text);
    java.util.regex.Matcher breaks = hardBreak.matcher(source);
    if (!breaks.find()) return source;
    StringBuilder joined = new StringBuilder(source.length());
    int from = 0;
    do {
      int until = breaks.start();
      while (until > from && indent(source.charAt(until - 1))) until--;
      joined.append(source, from, until);
      from = breaks.end();
      while (from < source.length() && indent(source.charAt(from))) from++;
    } while (breaks.find());
    return joined.append(source, from, source.length()).toString();
  }

  private static boolean indent(char c) {
    return c == '\t'
        || Character.getType(c) == Character.SPACE_SEPARATOR
        || c == '\u200b'
        || c == '\ufeff';
  }

  static boolean reflow(Question q) {
    String clean = continuous(q.stem);
    boolean changed = !q.stem.equals(clean);
    q.stem = clean;
    for (int i = 0; i < q.opts.length; i++) {
      clean = continuous(q.opts[i]);
      changed |= !q.opts[i].equals(clean);
      q.opts[i] = clean;
    }
    return changed;
  }

  static String key(String s) {
    return spaces.matcher(Normalizer.normalize(s, Normalizer.Form.NFKC)).replaceAll("");
  }

  static String forgiving(String s) {
    return key(s).replace("、", "").replaceAll("[。.,，;；]+$", "");
  }

  static int header(String val) {
    String x =
        key(val)
            .toLowerCase(Locale.ROOT)
            .replaceAll("[(（].*?[)）]", "")
            .replace("*", "")
            .replace(":", "");
    for (int j = 0; j < HEADERS.length; j++)
      for (String alias : HEADERS[j].split("\\|")) if (x.equals(alias)) return j;
    if (x.matches("(选项|答案|选项内容|option)?[a-h1-8]")) {
      char k = x.charAt(x.length() - 1);
      return 7 + (k >= 'a' ? k - 'a' : k - '1');
    }
    if (x.matches("[a-h]选项")) return 7 + x.charAt(0) - 'a';
    return -1;
  }

  static class Mapping {
    final int[] cols = new int[LABELS.length];
    int first, head;
    final Tables.Grid grid;

    Mapping(Tables.Grid g) {
      grid = g;
      Arrays.fill(cols, -1);
      first = g.rows.firstKey();
      int best = 0, k = 0;
      for (int r : g.rows.keySet()) {
        if (k++ >= 25) break;
        int[] m = new int[cols.length];
        Arrays.fill(m, -1);
        int score = 0, c = 0;
        for (String val : g.rows.get(r)) {
          if (val.length() < 50) {
            int j = header(val);
            if (j >= 0 && m[j] < 0) {
              m[j] = c;
              score += j == 0 || j == 3 ? 5 : 1;
            }
          }
          c++;
        }
        if (score > best && (m[0] >= 0 || m[3] >= 0)) {
          best = score;
          head = r;
          first = r + 1;
          System.arraycopy(m, 0, cols, 0, m.length);
        }
      }
      if (head == 0 && g.cols >= 3) {
        cols[0] = 0;
        cols[3] = g.cols - 1;
        if (g.cols == 3) cols[4] = 1;
        else for (int j = 1; j < g.cols - 1 && j <= 8; j++) cols[6 + j] = j;
      }
    }

    String get(int row, int j) {
      return grid.at(row, cols[j]);
    }

    boolean ready() {
      return cols[0] >= 0 && cols[3] >= 0 && cols[0] != cols[3];
    }

    String bank() {
      if (cols[6] >= 0)
        for (int r : grid.rows.tailMap(first).keySet()) {
          String s = get(r, 6);
          if (!s.isEmpty()) return s;
        }
      return "";
    }

    Question parse(int r) {
      Question q = new Question();
      q.row = r;
      q.cat = get(r, 2);
      if (q.cat.isEmpty()) q.cat = "未分类";
      q.extra = get(r, 5);
      q.stem = get(r, 0);
      q.raw = get(r, 3);
      String kind = key(get(r, 1)).toLowerCase(Locale.ROOT);
      q.type =
          kind.contains("判断") || kind.contains("是非") || kind.equals("tf")
              ? 3
              : kind.contains("多") || kind.equals("multiple")
                  ? 2
                  : kind.contains("单") || kind.equals("single") ? 1 : 0;
      ArrayList<String> opts = new ArrayList<>();
      boolean gap = false;
      if (!get(r, 4).isEmpty()) {
        String s = get(r, 4);
        String re =
            s.contains("\n")
                ? "\\n"
                : s.contains("|")
                    ? "\\|"
                    : s.contains("\t") ? "\\t" : "(?<=\\S)\\s+(?=[B-H][.．、:：])";
        for (String o : s.split(re)) if (!o.trim().isEmpty()) opts.add(strip(o, opts.size()));
      } else
        for (int j = 7; j < cols.length; j++) {
          String s = get(r, j);
          if (!s.isEmpty()) {
            if (opts.size() != j - 7) gap = true;
            opts.add(strip(s, j - 7));
          }
        }
      q.opts = opts.toArray(new String[0]);
      if (q.stem.isEmpty() && q.raw.isEmpty() && opts.isEmpty()) return null;
      resolve(q);
      if (gap) bad(q, "选项列不连续，请核对字母顺序");
      return q;
    }
  }

  static String strip(String s, int i) {
    s = s.trim();
    if (s.length() > 2
        && Character.toUpperCase(s.charAt(0)) == 'A' + i
        && "、.．:：)）".indexOf(s.charAt(1)) >= 0) return s.substring(2).trim();
    return s;
  }

  static int tf(String s) {
    String k = key(s).toLowerCase(Locale.ROOT);
    if (k.matches("正确|对|是|√|✓|✔|true|t|1|对的")) return 1;
    if (k.matches("错误|错|否|×|✗|✘|false|f|0|x|错的")) return 2;
    return 0;
  }

  static int match(Question q, String token) {
    String val = key(token);
    for (int j = 0; j < q.opts.length; j++) if (val.equals(key(q.opts[j]))) return 1 << j;
    int result = 0;
    String relaxed = forgiving(val);
    Set<String> possibilities = new HashSet<>();
    possibilities.add(relaxed);
    if (val.matches("[-+]?\\d+(\\.\\d+)?")) {
      try {
        BigDecimal d = new BigDecimal(val).stripTrailingZeros();
        possibilities.add(d.toPlainString());
        possibilities.add(d.movePointRight(2).stripTrailingZeros().toPlainString() + "%");
        if (d.scale() <= 0 && d.intValue() > 15000 && d.intValue() < 90000) {
          LocalDate date = LocalDate.of(1899, 12, 30).plusDays(d.intValue());
          String md = date.getMonthValue() + "月" + date.getDayOfMonth() + "日";
          possibilities.add(md);
          possibilities.add(date.getYear() + "年" + md);
        }
      } catch (Exception ignored) {
      }
    }
    if (val.matches("\\d+(天|日|年|月|元|次)")) {
      String unit = val.substring(val.length() - 1);
      if (key(q.stem).contains("()" + unit)) possibilities.add(val.substring(0, val.length() - 1));
    }
    for (int i = 0; i < q.opts.length; i++)
      if (possibilities.contains(forgiving(q.opts[i]))) result |= 1 << i;
    if (Integer.bitCount(result) == 1) return result;
    return 0;
  }

  static void bad(Question q, String why) {
    q.answer = 0;
    q.issue = why;
    if (q.type == 0) q.type = 1;
  }

  static void resolve(Question q) {
    resolve(q, false);
  }

  // Keep the first displayed spelling and map every original answer letter to its new position.
  // Manual corrections always use letters; imported cells may instead contain the option text.
  static void resolve(Question q, boolean lettersOnly) {
    reflow(q);
    q.answer = 0;
    q.mergedOptions = false;
    q.issue = "";
    q.note = "";
    if (q.stem.trim().isEmpty()) {
      bad(q, "缺少题干");
      return;
    }
    if (q.raw.trim().isEmpty()) {
      bad(q, "缺少答案");
      return;
    }
    int bool = tf(q.raw);
    if (q.opts.length == 0 && (q.type == 3 || q.type == 0 && bool != 0)) {
      q.type = 3;
      q.opts = new String[] {"正确", "错误"};
    }
    Map<String, Integer> positions = new LinkedHashMap<>();
    int[] remap = new int[q.opts.length];
    ArrayList<String> unique = new ArrayList<>();
    for (int i = 0; i < q.opts.length; i++) {
      String normalized = key(q.opts[i]);
      if (normalized.isEmpty()) {
        bad(q, "选项中有空白");
        return;
      }
      Integer slot = positions.get(normalized);
      if (slot == null) {
        slot = unique.size();
        positions.put(normalized, slot);
        unique.add(q.opts[i]);
      }
      remap[i] = slot;
    }
    boolean merged = unique.size() != q.opts.length;
    q.mergedOptions = merged;
    if (merged) q.opts = unique.toArray(new String[0]);
    if (q.opts.length < 2 || q.opts.length > 12) {
      if (merged && q.opts.length < 2) {
        bad(q, "合并后只有一个选项，请补充不同的选项");
        return;
      }
      bad(q, "需要 2 至 12 个选项");
      return;
    }
    boolean tfPair = q.opts.length == 2 && tf(q.opts[0]) * tf(q.opts[1]) == 2;
    if (tfPair && (q.type == 3 || q.type == 0) && bool != 0) {
      q.type = 3;
      q.answer = bool == tf(q.opts[0]) ? 1 : 2;
      return;
    }
    int mask = 0;
    String raw = key(q.raw);
    if (!lettersOnly && !q.raw.contains("\n")) mask = match(q, q.raw);
    String code = raw.toUpperCase(Locale.ROOT).replaceAll("[,，、;；\\s|/+]+", "");
    if (mask == 0 && code.matches("[A-L]+")) {
      for (char c : code.toCharArray()) {
        if (c - 'A' >= remap.length) {
          mask = 0;
          break;
        }
        mask |= 1 << remap[c - 'A'];
      }
    }
    if (lettersOnly && mask == 0) {
      bad(q, "请填写范围内的选项字母");
      return;
    }
    if (mask == 0) {
      StringBuilder joined = new StringBuilder();
      for (String opt : q.opts) joined.append(key(opt));
      if (q.raw.contains("\n") && joined.toString().equals(raw)) mask = (1 << q.opts.length) - 1;
      else {
        String re = q.raw.contains("\n") ? "\\n" : q.raw.contains("|") ? "\\|" : "[;；、]";
        for (String part : q.raw.split(re)) {
          if (key(part).isEmpty()) continue;
          int one = match(q, part);
          if (one == 0) {
            bad(q, "答案与选项无法一一对应");
            return;
          }
          mask |= one;
        }
      }
    }
    if (mask == 0) {
      bad(q, "找不到对应选项");
      return;
    }
    int actual = Integer.bitCount(mask) > 1 ? 2 : tfPair && (q.type == 3 || q.type == 0) ? 3 : 1;
    if (q.type != 0 && actual != q.type) q.note = TYPES[q.type] + "按原表答案识别为" + TYPES[actual];
    q.type = actual;
    q.answer = mask;
  }

  static final class Batch {
    final List<Question> items = new ArrayList<>();
    final List<Integer> duplicateRows = new ArrayList<>();
    int pending, changed, merged;
    final int[] counts = new int[4];

    Batch(Mapping m) {
      if (!m.ready()) return;
      Map<String, Question> keys = new HashMap<>();
      for (int r : m.grid.rows.tailMap(m.first).keySet()) {
        Question q = m.parse(r);
        if (q == null) continue;
        if (q.mergedOptions) merged++;
        String k = q.key();
        Question before = keys.get(k);
        if (before != null) {
          if (before.answer == q.answer && (q.answer != 0 || before.raw.equals(q.raw))) {
            duplicateRows.add(r);
            continue;
          }
          bad(before, "同一题有不同答案，另见第 " + r + " 行");
          bad(q, "同一题有不同答案，另见第 " + before.row + " 行");
        }
        keys.put(k, q);
        items.add(q);
      }
      for (Question q : items)
        if (q.pending()) pending++;
        else {
          counts[q.type]++;
          if (!q.note.isEmpty()) changed++;
        }
    }
  }
}
