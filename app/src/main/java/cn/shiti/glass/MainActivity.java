package cn.shiti.glass;

import static cn.shiti.glass.Question.*;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import java.util.*;
import java.util.function.IntConsumer;

public final class MainActivity extends Exchange {
  static final String[] modeIcons = {
    "spark", "shuffle", "order", "wrong", "exam", "study", "star", "play"
  };
  static final String[] modeNotes = {
    "优先新题，按错次和上次练习时间穿插旧错题。",
    "先随机抽取未刷过的题，按设置混入待巩固题。",
    "从上次的位置按原表顺序继续，到末尾后从头开始。",
    "只抽取待巩固题。连续答对 3 次后移到已掌握。",
    "按题库随机抽题，交卷后统一判分。离开页面仍会计时。",
    "直接显示答案和解析，浏览不计入作答次数。",
    "只从收藏中抽取题目。",
    "重新练习这道题。"
  };
  int setupType;
  String setupCat;

  void config(int mode, String cat, int type) {
    setupCat = cat;
    setupType = type;
    renderConfig(mode, amount(), mix(), prefs.getInt("minutes", 30));
  }

  int number(EditText e, int fallback) {
    try {
      return Integer.parseInt(e.getText().toString().trim());
    } catch (Exception err) {
      return fallback;
    }
  }

  EditText numberField(LinearLayout row, int val) {
    EditText edit = input("数量", "" + val, false);
    edit.setInputType(InputType.TYPE_CLASS_NUMBER);
    edit.setHorizontallyScrolling(false);
    edit.setGravity(Gravity.CENTER);
    edit.setText("" + val);
    return add(row, edit, 86, 47, 0);
  }

