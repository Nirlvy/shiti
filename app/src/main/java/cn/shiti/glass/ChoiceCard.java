package cn.shiti.glass;

import android.graphics.*;
import android.os.Build;
import android.text.*;
import android.util.TypedValue;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/** A single surface for a choice. No elevated outline, native button or text subview. */
final class ChoiceCard extends View {
  private final Glass host;
  final String label;
  private final String letter;
  private final boolean compact, multiple;
  private final Paint surface = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint badgeText = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  private final RectF rim = new RectF();
  private final Path tick = new Path();
  final float radius;
  private final int left, right, diameter;
  private StaticLayout lines;
  private Shader stroke;
  private int tint;
  private boolean cross, picked;
  private final boolean simpleText;

  ChoiceCard(Glass a, int number, String value, boolean multi, boolean reading) {
    super(a, null, 0);
    host = a;
    label = value;
    letter = String.valueOf((char) ('A' + number));
    multiple = multi;
    compact = reading;
    radius = a.d(21);
    diameter = a.d(compact ? 25 : 33);
    left = compact ? diameter + a.d(11) : a.d(15) + diameter + a.d(12);
    right = compact ? 0 : a.d(15) + a.d(5) + a.d(20);
    setBackground(null);
    setForeground(null);
    setStateListAnimator(null);
    setOutlineProvider(null);
    setElevation(0);
    setTranslationZ(0);
    setPadding(0, 0, 0, 0);
    setContentDescription(letter + " " + label);
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    if (Build.VERSION.SDK_INT >= 29) setForceDarkAllowed(false);
    text.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
    text.setTextSize(sp(16));
    text.setColor(a.ink);
    text.bgColor = Color.TRANSPARENT;
    text.density = getResources().getDisplayMetrics().density;
    badgeText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    badgeText.setFakeBoldText(true);
    badgeText.setTextAlign(Paint.Align.CENTER);
    badgeText.setTextSize(sp(compact ? 13 : 15));
    simpleText =
        label.indexOf('\t') < 0
            && !TextDirectionHeuristics.ANYRTL_LTR.isRtl(label, 0, label.length());
  }

