package cn.shiti.glass;

import static android.view.ViewGroup.LayoutParams.*;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.animation.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;

abstract class Glass extends Activity {
  int ink, sub, blue, good, bad, amber;
  boolean dark, motion;
  SharedPreferences prefs;
  Optics.Sky sky;
  FrameLayout root, area;
  ScrollView scroll;
  LinearLayout body, bar, fixedTop, fixedBottom, frameColumn;
  Runnable back;
  int section = -1;
  final ArrayList<View> lenses = new ArrayList<>();
  final Handler handler = new Handler(Looper.getMainLooper());
  final int F = MATCH_PARENT, W = WRAP_CONTENT;

  int d(float n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  int size(int n) {
    return n < 0 ? n : d(n);
  }

  void pad(View v, int h, int y) {
    v.setPadding(d(h), d(y), d(h), d(y));
  }

  void setup() {
    prefs = getSharedPreferences("prefs", MODE_PRIVATE);
    getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
    if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
    root = new FrameLayout(this);
    sky = new Optics.Sky(this);
    area = new FrameLayout(this);
    root.addView(sky, new FrameLayout.LayoutParams(F, F));
    FrameLayout.LayoutParams center =
        new FrameLayout.LayoutParams(
            Math.min(getResources().getDisplayMetrics().widthPixels, d(640)),
            F,
            Gravity.CENTER_HORIZONTAL);
    root.addView(area, center);
    root.setOnApplyWindowInsetsListener(
        (v, insets) -> {
          int top = insets.getSystemWindowInsetTop(),
              bot = insets.getSystemWindowInsetBottom(),
              l = insets.getSystemWindowInsetLeft(),
              r = insets.getSystemWindowInsetRight();
          if (Build.VERSION.SDK_INT >= 30) {
            Insets t =
                insets.getInsets(
                    WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
            top = t.top;
            bot = t.bottom;
            l = t.left;
            r = t.right;
          }
          area.setPadding(l, top, r, bot);
          return insets;
        });
    colors();
    setContentView(root);
  }

  void colors() {
    int value = prefs.getInt("theme", 0);
    dark =
        value == 2
            || value == 0
                && (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
    motion =
        prefs.getBoolean("motion", true) && android.animation.ValueAnimator.areAnimatorsEnabled();
    ink = dark ? 0xfff4f8ff : 0xff152747;
    sub = dark ? 0xffb4c6e0 : 0xff536987;
    blue = dark ? 0xff9fceff : 0xff245ddb;
    good = dark ? 0xff59ebbe : 0xff00795c;
    bad = dark ? 0xffffa4ae : 0xffc7354c;
    amber = dark ? 0xffffd38a : 0xffa56008;
    sky.theme(dark);
    getWindow()
        .getDecorView()
        .setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | (dark
                    ? 0
                    : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    area.getLayoutParams().width = Math.min(getResources().getDisplayMetrics().widthPixels, d(640));
    area.requestLayout();
    if (prefs.getInt("theme", 0) == 0
        && dark
            != ((c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)) {
      colors();
      themeChanged();
    }
  }

  abstract void themeChanged();

  abstract void tab(int n);

  LinearLayout layout(boolean row) {
    LinearLayout v = new LinearLayout(this);
    v.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
    v.setGravity(row ? Gravity.CENTER_VERTICAL : Gravity.START);
    v.setClipChildren(false);
    v.setClipToPadding(false);
    return v;
  }

  LinearLayout col() {
    return layout(false);
  }

  LinearLayout row() {
    return layout(true);
  }

  <T extends View> T add(LinearLayout p, T v, int w, int h, int mt) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size(w), size(h));
    lp.topMargin = d(mt);
    p.addView(v, lp);
    return v;
  }

  <T extends View> T fill(LinearLayout p, T v, int mt) {
    return add(p, v, F, W, mt);
  }

  <T extends View> T flex(LinearLayout p, T v, int h) {
    p.addView(v, new LinearLayout.LayoutParams(0, size(h), 1));
    return v;
  }

  void gap(LinearLayout p, int n) {
    add(p, new Space(this), n, 1, 0);
  }

  TextView txt(String s, float sp, int color, boolean bold) {
    TextView t = new TextView(this);
    t.setBackground(null);
    t.getPaint().bgColor = Color.TRANSPARENT;
    t.setText(s);
    t.setTextColor(color);
    t.setTextSize(sp);
    t.setIncludeFontPadding(false);
    t.setGravity(Gravity.CENTER_VERTICAL);
    t.setLineSpacing(d(2), 1);
    t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
    if (bold) t.getPaint().setFakeBoldText(true);
    return t;
  }

  TextView one(TextView t) {
    t.setMaxLines(1);
    t.setEllipsize(TextUtils.TruncateAt.END);
    return t;
  }

  TextView center(TextView t) {
    t.setGravity(Gravity.CENTER);
    return t;
  }

  TextView small(String s) {
    return txt(s, 13, sub, false);
  }

  TextView title(String s) {
    return txt(s, 18, ink, true);
  }

  TextView label(LinearLayout p, String s, int mt) {
    return fill(p, txt(s, 14, sub, true), mt);
  }

  EditText input(String hint, String val, boolean multiline) {
    EditText e = new EditText(this);
    e.setTextColor(ink);
    e.setHintTextColor(sub);
    e.setTextSize(15);
    e.setHint(hint);
    e.setText(val);
    e.setSingleLine(!multiline);
    e.setHorizontallyScrolling(false);
    e.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    if (multiline) {
      e.setMinLines(2);
      e.setMaxLines(16);
      e.setInputType(
          InputType.TYPE_CLASS_TEXT
              | InputType.TYPE_TEXT_FLAG_MULTI_LINE
              | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    } else e.setImeOptions(EditorInfo.IME_ACTION_DONE);
    e.setBackground(shape(dark ? 0x99091832 : 0xc0ffffff, 15, Optics.alpha(blue, 45)));
    pad(e, 13, 12);
    e.setMinHeight(d(47));
    return e;
  }

  GradientDrawable shape(int color, int radius, int border) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(d(radius));
    if (border != 0) g.setStroke(Math.max(1, d(1)), border);
    return g;
  }

  <T extends View> T glass(T v, int radius, boolean refract) {
    if (refract) lenses.add(v);
    v.setBackground(new Optics.Lens(v, sky, radius, 0, refract));
    Optics.disableGlassShadow(v);
    return v;
  }

  LinearLayout card(LinearLayout parent, int mt) {
    LinearLayout p = fill(parent, glass(col(), 24, false), mt);
    pad(p, 17, 17);
    return p;
  }

  LinearLayout hero(LinearLayout parent, int mt) {
    LinearLayout p = fill(parent, glass(col(), 31, true), mt);
    pad(p, 19, 19);
    return p;
  }

  void divider(LinearLayout p, int top, int bottom) {
    View v = add(p, new View(this), F, 1, top);
    v.setBackgroundColor(Optics.alpha(sub, 32));
    if (bottom > 0) add(p, new Space(this), 1, bottom, 0);
  }

  <T extends View> T tap(T view, Runnable r) {
    view.setClickable(true);
    view.setFocusable(true);
    view.setOnClickListener(v -> r.run());
    view.setOnTouchListener(
        (v, e) -> {
          if (!motion) return false;
          switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
              Drawable surface = v.getBackground();
              if (v instanceof ChoiceCard)
                new Optics.Glint(v, e.getX(), e.getY(), ((ChoiceCard) v).radius);
              else if (surface instanceof Optics.Lens)
                new Optics.Glint(v, e.getX(), e.getY(), ((Optics.Lens) surface).radius);
              else if (surface instanceof GradientDrawable)
                new Optics.Glint(
                    v, e.getX(), e.getY(), ((GradientDrawable) surface).getCornerRadius());
              v.animate()
                  .scaleX(.958f)
                  .scaleY(.958f)
                  .alpha(.85f)
                  .setDuration(95)
                  .setInterpolator(new DecelerateInterpolator())
                  .start();
              break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
              v.animate()
                  .scaleX(1)
                  .scaleY(1)
                  .alpha(1)
                  .setDuration(285)
                  .setInterpolator(new OvershootInterpolator(1.15f))
                  .start();
              break;
          }
          return false;
        });
    return view;
  }

  Glyph glyph(String name, int color) {
    return new Glyph(this, name, color);
  }

  FrameLayout icon(String name, String desc, Runnable r) {
    FrameLayout v = Optics.singleLayer(glass(new FrameLayout(this), 24, false));
    v.setContentDescription(desc);
    v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    v.addView(
        glyph(name, name.equals("starred") ? amber : ink),
        new FrameLayout.LayoutParams(d(22), d(22), Gravity.CENTER));
    return tap(v, r);
  }

  FrameLayout badge(String name, int color) {
    FrameLayout v = new FrameLayout(this);
    GradientDrawable g =
        new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] {Optics.alpha(color, dark ? 75 : 43), Optics.alpha(color, dark ? 35 : 16)});
    g.setStroke(1, Optics.alpha(color, 42));
    g.setCornerRadius(d(14));
    v.setBackground(g);
    v.addView(glyph(name, color), new FrameLayout.LayoutParams(d(22), d(22), Gravity.CENTER));
    return v;
  }