  void renderConfig(int mode, int size, int ratio, int minutes) {
    page(-1, () -> tab(0), true);
    head("练习设置", back);
    LinearLayout h = hero(body, 11);
    pad(h, 18, 14);
    LinearLayout line = fill(h, row(), 0);
    add(line, badge(modeIcons[mode], blue), 43, 43, 0);
    gap(line, 11);
    flex(line, title(MODES[mode]), W);
    fill(h, txt(modeNotes[mode], 14, sub, false), 10);
    LinearLayout options = card(body, 12);
    pad(options, 17, 12);
    LinearLayout countRow = fill(options, row(), 0);
    flex(countRow, txt("每组题数", 16, ink, true), W);
    EditText num = numberField(countRow, size);
    LinearLayout presets = fill(options, row(), 5);
    for (int n : new int[] {5, 10, 20, 50, 100})
      flex(presets, link("" + n, () -> num.setText("" + n)), W);
    divider(options, 5, 4);
    LinearLayout chooseCat =
        item(options, "grid", "分类", setupCat.isEmpty() ? "全部分类" : setupCat, blue, 1, () -> {});
    LinearLayout chooseType = item(options, "book", "题型", TYPES[setupType], blue, 6, () -> {});
    LinearLayout timing = fill(options, row(), 8);
    flex(timing, txt("考试时长（分钟）", 15, ink, true), W);
    EditText min = numberField(timing, minutes);
    timing.setVisibility(mode == EXAM ? View.VISIBLE : View.GONE);
    SeekBar slider = new SeekBar(this);
    slider.setMax(20);
    slider.setProgress(ratio / 5);
    if (mode == SMART || mode == RANDOM) {
      divider(options, 6, 10);
      LinearLayout range = fill(options, row(), 0);
      flex(range, txt("混入旧错题", 16, ink, true), W);
      TextView pct = add(range, txt(ratio + "%", 16, blue, true), W, W, 0);
      slider.setContentDescription("混入旧错题百分比");
      fill(options, slider, 5);
      slider.setMinimumHeight(d(36));
      slider.setOnSeekBarChangeListener(
          new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int n, boolean user) {
              pct.setText((n * 5) + "%");
            }

            public void onStartTrackingTouch(SeekBar s) {}

            public void onStopTrackingTouch(SeekBar s) {}
          });
      fill(options, small("每组内不重复。题量不足时，优先用其他可选题补足。"), 4);
    }
    divider(options, 10, 2);
    toggle(options, "打乱选项顺序", "shuffle", false);
    if (mode != EXAM && mode != STUDY) AdvanceSettings.addTo(this, options);
    Runnable render =
        () -> renderConfig(mode, number(num, size), slider.getProgress() * 5, number(min, minutes));
    tap(
        chooseCat,
        () -> {
          ArrayList<String> names = new ArrayList<>();
          names.add("全部分类");
          names.addAll(store.categories(current).keySet());
          choose(
              "选择分类",
              names.toArray(new String[0]),
              setupCat.isEmpty() ? 0 : names.indexOf(setupCat),
              i -> {
                setupCat = i == 0 ? "" : names.get(i);
                render.run();
              });
        });
    tap(
        chooseType,
        () ->
            choose(
                "选择题型",
                TYPES,
                setupType,
                i -> {
                  setupType = i;
                  render.run();
                }));
    int available =
        store
            .list(
                current,
                mode == WRONG ? 1 : mode == FAV ? 3 : 0,
                setupCat,
                setupType,
                "",
                0,
                0,
                true)
            .size();
    fill(body, center(small("当前范围共 " + available + " 题，每组最多 500 题")), 15);
    Runnable save =
        () ->
            prefs
                .edit()
                .putInt("amount", number(num, size))
                .putInt("mix", slider.getProgress() * 5)
                .putInt("minutes", number(min, minutes))
                .apply();
    primary(
        body,
        "开始" + (mode == EXAM ? "考试" : "练习"),
        "play",
        13,
        () -> {
          if (number(num, 0) < 1 || number(num, 0) > 500) {
            num.setError("填写 1 至 500");
            return;
          }
          if (mode == EXAM && (number(min, 0) < 1 || number(min, 0) > 300)) {
            min.setError("填写 1 至 300");
            return;
          }
          if (available == 0) {
            toast("此范围暂无题目，请更换分类或题型");
            return;
          }
          save.run();
          start(
              mode,
              number(num, size),
              slider.getProgress() * 5,
              number(min, minutes),
              setupCat,
              setupType,
              0);
        });
    fill(
        body,
        link(
            "只保存题量和偏好",
            () -> {
              if (number(num, 0) < 1 || number(num, 0) > 500) {
                num.setError("填写 1 至 500");
                return;
              }
              if (number(min, 0) < 1 || number(min, 0) > 300) {
                min.setError("填写 1 至 300");
                return;
              }
              save.run();
              tab(0);
              toast("练习偏好已保存");
            }),
        6);
  }

  void start(int mode, int size, int ratio, int minutes, String cat, int type, long single) {
    Round old = store.round(current);
    if (old != null && !old.done) {
      if (old.mode == EXAM && old.end <= System.currentTimeMillis()) {
        session = old;
        finishExam();
        return;
      }
      confirm(
          "开始新一组？",
          "当前有未完成的" + MODES[old.mode] + "。开始新一组会替换断点，已提交的作答记录会保留。",
          "开始新一组",
          () -> begin(mode, size, ratio, minutes, cat, type, single));
      return;
    }
    begin(mode, size, ratio, minutes, cat, type, single);
  }

  void begin(int mode, int size, int ratio, int minutes, String cat, int type, long single) {
    final long bank = current;
    boolean shuffle = prefs.getBoolean("shuffle", false);
    work(
        "正在准备题目…",
        () -> {
          List<Question> pool =
              mode == ONE
                  ? Collections.singletonList(store.get(single))
                  : store.list(
                      bank, mode == WRONG ? 1 : mode == FAV ? 3 : 0, cat, type, "", 0, 0, true);
          List<Question> picked;
          if (mode == ORDER || mode == STUDY) {
            int last = store.pointer(bank, mode);
            int index = 0;
            while (index < pool.size() && pool.get(index).id <= last) index++;
            if (index >= pool.size()) index = 0;
            picked = pool.subList(index, Math.min(index + size, pool.size()));
          } else
            picked =
                Question.pick(pool, mode, size, ratio, new Random(), System.currentTimeMillis());
          if (picked.isEmpty()) return null;
          ArrayList<Question> full = new ArrayList<>();
          for (Question q : picked) full.add(store.get(q.id));
          Round a = new Round(bank, mode, full, shuffle, minutes, cat, type);
          store.save(a);
          return a;
        },
        r -> {
          if (r == null) {
            toast("此范围暂无可练习题目");
            return;
          }
          session = r;
          quiz(true);
        });
  }

  void resumeRound() {
    session = store.round(current);
    if (session == null) {
      tab(0);
      return;
    }
    if (session.done) {
      summary();
      return;
    }
    quiz(true);
  }

  void exit() {
    store.save(session);
    tab(0);
  }

  void quiz(boolean animate) {
    final Round r = session;
    if (r == null) {
      tab(0);
      return;
    }
    if (r.done) {
      summary();
      return;
    }
    boolean exam = r.mode == EXAM, study = r.mode == STUDY;
    if (exam && r.end <= System.currentTimeMillis()) {
      finishExam();
      return;
    }
    int at = r.pos;
    Question q = store.get(r.ids[at]);
    if (q == null) {
      tab(0);
      return;
    }
    fixedPage(this::exit, animate);
    playing = true;
    int generation = activityToken;
    boolean locked = r.locked[at] || study;
    LinearLayout header = fill(fixedTop, row(), 2);
    add(header, icon("back", "保存并退出", this::exit), 43, 43, 0);
    gap(header, 8);
    LinearLayout center = flex(header, col(), W);
    fill(center, center(one(txt(MODES[r.mode], 18, ink, true))), 0);
    if (exam) {
      TextView tick = fill(center, center(txt("", 13, blue, true)), 3);
      countdown(tick, timerToken);
    } else fill(center, center(small((at + 1) + " / " + r.ids.length)), 3);
    FrameLayout fav =
        add(
            header,
            icon(q.star ? "starred" : "star", q.star ? "取消收藏" : "收藏题目", () -> {}),
            43,
            43,
            0);
    tap(
        fav,
        () -> {
          store.star(q);
          Glyph star = (Glyph) fav.getChildAt(0);
          star.name = q.star ? "starred" : "star";
          star.ink = q.star ? amber : ink;
          star.invalidate();
          fav.setContentDescription(q.star ? "取消收藏" : "收藏题目");
          if (motion) {
            star.setScaleX(.48f);
            star.setScaleY(.48f);
            star.animate()
                .scaleX(1)
                .scaleY(1)
                .setDuration(320)
                .setInterpolator(new OvershootInterpolator(2))
                .start();
          }
        });
    FrameLayout line = add(fixedTop, new FrameLayout(this), F, 5, 14);
    line.setBackground(shape(Optics.alpha(sub, 37), 4, 0));
    View bar = new View(this);
    bar.setBackground(shape(0xff3975fa, 5, 0));
    line.addView(bar, new FrameLayout.LayoutParams(F, F));
    bar.setPivotX(0);
    bar.setScaleX((at + 1f) / r.ids.length);
    if (motion && animate) {
      bar.setScaleX(at / (float) r.ids.length);
      bar.animate().scaleX((at + 1f) / r.ids.length).setDuration(340).start();
    }
    LinearLayout question = hero(body, 4);
    LinearLayout meta = fill(question, row(), 0);
    add(meta, chip(TYPES[q.type] + "题", blue), W, W, 0);
    gap(meta, 8);
    flex(meta, one(small(q.cat)), W);
    TextView mistakes =
        add(
            meta,
            txt(
                exam ? (at + 1) + " / " + r.ids.length : "答错 " + q.errors + " 次",
                12,
                exam ? sub : bad,
                true),
            W,
            W,
            0);
    if (!exam && q.errors == 0) mistakes.setVisibility(View.GONE);
    TextView stem = fill(question, txt(q.stem, 19, ink, true), 15);
    stem.setLineSpacing(d(6), 1);
    stem.setTextIsSelectable(true);
    if (q.type == 2) fill(question, small("可选择多项，选全才算正确"), 13);
    String order = r.orders[at];
    final ChoiceCard[] options = new ChoiceCard[q.opts.length];
    final LinearLayout action = add(fixedBottom, row(), F, 56, 0);
    final LinearLayout links = fill(fixedBottom, row(), 3);
    TextView sheet = exam ? flex(links, link("", this::answerSheet), W) : null;
    if (exam) flex(links, link("提前交卷", this::confirmExam), W);
    else {
      if (at > 0) flex(links, link("上一题", () -> go(at - 1)), W);
      flex(links, link("保存并退出", this::exit), W);
    }
    for (int i = 0; i < q.opts.length; i++) {
      int real = order.charAt(i) - 'A';
      options[i] =
          fill(body, new ChoiceCard(this, i, q.opts[real], q.type == 2, false), i == 0 ? 15 : 11);
    }
    Runnable refresh =
        () -> {
          boolean revealed = r.locked[at] || study;
          for (int i = 0; i < options.length; i++) {
            int real = order.charAt(i) - 'A';
            int bit = 1 << real;
            boolean picked = (r.picks[at] & bit) != 0, correct = (q.answer & bit) != 0;
            int tint = revealed ? (correct ? good : picked ? bad : 0) : (picked ? blue : 0);
            ChoiceCard opt = options[i];
            opt.state(tint, revealed && !correct && picked, picked);
            opt.setContentDescription(
                (char) ('A' + i)
                    + " "
                    + q.opts[real]
                    + (revealed ? (correct ? " 正确选项" : picked ? " 错误选项" : "") : "")
                    + (picked ? " 已选" : revealed ? "" : " 未选"));
            if (revealed) {
              opt.setOnTouchListener(null);
              opt.setOnClickListener(null);
              opt.setClickable(false);
              opt.setFocusable(false);
              opt.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            }
          }
          if (exam) sheet.setText("答题卡  " + r.count() + " / " + r.ids.length);
        };
    if (!locked) {
      for (int j = 0; j < options.length; j++) {
        int index = j, bit = 1 << (order.charAt(j) - 'A');
        tap(
            options[j],
            () -> {
              if (generation != activityToken || r.locked[at]) return;
              if (exam && System.currentTimeMillis() >= r.end) {
                finishExam();
                return;
              }
              r.picks[at] = q.type == 2 ? r.picks[at] ^ bit : bit;
              if (!exam && q.type != 2) submit(q, generation);
              else {
                refresh.run();
                store.save(r);
                if (prefs.getBoolean("haptic", true))
                  options[index].performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
              }
            });
      }
    }
    // Reuse the question, scroll container, header and footer on submit.
    // Appending below the choices does not move any existing content.
    revealAnswer =
        delay -> {
          if (generation != activityToken || session != r || r.pos != at) return;
          if (delay == 0) {
            go(at + 1, false);
            return;
          }
          refresh.run();
          Question updated = store.get(q.id);
          if (!exam && updated.errors > 0) {
            mistakes.setText("答错 " + updated.errors + " 次");
            mistakes.setVisibility(View.VISIBLE);
          }
          showAnswer(body, updated, r.picks[at], order, study);
          View panel = body.getChildAt(body.getChildCount() - 1);
          action.removeAllViews();
          if (!study) {
            boolean ok = r.picks[at] == q.answer;
            int color = ok ? good : bad;
            LinearLayout result = flex(action, Optics.singleLayer(glass(row(), 23, false)), 52);
            result.setGravity(Gravity.CENTER);
            pad(result, 8, 0);
            add(result, glyph(ok ? "check" : "x", color), 20, 20, 0);
            gap(result, 6);
            LinearLayout status = add(result, col(), W, W, 0);
            fill(
                status,
                one(txt((ok ? "答对了  " : "应选  ") + q.letters(q.answer, order), 14, color, true)),
                0);
            fill(status, txt("查看解析  ↓", 12, sub, false), 2);
            result.setContentDescription(
                (ok ? "回答正确" : "回答错误") + "，正确答案 " + q.letters(q.answer, order) + "，查看解析");
            result.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            tap(
                result,
                () -> {
                  if (generation != activityToken) return;
                  cancelAdvance();
                  int y = Math.max(0, panel.getTop() - d(6));
                  if (motion) scroll.smoothScrollTo(0, y);
                  else scroll.scrollTo(0, y);
                });
            gap(action, 12);
          }
          TextView remaining = delay > 0 ? center(one(txt("", 11, 0xffeef6ff, false))) : null;
          flex(
              action,
              button(
                  at + 1 == r.ids.length ? "查看本组结果" : "下一题",
                  "arrow",
                  true,
                  remaining,
                  () -> {
                    if (generation != activityToken) return;
                    if (study) store.commit(r, false);
                    if (at + 1 == r.ids.length) {
                      r.done = true;
                      store.save(r);
                      summary();
                    } else go(at + 1);
                  }),
              52);
          if (remaining != null) {
            pending = new PendingAdvance(remaining, delay);
            pending.run();
          }
        };
    // Restoring a saved answer or revisiting a question never restarts the timer.
    if (locked) revealAnswer.accept(-1);
    else {
      refresh.run();
      if (exam) {
        if (at > 0) {
          flex(action, button("上一题", "", false, () -> go(at - 1)), 52);
          gap(action, 12);
        }
        flex(
            action,
            button(
                at + 1 == r.ids.length ? "交卷" : "下一题",
                "",
                true,
                () -> {
                  if (at + 1 == r.ids.length) confirmExam();
                  else go(at + 1);
                }),
            52);
      } else if (q.type == 2)
        flex(action, button("提交答案", "check", true, () -> submit(q, generation)), 52);
      else flex(action, center(small("点选答案后自动判题")), 52);
    }
  }

  private IntConsumer revealAnswer;
  private PendingAdvance pending;

  private final class PendingAdvance implements Runnable {
    final Round round = session;
    final int at = round.pos;
    final int generation = activityToken;
    final long deadline;
    final int delay;
    final TextView label;

    PendingAdvance(TextView label, int delay) {
      this.label = label;
      this.delay = delay;
      // Hold the label width as the countdown changes or the user stops it.
      label.setMinWidth(
          (int) Math.ceil(label.getPaint().measureText(AdvanceSettings.seconds(delay) + " 秒后跳转")));
      deadline = SystemClock.uptimeMillis() + delay;
    }

    @Override
    public void run() {
      if (pending != this) return;
      if (generation != activityToken
          || session != round
          || round.pos != at
          || round.done
          || !playing
          || isFinishing()
          || isDestroyed()) {
        cancelAdvance();
        return;
      }
      long now = SystemClock.uptimeMillis();
      if (now >= deadline) {
        pending = null;
        go(at + 1);
        return;
      }
      // Anchor ticks to the deadline so a busy frame cannot lengthen the delay.
      int secondsLeft = (int) ((deadline - now + 999) / 1000);
      label.setText(AdvanceSettings.seconds(Math.min(delay, secondsLeft * 1000)) + " 秒后跳转");
      handler.postAtTime(this, deadline - (secondsLeft - 1) * 1000L);
    }
  }

  private void cancelAdvance() {
    if (pending == null) return;
    handler.removeCallbacks(pending);
    pending.label.setText("点击继续");
    pending = null;
  }

  @Override
  public boolean dispatchTouchEvent(MotionEvent event) {
    // Stop at touch-down, before a scroll or a slower tap can land on the next question.
    if (event.getActionMasked() == MotionEvent.ACTION_DOWN) cancelAdvance();
    return super.dispatchTouchEvent(event);
  }

  @Override
  protected void onPause() {
    cancelAdvance();
    super.onPause();
  }

  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (!hasFocus) cancelAdvance();
  }

  @Override
  void page(int tab, Runnable up, boolean animate) {
    cancelAdvance();
    revealAnswer = null;
    super.page(tab, up, animate);
  }

  void submit(Question q, int token) {
    Round r = session;
    if (activityToken != token
        || r == null
        || r.done
        || r.mode == EXAM
        || r.mode == STUDY
        || r.locked[r.pos]
        || r.ids[r.pos] != q.id) return;
    if (r.picks[r.pos] == 0) {
      toast("请先选择答案");
      return;
    }
    if (prefs.getBoolean("haptic", true))
      body.performHapticFeedback(
          Build.VERSION.SDK_INT >= 30
              ? (r.picks[r.pos] == q.answer
                  ? HapticFeedbackConstants.CONFIRM
                  : HapticFeedbackConstants.REJECT)
              : HapticFeedbackConstants.VIRTUAL_KEY);
    store.commit(r, false);
    boolean canAdvance = r.picks[r.pos] == q.answer && r.pos + 1 < r.ids.length;
    if (revealAnswer != null) revealAnswer.accept(canAdvance ? AdvanceSettings.delay(prefs) : -1);
  }

  void showAnswer(LinearLayout parent, Question q, int pick, String order, boolean study) {
    LinearLayout p = Optics.singleLayer(card(parent, 16));
    boolean ok = q.answer == pick;
    LinearLayout top = fill(p, row(), 0);
    if (!study) {
      add(top, glyph(ok ? "check" : "x", ok ? good : bad), 22, 22, 0);
      gap(top, 6);
    }
    flex(
        top,
        txt(study ? "参考答案" : ok ? "回答正确" : "回答错误", 17, study ? blue : ok ? good : bad, true),
        W);
    if (!study && q.errors > 0)
      add(top, small(q.weak() ? "累计错 " + q.errors + " 次" : "已掌握"), W, W, 0);
    String msg = "正确答案  " + q.letters(q.answer, order);
    if (!study) msg += "      你的答案  " + q.letters(pick, order);
    fill(p, txt(msg, 15, ink, true), 10);
    if (!study && q.weak()) fill(p, small("已加入错题本，连续答对 " + q.streak + " / 3 次"), 8);
    if (!q.extra.isEmpty()) {
      divider(p, 12, 10);
      fill(p, txt(q.extra, 15, ink, false), 0).setTextIsSelectable(true);
    }
    if (!q.note.isEmpty()) fill(p, small(q.note), 9);
    fill(p, small("原表第 " + q.row + " 行"), 9);
  }

  void go(int index) {
    go(index, true);
  }

  private void go(int index, boolean animate) {
    if (index < 0 || index >= session.ids.length) return;
    session.pos = index;
    store.save(session);
    quiz(animate);
  }

  void countdown(TextView tick, int token) {
    if (token != timerToken || isFinishing() || isDestroyed() || session == null || session.done)
      return;
    long s = (session.end - System.currentTimeMillis() + 999) / 1000;
    if (s <= 0) {
      finishExam();
      return;
    }
    tick.setText(String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60));
    if (s < 60) tick.setTextColor(bad);
    handler.postDelayed(() -> countdown(tick, token), 850);
  }

  AlertDialog examDialog;

  void confirmExam() {
    if (session.done) return;
    examDialog =
        dialog("确认交卷？")
            .setMessage(
                "已答 " + session.count() + " 题，还有 " + session.unanswered() + " 题未答。未答题不得分，也不计入累计作答。")
            .setPositiveButton("交卷", (a, b) -> finishExam())
            .setNegativeButton("继续答题", null)
            .show();
  }

  void finishExam() {
    if (examDialog != null) examDialog.dismiss();
    timerToken++;
    if (!session.done) store.commit(session, true);
    summary();
  }

  void answerSheet() {
    fixedPage(() -> quiz(true), true);
    playing = true;
    LinearLayout h = head("答题卡", back);
    TextView time = add(h, txt("", 15, blue, true), W, W, 0);
    fill(body, small("蓝色为已答。点击题号可返回修改。"), 13);
    for (int k = 0; k < session.ids.length; k += 5) {
      LinearLayout row = fill(body, row(), 10);
      for (int j = 0; j < 5; j++) {
        int i = k + j;
        if (j > 0) gap(row, 8);
        if (i >= session.ids.length) {
          flex(row, new Space(this), 44);
          continue;
        }
        boolean set = session.picks[i] != 0;
        TextView t = flex(row, center(txt("" + (i + 1), 15, set ? Color.WHITE : ink, true)), 44);
        t.setBackground(shape(set ? 0xff386bf2 : dark ? 0x805676a1 : 0xcaffffff, 15, 0));
        tap(t, () -> go(i));
      }
    }
    primary(fixedBottom, "交卷", "check", 0, this::confirmExam);
    countdown(time, timerToken);
  }

  void summary() {
    summary(0);
  }

  void summary(int offset) {
    Round r = session;
    page(-1, () -> tab(0), true);
    head("本组结果", back);
    int n = r.ids.length, right = 0, done = 0;
    ArrayList<Integer> missed = new ArrayList<>();
    if (r.mode != STUDY)
      for (int i = 0; i < n; i++) {
        if (r.picks[i] != 0) done++;
        if (r.picks[i] == store.get(r.ids[i]).answer) right++;
        else missed.add(i);
      }
    LinearLayout h = hero(body, 18);
    h.setGravity(Gravity.CENTER_HORIZONTAL);
    if (r.mode == STUDY) {
      add(h, badge("study", blue), 56, 56, 9);
      fill(h, center(title("已浏览 " + n + " 道题")), 16);
      fill(h, center(small("背题不计入作答统计")), 8);
    } else {
      add(h, new Optics.Dial(this, dark, pct(right, n), motion, "正确率"), 135, 135, 0);
      fill(
          h,
          center(
              txt(
                  r.mode == EXAM ? "考试成绩  " + pct(right, n) + " 分" : "正确率  " + pct(right, n) + "%",
                  21,
                  ink,
                  true)),
          8);
      LinearLayout counts = fill(h, row(), 20);
      metric(counts, "" + right, "答对");
      split(counts);
      metric(counts, "" + (done - right), "答错");
      split(counts);
      metric(counts, "" + (n - done), "未答");
    }
    primary(
        body,
        "再练一组",
        "play",
        19,
        () -> {
          if (r.mode == ONE) start(ONE, 1, 0, 0, "", 0, r.ids[0]);
          else start(r.mode, amount(), mix(), prefs.getInt("minutes", 30), r.category, r.type, 0);
        });
    secondary(body, "回到首页", 12, () -> tab(0));
    if (!missed.isEmpty()) {
      label(body, "错题与未答题", 22);
      for (int i : missed.subList(offset, Math.min(offset + 20, missed.size()))) {
        Question q = store.get(r.ids[i]);
        LinearLayout p = card(body, 11);
        fill(p, txt((i + 1) + ".  " + q.stem, 16, ink, true), 0);
        fill(
            p,
            txt(
                "你的答案  "
                    + q.letters(r.picks[i], r.orders[i])
                    + "    正确答案  "
                    + q.letters(q.answer, r.orders[i]),
                14,
                bad,
                false),
            10);
        fill(p, txt(q.chosen(q.answer), 14, good, false), 7);
        tap(p, () -> detail(q, () -> summary(offset)));
      }
      LinearLayout pages = fill(body, row(), 15);
      if (offset > 0) flex(pages, link("上一页", () -> summary(offset - 20)), W);
      if (offset + 20 < missed.size()) flex(pages, link("下一页", () -> summary(offset + 20)), W);
    }
  }
}
