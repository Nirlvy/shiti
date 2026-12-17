package cn.shiti.glass;

import static android.graphics.Shader.TileMode.CLAMP;

import android.animation.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.*;
import android.view.animation.*;

final class Optics {
  static int alpha(int color, int a) {
    return (color & 0xffffff) | (a << 24);
  }

  static int panelTint(boolean night) {
    return night ? 0xbf233653 : 0xbaf9fdff;
  }

  // A platform shadow can show its rectangular cutout through translucent glass.
  // Keep the highlight in the painted rim and leave the view out of Z compositing.
  static void disableGlassShadow(View v) {
    v.setStateListAnimator(null);
    v.setOutlineProvider(null);
    v.setElevation(0);
    v.setTranslationZ(0);
    if (Build.VERSION.SDK_INT >= 29) v.setForceDarkAllowed(false);
  }

  // Composite each quiz control as one surface. Long explanations can be taller
  // than the GPU texture limit, so recheck the allocation on every size change.
  static <T extends View> T singleLayer(T v) {
    v.addOnLayoutChangeListener(
        (view, l, t, r, b, oldL, oldT, oldR, oldB) -> {
          int w = r - l, h = b - t;
          boolean fits = w > 0 && h > 0 && w <= 4096 && h <= 4096 && (long) w * h <= 1500000L;
          int type = fits ? View.LAYER_TYPE_SOFTWARE : View.LAYER_TYPE_NONE;
          if (view.getLayerType() != type) view.setLayerType(type, null);
        });
    return v;
  }