  TextView chip(String s, int color) {
    TextView t = center(txt(s, 12, color, true));
    t.setBackground(shape(Optics.alpha(color, dark ? 36 : 23), 18, 0));
    pad(t, 10, 5);
    return t;
  }

  LinearLayout button(String label, String icon, boolean primary, Runnable action) {
    return button(label, icon, primary, null, action);
  }

  LinearLayout button(
      String label, String icon, boolean primary, TextView caption, Runnable action) {
    LinearLayout v = row();
    v.setGravity(Gravity.CENTER);
    v.setMinimumHeight(d(52));
    if (caption == null) pad(v, 14, 12);
    else pad(v, 7, 2);
    if (primary) {
      GradientDrawable g =
          new GradientDrawable(
              GradientDrawable.Orientation.TL_BR, new int[] {0xff478fff, 0xff376bf7, 0xff4b57ed});
      g.setCornerRadius(d(27));
      g.setStroke(d(1), 0x88cbeaff);
      v.setBackground(g);
      v.setElevation(d(4));
      if (Build.VERSION.SDK_INT >= 28) {
        v.setOutlineAmbientShadowColor(0xff3267f0);
        v.setOutlineSpotShadowColor(0xff3267f0);
      }
    } else glass(v, 26, false);
    int color = primary ? Color.WHITE : blue;
    if (!icon.isEmpty()) {
      add(v, glyph(icon, color), 20, 20, 0);
      gap(v, 8);
    }
    TextView text = center(txt(label, 16, color, true));
    if (caption == null) add(v, text, W, W, 0);
    else {
      LinearLayout lines = add(v, col(), W, W, 0);
      lines.setGravity(Gravity.CENTER);
      add(lines, text, W, W, 0);
      add(lines, caption, W, W, 1);
    }
    return tap(v, action);
  }