  private float sp(int value) {
    return TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, value, getResources().getDisplayMetrics());
  }

  void state(int color, boolean wrong, boolean selected) {
    if (tint == color && cross == wrong && picked == selected) return;
    tint = color;
    cross = wrong;
    picked = selected;
    invalidate();
  }

  @Override
  public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
    super.onInitializeAccessibilityNodeInfo(info);
    if (isClickable()) {
      info.setClassName(multiple ? "android.widget.CheckBox" : "android.widget.RadioButton");
      info.setCheckable(true);
      info.setChecked(picked);
    }
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int w =
        MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED
            ? host.d(320)
            : MeasureSpec.getSize(widthSpec);
    int available = Math.max(1, w - left - right);
    if (lines == null || lines.getWidth() != available) {
      lines =
          StaticLayout.Builder.obtain(label, 0, label.length(), text, available)
              .setIncludePad(false)
              .setAlignment(Layout.Alignment.ALIGN_NORMAL)
              .setLineSpacing(host.d(3), 1)
              .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
              .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
              .build();
    }
    int h = Math.max(diameter, lines.getHeight());
    if (!compact) h = Math.max(host.d(66), h + 2 * host.d(14));
    setMeasuredDimension(resolveSize(w, widthSpec), resolveSize(h, heightSpec));
  }

  @Override
  protected void onSizeChanged(int w, int h, int oldW, int oldH) {
    if (compact || w <= 0 || h <= 0) return;
    // Flatten ordinary cards to a single RGBA layer. Never allocate an oversized layer for a long
    // option.
    int mode =
        (long) w * h <= 1500000L && w <= 4096 && h <= 4096 ? LAYER_TYPE_SOFTWARE : LAYER_TYPE_NONE;
    if (getLayerType() != mode) setLayerType(mode, null);
    float inset = host.d(1) * .5f;
    rim.set(inset, inset, w - inset, h - inset);
    stroke =
        new LinearGradient(
            0,
            0,
            w * .48f,
            h,
            host.dark
                ? new int[] {0x82ffffff, 0x22c8e1ff, 0x4bddefff}
                : new int[] {0xfaffffff, 0x64ffffff, 0xdeffffff},
            new float[] {0, .55f, 1},
            Shader.TileMode.CLAMP);
  }

  int surfaceColor() {
    if (compact) return Color.TRANSPARENT;
    if (tint == 0) return host.dark ? 0xbf233653 : 0xbaf9fdff;
    if (tint == host.good) return host.dark ? 0xe5113e3a : 0xe2dcfbef;
    if (tint == host.bad) return host.dark ? 0xe54a293b : 0xe2ffe7eb;
    return host.dark ? 0xe51b416c : 0xe2e3edff;
  }

  private void paintCard(Canvas c) {
    // One constant translucent fill. The only highlight follows the perimeter.
    surface.setShader(null);
    surface.setStyle(Paint.Style.FILL);
    surface.setColor(surfaceColor());
    c.drawRoundRect(0, 0, getWidth(), getHeight(), radius, radius, surface);
    surface.setStyle(Paint.Style.STROKE);
    float border = host.d(1);
    surface.setStrokeWidth(border);
    surface.setColor(tint == 0 ? Color.WHITE : Optics.alpha(tint, 156));
    if (tint == 0) surface.setShader(stroke);
    c.drawRoundRect(rim, radius - border / 2, radius - border / 2, surface);
    surface.setShader(null);
  }

  private void paintBadge(Canvas c) {
    float r = diameter * .5f;
    float cx = compact ? r : host.d(15) + r;
    float cy = compact ? r : getHeight() * .5f;
    surface.setStyle(Paint.Style.FILL);
    surface.setColor(
        compact
            ? Optics.alpha(host.blue, host.dark ? 45 : 22)
            : tint == 0 ? Optics.alpha(host.sub, 25) : tint);
    if (!compact && multiple)
      c.drawRoundRect(cx - r, cy - r, cx + r, cy + r, host.d(10), host.d(10), surface);
    else c.drawCircle(cx, cy, r, surface);
    badgeText.setColor(
        compact ? host.blue : tint == 0 ? host.sub : host.dark ? 0xff13223a : Color.WHITE);
    c.drawText(letter, cx, cy - (badgeText.ascent() + badgeText.descent()) * .5f, badgeText);
  }

  private void paintMark(Canvas c) {
    float x = getWidth() - host.d(25), y = getHeight() * .5f;
    float d = text.density;
    surface.setColor(tint);
    surface.setStyle(Paint.Style.STROKE);
    surface.setStrokeCap(Paint.Cap.ROUND);
    surface.setStrokeJoin(Paint.Join.ROUND);
    surface.setStrokeWidth(1.8f * d);
    tick.rewind();
    if (cross) {
      tick.moveTo(x - 5 * d, y - 5 * d);
      tick.lineTo(x + 5 * d, y + 5 * d);
      tick.moveTo(x + 5 * d, y - 5 * d);
      tick.lineTo(x - 5 * d, y + 5 * d);
    } else {
      tick.moveTo(x - 6 * d, y);
      tick.lineTo(x - 2 * d, y + 4 * d);
      tick.lineTo(x + 6 * d, y - 5 * d);
    }
    c.drawPath(tick, surface);
  }

  @Override
  protected void onDraw(Canvas c) {
    if (!compact) paintCard(c);
    paintBadge(c);
    if (!compact && tint != 0) paintMark(c);
    int saved = c.save();
    c.translate(left, (getHeight() - lines.getHeight()) / 2);
    if (simpleText) {
      // Measure with Android's line breaker; draw only the actual glyphs of each line.
      for (int i = 0; i < lines.getLineCount(); i++) {
        c.drawText(
            label,
            lines.getLineStart(i),
            lines.getLineVisibleEnd(i),
            lines.getLineLeft(i),
            lines.getLineBaseline(i),
            text);
      }
    } else if (Build.VERSION.SDK_INT >= 35) lines.drawText(c);
    else lines.draw(c);
    c.restoreToCount(saved);
  }
}
