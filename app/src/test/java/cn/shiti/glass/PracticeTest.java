package cn.shiti.glass;

import static cn.shiti.glass.Question.*;
import static org.junit.Assert.*;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "zh-rCN-w390dp-h844dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class PracticeTest {
  MainActivity a;

  @After
  public void closeTestDatabase() {
    if (a != null) {
      a.io.shutdownNow();
      a.store.close();
    }
  }

  void shot(String name) throws Exception {
    int w = 780, h = 1688;
    View v = a.root;
    a.area.getLayoutParams().width = w;
    v.measure(
        View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
    v.layout(0, 0, w, h);
    v.getViewTreeObserver().dispatchOnPreDraw();
    a.body.setAlpha(1);
    a.body.setTranslationY(0);
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    v.draw(new Canvas(b));
    assertTrue(name, a.body.getHeight() > 0);
    b.recycle();
    System.out.println(name + " height=" + a.body.getHeight());
  }

  @Test
  public void runApp() throws Exception {
    a = Robolectric.buildActivity(MainActivity.class).setup().get();
    a.prefs.edit().putBoolean("motion", false).apply();
    a.colors();
    a.tab(0);
    shot("welcome");
    new Optics.Refraction().get(a.sky, 10, 20, 720, 600, 62, 2);
    Import.Mapping m =
        new Import.Mapping(
            Tables.read(Tables.bytes(a.getAssets().open("demo.csv"), Tables.MAX)).get(0));
    Import.Batch batch = new Import.Batch(m);
    assertEquals(12, batch.items.size());
    assertEquals(0, batch.pending);
    Store s = a.store;
    Store.Added add = s.add("生活常识示例", 0, batch);
    long bank = add.bank;
    a.activate(bank);
    a.tab(0);
    shot("home");
    a.tab(1);
    shot("banks");
    a.tab(3);
    shot("mine");
    a.config(RANDOM, "", 0);
    shot("settings");
    Question q = batch.items.get(0);
    Round r = new Round(bank, SMART, batch.items, false, 1, "", 0);
    a.session = r;
    s.save(r);
    a.quiz(false);
    shot("quiz");
    r.picks[0] = 1;
    a.submit(q, a.activityToken);
    shot("incorrect");
    s.commit(r, false);
    assertEquals(1, s.stat(bank).tries);
    assertEquals(1, s.stat(bank).weak);
    a.exit();
    a.resumeRound();
    assertTrue(a.session.locked[0]);
    assertEquals(1, a.session.picks[0]);
    assertEquals(1, s.stat(bank).tries);
    a.go(1);
    shot("multi");
    a.session.picks[1] = 5;
    a.submit(batch.items.get(1), a.activityToken);
    assertEquals(2, s.stat(bank).tries);
    assertEquals(1, s.stat(bank).errors);
    a.tab(2);
    shot("wrong");
    a.tab(0);
    shot("resuming");
    for (int i = 0; i < 3; i++) {
      Round x = new Round(bank, WRONG, batch.items, true, 1, "", 0);
      x.picks[0] = q.answer;
      s.commit(x, true);
    }
    assertEquals(1, s.stat(bank).fixed);
    assertEquals(0, s.stat(bank).weak);
    Round x = new Round(bank, EXAM, batch.items, true, 1, "", 0);
    x.picks[0] = 4;
    x.picks[1] = 5;
    a.session = x;
    a.finishExam();
    shot("done");
    assertEquals(7, s.stat(bank).tries);
    assertEquals(2, s.stat(bank).seen);
    assertEquals(2, s.stat(bank).errors);
    assertEquals(1, s.stat(bank).weak);
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    s.backup(bytes, bank);
    long copy = s.restore(new ByteArrayInputStream(bytes.toByteArray()));
    Store.Stat st = s.stat(copy);
    assertEquals(7, st.tries);
    assertEquals(2, st.errors);
    assertEquals(1, st.weak);
    System.out.println("Backup data OK");
    a.prefs.edit().putInt("theme", 2).apply();
    a.colors();
    a.tab(0);
    shot("dark");
  }

  ArrayList<EditText> edits = new ArrayList<>();

  void findFields(View v) {
    if (v instanceof EditText) edits.add((EditText) v);
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int i = 0; i < g.getChildCount(); i++) findFields(g.getChildAt(i));
    }
  }

  View byText(View v, String label) {
    if (v instanceof ChoiceCard && label.equals(((ChoiceCard) v).label)) return v;
    if (v instanceof TextView && label.equals(((TextView) v).getText().toString())) return v;
    if (v instanceof ViewGroup) {
      ViewGroup group = (ViewGroup) v;
      for (int i = 0; i < group.getChildCount(); i++) {
        View match = byText(group.getChildAt(i), label);
        if (match != null) return match;
      }
    }
    return null;
  }

  void hit(String label) {
    View button = byText(a.root, label);
    assertNotNull(label, button);
    while (!button.isClickable() && button.getParent() instanceof View)
      button = (View) button.getParent();
    assertTrue(label, button.performClick());
  }

  @Test
  public void interact() throws Exception {
    a = Robolectric.buildActivity(MainActivity.class).setup().get();
    a.prefs.edit().putBoolean("motion", false).putBoolean("shuffle", true).apply();
    a.colors();
    a.grids = Tables.read(Tables.bytes(a.getAssets().open("demo.csv"), Tables.MAX));
    a.mapping = new Import.Mapping(a.grids.get(0));
    a.bankName = "示例题库";
    a.batch = new Import.Batch(a.mapping);
    a.preview();
    shot("preview");
    findFields(a.body);
    assertEquals("示例题库", edits.get(0).getText().toString());
    a.columns();
    shot("columns");
    Store.Added add = a.store.add("示例题库", 0, a.batch);
    long b = add.bank;
    a.activate(b);
    a.tab(0);
    hit("随机刷题");
    edits.clear();
    findFields(a.body);
    assertEquals("10", edits.get(0).getText().toString());
    hit("开始练习");
    a.io.submit(() -> {}).get(20, java.util.concurrent.TimeUnit.SECONDS);
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    assertTrue(a.playing);
    assertEquals(10, a.session.ids.length);
    Round r = new Round(b, SMART, a.batch.items, true, 5, "", 0);
    a.session = r;
    a.store.save(r);
    a.quiz(false);
    hit("水星");
    assertEquals(2, r.picks[0]);
    assertTrue(r.locked[0]);
    assertEquals(1, a.store.stat(b).tries);
    assertEquals(0, a.store.stat(b).errors);
    hit("下一题");
    hit("2");
    assertFalse(r.locked[1]);
    hit("保存并退出");
    a.resumeRound();
    assertEquals(1, a.session.picks[1]);
    assertEquals(r.orders[1], a.session.orders[1]);
    hit("6");
    hit("提交答案");
    assertEquals(5, a.session.picks[1]);
    assertEquals(2, a.store.stat(b).tries);
    assertEquals(0, a.store.stat(b).errors);
    hit("下一题");
    hit("错误");
    assertEquals(1, a.store.stat(b).weak);
    assertEquals(1, a.store.stat(b).errors);
    hit("上一题");
    hit("下一题");
    assertTrue(a.session.locked[2]);
    assertEquals(3, a.store.stat(b).tries);
    a.exit();
    a.tab(2);
    assertNotNull(byText(a.root, "错 1 次"));
    a.tab(1);
    a.tab(3);
    Store.Added twice = a.store.add("示例题库", b, a.batch);
    assertEquals(12, twice.dups);
    ByteArrayOutputStream log = new ByteArrayOutputStream();
    a.store.logCsv(log, b);
    assertTrue(log.toString("UTF-8").contains("水星") || log.toString("UTF-8").contains("太阳系"));
    System.out.println(
        "Click path, resume with shuffled options, filters, append and CSV export OK");
  }

  void finishTask() throws Exception {
    a.io.submit(() -> {}).get(90, java.util.concurrent.TimeUnit.SECONDS);
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  }

  @Test
  public void packagedResources() throws Exception {
    a = Robolectric.buildActivity(MainActivity.class).setup().get();
    assertEquals(
        3,
        new Import.Batch(
                new Import.Mapping(
                    Tables.read(Tables.bytes(a.getAssets().open("template.xlsx"), Tables.MAX))
                        .get(0)))
            .items.size());
    a.loadDemo();
    finishTask();
    assertEquals(12, a.stat.total);
  }

  Import.Batch initSample() throws Exception {
    a = Robolectric.buildActivity(MainActivity.class).setup().get();
    a.prefs.edit().putBoolean("motion", false).apply();
    a.colors();
    Import.Batch batch =
        new Import.Batch(
            new Import.Mapping(
                Tables.read(Tables.bytes(a.getAssets().open("demo.csv"), Tables.MAX)).get(0)));
    a.activate(a.store.add("练习", 0, batch).bank);
    a.tab(0);
    return batch;
  }

  void measure(int w, int h) {
    a.area.getLayoutParams().width = w;
    a.root.measure(
        View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
    a.root.layout(0, 0, w, h);
    a.root.getViewTreeObserver().dispatchOnPreDraw();
  }

  int[] bounds(View view) {
    int[] at = new int[2];
    view.getLocationInWindow(at);
    return new int[] {at[0], at[1], view.getWidth(), view.getHeight()};
  }

  // Compare what was actually drawn, not only the screen coordinates of the controls.
  int[] areaPixels(int start, int end) {
    int w = a.root.getWidth(), h = end - start;
    Bitmap image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(image);
    canvas.translate(0, -start);
    a.root.draw(canvas);
    int[] pixels = new int[w * h];
    image.getPixels(pixels, 0, w, 0, 0, w, h);
    image.recycle();
    return pixels;
  }

  @Test
  public void stationaryFrameAndLongOptions() throws Exception {
    Import.Batch b = initSample();
    // Compare every footer pixel in manual mode. The timed subtitle changes on interaction.
    hit("练习设置");
    hit("答对后自动下一题");
    a.onBackPressed();
    assertEquals(-1, AdvanceSettings.delay(a.prefs));
    a.area.setPadding(0, 62, 0, 46);
    int w = 640, h = 1136;
    for (int i = 0; i < 3; i++) {
      Question q = b.items.get(i);
      q.stem = String.join(" ", Collections.nCopies(12, "在较窄的屏幕上滚动到选项，然后选择答案。"));
      q.extra = String.join(" ", Collections.nCopies(22, "检查长解析是否只能在中间滚动。"));
      q.opts[0] = "这是一条较长的选项文字，需要换行，同时应保持选项的高度不变。";
      a.store.update(q);
      Round r = new Round(a.current, SMART, b.items, false, 1, "", 0);
      r.pos = i;
      a.session = r;
      a.store.save(r);
      a.quiz(false);
      measure(w, h);
      LinearLayout top = a.fixedTop, bottom = a.fixedBottom;
      ScrollView page = a.scroll;
      int[] t = bounds(top), f = bounds(bottom);
      assertTrue(t[1] >= 62);
      assertTrue(f[1] + f[3] <= h - 46);
      assertTrue(page.getHeight() > 0);
      View option = byText(a.root, q.opts[0]);
      assertTrue(option instanceof ChoiceCard);
      assertNull(option.getBackground());
      assertNull(option.getForeground());
      assertNull(option.getOutlineProvider());
      assertEquals(0f, option.getElevation(), 0f);
      assertTrue(option.getHeight() > a.d(66));
      assertTrue(option.getContentDescription().toString().contains(q.opts[0]));
      int[] topPixels = areaPixels(0, t[1] + t[3]);
      int y0 = option.getTop();
      page.scrollTo(0, y0 - 24);
      int y = page.getScrollY();
      assertTrue(y > 0);
      int[] old = bounds(option);
      hit(q.opts[0]);
      measure(w, h);
      if (q.type == 2) {
        assertFalse(r.locked[i]);
        assertArrayEquals(old, bounds(option));
        hit("提交答案");
      }
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(550));
      measure(w, h);
      assertTrue(r.locked[i]);
      assertSame(top, a.fixedTop);
      assertSame(bottom, a.fixedBottom);
      assertSame(page, a.scroll);
      assertArrayEquals(t, bounds(top));
      assertArrayEquals(f, bounds(bottom));
      assertEquals(y, page.getScrollY());
      assertArrayEquals(old, bounds(option));
      assertArrayEquals(topPixels, areaPixels(0, t[1] + t[3]));
      int[] bottomPixels = areaPixels(f[1], h);
      hit("查看解析  ↓");
      measure(w, h);
      assertTrue(page.getScrollY() > y);
      assertArrayEquals(t, bounds(top));
      assertArrayEquals(f, bounds(bottom));
      page.scrollTo(0, 99999);
      measure(w, h);
      assertArrayEquals(t, bounds(top));
      assertArrayEquals(f, bounds(bottom));
      assertArrayEquals(topPixels, areaPixels(0, t[1] + t[3]));
      assertArrayEquals(bottomPixels, areaPixels(f[1], h));
      measure(1136, 640);
      int[] afterRotation = bounds(top), landscapeBottom = bounds(bottom);
      assertTrue(page.getHeight() > 0);
      page.scrollTo(0, 0);
      measure(1136, 640);
      assertArrayEquals(afterRotation, bounds(top));
      assertArrayEquals(landscapeBottom, bounds(bottom));
    }
    assertEquals(3, a.store.stat(a.current).tries);
    System.out.println(
        "Single, multi, true/false: frame, option bounds, scroll offset and multiline text"
            + " verified");
  }

  @Test
  public void readingDoesNotAffectRound() throws Exception {
    Import.Batch b = initSample();
    Round r = new Round(a.current, RANDOM, b.items, true, 3, "", 0);
    r.pos = 1;
    r.picks[1] = 4;
    a.store.save(r);
    a.tab(0);
    hit("纯看题");
    measure(780, 1688);
    assertEquals(12, a.reader.getCount());
    assertNull(byText(a.root, "收起答案"));
    assertNotNull(byText(a.root, "金星"));
    int[] top = bounds(a.fixedTop), bottom = bounds(a.fixedBottom);
    int[] pixels = areaPixels(0, top[1] + top[3]);
    hit("查看答案");
    measure(780, 1688);
    assertNotNull(byText(a.root, "收起答案"));
    assertNotNull(byText(a.root, "水星的轨道最靠近太阳。"));
    hit("收起答案");
    hit("仅看题干");
    measure(780, 1688);
    assertNull(byText(a.root, "金星"));
    hit("显示选项");
    measure(780, 1688);
    a.reader.change("数学", 2);
    measure(780, 1688);
    assertTrue(a.reader.getCount() > 0);
    for (int i = 0; i < a.reader.getCount(); i++) {
      assertEquals("数学", a.reader.getItem(i).cat);
      assertEquals(2, a.reader.getItem(i).type);
    }
    a.reader.change("", 0);
    measure(780, 1688);
    a.reader.feed.setSelectionFromTop(5, -19);
    measure(780, 1688);
    assertEquals(5, a.reader.feed.getFirstVisiblePosition());
    assertArrayEquals(top, bounds(a.fixedTop));
    assertArrayEquals(pixels, areaPixels(0, top[1] + top[3]));
    assertArrayEquals(bottom, bounds(a.fixedBottom));
    a.onBackPressed();
    assertEquals(0, a.stat.tries);
    assertEquals(0, a.stat.errors);
    assertEquals(r.save(), a.store.round(a.current).save());
    hit("纯看题");
    measure(780, 1688);
    assertEquals(5, a.reader.feed.getFirstVisiblePosition());
    assertEquals(-19, a.reader.feed.getChildAt(0).getTop());
    a.onBackPressed();
    a.resumeRound();
    assertEquals(1, a.session.pos);
    assertEquals(4, a.session.picks[1]);
    System.out.println(
        "Independent continuous reader, reveal, filters, position and practice resume verified");
  }

  @Test
  public void migrationAndRestoreKeepPractice() throws Exception {
    Import.Batch b = initSample();
    Store before = a.store;
    long bank = a.current;
    Round r = new Round(bank, RANDOM, b.items, false, 1, "", 0);
    r.picks[0] = 1;
    before.commit(r, false);
    Question original = b.items.get(0);
    before.star(original);
    Question old = new Question();
    old.bank = bank;
    old.type = 2;
    old.stem = "旧\r\n题";
    old.opts = new String[] {"蓝", "红", "蓝", "绿"};
    old.raw = "AD";
    old.issue = "选项有空白或重复";
    long id = before.db.insertOrThrow("q", null, Store.values(old));
    old.stem = "其他问题";
    old.issue = "答案与选项无法一一对应";
    long other = before.db.insertOrThrow("q", null, Store.values(old));
    assertEquals(2, before.stat(bank).pending);
    ByteArrayOutputStream backup = new ByteArrayOutputStream();
    before.backup(backup, bank);
    before.db.setVersion(1);
    before.close();
    Store after = a.store = new Store(a);
    assertEquals(3, after.db.getVersion());
    assertArrayEquals(new String[] {"蓝", "红", "绿"}, after.get(id).opts);
    assertEquals(5, after.get(id).answer);
    assertEquals(0, after.get(other).answer);
    assertEquals(r.save(), after.round(bank).save());
    assertTrue(after.get(original.id).star);
    long restore = after.restore(new ByteArrayInputStream(backup.toByteArray()));
    for (long key : new long[] {bank, restore}) {
      Store.Stat stat = after.stat(key);
      assertEquals(13, stat.total);
      assertEquals(1, stat.pending);
      assertEquals(1, stat.tries);
      assertEquals(1, stat.errors);
      assertEquals(1, stat.star);
      assertEquals(1, stat.weak);
      assertEquals(5, after.list(key, 0, "", 0, "旧题", 1, 0, false).get(0).answer);
    }
    System.out.println(
        "V1 migration, old backup, deduplication and progress preservation verified");
  }

  @Test
  public void removeHardBreaksWithoutChangingAnswers() throws Exception {
    Import.Batch batch = initSample();
    long bank = a.current;
    Store before = a.store;
    Question q = batch.items.get(1);
    q.stem = "第一行里一半的词被断\n开了。";
    q.opts[0] = "白\r\n色";
    q.extra = "这是正文。\n这是第二段解析。";
    before.update(q);
    Round r = new Round(bank, SMART, batch.items, true, 1, "", 0);
    r.pos = 1;
    r.picks[1] = 4;
    before.save(r);
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    before.backup(bytes, bank);
    before.db.setVersion(2);
    before.close();
    Store after = a.store = new Store(a);
    assertEquals(3, after.db.getVersion());
    assertEquals(r.save(), after.round(bank).save());
    long restored = after.restore(new ByteArrayInputStream(bytes.toByteArray()));
    for (long b : new long[] {bank, restored}) {
      Question rec = after.list(b, 0, "", 0, "断开", 1, 0, false).get(0);
      assertEquals("第一行里一半的词被断开了。", rec.stem);
      assertEquals("白色", rec.opts[0]);
      assertEquals(q.extra, rec.extra);
      assertEquals(q.answer, rec.answer);
      assertEquals(q.raw, rec.raw);
      assertEquals(4, rec.opts.length);
    }
  }

  @Test
  public void examDoesNotMoveOrReveal() throws Exception {
    Import.Batch b = initSample();
    Round r = new Round(a.current, EXAM, b.items, false, 10, "", 0);
    a.store.save(r);
    a.session = r;
    a.quiz(false);
    measure(640, 1000);
    int[] top = bounds(a.fixedTop), bottom = bounds(a.fixedBottom);
    a.scroll.scrollTo(0, 100);
    int scroll = a.scroll.getScrollY();
    hit("水星");
    measure(640, 1000);
    assertEquals(scroll, a.scroll.getScrollY());
    assertArrayEquals(top, bounds(a.fixedTop));
    assertArrayEquals(bottom, bounds(a.fixedBottom));
    assertNotNull(byText(a.root, "答题卡  1 / 12"));
    assertNull(byText(a.root, "回答正确"));
    assertFalse(r.locked[0]);
    assertEquals(0, a.store.stat(a.current).tries);
    hit("下一题");
    measure(640, 1000);
    assertArrayEquals(top, bounds(a.fixedTop));
    assertArrayEquals(bottom, bounds(a.fixedBottom));
    hit("2");
    hit("6");
    measure(640, 1000);
    assertEquals(5, r.picks[1]);
    assertNotNull(byText(a.root, "答题卡  2 / 12"));
    assertArrayEquals(top, bounds(a.fixedTop));
    assertArrayEquals(bottom, bounds(a.fixedBottom));
  }

  private View glassParent(String text) {
    View view = byText(a.root, text);
    assertNotNull(text, view);
    while (!(view.getBackground() instanceof Optics.Lens)) {
      assertNull(text, view.getBackground());
      assertTrue(text, view.getParent() instanceof View);
      view = (View) view.getParent();
    }
    return view;
  }

  private void checkGlass(View view) {
    assertNull(view.getStateListAnimator());
    assertNull(view.getOutlineProvider());
    assertEquals(0, view.getZ(), 0f);
    assertEquals(View.LAYER_TYPE_SOFTWARE, view.getLayerType());
    Optics.Lens glass = (Optics.Lens) view.getBackground();
    int w = view.getWidth(), h = view.getHeight();
    float radius = Math.min(glass.radius, Math.min(w, h) / 2f);
    Bitmap panel = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    glass.setBounds(0, 0, w, h);
    glass.draw(new Canvas(panel));
    int[] pixels = new int[w * h];
    panel.getPixels(pixels, 0, w, 0, 0, w, h);
    panel.recycle();
    assertEquals(0, Color.alpha(pixels[0]));
    int middle = pixels[(h / 2) * w + w / 2];
    assertTrue(Color.alpha(middle) > 0 && Color.alpha(middle) < 255);
    assertNotEquals(middle, pixels[w / 2]);
    // Scan the interior across the previous shadow cutout, excluding only the curved rim.
    float inside = radius - a.d(3);
    for (int y = 0; y < h; y++) {
      float dy = Math.max(0, Math.abs(y + .5f - h / 2f) - (h / 2f - radius));
      for (int x = 0; x < w; x++) {
        float dx = Math.max(0, Math.abs(x + .5f - w / 2f) - (w / 2f - radius));
        if (dx * dx + dy * dy < inside * inside && pixels[y * w + x] != middle)
          fail("Unexpected band in " + w + "x" + h + " panel at " + x + "," + y);
      }
    }
  }

  @Test
  public void feedbackIsUniformForCorrectAndWrongAnswers() throws Exception {
    Import.Batch batch = initSample();
    Question q = batch.items.get(2);
    for (int theme : new int[] {1, 2}) {
      a.prefs.edit().putInt("theme", theme).apply();
      a.colors();
      for (boolean correct : new boolean[] {true, false}) {
        Round round = new Round(a.current, SMART, batch.items, false, 1, "", 0);
        round.pos = 2;
        a.session = round;
        a.store.save(round);
        a.quiz(false);
        measure(780, 1688);
        hit(correct ? "正确" : "错误");
        String title = correct ? "回答正确" : "回答错误";
        for (int width : new int[] {720, 780}) {
          measure(width, 1688);
          View back = ((ViewGroup) a.fixedTop.getChildAt(0)).getChildAt(0);
          assertEquals("保存并退出", back.getContentDescription());
          checkGlass(back);
          checkGlass(glassParent(title));
          View status = glassParent("查看解析  ↓");
          checkGlass(status);
          assertTrue(status.getContentDescription().toString().startsWith(title));
          assertEquals(
              correct ? a.good : a.bad, ((TextView) byText(a.root, title)).getCurrentTextColor());
        }
        assertTrue(glassParent("查看解析  ↓").performClick());
        assertEquals(correct, round.picks[2] == q.answer);
      }
    }
    assertEquals(2, a.store.get(q.id).errors);
    View result = glassParent("回答错误");
    result.layout(0, 0, 720, 5000);
    assertEquals(View.LAYER_TYPE_NONE, result.getLayerType());
    result.layout(0, 0, 720, 300);
    assertEquals(View.LAYER_TYPE_SOFTWARE, result.getLayerType());
  }

  private void selectFilter(String field, int index) {
    hit(field);
    android.app.AlertDialog dialog =
        org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
    assertTrue(dialog.isShowing());
    ListView list = dialog.getListView();
    assertTrue(list.performItemClick(list.getAdapter().getView(index, null, list), index, index));
    assertFalse(dialog.isShowing());
  }

  @Test
  public void modeComesFromHomeAndSurvivesFilters() throws Exception {
    initSample();
    hit("随机刷题");
    hit("50");
    selectFilter("分类", 1);
    selectFilter("题型", 3);
    measure(780, 1688);
    assertFalse(a.setupCat.isEmpty());
    assertEquals(3, a.setupType);
    assertNotNull(byText(a.root, "混入旧错题"));
    findFields(a.body);
    assertEquals("50", edits.get(0).getText().toString());
    ViewGroup heading = (ViewGroup) byText(a.root, "随机刷题").getParent();
    assertFalse(heading.isClickable());
    assertFalse(heading.performClick());
    assertEquals(3, heading.getChildCount()); // Icon, spacing and title only.
    a.onBackPressed();
    hit("模拟考试");
    assertNotNull(byText(a.root, "考试时长（分钟）"));
    assertNull(byText(a.root, "混入旧错题"));
  }

  private Round playSample(Import.Batch batch, int mode, int index) {
    Round r = new Round(a.current, mode, batch.items, false, 10, "", 0);
    r.pos = index;
    a.session = r;
    a.store.save(r);
    a.quiz(false);
    measure(780, 1688);
    return r;
  }

  private void elapse(long ms) {
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms));
  }

  @Test
  public void correctAnswersAdvanceOnceAfterFeedback() throws Exception {
    Import.Batch batch = initSample();
    Round r = playSample(batch, SMART, 0);
    int[] top = bounds(a.fixedTop), bottom = bounds(a.fixedBottom);
    hit("水星");
    assertTrue(r.locked[0]);
    assertNotNull(byText(a.root, "回答正确"));
    assertNotNull(byText(a.root, "1 秒后跳转"));
    assertEquals(1, a.store.stat(a.current).tries);
    elapse(999);
    assertEquals(0, r.pos);
    elapse(1);
    measure(780, 1688);
    assertEquals(1, r.pos);
    assertEquals(1, a.store.round(a.current).pos);
    assertArrayEquals(top, bounds(a.fixedTop));
    assertArrayEquals(bottom, bounds(a.fixedBottom));
    hit("2");
    hit("6");
    elapse(1500);
    assertFalse(r.locked[1]);
    assertEquals(1, r.pos);
    hit("提交答案");
    assertNotNull(byText(a.root, "回答正确"));
    elapse(1000);
    assertEquals(2, r.pos);
    hit("错误");
    elapse(3000);
    assertEquals(2, r.pos);
    assertNotNull(byText(a.root, "回答错误"));
    assertEquals(3, a.store.stat(a.current).tries);
    assertEquals(1, a.store.stat(a.current).errors);
    assertEquals(1, a.store.stat(a.current).weak);
  }

  @Test
  public void immediateModeCommitsBeforeLeavingAndStopsOnLast() throws Exception {
    Import.Batch batch = initSample();
    hit("练习设置");
    hit("立即");
    assertEquals(0, AdvanceSettings.delay(a.prefs));
    Round r = playSample(batch, ORDER, 0);
    View old = byText(a.root, "水星");
    int generation = a.activityToken;
    hit("水星");
    assertEquals(1, r.pos);
    assertEquals(1, a.store.round(a.current).pos);
    assertTrue(a.store.round(a.current).locked[0]);
    assertNull(byText(a.root, "回答正确"));
    assertEquals(1f, a.body.getAlpha(), 0f);
    old.performClick();
    a.submit(batch.items.get(0), generation);
    assertEquals(1, a.store.stat(a.current).tries);
    hit("2");
    hit("6");
    assertEquals(1, r.pos);
    hit("提交答案");
    assertEquals(2, r.pos);
    hit("正确");
    assertEquals(3, r.pos);
    assertEquals(3, a.store.stat(a.current).tries);
    hit("太阳");
    assertEquals(3, r.pos);
    assertNotNull(byText(a.root, "回答错误"));
    assertEquals(1, a.store.stat(a.current).errors);
    int last = r.ids.length - 1;
    a.go(last);
    Question q = batch.items.get(last);
    r.picks[last] = q.answer;
    a.submit(q, a.activityToken);
    elapse(3000);
    assertEquals(last, r.pos);
    assertFalse(r.done);
    assertNotNull(byText(a.root, "回答正确"));
    hit("查看本组结果");
    assertTrue(a.store.round(a.current).done);
    assertEquals(5, a.store.stat(a.current).tries);
  }

  @Test
  public void viewingExplanationOrNavigatingStopsTheTimer() throws Exception {
    Import.Batch batch = initSample();
    hit("练习设置");
    hit("0.5 秒");
    Round r = playSample(batch, RANDOM, 0);
    hit("水星");
    measure(780, 1688);
    assertNotNull(byText(a.root, "0.5 秒后跳转"));
    int[] next = bounds(byText(a.root, "下一题"));
    int[] top = bounds(a.fixedTop), bottom = bounds(a.fixedBottom);
    hit("查看解析  ↓");
    measure(780, 1688);
    assertNotNull(byText(a.root, "点击继续"));
    assertArrayEquals(next, bounds(byText(a.root, "下一题")));
    assertArrayEquals(top, bounds(a.fixedTop));
    assertArrayEquals(bottom, bounds(a.fixedBottom));
    elapse(1000);
    assertEquals(0, r.pos);
    hit("下一题");
    hit("2");
    hit("6");
    hit("提交答案");
    elapse(400);
    hit("下一题");
    elapse(1000);
    assertEquals(2, r.pos);
    hit("正确");
    hit("上一题");
    elapse(1000);
    assertEquals(1, r.pos);
    hit("下一题");
    elapse(1000);
    assertEquals(2, r.pos);
    assertNull(byText(a.root, "0.5 秒后跳转"));
    assertEquals(3, a.store.stat(a.current).tries);
  }

  @Test
  public void touchExitAndPauseCannotSkipAQuestion() throws Exception {
    Import.Batch batch = initSample();
    Round r = playSample(batch, WRONG, 0);
    hit("水星");
    elapse(950);
    long now = android.os.SystemClock.uptimeMillis();
    MotionEvent touch = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 6, 6, 0);
    a.dispatchTouchEvent(touch);
    touch.setAction(MotionEvent.ACTION_CANCEL);
    a.dispatchTouchEvent(touch);
    touch.recycle();
    elapse(2000);
    assertEquals(0, r.pos);
    r = playSample(batch, FAV, 2);
    hit("正确");
    hit("保存并退出");
    a.resumeRound();
    elapse(2000);
    assertEquals(2, a.session.pos);
    assertTrue(a.session.locked[2]);
    assertEquals(2, a.store.stat(a.current).tries);
    r = playSample(batch, RANDOM, 0);
    hit("水星");
    a.onPause();
    elapse(2000);
    assertEquals(0, r.pos);
    assertEquals(0, a.store.round(a.current).pos);
    assertEquals(3, a.store.stat(a.current).tries);
  }

  @Test
  public void customSecondsAndOffAreSharedAcrossSettings() throws Exception {
    Import.Batch batch = initSample();
    assertEquals(1000, AdvanceSettings.delay(a.prefs));
    a.tab(3);
    hit("自定义");
    elapse(0);
    android.app.AlertDialog dialog =
        org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
    edits.clear();
    findFields(dialog.getWindow().getDecorView());
    assertEquals(1, edits.size());
    EditText field = edits.get(0);
    field.setText("60.01");
    dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
    assertTrue(dialog.isShowing());
    assertNotNull(field.getError());
    assertEquals(1000, AdvanceSettings.delay(a.prefs));
    field.setText("1.25");
    dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
    assertFalse(dialog.isShowing());
    assertEquals(1250, AdvanceSettings.delay(a.prefs));
    a.config(RANDOM, "", 0);
    assertTrue(byText(a.root, "1.25 秒").isSelected());
    hit("答对后自动下一题");
    assertEquals(-1, AdvanceSettings.delay(a.prefs));
    Round r = playSample(batch, SMART, 0);
    hit("水星");
    elapse(3000);
    assertEquals(0, r.pos);
    a.tab(3);
    hit("答对后自动下一题");
    assertEquals(1250, AdvanceSettings.delay(a.prefs));
    r = playSample(batch, SMART, 2);
    hit("正确");
    long due = android.os.SystemClock.uptimeMillis() + 1250;
    assertNotNull(byText(a.root, "1.25 秒后跳转"));
    elapse(250);
    assertNotNull(byText(a.root, "1 秒后跳转"));
    // Rendering the updated label can advance Robolectric's clock by a frame.
    // Sample on the main queue immediately before and at the original deadline.
    int[] positions = {-1, -1};
    a.handler.postAtTime(() -> positions[0] = a.session.pos, due - 1);
    a.handler.postAtTime(() -> positions[1] = a.session.pos, due);
    elapse(due - android.os.SystemClock.uptimeMillis());
    assertArrayEquals(new int[] {2, 3}, positions);
    assertEquals(3, r.pos);
    a.config(EXAM, "", 0);
    assertNull(byText(a.root, "答对后自动下一题"));
    a.config(STUDY, "", 0);
    assertNull(byText(a.root, "答对后自动下一题"));
    r = playSample(batch, STUDY, 0);
    elapse(3000);
    assertEquals(0, r.pos);
    assertNotNull(byText(a.root, "参考答案"));
    r = playSample(batch, EXAM, 0);
    hit("水星");
    elapse(3000);
    assertEquals(0, r.pos);
    assertFalse(r.locked[0]);
    assertNull(byText(a.root, "回答正确"));
  }

  @Test
  public void secondsParsing() {
    assertEquals(0, AdvanceSettings.parseMillis("0"));
    assertEquals(50, AdvanceSettings.parseMillis(".05"));
    assertEquals(250, AdvanceSettings.parseMillis("0,25"));
    assertEquals(60000, AdvanceSettings.parseMillis("60.00"));
    for (String invalid : new String[] {"", ".", "-1", "0.001", "60.01", "1e2", "NaN", "9999999"})
      assertEquals(invalid, -1, AdvanceSettings.parseMillis(invalid));
  }

  Bitmap drawCard(ChoiceCard card, int width) {
    card.measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    card.layout(0, 0, width, card.getMeasuredHeight());
    Bitmap b = Bitmap.createBitmap(width, card.getHeight(), Bitmap.Config.ARGB_8888);
    card.draw(new Canvas(b));
    return b;
  }

  @Test
  public void choiceCardHasNoInnerBand() throws Exception {
    initSample();
    int count = 0;
    for (int theme : new int[] {1, 2}) {
      a.prefs.edit().putInt("theme", theme).apply();
      a.colors();
      for (int w : new int[] {560, 636, 700, 1050})
        for (int color : new int[] {0, a.blue, a.good, a.bad}) {
          ChoiceCard card = new ChoiceCard(a, 1, "项目说明", color == a.blue, false);
          card.state(color, color == a.bad, color != 0);
          Bitmap image = drawCard(card, w);
          int h = image.getHeight();
          assertEquals(View.LAYER_TYPE_SOFTWARE, card.getLayerType());
          assertNull(card.getOutlineProvider());
          assertEquals(0, card.getElevation(), 0f);
          assertNull(card.getBackground());
          assertEquals(0, Color.alpha(image.getPixel(0, 0)));
          int flat = image.getPixel(w / 2, a.d(6));
          assertTrue(Color.alpha(flat) > 0 && Color.alpha(flat) < 255);
          // Between the last glyph and the mark there is only the glass. Scan its
          // full height, including both sides of the former 21 dp shadow boundary.
          int[] px = new int[w * h];
          image.getPixels(px, 0, w, 0, 0, w, h);
          for (int y = a.d(3); y < h - a.d(3); y++)
            for (int x = a.d(140); x < w - a.d(38); x++) {
              if (px[y * w + x] != flat)
                fail("extra layer at " + x + "," + y + " theme " + theme + " state " + color);
            }
          // Empty glyphs leave the same color across the whole label area.
          ChoiceCard blank = new ChoiceCard(a, 1, "　", color == a.blue, false);
          blank.state(color, color == a.bad, color != 0);
          Bitmap noText = drawCard(blank, w);
          assertEquals(h, noText.getHeight());
          int[] bg = new int[px.length];
          noText.getPixels(bg, 0, w, 0, 0, w, h);
          int letters = 0;
          for (int y = a.d(3); y < h - a.d(3); y++)
            for (int x = a.d(51); x < w - a.d(38); x++) {
              int i = y * w + x;
              if (bg[i] != flat) fail("non-uniform glass at " + x + "," + y);
              if (px[i] != bg[i]) {
                assertTrue(x >= a.d(59) && x < a.d(129));
                letters++;
              }
            }
          assertTrue(letters > 50);
          assertTrue(letters < a.d(65) * a.d(17));
          image.recycle();
          noText.recycle();
          count++;
        }
      ChoiceCard read = new ChoiceCard(a, 2, "连续阅读", false, true);
      Bitmap b = drawCard(read, 636);
      for (int x = a.d(120); x < b.getWidth(); x++)
        for (int y = 0; y < b.getHeight(); y++) assertEquals(0, Color.alpha(b.getPixel(x, y)));
      b.recycle();
    }
    System.out.println(
        "Uniform card fill, no inner band: "
            + count
            + " width, theme and selection combinations. Reader rows transparent.");
  }
}
