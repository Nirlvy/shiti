package cn.shiti.glass;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.math.BigDecimal;

/** Shared practice preference. Keep the chosen duration when the switch is off. */
final class AdvanceSettings {
  private static final String ENABLED = "autoNextCorrect";
  private static final String DELAY = "autoNextMillis";
  private static final int[] PRESETS = {0, 500, 1000, 2000};
  private static final int MAX_MS = 60000;

  private static int millis(SharedPreferences prefs) {
    int ms = prefs.getInt(DELAY, 1000);
    return ms < 0 || ms > MAX_MS ? 1000 : ms;
  }

  static int delay(SharedPreferences prefs) {
    return prefs.getBoolean(ENABLED, true) ? millis(prefs) : -1;
  }

  static String seconds(int ms) {
    return BigDecimal.valueOf(ms, 3).stripTrailingZeros().toPlainString();
  }

  static int parseMillis(String value) {
    String s = value.trim().replace(',', '.');
    if (!s.matches("(?:[0-9]{1,3}(?:\\.[0-9]{0,2})?|\\.[0-9]{1,2})")) return -1;
    int ms = new BigDecimal(s).movePointRight(3).intValueExact();
    return ms <= MAX_MS ? ms : -1;
  }

  static void addTo(Dashboard a, LinearLayout parent) {
    LinearLayout choices = a.row();
    boolean enabled = a.prefs.getBoolean(ENABLED, true);
    a.switchRow(
        parent,
        "答对后自动下一题",
        enabled,
        (v, on) -> {
          a.prefs.edit().putBoolean(ENABLED, on).apply();
          choices.setVisibility(on ? View.VISIBLE : View.GONE);
        });
    a.fill(parent, choices, 2);
    choices.setPadding(0, 0, 0, a.d(6));
    choices.setVisibility(enabled ? View.VISIBLE : View.GONE);
    TextView[] buttons = new TextView[PRESETS.length + 1];
    Runnable refresh =
        () -> {
          int delay = millis(a.prefs);
          int selected = PRESETS.length;
          for (int i = 0; i < PRESETS.length; i++) if (delay == PRESETS[i]) selected = i;
          for (int i = 0; i < buttons.length; i++) {
            boolean active = i == selected;
            TextView t = buttons[i];
            boolean custom = i == PRESETS.length;
            String label =
                custom
                    ? (active ? seconds(delay) + " 秒" : "自定义")
                    : PRESETS[i] == 0 ? "立即" : seconds(PRESETS[i]) + " 秒";
            t.setText(label);
            t.setContentDescription(custom && active ? "自定义停留时间，" + label : label);
            t.setSelected(active);
            t.setTextColor(active ? (a.dark ? 0xff102541 : Color.WHITE) : a.blue);
            t.setBackground(
                a.shape(active ? a.blue : Optics.alpha(a.blue, a.dark ? 34 : 21), 19, 0));
          }
        };
    for (int i = 0; i < buttons.length; i++) {
      int index = i;
      if (i > 0) a.gap(choices, 5);
      TextView t = buttons[i] = a.flex(choices, a.center(a.one(a.txt("", 13, a.blue, true))), 39);
      t.setAutoSizeTextTypeUniformWithConfiguration(10, 13, 1, TypedValue.COMPLEX_UNIT_SP);
      a.tap(
          t,
          () -> {
            if (index == PRESETS.length) edit(a, refresh);
            else {
              a.prefs.edit().putInt(DELAY, PRESETS[index]).apply();
              refresh.run();
            }
          });
    }
    refresh.run();
  }

  private static void edit(Dashboard a, Runnable refresh) {
    LinearLayout content = a.col();
    a.pad(content, 24, 14);
    EditText field = a.input("停留秒数", seconds(millis(a.prefs)), false);
    field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    field.setImeOptions(EditorInfo.IME_ACTION_DONE);
    field.setGravity(Gravity.CENTER);
    field.setSelectAllOnFocus(true);
    field.setContentDescription("答对后停留秒数");
    a.fill(content, field, 0);
    a.fill(content, a.small("可填 0 到 60 秒，最多两位小数。填 0 立即切题。"), 10);
    AlertDialog dialog =
        a.dialog("答对后停留时间（秒）")
            .setView(content)
            .setPositiveButton("确定", null)
            .setNegativeButton("取消", null)
            .create();
    Runnable apply =
        () -> {
          int ms = parseMillis(field.getText().toString());
          if (ms < 0) {
            field.setError("请输入 0 到 60 之间的秒数，最多两位小数");
            return;
          }
          a.prefs.edit().putInt(DELAY, ms).apply();
          refresh.run();
          dialog.dismiss();
        };
    dialog.setOnShowListener(
        d -> {
          dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> apply.run());
          field.requestFocus();
        });
    field.setOnEditorActionListener(
        (v, id, e) -> {
          if (id != EditorInfo.IME_ACTION_DONE) return false;
          apply.run();
          return true;
        });
    dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    dialog.show();
  }
}