  static class Sky extends View {
    Bitmap map;
    boolean dark;
    float scale;
    int serial;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    Sky(Context c) {
      super(c);
      setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void theme(boolean night) {
      if (night != dark) {
        dark = night;
        map = null;
        invalidate();
      }
    }

    void glow(Canvas c, float x, float y, float rad, int color) {
      p.setShader(
          new RadialGradient(
              x,
              y,
              rad,
              new int[] {color, alpha(color, Color.alpha(color) / 2), alpha(color, 0)},
              new float[] {0, .46f, 1},
              CLAMP));
      c.drawCircle(x, y, rad, p);
    }

    void sash(Canvas c, float y, float turn, float width, int start, int mid, int fade) {
      c.save();
      c.translate(0, y);
      c.rotate(turn, 220, 0);
      Path band = new Path();
      band.moveTo(-160, 82);
      band.cubicTo(126, 148, 220, -146, 546, -78);
      band.lineTo(546, -78 + width);
      band.cubicTo(217, -124 + width, 165, 165 + width, -160, 82 + width);
      band.close();
      p.setShader(
          new LinearGradient(
              0,
              -17,
              56,
              width + 44,
              new int[] {start, mid, fade},
              new float[] {0, .46f, 1},
              CLAMP));
      c.drawPath(band, p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(1.25f);
      p.setShader(
          new LinearGradient(
              0, 20, 436, 0, new int[] {0x10ffffff, 0x9affffff, 0x00ffffff}, null, CLAMP));
      c.drawPath(band, p);
      p.setStyle(Paint.Style.FILL);
      c.restore();
    }

    void generate() {
      int w = getWidth(), h = getHeight();
      if (w <= 0 || h <= 0) return;
      scale = Math.min(1f, 1100f / Math.max(w, h));
      map =
          Bitmap.createBitmap(
              Math.max(1, (int) (w * scale)),
              Math.max(1, (int) (h * scale)),
              Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(map);
      c.scale(map.getWidth() / 420f, map.getHeight() / 900f);
      p.setShader(
          new LinearGradient(
              0,
              0,
              200,
              900,
              dark
                  ? new int[] {0xff0b1730, 0xff132341, 0xff111629}
                  : new int[] {0xffe6f5ff, 0xffdcecff, 0xfff0f2ff},
              null,
              CLAMP));
      c.drawRect(0, 0, 420, 900, p);
      glow(c, 388, 66, 305, dark ? 0xa04650af : 0xd399adff);
      glow(c, 42, 336, 279, dark ? 0xc50f4670 : 0xd577dfff);
      glow(c, 392, 356, 226, dark ? 0x772379c0 : 0x9969c2ff);
      glow(c, 32, 651, 270, dark ? 0x88453792 : 0x999d9eff);
      glow(c, 318, 811, 300, dark ? 0x772d5c8e : 0xa599daff);
      sash(c, 172, -16, 120, 0x13ffffff, dark ? 0x403a7aff : 0x675784ff, 0x07ffffff);
      sash(c, 231, -24, 46, 0x07ffffff, dark ? 0x4066aaff : 0x8adffaff, 0x13ffffff);
      sash(c, 264, -22, 30, 0x03ffffff, dark ? 0x4d8aacfa : 0xaaffffff, 0x00ffffff);
      sash(c, 296, -21, 102, 0x18ffffff, dark ? 0x282bb9e9 : 0x7738c3fa, 0x00ffffff);
      sash(c, 618, 18, 94, 0x00ffffff, dark ? 0x313978f9 : 0x50aa9afe, 0x03ffffff);
      sash(c, 710, 16, 145, 0x04ffffff, dark ? 0x442e69b7 : 0x7795c3ff, 0x07ffffff);
      sash(c, 746, 10, 48, 0x00ffffff, 0x45ffffff, 0x10ffffff);
      glow(c, 285, 507, 282, dark ? 0xb514233c : 0xdcf9fbff);
      glow(c, 35, 856, 214, dark ? 0x88225672 : 0xc9c4f5ff);
      p.setShader(null);
      serial++;
    }

    protected void onSizeChanged(int w, int h, int a, int b) {
      map = null;
    }

    protected void onDraw(Canvas c) {
      if (map == null) generate();
      if (map != null) c.drawBitmap(map, null, new Rect(0, 0, getWidth(), getHeight()), p);
    }
  }

  // AGSL samples the actual wallpaper along the rounded edge's surface normal.
  @android.annotation.TargetApi(33)
  static class Refraction {
    static final String SRC =
        "uniform shader scene; uniform float2 origin; uniform float2 box; uniform float radius;"
            + " uniform float factor; uniform float density;half4 main(float2 p){float2"
            + " v=p-box*0.5;float2 q=abs(v)-box*0.5+radius;float2 a=max(q,float2(0.));float"
            + " d=radius-length(a)-min(max(q.x,q.y),0.); float2"
            + " n=sign(v)*(length(a)>0.001?normalize(a):(q.x>q.y?float2(1.,0.):float2(0.,1.)));float"
            + " k=clamp(1.-d/min(14.*density,radius),0.,1.); float2"
            + " shift=n*k*k*min(19.*density,radius)*factor;float2 uv=(origin+p)*factor; float2"
            + " z=float2(4.5,3.)*density*factor;half4"
            + " sm=(scene.eval(uv+z)+scene.eval(uv-z)+scene.eval(uv+float2(z.y,-z.x))+scene.eval(uv+float2(-z.y,z.x)))*0.25;half4"
            + " edge=scene.eval(uv-shift);edge.r=scene.eval(uv-shift*1.12).r;edge.b=scene.eval(uv-shift*0.88).b;return"
            + " mix(sm,edge,half(k));}";
    final RuntimeShader shader = new RuntimeShader(SRC);
    int serial = -1;

    Shader get(Sky bg, float x, float y, float w, float h, float r, float d) {
      if (serial != bg.serial) {
        shader.setInputShader("scene", new BitmapShader(bg.map, CLAMP, CLAMP));
        serial = bg.serial;
        shader.setFloatUniform("factor", bg.scale);
        shader.setFloatUniform("density", d);
      }
      shader.setFloatUniform("origin", x, y);
      shader.setFloatUniform("box", w, h);
      shader.setFloatUniform("radius", r);
      return shader;
    }
  }

  static class Lens extends Drawable {
    final View host;
    final Sky bg;
    final float radius, d;
    final int color;
    final boolean strong;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF rect = new RectF();
    final int[] xy = new int[2];
    Refraction shader;
    static boolean support = true;

    Lens(View host, Sky sky, int r, int color, boolean strong) {
      this.host = host;
      bg = sky;
      d = host.getResources().getDisplayMetrics().density;
      radius = r * d;
      this.color = color;
      this.strong = strong;
    }

    public void getOutline(Outline out) {
      out.setEmpty();
    }

    public void draw(Canvas c) {
      int w = getBounds().width(), h = getBounds().height();
      if (w < 1 || h < 1) return;
      boolean night = bg.dark;
      float r = Math.min(radius, Math.min(w, h) * .5f);
      rect.set(getBounds());
      p.setStyle(Paint.Style.FILL);
      p.setShader(null);
      if (strong
          && Build.VERSION.SDK_INT >= 33
          && c.isHardwareAccelerated()
          && bg.map != null
          && support) {
        try {
          if (shader == null) shader = new Refraction();
          host.getLocationInWindow(xy);
          p.setColor(Color.WHITE);
          p.setShader(shader.get(bg, xy[0], xy[1], w, h, r, d));
          c.drawRoundRect(rect, r, r, p);
        } catch (RuntimeException e) {
          support = false;
          android.util.Log.w("Shiti", "Glass fallback", e);
        }
      }
      if (!strong && color == 0) {
        // Identical to an unselected ChoiceCard. No inner gradient or second fill.
        p.setColor(panelTint(night));
      } else {
        int[] fill =
            color != 0
                ? new int[] {color, alpha(color, Math.max(0, Color.alpha(color) - 27)), color}
                : night
                    ? new int[] {0xa4314769, 0xbb1c2b48, 0xbb233551}
                    : new int[] {0xc9ffffff, 0x71f5fbff, 0xb5ffffff};
        p.setColor(Color.WHITE);
        p.setShader(new LinearGradient(0, 0, w * .65f, h, fill, null, CLAMP));
      }
      c.drawRoundRect(rect, r, r, p);
      p.setColor(Color.WHITE);
      rect.inset(d * .52f, d * .52f);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(d * 1.04f);
      int highlight = night ? 0x79ffffff : 0xfaffffff;
      p.setShader(
          new LinearGradient(
              0,
              0,
              w * .38f,
              h,
              new int[] {
                highlight,
                night ? 0x21ffffff : 0x88ffffff,
                0x26ffffff,
                night ? 0x43ffffff : 0xf4ffffff
              },
              new float[] {0, .32f, .65f, 1},
              CLAMP));
      c.drawRoundRect(rect, r, r, p);
      if (strong) {
        rect.inset(1.3f * d, 1.3f * d);
        p.setStrokeWidth(1.7f * d);
        p.setShader(
            new LinearGradient(
                0,
                0,
                0,
                h,
                new int[] {night ? 0x19ffffff : 0x60ffffff, 0x05ffffff, 0x123a71b6},
                null,
                CLAMP));
        c.drawRoundRect(rect, Math.max(0, r - 1.6f * d), Math.max(0, r - 1.6f * d), p);
      }
    }

    public void setAlpha(int a) {}

    public void setColorFilter(ColorFilter filter) {}

    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }

  // A specular glint follows the finger and expands across the glass on release.
  static final class Glint extends Drawable {
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path clip = new Path();
    final float x, y, maxRadius;
    float fraction;

    Glint(View v, float px, float py, float radius) {
      x = px;
      y = py;
      maxRadius = (float) Math.hypot(v.getWidth(), v.getHeight());
      setBounds(0, 0, v.getWidth(), v.getHeight());
      clip.addRoundRect(new RectF(getBounds()), radius, radius, Path.Direction.CW);
      v.getOverlay().add(this);
      ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
      anim.setDuration(480);
      anim.setInterpolator(new DecelerateInterpolator(1.2f));
      anim.addUpdateListener(
          a -> {
            fraction = (float) a.getAnimatedValue();
            invalidateSelf();
          });
      anim.addListener(
          new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator a) {
              v.getOverlay().remove(Glint.this);
            }
          });
      anim.start();
    }

    public void draw(Canvas c) {
      float rad = Math.max(1f, maxRadius * (.15f + .92f * fraction));
      int strength = (int) (85 * (1f - fraction));
      paint.setShader(
          new RadialGradient(
              x,
              y,
              rad,
              new int[] {
                alpha(Color.WHITE, strength),
                alpha(0xffdbf9ff, strength / 2),
                alpha(Color.WHITE, strength),
                0x00ffffff
              },
              new float[] {0, .65f, .82f, 1},
              CLAMP));
      c.save();
      c.clipPath(clip);
      c.drawCircle(x, y, rad, paint);
      c.restore();
    }

    public void setAlpha(int a) {}

    public void setColorFilter(ColorFilter f) {}

    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }
  }

