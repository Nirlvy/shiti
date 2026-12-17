package cn.shiti.glass;

import static cn.shiti.glass.Question.*;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

abstract class Dashboard extends Glass {
  Store store;
  Store.Stat stat;
  long current;
  Round session;
  int timerToken, activityToken;
  final ExecutorService io = Executors.newSingleThreadExecutor();

  abstract void loadFile();

  abstract void export(int which);

  abstract void loadDemo();

  abstract void config(int mode, String cat, int type);

  abstract void start(
      int mode, int size, int ratio, int minutes, String cat, int type, long single);

  abstract void resumeRound();

  abstract void showAnswer(LinearLayout parent, Question q, int pick, String order, boolean study);

  static final int TEMPLATE = 21, BACKUP = 22, LOGS = 23, RESTORE = 24, IMPORT = 25;

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    setup();
    store = new Store(this);
    current = prefs.getLong("active", 0);
    if (b != null) current = b.getLong("bank", current);
    if (store.stat(current) == null) {
      List<Long> ids = store.ids();
      current = ids.isEmpty() ? 0 : ids.get(0);
    }
    if (b != null && b.getBoolean("reading") && current != 0) openReader();
    else if (b != null && b.getBoolean("playing") && store.round(current) != null) resumeRound();
    else tab(b == null ? 0 : Math.max(0, b.getInt("section", 0)));
  }

  boolean playing;
  ReaderFeed reader;

  void openReader() {
    stat = store.stat(current);
    if (stat == null || stat.total == 0) {
      tab(0);
      toast("请先导入可用题目");
      return;
    }
    fixedPage(() -> tab(0), false);
    reader = new ReaderFeed(this);
  }

  @Override
  protected void onPause() {
    if (reader != null) reader.remember();
    super.onPause();
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putLong("bank", current);
    b.putInt("section", section);
    b.putBoolean("playing", playing);
    b.putBoolean("reading", reader != null);
    if (reader != null) reader.remember();
  }

  protected void onDestroy() {
    timerToken++;
    activityToken++;
    io.shutdown();
    ioClose();
    super.onDestroy();
  }

  void ioClose() {
    if (io.isTerminated()) store.close();
    else
      new Thread(
              () -> {
                try {
                  if (io.awaitTermination(30, TimeUnit.SECONDS)) store.close();
                } catch (Exception ignored) {
                }
              })
          .start();
  }

  void themeChanged() {
    if (reader != null) openReader();
    else if (playing) resumeRound();
    else tab(Math.max(0, section));
  }

  void page(int tab, Runnable up, boolean animate) {
    if (reader != null) {
      reader.remember();
      reader = null;
    }
    super.page(tab, up, animate);
    timerToken++;
    playing = false;
    activityToken++;
  }

  void tab(int n) {
    stat = store.stat(current);
    session = store.round(current);
    if (n == 0) home();
    else if (n == 1) banks();
    else if (n == 2) browse(1, "", 0, "", 0, true);
    else mine();
  }

  void activate(long id) {
    current = id;
    prefs.edit().putLong("active", id).apply();
    stat = store.stat(id);
    session = store.round(id);
  }

  int amount() {
    return prefs.getInt("amount", 10);
  }

  int mix() {
    return prefs.getInt("mix", 30);
  }

  void metric(LinearLayout row, String value, String caption) {
    LinearLayout v = flex(row, col(), W);
    v.setGravity(Gravity.CENTER);
    TextView num = center(one(txt(value, 19, ink, true)));
    num.setAutoSizeTextTypeUniformWithConfiguration(
        10, 19, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
    fill(v, num, 0).setMinHeight(d(25));
    fill(v, center(txt(caption, 12, sub, false)), 3);
  }

  void split(LinearLayout p) {
    View v = add(p, new View(this), 1, 27, 0);
    v.setBackgroundColor(Optics.alpha(sub, 38));
  }

  void picker() {
    List<Long> ids = store.ids();
    String[] names = new String[ids.size() + 1];
    for (int i = 0; i < ids.size(); i++) names[i] = store.stat(ids.get(i)).name;
    names[names.length - 1] = "＋  导入新题库";
    choose(
        "切换题库",
        names,
        ids.indexOf(current),
        i -> {
          if (i == ids.size()) loadFile();
          else {
            activate(ids.get(i));
            tab(0);
          }
        });
  }

  void home() {
    page(0, null, true);
    LinearLayout header = fill(body, row(), 1);
    add(header, glyph("logo", blue), 35, 35, 0);
    gap(header, 9);
    TextView brand = flex(header, one(txt("拾题", 28, ink, true)), W);
    brand.setAutoSizeTextTypeUniformWithConfiguration(
        17, 28, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
    if (stat != null && stat.total > 0) {
      LinearLayout read = add(header, glass(row(), 23, false), W, 43, 0);
      pad(read, 12, 0);
      add(read, glyph("eye", blue), 19, 19, 0);
      gap(read, 5);
      add(read, txt("纯看题", 14, blue, true), W, W, 0);
      tap(read, this::openReader);
      gap(header, 9);
    }
    if (stat != null) {
      add(header, icon("star", "我的收藏", () -> browse(3, "", 0, "", 0, true)), 43, 43, 0);
      gap(header, 10);
    }
    add(header, icon("plus", "导入题库", this::loadFile), 43, 43, 0);
    if (stat == null) {
      welcome();
      return;
    }
    LinearLayout h = hero(body, 15);
    pad(h, 18, 15);
    LinearLayout pick = fill(h, row(), 0);
    add(pick, glyph("book", blue), 19, 19, 0);
    gap(pick, 7);
    flex(pick, one(txt(stat.name, 16, ink, true)), W);
    add(pick, glyph("down", sub), 18, 18, 0);
    pad(pick, 2, 3);
    tap(pick, this::picker);
    LinearLayout overview = fill(h, row(), 3);
    LinearLayout left = flex(overview, col(), W);
    left.setPadding(d(5), 0, 0, 0);
    fill(left, txt("今日作答", 14, sub, false), 0);
    LinearLayout last = fill(left, row(), 2);
    last.setGravity(Gravity.BOTTOM);
    TextView big = txt("" + stat.today, 49, ink, false);
    big.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    add(last, big, W, W, 0);
    gap(last, 6);
    TextView unit = add(last, txt("次", 15, sub, true), W, W, 0);
    unit.setPadding(0, 0, 0, d(7));
    if (stat.pending > 0) {
      TextView pending = add(left, chip(stat.pending + " 题待核对  ›", amber), W, W, 3);
      tap(pending, () -> browse(4, "", 0, "", 0, true));
    }
    add(overview, new Optics.Dial(this, dark, pct(stat.seen, stat.total), motion), 108, 108, 0);
    divider(h, 5, 10);
    LinearLayout nums = fill(h, row(), 0);
    metric(nums, stat.seen + " / " + stat.total, "已刷题目");
    split(nums);
    metric(nums, "" + stat.tries, "累计作答");
    split(nums);
    metric(nums, stat.rate(), "正确率");
    boolean resume = session != null && !session.done;
    if (stat.total > 0) {
      primary(
          h,
          resume
              ? "继续" + MODES[session.mode] + "   " + (session.pos + 1) + " / " + session.ids.length
              : "开始智能练习   " + Math.min(stat.total, amount()) + " 题",
          "play",
          14,
          () -> {
            if (resume) resumeRound();
            else start(SMART, amount(), mix(), 30, "", 0, 0);
          });
    } else primary(h, "核对题目", "edit", 16, () -> browse(4, "", 0, "", 0, true));
    LinearLayout heading = fill(body, row(), 10);
    flex(heading, title("练习模式"), W);
    LinearLayout settings = add(heading, row(), W, 42, 0);
    add(settings, glyph("filter", blue), 17, 17, 0);
    gap(settings, 5);
    add(settings, txt("练习设置", 13, blue, true), W, W, 0);
    tap(settings, () -> config(SMART, "", 0));
    LinearLayout a = fill(body, row(), 4);
    tile(a, "shuffle", "随机刷题", "错题占比 " + mix() + "%", blue, () -> config(RANDOM, "", 0));
    gap(a, 12);
    tile(a, "order", "顺序练习", "按题库顺序", dark ? 0xff57d9d3 : 0xff037f91, () -> config(ORDER, "", 0));
    a = fill(body, row(), 10);
    tile(
        a,
        "wrong",
        "错题重练",
        stat.weak + " 道待巩固",
        bad,
        () -> {
          if (stat.weak > 0) config(WRONG, "", 0);
          else tab(2);
        });
    gap(a, 12);
    tile(a, "exam", "模拟考试", "限时交卷", dark ? 0xffcab2ff : 0xff7649da, () -> config(EXAM, "", 0));
    a = fill(body, row(), 10);
    tile(a, "study", "背题模式", "直接看答案", amber, () -> config(STUDY, "", 0));
    gap(a, 12);
    tile(a, "grid", "专项练习", "按分类或题型", dark ? 0xff86caee : 0xff2973ba, () -> categoryPage());
  }

  void tile(
      LinearLayout row, String icon, String label, String subtext, int color, Runnable click) {
    LinearLayout v = flex(row, glass(row(), 23, false), W);
    v.setMinimumHeight(d(73));
    int w = getResources().getConfiguration().screenWidthDp;
    boolean narrow = w < 370;
    pad(v, narrow ? 9 : 13, 11);
    add(v, badge(icon, color), narrow ? 32 : 39, narrow ? 32 : 39, 0);
    gap(v, narrow ? 7 : 10);
    LinearLayout labels = flex(v, col(), W);
    fill(labels, txt(label, narrow ? 14 : 15.5f, ink, true), 0);
    fill(labels, txt(subtext, 11.5f, sub, false), 4);
    tap(v, click);
  }

  void welcome() {
    LinearLayout p = hero(body, 24);
    p.setGravity(Gravity.CENTER_HORIZONTAL);
    pad(p, 21, 25);
    FrameLayout plate = add(p, glass(new FrameLayout(this), 33, true), 104, 104, 7);
    plate.addView(glyph("logo", blue), new FrameLayout.LayoutParams(d(76), d(76), Gravity.CENTER));
    if (motion) {
      plate.setRotation(-12);
      plate
          .animate()
          .rotation(0)
          .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f))
          .setDuration(600)
          .start();
    }
    fill(p, center(txt("导入第一份题库", 24, ink, true)), 20);
    fill(p, center(txt("从手机选择 Excel 或 CSV 表格\n题库和学习记录只保存在本机", 14, sub, false)), 11)
        .setLineSpacing(d(5), 1);
    primary(p, "选择表格", "import", 24, this::loadFile);
    fill(p, link("先试练 12 道示例题", this::loadDemo), 9);
    LinearLayout q = card(body, 18);
    pad(q, 17, 10);
    item(q, "book", "获取 Excel 模板", "单选、多选、判断各一题", blue, 0, () -> export(TEMPLATE));
    divider(q, 7, 7);
    item(q, "import", "从备份恢复", "导入之前导出的学习记录", good, 0, () -> export(RESTORE));
  }

  void banks() {
    page(1, null, true);
    LinearLayout h = head("题库", null);
    add(h, icon("plus", "导入题库", this::loadFile), 43, 43, 0);
    primary(body, "导入表格", "import", 19, this::loadFile);
    for (long id : store.ids()) {
      Store.Stat s = store.stat(id);
      LinearLayout card = card(body, 16);
      LinearLayout row = fill(card, row(), 0);
      if (id == current) {
        add(row, chip("当前", blue), W, W, 0);
        gap(row, 9);
      }
      flex(row, one(title(s.name)), W);
      add(row, icon("more", "管理题库", () -> manage(id)), 39, 39, 0);
      fill(card, small("已刷 " + s.seen + " / " + s.total + " 题    正确率 " + s.rate()), 8);
      fill(card, small("单选 " + s.types[1] + "    多选 " + s.types[2] + "    判断 " + s.types[3]), 6);
      LinearLayout actions = fill(card, row(), 9);
      flex(
          actions,
          link(
              "浏览题目",
              () -> {
                activate(id);
                browse(0, "", 0, "", 0, true);
              }),
          W);
      flex(
          actions,
          link(
              "分类练习",
              () -> {
                activate(id);
                categoryPage();
              }),
          W);
      flex(
          actions,
          link(
              id == current ? "去练习" : "切换题库",
              () -> {
                activate(id);
                tab(0);
              }),
          W);
      if (s.pending > 0)
        fill(
                card,
                link(
                    "待核对 " + s.pending + " 题",
                    () -> {
                      activate(id);
                      browse(4, "", 0, "", 0, true);
                    }),
                3)
            .setTextColor(amber);
      if (s.changed > 0)
        fill(
            card,
            link(
                "查看按答案调整题型的 " + s.changed + " 题",
                () -> {
                  activate(id);
                  browse(5, "", 0, "", 0, true);
                }),
            2);
    }
    LinearLayout help = card(body, 16);
    pad(help, 16, 10);
    item(help, "export", "保存 Excel 模板", "支持选项分列或在一格内换行", blue, 0, () -> export(TEMPLATE));
    divider(help, 5, 5);
    item(help, "import", "恢复题库备份", "保留现有题库", good, 0, () -> export(RESTORE));
    if (stat == null) fill(body, link("载入示例题库", this::loadDemo), 12);
  }

  void manage(long id) {
    Store.Stat s = store.stat(id);
    choose(
        s.name,
        new String[] {"重命名", "追加题目", "导出本题库备份", "删除题库"},
        -1,
        i -> {
          if (i == 0) {
            EditText e = input("题库名", s.name, false);
            dialog("重命名")
                .setView(e)
                .setNegativeButton("取消", null)
                .setPositiveButton(
                    "保存",
                    (a, b) -> {
                      String n = e.getText().toString().trim();
                      if (n.isEmpty()) return;
                      store.rename(id, n);
                      tab(1);
                    })
                .show();
          }
          if (i == 1) {
            activate(id);
            appendTo = id;
            loadFile();
          }
          if (i == 2) {
            activate(id);
            export(BACKUP);
          }
          if (i == 3)
            confirm(
                "删除题库？",
                "将删除「" + s.name + "」中的所有题目和作答记录。此操作无法撤回。",
                "删除",
                () -> {
                  store.delete(id);
                  if (id == current) {
                    List<Long> ids = store.ids();
                    activate(ids.isEmpty() ? 0 : ids.get(0));
                  }
                  tab(1);
                });
        });
  }

  long appendTo;

  void categoryPage() {
    page(-1, () -> tab(0), true);
    head("专项练习", back);
    LinearLayout group = card(body, 19);
    for (int i = 1; i <= 3; i++) {
      int t = i;
      if (i > 1) divider(group, 5, 5);
      item(
          group, "book", TYPES[i] + "题", stat.types[i] + " 题", blue, 0, () -> config(SMART, "", t));
    }
    label(body, "业务分类", 21);
    LinearLayout c = card(body, 9);
    boolean first = true;
    for (Map.Entry<String, Integer> cat : store.categories(current).entrySet()) {
      if (!first) divider(c, 6, 6);
      first = false;
      item(
          c,
          "grid",
          cat.getKey(),
          cat.getValue() + " 题",
          blue,
          0,
          () -> config(SMART, cat.getKey(), 0));
    }
  }

  void mine() {
    page(3, null, true);
    head("我的", null);
    if (stat != null) {
      LinearLayout p = hero(body, 19);
      LinearLayout top = fill(p, row(), 0);
      flex(top, one(title(stat.name)), W);
      add(top, link("切换", this::picker), W, W, 0);
      LinearLayout r = fill(p, row(), 9);
      metric(r, "" + stat.tries, "累计作答");
      split(r);
      metric(r, "" + stat.seen, "已刷题目");
      split(r);
      metric(r, stat.rate(), "正确率");
      divider(p, 17, 12);
      fill(p, small("最近 7 天作答次数"), 0);
      LinearLayout chart = fill(p, row(), 11);
      chart.setGravity(Gravity.BOTTOM);
      int[] n = new int[7];
      int max = 1;
      for (int j = 0; j < 7; j++) {
        n[j] = store.daily(current, j - 6);
        max = Math.max(max, n[j]);
      }
      for (int j = 0; j < 7; j++) {
        LinearLayout col = flex(chart, col(), W);
        col.setGravity(Gravity.CENTER);
        fill(col, center(txt("" + n[j], 11, sub, false)), 0);
        add(col, new View(this), 15, Math.max(3, n[j] * 59 / max), 5)
            .setBackground(
                shape(n[j] == 0 ? Optics.alpha(sub, 45) : j == 6 ? blue : 0xff82aeff, 8, 0));
        fill(
            col,
            center(
                txt(
                    j == 6
                        ? "今天"
                        : "周"
                            + "一二三四五六日"
                                .charAt(
                                    LocalDate.now().plusDays(j - 6).getDayOfWeek().getValue() - 1),
                    11,
                    sub,
                    false)),
            6);
      }
      LinearLayout study = card(body, 15);
      pad(study, 16, 9);
      item(study, "star", "我的收藏", stat.star + " 题", amber, 0, () -> browse(3, "", 0, "", 0, true));
      divider(study, 6, 6);
      item(
          study,
          "filter",
          "练习设置",
          "每组 " + amount() + " 题，混入 " + mix() + "% 错题",
          blue,
          0,
          () -> config(SMART, "", 0));
    }
    LinearLayout options = card(body, 15);
    pad(options, 16, 9);
    String[] themes = {"跟随系统", "浅色", "深色"};
    item(
        options,
        "theme",
        "外观",
        themes[prefs.getInt("theme", 0)],
        blue,
        0,
        () ->
            choose(
                "外观",
                themes,
                prefs.getInt("theme", 0),
                i -> {
                  prefs.edit().putInt("theme", i).apply();
                  colors();
                  tab(3);
                }));
    divider(options, 5, 5);
    toggle(options, "界面动效", "motion", true);
    toggle(options, "答题触感", "haptic", true);
    divider(options, 5, 0);
    AdvanceSettings.addTo(this, options);
    LinearLayout data = card(body, 15);
    pad(data, 16, 9);
    if (stat != null) {
      item(data, "export", "备份当前题库", "包含题目、收藏和作答记录", blue, 0, () -> export(BACKUP));
      divider(data, 5, 5);
      item(data, "chart", "导出作答明细", "CSV 表格，按原始选项顺序显示", good, 0, () -> export(LOGS));
      divider(data, 5, 5);
    }
    item(data, "import", "恢复题库备份", "恢复为独立题库", blue, 0, () -> export(RESTORE));
    fill(body, center(small("拾题  1.1.4     离线版")), 23);
  }

  Switch toggle(LinearLayout p, String s, String key, boolean fallback) {
    return switchRow(
        p,
        s,
        prefs.getBoolean(key, fallback),
        (v, b) -> {
          prefs.edit().putBoolean(key, b).apply();
          if (key.equals("motion")) colors();
        });
  }

  Switch switchRow(
      LinearLayout p, String s, boolean checked, CompoundButton.OnCheckedChangeListener changed) {
    LinearLayout r = fill(p, row(), 3);
    r.setMinimumHeight(d(48));
    flex(r, txt(s, 15, ink, false), W);
    Switch t = add(r, new Switch(this), W, W, 0);
    t.setContentDescription(s);
    t.setChecked(checked);
    t.setOnCheckedChangeListener(changed);
    r.setOnClickListener(v -> t.toggle());
    return t;
  }

  static final String[] lists = {"全部题目", "待巩固", "已掌握", "我的收藏", "待核对", "题型调整", "未刷题目"};

  void browse(int filter, String cat, int type, String search, int offset, boolean animate) {
    stat = store.stat(current);
    boolean wrong = filter == 1 || filter == 2;
    Runnable up = wrong ? null : () -> tab(filter == 3 ? 3 : 1);
    page(wrong ? 2 : -1, up, animate);
    LinearLayout h = head(wrong ? "错题本" : lists[filter], up);
    if (stat == null) {
      empty("book", "还没有题库", "导入表格后，答错的题会自动保存在这里。");
      primary(body, "导入题库", "import", 16, this::loadFile);
      return;
    }
    if (wrong) {
      add(h, icon("book", "切换题库", this::picker), 43, 43, 0);
      fill(body, one(small(stat.name)), 11);
      LinearLayout r = fill(body, row(), 16);
      for (int i = 1; i <= 2; i++) {
        int f = i;
        if (i > 1) gap(r, 9);
        TextView seg =
            flex(
                r,
                center(
                    txt(
                        lists[i] + "  " + (i == 1 ? stat.weak : stat.fixed),
                        15,
                        filter == i ? Color.WHITE : sub,
                        true)),
                46);
        seg.setBackground(shape(filter == i ? 0xff386cf0 : dark ? 0x99445c7a : 0xadffffff, 23, 0));
        tap(seg, () -> browse(f, "", 0, "", 0, false));
      }
      fill(body, small("连续答对 3 次后移入已掌握，再答错会重新加入。"), 12);
    }
    if (filter == 4) fill(body, small("这些题不参加练习。点开后对照原表修正选项和答案。"), 13);
    if (filter == 5) fill(body, small("这些题的原题型与答案数量不一致，已按答案数量识别。"), 13);
    if (filter == 1 && stat.weak > 0 || filter == 3 && stat.star > 0)
      primary(
          body,
          filter == 1 ? "重练错题" : "练习收藏",
          "play",
          15,
          () -> config(filter == 1 ? WRONG : FAV, cat, type));
    LinearLayout find = fill(body, row(), 14);
    EditText e = flex(find, input("搜索题干、选项、原表行号", search, false), W);
    gap(find, 9);
    Runnable lookup = () -> browse(filter, cat, type, e.getText().toString().trim(), 0, false);
    add(find, icon("search", "搜索", lookup), 45, 45, 0);
    e.setOnEditorActionListener(
        (v, i, event) -> {
          lookup.run();
          return true;
        });
    if (filter != 4) {
      LinearLayout line = fill(body, row(), 5);
      flex(
          line,
          one(
              link(
                  cat.isEmpty() ? "全部分类  ⌄" : cat,
                  () -> {
                    ArrayList<String> names = new ArrayList<>();
                    names.add("全部分类");
                    names.addAll(store.categories(current).keySet());
                    choose(
                        "选择分类",
                        names.toArray(new String[0]),
                        cat.isEmpty() ? 0 : names.indexOf(cat),
                        i -> browse(filter, i == 0 ? "" : names.get(i), type, search, 0, false));
                  })),
          W);
      flex(
          line,
          link(
              TYPES[type] + "  ⌄",
              () -> choose("题型", TYPES, type, i -> browse(filter, cat, i, search, 0, false))),
          W);
    }
    List<Question> rows = store.list(current, filter, cat, type, search, 21, offset, false);
    Runnable again = () -> browse(filter, cat, type, search, offset, false);
    if (rows.isEmpty()) {
      boolean blank = cat.isEmpty() && type == 0 && search.isEmpty();
      empty(
          filter == 4 ? "check" : wrong ? "wrong" : "book",
          blank && filter == 1
              ? "暂时没有待巩固的题"
              : blank && filter == 2
                  ? "还没有已掌握的错题"
                  : blank && filter == 3 ? "还没有收藏" : blank && filter == 4 ? "全部核对完毕" : "没有匹配的题目",
          blank && filter == 1
              ? "答错后会自动收藏到这里，并累计每道题的错误次数。"
              : blank && filter == 3
                  ? "答题时点右上角的星标，就能在这里找到。"
                  : blank && filter == 4 ? "已修正的题目可以正常练习了。" : "可以切换分类、题型或搜索条件。");
    }
    for (int i = 0; i < Math.min(rows.size(), 20); i++) {
      Question q = rows.get(i);
      LinearLayout p = card(body, 12);
      LinearLayout top = fill(p, row(), 0);
      add(top, chip(TYPES[q.type], blue), W, W, 0);
      gap(top, 8);
      flex(top, one(small(q.cat)), W);
      add(
          top,
          txt(
              q.pending()
                  ? "第 " + q.row + " 行"
                  : q.errors > 0 ? "错 " + q.errors + " 次" : "已答 " + q.tries + " 次",
              13,
              q.errors > 0 ? bad : sub,
              true),
          W,
          W,
          0);
      TextView stem = fill(p, txt(q.stem.isEmpty() ? "（题干为空）" : q.stem, 16, ink, true), 11);
      stem.setMaxLines(3);
      stem.setEllipsize(TextUtils.TruncateAt.END);
      if (q.pending() || filter == 5 || q.errors > 0)
        fill(
            p,
            txt(
                q.pending()
                    ? q.issue
                    : filter == 5
                        ? q.note
                        : "连续答对 "
                            + q.streak
                            + " 次    正确率 "
                            + pct(q.tries - q.errors, q.tries)
                            + "%",
                13,
                q.pending() ? amber : sub,
                false),
            8);
      tap(
          p,
          () -> {
            if (q.pending()) repair(q, again);
            else detail(q, again);
          });
    }
    LinearLayout pages = fill(body, row(), 17);
    if (offset > 0)
      flex(pages, link("上一页", () -> browse(filter, cat, type, search, offset - 20, true)), W);
    if (rows.size() > 20)
      flex(pages, link("下一页", () -> browse(filter, cat, type, search, offset + 20, true)), W);
  }

  void repair(Question q, Runnable again) {
    page(-1, again, true);
    head("核对第 " + q.row + " 行", again);
    LinearLayout box = card(body, 18);
    fill(box, txt(q.issue, 16, amber, true), 0);
    fill(box, small("原表答案"), 12);
    fill(box, txt(q.raw, 15, ink, false), 6).setTextIsSelectable(true);
    label(body, "题干", 18);
    EditText stem = fill(body, input("题目内容", q.stem, true), 7);
    label(body, "选项，每行一个", 16);
    EditText options = fill(body, input("每行填写一个选项", String.join("\n", q.opts), true), 7);
    label(body, "确认正确答案", 16);
    EditText answer = fill(body, input("填字母，如 A 或 ACD", "", false), 7);
    primary(
        body,
        "保存并加入练习",
        "check",
        18,
        () -> {
          Question edited = store.get(q.id);
          edited.stem = stem.getText().toString().trim();
          edited.opts = options.getText().toString().trim().split("\\n");
          for (int i = 0; i < edited.opts.length; i++) edited.opts[i] = edited.opts[i].trim();
          edited.raw = answer.getText().toString().trim().toUpperCase(Locale.ROOT);
          Import.resolve(edited, true);
          if (edited.pending()) {
            toast(edited.issue);
            return;
          }
          confirm(
              "确认答案",
              edited.chosen(edited.answer),
              "保存",
              () -> {
                edited.note = "";
                edited.extra = q.extra;
                store.update(edited);
                stat = store.stat(current);
                toast("已加入练习");
                again.run();
              });
        });
  }

  void detail(Question q, Runnable again) {
    page(-1, again, true);
    LinearLayout h = head("题目详情", again);
    add(
        h,
        icon(
            q.star ? "starred" : "star",
            "切换收藏",
            () -> {
              store.star(q);
              detail(q, again);
            }),
        43,
        43,
        0);
    LinearLayout p = card(body, 18);
    fill(p, small(q.cat + "    " + TYPES[q.type] + "    第 " + q.row + " 行"), 0);
    fill(p, title(q.stem), 14);
    for (int i = 0; i < q.opts.length; i++)
      fill(
          p,
          txt(
              (char) ('A' + i) + "    " + q.opts[i],
              16,
              (q.answer & (1 << i)) != 0 ? good : ink,
              false),
          13);
    showAnswer(body, q, 0, q.order(false, new Random()), true);
    LinearLayout m = card(body, 14);
    fill(m, title("答题记录"), 0);
    fill(m, small("已答 " + q.tries + " 次    答错 " + q.errors + " 次    连续答对 " + q.streak + " 次"), 10);
    if (q.tries > 0)
      fill(
          m,
          small(
              "正确率 "
                  + pct(q.tries - q.errors, q.tries)
                  + "%    最近作答 "
                  + new java.text.SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
                      .format(new Date(q.last))),
          7);
    primary(body, "重练这道题", "play", 17, () -> start(ONE, 1, 0, 0, "", 0, q.id));
  }
}
