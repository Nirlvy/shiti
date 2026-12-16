package cn.shiti.glass;

import java.util.*;

final class Question {
  static final String[] TYPES = {"全部题型", "单选", "多选", "判断"};
  static final String[] MODES = {"智能练习", "随机刷题", "顺序练习", "错题重练", "模拟考试", "背题模式", "收藏练习", "单题重练"};
  static final int SMART = 0,
      RANDOM = 1,
      ORDER = 2,
      WRONG = 3,
      EXAM = 4,
      STUDY = 5,
      FAV = 6,
      ONE = 7;
  long id, bank, last;
  int row, type, answer, tries, errors, streak;
  boolean star, mergedOptions;
  String stem = "", cat = "", extra = "", raw = "", issue = "", note = "";
  String[] opts = new String[0];

  boolean pending() {
    return answer == 0;
  }

  boolean weak() {
    return errors > 0 && streak < 3;
  }

  void record(int mask, long time) {
    tries++;
    if (mask == answer) streak++;
    else {
      errors++;
      streak = 0;
    }
    last = time;
  }

  String key() {
    StringBuilder b = new StringBuilder(Import.key(stem));
    for (String s : opts) b.append('\u001e').append(Import.key(s));
    return b.toString();
  }

  String letters(int mask, String order) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < order.length(); i++)
      if ((mask & (1 << (order.charAt(i) - 'A'))) != 0) b.append((char) ('A' + i));
    return b.length() == 0 ? "未作答" : b.toString();
  }

  String order(boolean shuffle, Random random) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < opts.length; i++) b.append((char) ('A' + i));
    if (shuffle && type != 3)
      for (int i = b.length() - 1; i > 0; i--) {
        int j = random.nextInt(i + 1);
        char x = b.charAt(i);
        b.setCharAt(i, b.charAt(j));
        b.setCharAt(j, x);
      }
    return b.toString();
  }

  String chosen(int mask) {
    ArrayList<String> v = new ArrayList<>();
    for (int i = 0; i < opts.length; i++) if ((mask & (1 << i)) != 0) v.add(opts[i]);
    return String.join("、", v);
  }

  static int pct(long n, long d) {
    return d == 0 ? 0 : (int) Math.round(n * 100.0 / d);
  }

  // Weighted sampling without replacement. The sub-pools stay disjoint across a round.
  static List<Question> pick(
      List<Question> src, int mode, int size, int ratio, Random rnd, long now) {
    List<Question> all = new ArrayList<>(),
        fresh = new ArrayList<>(),
        old = new ArrayList<>(),
        weak = new ArrayList<>();
    for (Question q : src) {
      if (q.pending() || mode == WRONG && !q.weak() || mode == FAV && !q.star) continue;
      all.add(q);
      if (q.weak()) weak.add(q);
      else if (q.tries == 0) fresh.add(q);
      else old.add(q);
    }
    size = Math.min(size, all.size());
    if (mode == ORDER || mode == STUDY || mode == ONE) {
      if (mode == ORDER) {
        int p = 0;
        while (p < all.size() && all.get(p).tries > 0) p++;
        if (p < all.size()) Collections.rotate(all, -p);
      }
      return new ArrayList<>(all.subList(0, size));
    }
    if (mode == EXAM || mode == FAV) {
      Collections.shuffle(all, rnd);
      return new ArrayList<>(all.subList(0, size));
    }
    Map<Question, Double> scores = new HashMap<>();
    for (Question q : weak) {
      double cooldown = Math.min(1, Math.max(0, now - q.last) / 3600000.0);
      double weight = (1 + Math.log1p(q.errors)) * (0.15 + 0.85 * cooldown) / (1 + 0.45 * q.streak);
      scores.put(q, -Math.log(1 - rnd.nextDouble()) / weight);
    }
    weak.sort(Comparator.comparingDouble(scores::get));
    if (mode == WRONG) return new ArrayList<>(weak.subList(0, size));
    Collections.shuffle(fresh, rnd);
    Collections.shuffle(old, rnd);
    if (mode == SMART) old.sort(Comparator.comparingLong(a -> a.last));
    int want =
        Math.min(
            weak.size(),
            Math.max(size - fresh.size() - old.size(), Math.round(size * ratio / 100f)));
    List<Question> normal = new ArrayList<>(fresh);
    normal.addAll(old);
    ArrayList<Question> out = new ArrayList<>(normal.subList(0, size - want));
    for (int j = 0; j < want; j++) out.add(rnd.nextInt(out.size() + 1), weak.get(j));
    if (out.size() > 1 && out.get(0).weak() && now - out.get(0).last < 90000) {
      for (int i = Math.min(out.size() - 1, 3); i < out.size(); i++) {
        if (!out.get(i).weak() || now - out.get(i).last >= 90000) {
          Collections.swap(out, 0, i);
          break;
        }
      }
    }
    return out;
  }
}