  LinearLayout primary(LinearLayout p, String s, String glyph, int mt, Runnable action) {
    return fill(p, button(s, glyph, true, action), mt);
  }

  LinearLayout secondary(LinearLayout p, String s, int mt, Runnable action) {
    return fill(p, button(s, "", false, action), mt);
  }

  TextView link(String text, Runnable click) {
    TextView t = center(txt(text, 14, blue, true));
    pad(t, 4, 8);
    t.setMinHeight(d(40));
    return tap(t, click);
  }

  LinearLayout item(
      LinearLayout p, String icon, String label, String hint, int color, int mt, Runnable click) {
    LinearLayout v = fill(p, row(), mt);
    v.setMinimumHeight(d(51));
    pad(v, 0, 6);
    if (!icon.isEmpty()) {
      add(v, badge(icon, color), 38, 38, 0);
      gap(v, 12);
    }
    LinearLayout text = flex(v, col(), W);
    fill(text, txt(label, 16, ink, true), 0);
    if (hint != null && !hint.isEmpty()) fill(text, small(hint), 4);
    if (click != null) {
      gap(v, 5);
      add(v, glyph("next", sub), 19, 19, 0);
      tap(v, click);
    }
    return v;
  }

  void hideKeyboard() {
    InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
    im.hideSoftInputFromWindow(root.getWindowToken(), 0);
  }

  void page(int tab, Runnable up, boolean animate) {
    hideKeyboard();
    int prev = section;
    section = tab;
    back = up;
    lenses.clear();
    area.removeAllViews();
    fixedTop = fixedBottom = frameColumn = null;
    scroll = new ScrollView(this);
    scroll.setVerticalScrollBarEnabled(false);
    scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
    scroll.setClipToPadding(false);
    scroll.setFillViewport(true);
    scroll.setOnScrollChangeListener(
        (v, x, y, oldX, oldY) -> {
          if (Build.VERSION.SDK_INT >= 33) for (View lens : lenses) lens.invalidate();
        });
    body = col();
    body.setPadding(d(20), d(10), d(20), d(tab >= 0 ? 99 : 34));
    scroll.addView(body, new ScrollView.LayoutParams(F, W));
    area.addView(scroll, new FrameLayout.LayoutParams(F, F));
    if (tab >= 0) nav(prev, tab);
    if (animate && motion) {
      body.setAlpha(.22f);
      body.setTranslationY(d(12));
      body.animate()
          .alpha(1)
          .translationY(0)
          .setInterpolator(new DecelerateInterpolator(1.8f))
          .setDuration(300)
          .start();
    }
  }