  static class Dial extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final boolean dark;
    final int percent;
    float progress;
    String caption;

    Dial(Context c, boolean night, int v, boolean motion) {
      this(c, night, v, motion, "已刷进度");
    }

    Dial(Context c, boolean night, int v, boolean motion, String label) {
      super(c);
      dark = night;
      percent = v;
      progress = v;
      caption = label;
      setContentDescription(label + " " + v + "%");
      if (motion && v > 0) {
        ValueAnimator a = ValueAnimator.ofFloat(0, v);
        a.setDuration(750);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(
            z -> {
              progress = (float) z.getAnimatedValue();
              invalidate();
            });
        a.start();
      }
    }

    protected void onDraw(Canvas c) {
      int size = Math.min(getWidth(), getHeight());
      c.save();
      c.translate(getWidth() / 2f, getHeight() / 2f);
      c.scale(size / 124f, size / 124f);
      p.setStyle(Paint.Style.FILL);
      p.setShader(
          new RadialGradient(
              0,
              5,
              61,
              new int[] {0x003356da, 0x003356da, 0x323356da, 0x003356da},
              new float[] {0, .65f, .84f, 1},
              CLAMP));
      c.drawCircle(0, 5, 61, p);
      p.setShader(
          new LinearGradient(
              -38,
              -48,
              39,
              45,
              dark
                  ? new int[] {0xff425881, 0xff1b3153, 0xff2e4767}
                  : new int[] {0xffffffff, 0xccdaeaff, 0xffffffff},
              null,
              CLAMP));
      c.drawCircle(0, 0, 55, p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(1f);
      p.setShader(null);
      p.setColor(dark ? 0x80cae5ff : 0xffffffff);
      c.drawCircle(0, 0, 55, p);
      p.setStrokeWidth(11);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setShader(
          new SweepGradient(
              0,
              0,
              dark
                  ? new int[] {0xff30446a, 0xff687ca0, 0xff3b5173, 0xff30446a}
                  : new int[] {0xffadcaff, 0xffd8f5ff, 0xff9fccff, 0xffe2ecff, 0xffadcaff},
              null));
      c.drawCircle(0, 0, 46, p);
      p.setStrokeWidth(1.2f);
      p.setShader(null);
      p.setColor(0x9affffff);
      c.drawArc(-50, -50, 50, 50, 158, 164, false, p);
      c.rotate(-90);
      p.setStrokeWidth(10.6f);
      p.setShader(
          new SweepGradient(
              0, 0, new int[] {0xff3462ff, 0xff436dff, 0xff02bcef, 0xff5ae1ec, 0xff3462ff}, null));
      if (progress > 0) c.drawArc(-46, -46, 46, 46, 0, progress * 3.6f, false, p);
      c.rotate(progress * 3.6f);
      p.setStyle(Paint.Style.FILL);
      p.setShader(null);
      p.setColor(0xffffffff);
      c.drawCircle(46, 0, 5.5f, p);
      p.setColor(0xff3677ff);
      c.drawCircle(46, 0, 3.8f, p);
      c.rotate(90 - progress * 3.6f);
      p.setTextAlign(Paint.Align.CENTER);
      p.setTextSize(24);
      p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
      p.setColor(dark ? 0xfff5faff : 0xff172e55);
      c.drawText(percent + "%", 0, 2, p);
      p.setTextSize(10);
      p.setColor(dark ? 0xffc4def5 : 0xff4c6589);
      c.drawText(caption, 0, 19, p);
      c.restore();
    }
  }
}
