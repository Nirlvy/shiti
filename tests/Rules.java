package cn.shiti.glass;

import static cn.shiti.glass.Question.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class Rules {
  static void require(boolean v, String msg) {
    if (!v) throw new AssertionError(msg);
  }

  static Import.Batch read(byte[] in) throws Exception {
    return new Import.Batch(new Import.Mapping(Tables.read(in).get(0)));
  }

  static Question make(int i) {
    Question q = new Question();
    q.id = i;
    q.row = i;
    q.type = 1;
    q.stem = "Q" + i;
    q.opts = new String[] {"red", "green", "blue", "black"};
    q.raw = "green";
    Import.resolve(q);
    return q;
  }

  public static void main(String[] argv) throws Exception {
    String s =
        "题干,题型,选项,答案\r\n"
            + "\"1,2\",单选,\"一\n"
            + "二\",二\n"
            + "3,多选,\"a\n"
            + "b\n"
            + "c\",AC\n"
            + "4,判断,,错\n"
            + "5,判断,,正确\n"
            + "6,单选,\"蓝\n"
            + "绿\",红\n"
            + "7,多选,\"a\n"
            + "b\n"
            + "c\",\"a\n"
            + "c\"\n"
            + "8,单选,\"1%\n"
            + "20%\",0.2\n"
            + "9,判断,,√\n"
            + "9,判断,,√\n";
    Import.Batch set = read(s.getBytes(StandardCharsets.UTF_8));
    for (String sep :
        new String[] {
          "\r",
          "\n",
          "\r\n",
          "\n   \n",
          "\u2028",
          "\u2029",
          "\u0085",
          "_x000D_",
          "_x000A_",
          "\r\n\u3000 "
        }) {
      require("图书馆（  ）".equals(Import.continuous("图书" + sep + "馆（  ）")), "uneven lines");
    }
    require(Import.continuous("（  ）  20 日").equals("（  ）  20 日"), "preserve ordinary spaces");
    Import.Batch wrapped =
        read(
            ("题干,题型,选项,答案,解析\r\n"
                    + "\"哪几种属\r\n于颜色？\",多选,\"蓝色\r\n水滴\r\n红色\",\"蓝色\r\n红色\",\"第一段\r\n第二段\"\r\n")
                .getBytes(StandardCharsets.UTF_8));
    Question merged = wrapped.items.get(0);
    require(merged.stem.equals("哪几种属于颜色？"), "line break in stem");
    require(
        merged.answer == 5 && merged.opts.length == 3 && merged.raw.equals("蓝色\n红色"),
        "retain choice and answer delimiters");
    require(merged.extra.equals("第一段\n第二段"), "retain explanation");
    Question columns =
        read("题干,选项A,选项B,答案\n颜色,\"深\n蓝色\",白色,A\n".getBytes(StandardCharsets.UTF_8)).items.get(0);
    require(
        columns.opts.length == 2 && columns.opts[0].equals("深蓝色") && columns.answer == 1,
        "reflow within option column");
    require(!Import.reflow(columns), "idempotent reflow");
    int[] masks = {2, 5, 2, 1, 0, 5, 2, 1};
    require(
        set.items.size() == masks.length && set.duplicateRows.size() == 1 && set.pending == 1,
        "quoted CSV");
    for (int i = 0; i < masks.length; i++)
      require(set.items.get(i).answer == masks[i], "answer " + i);
    set = read("题型,题干,选项A,选项B,答案\n单选,编号,1,2,A\n".getBytes("GB18030"));
    require(set.items.get(0).answer == 1, "Chinese encoding");
    set = read(Files.readAllBytes(Paths.get("app/src/main/assets/template.xlsx")));
    require(Arrays.equals(set.counts, new int[] {0, 1, 1, 1}), "template");
    set = read(Files.readAllBytes(Paths.get("app/src/main/assets/demo.csv")));
    require(set.items.size() == 12 && set.pending == 0, "demo");
    for (String[] example :
        new String[][] {
          {"AD", "5"}, {"AC", "1"}, {"C", "1"}, {"D", "4"}, {"A，C，D", "5"}, {"red\nred\nblack", "5"}
        }) {
      Question dup = make(8);
      dup.opts = new String[] {"red", "green", "ｒｅｄ ", "black"};
      dup.raw = example[0];
      Import.resolve(dup);
      require(
          dup.mergedOptions
              && dup.answer == Integer.parseInt(example[1])
              && Arrays.equals(dup.opts, new String[] {"red", "green", "black"}),
          "remap " + example[0]);
    }
    Question collapsed = make(4);
    collapsed.opts = new String[] {"green", "green"};
    Import.resolve(collapsed);
    require(collapsed.pending(), "no valid alternatives");
    Question manual = make(3);
    manual.opts = new String[] {"D", "green", "D", "black"};
    manual.raw = "D";
    Import.resolve(manual, true);
    require(manual.answer == 4, "manual letters take priority");
    Question q = make(1);
    require(q.answer == 2, "text match");
    q.record(4, 100);
    q.record(1, 101);
    q.record(2, 102);
    q.record(2, 103);
    require(q.weak() && q.errors == 2, "mistake count");
    q.record(2, 104);
    require(!q.weak() && q.streak == 3, "mastery");
    q.record(4, 105);
    require(q.weak() && q.errors == 3 && q.streak == 0, "re-entry");
    Random random = new Random(7);
    long now = 1700000000000L;
    for (int i = 0; i < 100; i++) {
      String order = q.order(true, random);
      String letter = q.letters(2, order);
      require(letter.length() == 1 && order.charAt(letter.charAt(0) - 65) == 'B', "choice order");
    }
    List<Question> pool = new ArrayList<>();
    for (int i = 0; i < 120; i++) {
      Question t = make(i);
      if (i < 30) t.record(1, now - 99999999);
      else if (i < 60) t.record(2, now);
      pool.add(t);
    }
    for (int mode : new int[] {SMART, RANDOM})
      for (int k = 0; k < 200; k++) {
        List<Question> list = pick(pool, mode, 10, 30, random, now);
        int weak = 0, fresh = 0;
        for (Question t : list) {
          if (t.weak()) weak++;
          if (t.tries == 0) fresh++;
        }
        require(new HashSet<>(list).size() == 10 && weak == 3 && fresh == 7, "7+3");
      }
    require(pick(pool, WRONG, 40, 30, random, now).size() == 30, "wrong only");
    require(pick(pool, SMART, 150, 30, random, now).size() == 120, "small bank");
    require(pick(pool, SMART, 10, 0, random, now).stream().noneMatch(Question::weak), "0% mix");
    require(pick(pool, SMART, 10, 100, random, now).stream().allMatch(Question::weak), "100% mix");
    Question often = make(1), rare = make(2);
    often.errors = 14;
    often.tries = 14;
    rare.errors = 1;
    rare.tries = 1;
    int samples = 0;
    for (int i = 0; i < 3000; i++)
      if (pick(Arrays.asList(often, rare), WRONG, 1, 100, random, now).get(0) == often) samples++;
    require(samples > 1850, "wrong weight");
    System.out.println(
        "OK: CSV, XLSX, matching, duplicates, mastery, 100 shuffles, 400 mixed practice rounds and"
            + " 3000 weighted draws");
  }
}
