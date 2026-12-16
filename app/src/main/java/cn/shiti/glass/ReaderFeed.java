package cn.shiti.glass;

import static cn.shiti.glass.Question.TYPES;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.util.*;

// This adapter has no Round. Only the local reading position and presentation preferences change.
final class ReaderFeed extends BaseAdapter implements AbsListView.OnScrollListener {
  final Dashboard a;
  final long bank;
  final String prefix;
  final ListView feed;
  final ArrayList<String> categories = new ArrayList<>();
  final HashSet<Long> shown = new HashSet<>();
  final LruCache<Long, Question> cache = new LruCache<>(40);
  final TextView catButton, typeButton, modeButton, position;
  final LinearLayout empty;
  List<Question> rows = Collections.emptyList();
  String cat;
  int type;
  boolean stemsOnly;

  ReaderFeed(Dashboard host) {
    a = host;
    bank = a.current;
    prefix = "read." + bank + ".";
    categories.add("全部分类");
    categories.addAll(a.store.categories(bank).keySet());
    cat = a.prefs.getString(prefix + "cat", "");
    if (!categories.contains(cat)) cat = "";
    type = a.prefs.getInt(prefix + "type", 0);
    stemsOnly = a.prefs.getBoolean("stemsOnly", false);
    LinearLayout header = a.head("纯看题", a.back);
    modeButton = a.add(header, a.link("", this::toggleOptions), a.W, a.W, 0);
    LinearLayout filters = a.fill(a.fixedTop, a.row(), 10);
    catButton =
        filter(
            filters,
            () ->
                a.choose(
                    "选择分类",
                    categories.toArray(new String[0]),
                    Math.max(0, categories.indexOf(cat)),
                    i -> change(i == 0 ? "" : categories.get(i), type)));
    a.gap(filters, 10);
    typeButton = filter(filters, () -> a.choose("选择题型", TYPES, type, i -> change(cat, i)));

    // ListView virtualises long banks. It is the sole scrolling surface.
    a.frameColumn.removeView(a.scroll);
    a.scroll.removeView(a.body);
    a.frameColumn.addView(a.body, 1, new LinearLayout.LayoutParams(a.F, 0, 1));
    a.body.setPadding(0, 0, 0, 0);
    a.body.setClipChildren(true);
    a.body.setClipToPadding(true);
    feed = new ListView(a);
    feed.setDivider(null);
    feed.setDividerHeight(0);
    feed.setSelector(new ColorDrawable(Color.TRANSPARENT));
    feed.setCacheColorHint(Color.TRANSPARENT);
    feed.setOverScrollMode(View.OVER_SCROLL_NEVER);
    feed.setVerticalScrollBarEnabled(false);
    feed.setItemsCanFocus(true);
    a.add(a.body, feed, a.F, a.F, 0);
    empty = a.fill(a.body, a.col(), 0);
    a.pad(empty, 24, 24);
    a.fill(empty, a.center(a.title("当前范围没有题目")), 18);
    a.secondary(empty, "查看全部题目", 18, () -> change("", 0));
    feed.setEmptyView(empty);
    feed.setAdapter(this);
    LinearLayout dock = a.fill(a.fixedBottom, a.glass(a.row(), 26, false), 0);
    a.pad(dock, 16, 5);
    a.add(dock, a.glyph("eye", a.blue), 20, 20, 0);
    a.gap(dock, 9);
    position = a.flex(dock, a.one(a.txt("", 14, a.ink, true)), a.W);
    a.add(dock, a.link("跳转题号", this::jump), a.W, a.W, 0);
    feed.setOnScrollListener(this);
    load();
  }

  TextView filter(LinearLayout parent, Runnable action) {
    LinearLayout wrap = a.flex(parent, a.glass(a.row(), 20, false), 40);
    a.pad(wrap, 13, 0);
    TextView text = a.flex(wrap, a.one(a.txt("", 14, a.ink, true)), a.W);
    a.add(wrap, a.glyph("down", a.sub), 17, 17, 0);
    a.tap(wrap, action);
    return text;
  }

  String anchorKey() {
    return prefix + type + "." + cat + ".";
  }

  void remember() {
    if (getCount() == 0 || feed.getChildCount() == 0) return;
    int at = feed.getFirstVisiblePosition();
    if (at < 0 || at >= getCount()) return;
    String key = anchorKey();
    a.prefs
        .edit()
        .putLong(key + "id", getItemId(at))
        .putInt(key + "offset", feed.getChildAt(0).getTop())
        .putBoolean(key + "compact", stemsOnly)
        .apply();
  }

  void change(String newCat, int newType) {
    remember();
    cat = newCat;
    type = newType;
    a.prefs.edit().putString(prefix + "cat", cat).putInt(prefix + "type", type).apply();
    load();
  }

