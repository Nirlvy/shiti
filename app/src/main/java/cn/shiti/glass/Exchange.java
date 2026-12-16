package cn.shiti.glass;

import static cn.shiti.glass.Question.*;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.Callable;

abstract class Exchange extends Dashboard {
  List<Tables.Grid> grids;
  Import.Mapping mapping;
  Import.Batch batch;
  int sheet;
  String fileName = "", bankName = "";
  long destination, exportBank;

  interface Result<T> {
    void done(T value);
  }

  <T> void work(String label, Callable<T> task, Result<T> next) {
    ProgressDialog dlg =
        new ProgressDialog(
            this,
            dark ? AlertDialog.THEME_DEVICE_DEFAULT_DARK : AlertDialog.THEME_DEVICE_DEFAULT_LIGHT);
    dlg.setMessage(label);
    dlg.setCancelable(false);
    dlg.show();
    io.execute(
        () -> {
          try {
            T result = task.call();
            runOnUiThread(
                () -> {
                  if (isFinishing() || isDestroyed()) return;
                  dlg.dismiss();
                  next.done(result);
                });
          } catch (Exception | OutOfMemoryError error) {
            runOnUiThread(
                () -> {
                  if (isFinishing() || isDestroyed()) return;
                  dlg.dismiss();
                  String msg = error.getMessage();
                  if (msg == null
                      || msg.length() > 200
                      || !(error instanceof IOException
                          || error instanceof IllegalArgumentException)
                      || !msg.matches("(?s).*[一-龥].*")) msg = "无法处理此文件。请确认文件完整、未加密，或另存为 XLSX 重试。";
                  dialog("操作未完成").setMessage(msg).setPositiveButton("知道了", null).show();
                });
          }
        });
  }

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (b != null) {
      destination = b.getLong("destination");
      exportBank = b.getLong("exportBank");
    }
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putLong("destination", destination);
    b.putLong("exportBank", exportBank);
  }

  void loadFile() {
    destination = appendTo;
    appendTo = 0;
    open(IMPORT);
  }

  void loadDemo() {
    work(
        "正在准备示例题…",
        () -> {
          byte[] data = Tables.bytes(getAssets().open("demo.csv"), Tables.MAX);
          Import.Mapping m = new Import.Mapping(Tables.read(data).get(0));
          return store.add(m.bank(), 0, new Import.Batch(m));
        },
        a -> {
          activate(a.bank);
          tab(0);
        });
  }

  void open(int code) {
    Intent i =
        new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*");
    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false);
    try {
      startActivityForResult(i, code);
    } catch (ActivityNotFoundException err) {
      toast("请先启用系统文件管理器");
    }
  }

  void export(int which) {
    if (which == RESTORE) {
      open(RESTORE);
      return;
    }
    exportBank = current;
    String hint =
        which == TEMPLATE
            ? "拾题导入模板.xlsx"
            : (stat.name.replaceAll("[\\\\/:*?\"<>|]", "_")
                + (which == LOGS ? "-作答明细.csv" : "-备份.shiti"));
    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
    i.setType(
        which == TEMPLATE
            ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            : which == LOGS ? "text/csv" : "application/octet-stream");
    i.putExtra(Intent.EXTRA_TITLE, hint);
    try {
      startActivityForResult(i, which);
    } catch (ActivityNotFoundException err) {
      toast("请先启用系统文件管理器");
    }
  }

  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (result != RESULT_OK || data == null || data.getData() == null) return;
    Uri uri = data.getData();
    ContentResolver resolver = getContentResolver();
    if (request == IMPORT) {
      String name = "新题库";
      try (Cursor c =
          resolver.query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
        if (c != null && c.moveToFirst() && c.getString(0) != null)
          name = c.getString(0).replaceFirst("\\.[^.]+$", "");
      } catch (Exception ignored) {
      }
      fileName = name;
      work(
          "正在读取题库…",
          () -> Tables.read(Tables.bytes(resolver.openInputStream(uri), Tables.MAX)),
          s -> {
            grids = s;
            selectSheet(0);
          });
    } else if (request == RESTORE) {
      work(
          "正在恢复题库与记录…",
          () -> store.restore(resolver.openInputStream(uri)),
          id -> {
            activate(id);
            tab(0);
            toast("已恢复为新题库");
          });
    } else if (request >= TEMPLATE && request <= LOGS) {
      work(
          "正在保存文件…",
          () -> {
            try (OutputStream out = resolver.openOutputStream(uri, "wt")) {
              if (out == null) throw new IOException("无法写入所选位置");
              if (request == TEMPLATE)
                out.write(Tables.bytes(getAssets().open("template.xlsx"), Tables.MAX));
              else if (request == LOGS) store.logCsv(out, exportBank);
              else store.backup(out, exportBank);
            }
            return true;
          },
          ok -> toast("已保存"));
    }
  }

  void selectSheet(int index) {
    batch = null;
    sheet = index;
    mapping = new Import.Mapping(grids.get(index));
    bankName = mapping.bank();
    if (bankName.isEmpty()) bankName = fileName;
    analyze();
  }

  void analyze() {
    if (!mapping.ready()) {
      columns();
      return;
    }
    work(
        "正在匹配选项和答案…",
        () -> new Import.Batch(mapping),
        b -> {
          batch = b;
          preview();
        });
  }

  void leaveImport() {
    grids = null;
    batch = null;
    mapping = null;
    destination = 0;
    tab(1);
  }

  void sheetPicker() {
    String[] names = new String[grids.size()];
    for (int i = 0; i < names.length; i++) names[i] = grids.get(i).name;
    choose("选择工作表", names, sheet, this::selectSheet);
  }

  void preview() {
    page(-1, this::leaveImport, true);
    LinearLayout h = head("导入预览", back);
    add(h, link("调整列", this::columns), W, W, 0);
    if (grids.size() > 1)
      fill(body, link("工作表  " + mapping.grid.name + "  ⌄", this::sheetPicker), 10);
    int ready = batch.items.size() - batch.pending;
    LinearLayout p = hero(body, 17);
    LinearLayout r = fill(p, row(), 0);
    metric(r, "" + ready, "可练习");
    split(r);
    metric(r, "" + batch.pending, "待核对");
    split(r);
    metric(r, "" + batch.duplicateRows.size(), "重复跳过");
    divider(p, 16, 13);
    fill(
        p,
        small("单选 " + batch.counts[1] + "    多选 " + batch.counts[2] + "    判断 " + batch.counts[3]),
        0);
    if (batch.changed > 0) fill(p, small(batch.changed + " 题已按答案数量调整题型，导入后可在题库查看。"), 7);
    if (batch.merged > 0) fill(p, small("已合并 " + batch.merged + " 题中的重复选项，并同步更新答案。"), 7);
    if (batch.pending > 0) fill(p, txt("待核对题目将单独保存，修正前不参与练习。", 13, amber, false), 9);
    if (!batch.duplicateRows.isEmpty())
      fill(
          p,
          link(
              "查看重复行",
              () ->
                  dialog("重复行")
                      .setMessage(
                          batch
                                  .duplicateRows
                                  .subList(0, Math.min(150, batch.duplicateRows.size()))
                                  .toString()
                              + "\n题干、选项与答案一致的题只保留一份。")
                      .setPositiveButton("知道了", null)
                      .show()),
          4);
    if (!store.ids().isEmpty()) {
      Store.Stat s = store.stat(destination);
      fill(
          body,
          link(
              s == null ? "新建题库  ⌄" : "追加到「" + s.name + "」  ⌄",
              () -> {
                List<Long> ids = store.ids();
                ids.add(0, 0L);
                String[] arr = new String[ids.size()];
                arr[0] = "新建题库";
                for (int i = 1; i < arr.length; i++) arr[i] = "追加到 " + store.stat(ids.get(i)).name;
                choose(
                    "导入位置",
                    arr,
                    ids.indexOf(destination),
                    i -> {
                      destination = ids.get(i);
                      preview();
                    });
              }),
          8);
    }
    EditText name = input("请输入题库名称", bankName, false);
    if (destination == 0) {
      label(body, "题库名称", 14);
      fill(body, name, 7);
    }
    if (!batch.items.isEmpty())
      primary(
          body,
          "确认导入",
          "import",
          15,
          () -> {
            bankName = name.getText().toString().trim();
            if (destination == 0 && bankName.isEmpty()) {
              name.setError("请填写题库名");
              return;
            }
            int skipped = batch.duplicateRows.size();
            work(
                "正在保存到本机…",
                () -> store.add(bankName, destination, batch),
                a -> {
                  activate(a.bank);
                  grids = null;
                  mapping = null;
                  batch = null;
                  destination = 0;
                  tab(0);
                  toast(
                      "新增 "
                          + a.imported
                          + " 题，待核对 "
                          + a.pending
                          + " 题，跳过重复 "
                          + (a.dups + skipped)
                          + " 行");
                });
          });
    else fill(body, small("没有发现题目，请调整列或起始行。"), 15);
    if (batch.pending > 0) {
      label(body, "需核对的原表行", 19);
      LinearLayout issues = card(body, 9);
      int seen = 0;
      for (Question q : batch.items)
        if (q.pending()) {
          if (seen++ >= 25) {
            fill(issues, small("更多待核对题目将保留在题库中"), 7);
            break;
          }
          fill(issues, small("第 " + q.row + " 行    " + q.issue), seen == 1 ? 0 : 6);
        }
    }
    label(body, "题目预览", 19);
    int shown = 0;
    for (Question q : batch.items)
      if (!q.pending() && shown < 3) {
        shown++;
        LinearLayout v = card(body, 10);
        fill(v, small("第 " + q.row + " 行    " + q.cat + "    " + TYPES[q.type]), 0);
        fill(v, txt(q.stem, 16, ink, true), 10);
        for (int j = 0; j < q.opts.length; j++)
          fill(
              v,
              txt(
                  (char) ('A' + j) + "   " + q.opts[j],
                  14,
                  (q.answer & (1 << j)) != 0 ? good : sub,
                  false),
              7);
        fill(
            v, txt("答案  " + q.letters(q.answer, q.order(false, new Random())), 14, good, true), 11);
      }
  }

  void columns() {
    int[] previous = mapping.cols.clone();
    int prevFirst = mapping.first;
    page(
        -1,
        batch == null
            ? this::leaveImport
            : () -> {
              System.arraycopy(previous, 0, mapping.cols, 0, previous.length);
              mapping.first = prevFirst;
              preview();
            },
        true);
    head("调整列", back);
    if (grids.size() > 1)
      fill(body, link("工作表  " + mapping.grid.name + "  ⌄", this::sheetPicker), 10);
    fill(body, small("题干、答案为必选。选项可合在一列，或分别指定 A 至 H 列。判断题可省略选项。"), 12);
    LinearLayout conf = card(body, 14);
    fill(conf, txt("首道题所在行", 15, ink, true), 0);
    EditText first = fill(conf, input("原表行号", "" + mapping.first, false), 7);
    first.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    String[] names = new String[mapping.grid.cols + 1];
    names[0] = "未使用";
    for (int j = 0; j < mapping.grid.cols; j++) {
      String k = mapping.grid.at(mapping.head, j);
      if (k.isEmpty()) k = mapping.grid.at(mapping.first, j);
      names[j + 1] =
          colName(j) + " 列    " + k.substring(0, Math.min(26, k.length())).replace('\n', ' ');
    }
    for (int j = 0; j < mapping.cols.length; j++) {
      int index = j;
      LinearLayout r = fill(conf, row(), 6);
      r.setMinimumHeight(d(45));
      add(r, txt(Import.LABELS[j], 15, ink, true), 80, W, 0);
      TextView choice = flex(r, one(txt(names[mapping.cols[j] + 1], 14, blue, false)), W);
      add(r, glyph("down", sub), 17, 17, 0);
      tap(
          r,
          () ->
              choose(
                  Import.LABELS[index],
                  names,
                  mapping.cols[index] + 1,
                  i -> {
                    mapping.cols[index] = i - 1;
                    choice.setText(names[i]);
                  }));
    }
    primary(
        body,
        "重新预览",
        "check",
        14,
        () -> {
          try {
            mapping.first = Integer.parseInt(first.getText().toString());
            if (mapping.first < 1) throw new Exception();
          } catch (Exception e) {
            toast("请填写有效行号");
            return;
          }
          if (!mapping.ready()) {
            toast("请选择不同的题干列和答案列");
            return;
          }
          analyze();
        });
  }

  static String colName(int col) {
    return (col >= 26 ? String.valueOf((char) ('A' + col / 26 - 1)) : "") + (char) ('A' + col % 26);
  }
}
