package cn.shiti.glass;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Glyph extends View {
  String name;
  int ink;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

  Glyph(Context c, String s, int color) {
    super(c);
    name = s;
    ink = color;
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  }

  void line(Canvas c, float... xy) {
    Path f = new Path();
    f.moveTo(xy[0], xy[1]);
    for (int i = 2; i < xy.length; i += 2) f.lineTo(xy[i], xy[i + 1]);
    c.drawPath(f, p);
  }

  void dot(Canvas c, float x, float y, float r) {
    p.setStyle(Paint.Style.FILL);
    c.drawCircle(x, y, r, p);
    p.setStyle(Paint.Style.STROKE);
  }

  void box(Canvas c, float x, float y, float w, float h, float r) {
    c.drawRoundRect(x, y, x + w, y + h, r, r, p);
  }

  protected void onDraw(Canvas c) {
    c.save();
    c.translate(getWidth() * .5f, getHeight() * .5f);
    float scale = Math.min(getWidth(), getHeight()) / 24f;
    c.scale(scale, scale);
    c.translate(-12, -12);
    p.setColor(ink);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.85f);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    switch (name) {
      case "eye":
        Path eye = new Path();
        eye.moveTo(2, 12);
        eye.cubicTo(7, 2, 17, 2, 22, 12);
        eye.cubicTo(17, 22, 7, 22, 2, 12);
        c.drawPath(eye, p);
        c.drawCircle(12, 12, 3.2f, p);
        break;
      case "home":
        line(c, 3, 10, 12, 2.8f, 21, 10, 21, 19, 19, 21, 5, 21, 3, 19, 3, 10);
        line(c, 10, 16.5f, 14, 16.5f);
        break;
      case "book":
        box(c, 4, 3, 16, 18, 3);
        line(c, 8, 3.5f, 8, 20);
        line(c, 11.7f, 8, 16, 8);
        break;
      case "wrong":
        box(c, 3.4f, 4, 17, 17, 4);
        line(c, 8, 2.4f, 8, 6);
        line(c, 16, 2.4f, 16, 6);
        line(c, 9.4f, 11, 14.6f, 16.2f);
        line(c, 9.4f, 16.2f, 14.6f, 11);
        break;
      case "me":
        c.drawCircle(12, 7.4f, 4.3f, p);
        c.drawArc(3.5f, 14, 20.5f, 26, 180, 180, false, p);
        break;
      case "plus":
        line(c, 5, 12, 19, 12);
        line(c, 12, 5, 12, 19);
        break;
      case "import":
        line(c, 12, 2, 12, 15);
        line(c, 7.6f, 10.7f, 12, 15, 16.4f, 10.7f);
        line(c, 3, 15, 3, 19, 5, 21, 19, 21, 21, 19, 21, 15);
        break;
      case "export":
        line(c, 12, 3, 12, 15);
        line(c, 7.6f, 7.4f, 12, 3, 16.4f, 7.4f);
        line(c, 3, 15, 3, 19, 5, 21, 19, 21, 21, 19, 21, 15);
        break;
      case "back":
        line(c, 14.7f, 5.5f, 8.2f, 12, 14.7f, 18.5f);
        break;
      case "next":
        line(c, 9, 5.8f, 15.2f, 12, 9, 18.2f);
        break;
      case "down":
        line(c, 6, 9, 12, 15, 18, 9);
        break;
      case "arrow":
        line(c, 4, 12, 20, 12);
        line(c, 13, 5, 20, 12, 13, 19);
        break;
      case "check":
        p.setStrokeWidth(2.4f);
        line(c, 4.5f, 12.5f, 10, 18, 20, 6.5f);
        break;
      case "x":
        line(c, 6, 6, 18, 18);
        line(c, 6, 18, 18, 6);
        break;
      case "order":
        for (int i = 0; i < 3; i++) {
          dot(c, 4, 6 + i * 6, 1.3f);
          line(c, 9, 6 + i * 6, 20, 6 + i * 6);
        }
        break;
      case "shuffle":
        line(c, 3, 6, 6, 6, 17, 18, 21, 18);
        line(c, 18, 15, 21, 18, 18, 21);
        line(c, 3, 18, 6, 18, 9.1f, 14.7f);
        line(c, 14.8f, 8.5f, 17, 6, 21, 6);
        line(c, 18, 3, 21, 6, 18, 9);
        break;
      case "spark":
        line(
            c, 10, 3, 12.6f, 10.2f, 19, 12.5f, 12.6f, 15, 10, 22, 7.4f, 15, 1, 12.5f, 7.4f, 10.2f,
            10, 3);
        line(c, 19, 1.6f, 19, 7.2f);
        line(c, 16.2f, 4.4f, 21.8f, 4.4f);
        break;
      case "exam":
        c.drawCircle(12, 13.6f, 8.1f, p);
        line(c, 9.5f, 2, 14.5f, 2);
        line(c, 12, 2, 12, 5);
        line(c, 18, 7.8f, 20.4f, 5.4f);
        line(c, 12, 13.6f, 15.5f, 10.1f);
        break;
      case "study":
        line(c, 2, 5, 7, 5, 12, 7.3f, 17, 5, 22, 5, 22, 19, 17, 19, 12, 21, 7, 19, 2, 19, 2, 5);
        line(c, 12, 7.3f, 12, 21);
        break;
      case "star":
      case "starred":
        if (name.equals("starred")) p.setStyle(Paint.Style.FILL_AND_STROKE);
        line(
            c, 12, 2.5f, 15, 8.5f, 22, 9.7f, 17, 14.5f, 18.2f, 21, 12, 18, 5.8f, 21, 7, 14.5f, 2,
            9.7f, 9, 8.5f, 12, 2.5f);
        break;
      case "filter":
        line(c, 3, 7, 7, 7);
        c.drawCircle(9.5f, 7, 2.4f, p);
        line(c, 12, 7, 21, 7);
        line(c, 3, 17, 12, 17);
        c.drawCircle(14.5f, 17, 2.4f, p);
        line(c, 17, 17, 21, 17);
        break;
      case "more":
        for (int i = 0; i < 3; i++) dot(c, 5 + i * 7, 12, 1.6f);
        break;
      case "warn":
        c.drawCircle(12, 12, 9, p);
        line(c, 12, 7, 12, 13);
        dot(c, 12, 17, 1.1f);
        break;
      case "chart":
        p.setStrokeWidth(3);
        line(c, 5, 13, 5, 20);
        line(c, 12, 5, 12, 20);
        line(c, 19, 9, 19, 20);
        break;
      case "grid":
        for (int a = 0; a < 2; a++)
          for (int b = 0; b < 2; b++) box(c, 3 + a * 11, 3 + b * 11, 7, 7, 2);
        break;
      case "search":
        c.drawCircle(10, 10, 7, p);
        line(c, 15, 15, 21, 21);
        break;
      case "theme":
        c.drawCircle(12, 12, 9, p);
        p.setStyle(Paint.Style.FILL);
        c.drawArc(3, 3, 21, 21, 90, 180, true, p);
        break;
      case "play":
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        line(c, 7, 4.5f, 19, 12, 7, 19.5f, 7, 4.5f);
        break;
      case "edit":
        line(c, 4, 16, 16, 4, 20, 8, 8, 20, 3, 21, 4, 16);
        line(c, 13, 7, 17, 11);
        break;
      case "logo":
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff62c3ff);
        c.save();
        c.rotate(-16, 10, 12);
        box(c, 2.5f, 2, 15.8f, 18.8f, 4);
        c.restore();
        c.rotate(10, 13, 12);
        p.setShader(
            new LinearGradient(3, 4, 19, 22, 0xff5195ff, 0xff3e50e9, Shader.TileMode.CLAMP));
        box(c, 5.6f, 3, 16.5f, 19, 4.5f);
        p.setShader(null);
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.3f);
        line(c, 9.7f, 12.4f, 12.8f, 15.4f, 18, 9.6f);
        break;
    }
    c.restore();
  }
}