  // System bars are inset once by area. Only the centre child scrolls or animates.
  void fixedPage(Runnable up, boolean animate) {
    page(-1, up, animate);
    area.removeView(scroll);
    frameColumn = col();
    // Clip the entire scrolling viewport so cards can never draw over the pinned controls.
    frameColumn.setClipChildren(true);
    frameColumn.setClipToPadding(true);
    area.addView(frameColumn, new FrameLayout.LayoutParams(F, F));
    fixedTop = fill(frameColumn, col(), 0);
    fixedTop.setPadding(d(20), d(10), d(20), d(8));
    body.setPadding(d(20), d(6), d(20), d(14));
    scroll.setClipToPadding(true);
    scroll.setClipChildren(true);
    scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
    scroll.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
    frameColumn.addView(scroll, new LinearLayout.LayoutParams(F, 0, 1));
    fixedBottom = fill(frameColumn, col(), 0);
    fixedBottom.setPadding(d(20), d(8), d(20), d(8));
  }

  void nav(int prev, int active) {
    FrameLayout frame = glass(new FrameLayout(this), 38, true);
    FrameLayout.LayoutParams b =
        new FrameLayout.LayoutParams(F, d(73), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    b.setMargins(d(19), 0, d(19), d(13));
    area.addView(frame, b);
    frame.setBackground(new Optics.Lens(frame, sky, 38, dark ? 0xf2223353 : 0xf2f6fbff, true));
    LinearLayout nav = row();
    nav.setGravity(Gravity.CENTER);
    pad(nav, 7, 6);
    frame.addView(nav, new FrameLayout.LayoutParams(F, F));
    String[] names = {"首页", "题库", "错题", "我的"}, icons = {"home", "book", "wrong", "me"};
    for (int i = 0; i < 4; i++) {
      final int dest = i;
      int color = i == active ? blue : sub;
      LinearLayout v = flex(nav, col(), F);
      v.setGravity(Gravity.CENTER);
      if (i == active) {
        v.setBackground(new Optics.Lens(v, sky, 32, dark ? 0xee354e7d : 0xffdbeaff, false));
        if (prev >= 0 && prev != active && motion)
          v.post(
              () -> {
                v.setTranslationX((prev - active) * v.getWidth() * .53f);
                v.animate()
                    .translationX(0)
                    .setDuration(330)
                    .setInterpolator(new OvershootInterpolator(.74f))
                    .start();
              });
      }
      add(v, glyph(icons[i], color), 23, 23, 0);
      add(v, txt(names[i], 11.5f, color, i == active), W, W, 3);
      tap(v, () -> tab(dest));
    }
  }

  LinearLayout head(String label, Runnable up) {
    LinearLayout p = fill(fixedTop == null ? body : fixedTop, row(), 2);
    p.setMinimumHeight(d(46));
    if (up != null) {
      add(p, icon("back", "返回", up), 43, 43, 0);
      gap(p, 13);
    }
    flex(p, one(txt(label, up == null ? 29 : 21, ink, true)), W);
    return p;
  }

  void toast(String text) {
    Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
  }

  AlertDialog.Builder dialog(String label) {
    return new AlertDialog.Builder(
            this,
            dark ? AlertDialog.THEME_DEVICE_DEFAULT_DARK : AlertDialog.THEME_DEVICE_DEFAULT_LIGHT)
        .setTitle(label);
  }

  void confirm(String title, String msg, String action, Runnable next) {
    dialog(title)
        .setMessage(msg)
        .setNegativeButton("取消", null)
        .setPositiveButton(action, (a, b) -> next.run())
        .show();
  }

  interface Choice {
    void on(int i);
  }

  void choose(String label, String[] choices, int checked, Choice change) {
    dialog(label)
        .setSingleChoiceItems(
            choices,
            checked,
            (a, i) -> {
              a.dismiss();
              change.on(i);
            })
        .setNegativeButton("取消", null)
        .show();
  }

  void empty(String icon, String title, String note) {
    LinearLayout v = hero(body, 22);
    pad(v, 24, 32);
    v.setGravity(Gravity.CENTER_HORIZONTAL);
    add(v, badge(icon, blue), 54, 54, 0);
    fill(v, center(txt(title, 19, ink, true)), 16);
    fill(v, center(txt(note, 14, sub, false)), 9);
  }

  public void onBackPressed() {
    if (back != null) back.run();
    else if (section > 0) tab(0);
    else super.onBackPressed();
  }
}