  void load() {
    catButton.setText(cat.isEmpty() ? "全部分类" : cat);
    typeButton.setText(TYPES[type]);
    modeButton.setText(stemsOnly ? "显示选项" : "仅看题干");
    rows = a.store.list(bank, 0, cat, type, "", 0, 0, true);
    shown.clear();
    String key = anchorKey();
    long saved = a.prefs.getLong(key + "id", -1);
    int index = 0;
    for (int i = 0; i < getCount(); i++)
      if (getItemId(i) == saved) {
        index = i;
        break;
      }
    notifyDataSetChanged();
    int offset =
        a.prefs.getBoolean(key + "compact", false) == stemsOnly
            ? a.prefs.getInt(key + "offset", 0)
            : 0;
    if (getCount() != 0) feed.setSelectionFromTop(index, Math.max(-a.d(120), Math.min(0, offset)));
    position.setText(getCount() == 0 ? "暂无题目" : (index + 1) + " / " + getCount() + " 题");
  }

  void toggleOptions() {
    int at = Math.max(0, feed.getFirstVisiblePosition());
    stemsOnly = !stemsOnly;
    a.prefs.edit().putBoolean("stemsOnly", stemsOnly).apply();
    modeButton.setText(stemsOnly ? "显示选项" : "仅看题干");
    shown.clear();
    notifyDataSetChanged();
    if (getCount() > 0) feed.setSelectionFromTop(at, 0);
  }

  void jump() {
    if (getCount() == 0) {
      a.toast("请先选择有题目的分类");
      return;
    }
    EditText input = a.input("1 至 " + getCount(), "", false);
    input.setInputType(InputType.TYPE_CLASS_NUMBER);
    LinearLayout pad = a.col();
    a.pad(pad, 22, 10);
    a.fill(pad, input, 0);
    AlertDialog d =
        a.dialog("跳转题号")
            .setView(pad)
            .setPositiveButton("跳转", null)
            .setNegativeButton("取消", null)
            .show();
    d.getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              int n = 0;
              try {
                n = Integer.parseInt(input.getText().toString().trim());
              } catch (NumberFormatException ignored) {
              }
              if (n < 1 || n > getCount()) {
                input.setError("请填写 1 至 " + getCount());
                return;
              }
              d.dismiss();
              feed.setSelectionFromTop(n - 1, 0);
            });
  }

  @Override
  public int getCount() {
    return rows.size();
  }

  @Override
  public boolean hasStableIds() {
    return true;
  }

  @Override
  public long getItemId(int i) {
    return rows.get(i).id;
  }

  @Override
  public Question getItem(int i) {
    long id = getItemId(i);
    Question q = cache.get(id);
    if (q == null) {
      q = a.store.get(id);
      cache.put(id, q);
    }
    return q;
  }

  @Override
  public boolean areAllItemsEnabled() {
    return false;
  }

  @Override
  public boolean isEnabled(int i) {
    return false;
  }

  @Override
  public View getView(int pos, View recycled, ViewGroup parent) {
    Question q = getItem(pos);
    LinearLayout box = recycled == null ? a.col() : (LinearLayout) recycled;
    box.removeAllViews();
    box.setPadding(a.d(20), a.d(6), a.d(20), a.d(7));
    LinearLayout card = a.card(box, 0);
    card.setElevation(0);
    card.setOutlineProvider(null);
    card.setPadding(a.d(17), a.d(16), a.d(17), a.d(10));
    LinearLayout top = a.fill(card, a.row(), 0);
    a.add(top, a.chip(TYPES[q.type] + "题", a.blue), a.W, a.W, 0);
    a.gap(top, 9);
    a.flex(top, a.one(a.small(q.cat)), a.W);
    a.add(top, a.txt("第 " + (pos + 1) + " 题", 13, a.sub, true), a.W, a.W, 0);
    TextView stem = a.fill(card, a.txt(q.stem, 18, a.ink, true), 13);
    stem.setLineSpacing(a.d(5), 1);
    if (!stemsOnly)
      for (int i = 0; i < q.opts.length; i++) {
        a.fill(card, new ChoiceCard(a, i, q.opts[i], q.type == 2, true), i == 0 ? 15 : 10);
      }
    a.divider(card, 14, 0);
    LinearLayout details = a.fill(card, a.col(), 0);
    TextView reveal = a.fill(card, a.center(a.txt("", 14, a.blue, true)), 2);
    reveal.setMinHeight(a.d(37));
    Runnable render =
        () -> {
          boolean open = shown.contains(q.id);
          details.removeAllViews();
          reveal.setText(open ? "收起答案" : "查看答案");
          if (open) {
            a.fill(
                details,
                a.txt(
                    "答案  "
                        + q.letters(q.answer, q.order(false, null))
                        + "    "
                        + q.chosen(q.answer),
                    15,
                    a.good,
                    true),
                13);
            if (!q.extra.isEmpty()) a.fill(details, a.txt(q.extra, 15, a.ink, false), 9);
          }
        };
    render.run();
    a.tap(
        reveal,
        () -> {
          if (!shown.add(q.id)) shown.remove(q.id);
          render.run();
        });
    return box;
  }

  @Override
  public void onScrollStateChanged(AbsListView view, int state) {
    if (state == SCROLL_STATE_IDLE && a.reader == this) remember();
  }

  @Override
  public void onScroll(AbsListView v, int first, int visible, int total) {
    if (total == 0 || visible == 0 || first >= total) return;
    int end = Math.min(total, first + visible);
    position.setText((first + 1) + (end > first + 1 ? " – " + end : "") + " / " + total + " 题");
  }
}
