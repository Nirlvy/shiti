package cn.shiti.glass;

import static cn.shiti.glass.Question.*;

import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

final class Store extends SQLiteOpenHelper {
  final SQLiteDatabase db;

  Store(Context c) {
    super(c.getApplicationContext(), "shiti.db", null, 3);
    db = getWritableDatabase();
    db.enableWriteAheadLogging();
  }

  public void onConfigure(SQLiteDatabase d) {
    d.setForeignKeyConstraintsEnabled(true);
  }

  public void onCreate(SQLiteDatabase d) {
    d.execSQL(
        "CREATE TABLE bank(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,session TEXT,seq"
            + " INTEGER DEFAULT 0,study INTEGER DEFAULT 0)");
    d.execSQL(
        "CREATE TABLE q(id INTEGER PRIMARY KEY AUTOINCREMENT,b INTEGER NOT NULL REFERENCES bank(id)"
            + " ON DELETE CASCADE,src INTEGER,cat TEXT,kind INTEGER,stem TEXT,opts TEXT,ans"
            + " INTEGER,extra TEXT,raw TEXT,issue TEXT,note TEXT,star INTEGER DEFAULT 0,tries"
            + " INTEGER DEFAULT 0,errors INTEGER DEFAULT 0,streak INTEGER DEFAULT 0,stamp INTEGER"
            + " DEFAULT 0)");
    d.execSQL("CREATE INDEX q_bank ON q(b,cat,kind)");
    d.execSQL(
        "CREATE TABLE log(id INTEGER PRIMARY KEY AUTOINCREMENT,qid INTEGER NOT NULL REFERENCES"
            + " q(id) ON DELETE CASCADE,t INTEGER,mode INTEGER,pick INTEGER,ok INTEGER)");
    d.execSQL("CREATE INDEX byQ ON log(qid,t)");
    d.execSQL("CREATE INDEX byT ON log(t)");
  }

  public void onUpgrade(SQLiteDatabase d, int oldVersion, int newVersion) {
    // SQLiteOpenHelper wraps this in a transaction. Keep stable row ids, all answer
    // bits, log records, stars, counters and in-progress orderings for playable rows.
    if (oldVersion >= 3) return;
    long last = 0;
    while (true) {
      List<Question> batch = new ArrayList<>();
      try (Cursor c = d.rawQuery("SELECT * FROM q WHERE id>? ORDER BY id LIMIT 256", args(last))) {
        while (c.moveToNext()) batch.add(read(c));
      }
      if (batch.isEmpty()) return;
      for (Question q : batch) {
        last = q.id;
        boolean reflowed = Import.reflow(q);
        if (oldVersion < 2 && upgradePending(q)) {
          d.update("q", values(q), "id=?", args(q.id));
        } else if (reflowed) {
          ContentValues text = new ContentValues();
          text.put("stem", q.stem);
          text.put("opts", new JSONArray(Arrays.asList(q.opts)).toString());
          d.update("q", text, "id=?", args(q.id));
        }
      }
    }
  }

  static boolean upgradePending(Question q) {
    if (!q.pending() || !"选项有空白或重复".equals(q.issue)) return false;
    Import.resolve(q);
    return q.mergedOptions;
  }

  static class Stat {
    long id;
    String name;
    int total, seen, tries, errors, star, weak, fixed, pending, today, changed;
    int[] types = new int[4];

    String rate() {
      return tries == 0 ? "—" : pct(tries - errors, tries) + "%";
    }
  }

  static String[] args(long i) {
    return new String[] {Long.toString(i)};
  }

  List<Long> ids() {
    ArrayList<Long> ids = new ArrayList<>();
    try (Cursor c = db.rawQuery("SELECT id FROM bank ORDER BY id DESC", null)) {
      while (c.moveToNext()) ids.add(c.getLong(0));
    }
    return ids;
  }

  static long midnight(int offset) {
    return LocalDate.now()
        .plusDays(offset)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli();
  }

  int daily(long id, int day) {
    try (Cursor c =
        db.rawQuery(
            "SELECT count(*) FROM log JOIN q ON qid=q.id WHERE b=? AND t>=? AND t<?",
            new String[] {"" + id, "" + midnight(day), "" + midnight(day + 1)})) {
      c.moveToFirst();
      return c.getInt(0);
    }
  }

  Stat stat(long id) {
    Stat s = new Stat();
    s.id = id;
    try (Cursor c = db.rawQuery("SELECT name FROM bank WHERE id=?", args(id))) {
      if (!c.moveToFirst()) return null;
      s.name = c.getString(0);
    }
    try (Cursor c =
        db.rawQuery(
            "SELECT count(*),sum(tries>0),sum(tries),sum(errors),sum(star),sum(errors>0 AND"
                + " streak<3),sum(errors>0 AND"
                + " streak>=3),sum(kind=1),sum(kind=2),sum(kind=3),sum(note<>'') FROM q WHERE b=?"
                + " AND ans>0",
            args(id))) {
      c.moveToFirst();
      s.total = c.getInt(0);
      s.seen = c.getInt(1);
      s.tries = c.getInt(2);
      s.errors = c.getInt(3);
      s.star = c.getInt(4);
      s.weak = c.getInt(5);
      s.fixed = c.getInt(6);
      for (int i = 1; i <= 3; i++) s.types[i] = c.getInt(6 + i);
      s.changed = c.getInt(10);
    }
    try (Cursor c = db.rawQuery("SELECT count(*) FROM q WHERE b=? AND ans=0", args(id))) {
      c.moveToFirst();
      s.pending = c.getInt(0);
    }
    s.today = daily(id, 0);
    return s;
  }

  Map<String, Integer> categories(long id) {
    Map<String, Integer> result = new LinkedHashMap<>();
    try (Cursor c =
        db.rawQuery(
            "SELECT cat,count(*) FROM q WHERE b=? AND ans>0 GROUP BY cat ORDER BY count(*) DESC",
            args(id))) {
      while (c.moveToNext()) result.put(c.getString(0), c.getInt(1));
    }
    return result;
  }

  static ContentValues values(Question q) {
    ContentValues c = new ContentValues();
    c.put("b", q.bank);
    c.put("src", q.row);
    c.put("cat", q.cat);
    c.put("kind", q.type);
    c.put("stem", q.stem);
    c.put("opts", new JSONArray(Arrays.asList(q.opts)).toString());
    c.put("ans", q.answer);
    c.put("extra", q.extra);
    c.put("raw", q.raw);
    c.put("issue", q.issue);
    c.put("note", q.note);
    return c;
  }

  static Question read(Cursor c) {
    Question q = new Question();
    q.id = c.getLong(0);
    q.bank = c.getLong(1);
    q.row = c.getInt(2);
    q.cat = c.getString(3);
    q.type = c.getInt(4);
    q.stem = c.getString(5);
    try {
      JSONArray a = new JSONArray(c.getString(6));
      q.opts = new String[a.length()];
      for (int i = 0; i < a.length(); i++) q.opts[i] = a.getString(i);
    } catch (JSONException e) {
      throw new IllegalStateException(e);
    }
    q.answer = c.getInt(7);
    q.extra = c.getString(8);
    q.raw = c.getString(9);
    q.issue = c.getString(10);
    q.note = c.getString(11);
    q.star = c.getInt(12) == 1;
    q.tries = c.getInt(13);
    q.errors = c.getInt(14);
    q.streak = c.getInt(15);
    q.last = c.getLong(16);
    return q;
  }

  Question get(long id) {
    try (Cursor c = db.rawQuery("SELECT * FROM q WHERE id=?", args(id))) {
      return c.moveToFirst() ? read(c) : null;
    }
  }

  void update(Question q) {
    db.update("q", values(q), "id=?", args(q.id));
  }

  void star(Question q) {
    q.star = !q.star;
    db.execSQL("UPDATE q SET star=? WHERE id=?", new Object[] {q.star ? 1 : 0, q.id});
  }

  void rename(long id, String name) {
    db.execSQL("UPDATE bank SET name=? WHERE id=?", new Object[] {name, id});
  }

  void delete(long id) {
    db.delete("bank", "id=?", args(id));
  }

  long create(String name) {
    ContentValues row = new ContentValues();
    row.put("name", name);
    return db.insertOrThrow("bank", null, row);
  }

  static class Added {
    long bank;
    int imported, pending, dups, conflicts;
  }

  Added add(String name, long into, Import.Batch batch) {
    Added got = new Added();
    db.beginTransaction();
    try {
      got.bank = into == 0 ? create(name) : into;
      Map<String, Integer> seen = new HashMap<>();
      if (into != 0)
        try (Cursor c = db.rawQuery("SELECT * FROM q WHERE b=?", args(into))) {
          while (c.moveToNext()) {
            Question q = read(c);
            seen.put(q.key(), q.answer);
          }
        }
      for (Question q : batch.items) {
        if (into != 0) {
          Integer prior = seen.get(q.key());
          if (prior != null) {
            if (prior == q.answer) {
              got.dups++;
              continue;
            }
            Import.bad(q, "题库已有同题，答案不同，请核对");
            got.conflicts++;
          }
        }
        q.bank = got.bank;
        q.id = db.insertOrThrow("q", null, values(q));
        if (q.pending()) got.pending++;
        else got.imported++;
      }
      db.setTransactionSuccessful();
      return got;
    } finally {
      db.endTransaction();
    }
  }

  static final String[] filters = {
    "ans>0",
    "ans>0 AND errors>0 AND streak<3",
    "ans>0 AND errors>0 AND streak>=3",
    "ans>0 AND star=1",
    "ans=0",
    "ans>0 AND note<>''",
    "ans>0 AND tries=0"
  };

  List<Question> list(
      long bank,
      int filter,
      String cat,
      int type,
      String search,
      int limit,
      int offset,
      boolean brief) {
    String where = "b=? AND " + filters[filter];
    ArrayList<String> a = new ArrayList<>();
    a.add("" + bank);
    if (!cat.isEmpty()) {
      where += " AND cat=?";
      a.add(cat);
    }
    if (type != 0) {
      where += " AND kind=?";
      a.add("" + type);
    }
    if (!search.isEmpty()) {
      where += " AND (instr(stem,?)>0 OR instr(opts,?)>0 OR cast(src as text)=?)";
      a.add(search);
      a.add(search);
      a.add(search);
    }
    String order = filter == 1 || filter == 2 ? "errors DESC,stamp DESC" : "id";
    String sql =
        "SELECT "
            + (brief ? "id,tries,errors,streak,stamp,star,ans,kind" : "*")
            + " FROM q WHERE "
            + where
            + " ORDER BY "
            + order;
    if (limit > 0) sql += " LIMIT " + limit + " OFFSET " + offset;
    ArrayList<Question> result = new ArrayList<>();
    try (Cursor c = db.rawQuery(sql, a.toArray(new String[0]))) {
      while (c.moveToNext()) {
        if (!brief) {
          result.add(read(c));
          continue;
        }
        Question q = new Question();
        q.id = c.getLong(0);
        q.tries = c.getInt(1);
        q.errors = c.getInt(2);
        q.streak = c.getInt(3);
        q.last = c.getLong(4);
        q.star = c.getInt(5) > 0;
        q.answer = c.getInt(6);
        q.type = c.getInt(7);
        result.add(q);
      }
    }
    return result;
  }

  int pointer(long bank, int mode) {
    try (Cursor c =
        db.rawQuery(
            "SELECT " + (mode == STUDY ? "study" : "seq") + " FROM bank WHERE id=?", args(bank))) {
      c.moveToFirst();
      return c.getInt(0);
    }
  }

  void save(Round r) {
    db.execSQL("UPDATE bank SET session=? WHERE id=?", new Object[] {r.save(), r.bank});
  }

  Round round(long id) {
    try (Cursor c = db.rawQuery("SELECT session FROM bank WHERE id=?", args(id))) {
      if (!c.moveToFirst() || c.isNull(0)) return null;
      try {
        return new Round(id, c.getString(0));
      } catch (Exception e) {
        return null;
      }
    }
  }

  void record(Question q, int pick, int mode, long t) {
    q.record(pick, t);
    db.execSQL(
        "UPDATE q SET tries=?,errors=?,streak=?,stamp=? WHERE id=?",
        new Object[] {q.tries, q.errors, q.streak, q.last, q.id});
    db.execSQL(
        "INSERT INTO log(qid,t,mode,pick,ok) VALUES(?,?,?,?,?)",
        new Object[] {q.id, t, mode, pick, pick == q.answer ? 1 : 0});
  }

  void commit(Round r, boolean finish) {
    if (r.done) return;
    db.beginTransaction();
    try {
      int a = r.mode == EXAM ? 0 : r.pos, n = r.mode == EXAM ? r.ids.length : r.pos + 1;
      for (int i = a; i < n; i++) {
        if (r.locked[i]) continue;
        if (r.picks[i] != 0 && r.mode != STUDY)
          record(get(r.ids[i]), r.picks[i], r.mode, System.currentTimeMillis());
        r.locked[i] = true;
      }
      if (r.mode == ORDER || r.mode == STUDY)
        db.execSQL(
            "UPDATE bank SET " + (r.mode == STUDY ? "study" : "seq") + "=? WHERE id=?",
            new Object[] {r.ids[r.pos], r.bank});
      r.done = finish;
      save(r);
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
  }

  static String csv(String s) {
    if (s.matches("(?s)^[=+@\\-\\t\\r].*")) s = "'" + s;
    return "\"" + s.replace("\"", "\"\"") + "\"";
  }

  void logCsv(OutputStream stream, long b) throws Exception {
    try (Writer out = new BufferedWriter(new OutputStreamWriter(stream, StandardCharsets.UTF_8));
        Cursor c =
            db.rawQuery(
                "SELECT src,cat,kind,stem,t,mode,pick,ans,ok FROM log JOIN q ON q.id=qid WHERE b=?"
                    + " ORDER BY log.id",
                args(b))) {
      out.write("\ufeff原表行,分类,题型,题干,作答时间,模式,所选字母(原序),答案字母(原序),结果\r\n");
      java.text.SimpleDateFormat fmt =
          new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA);
      Question q = new Question();
      while (c.moveToNext())
        out.write(
            c.getInt(0)
                + ","
                + csv(c.getString(1))
                + ","
                + TYPES[c.getInt(2)]
                + ","
                + csv(c.getString(3))
                + ","
                + fmt.format(new Date(c.getLong(4)))
                + ","
                + MODES[c.getInt(5)]
                + ","
                + q.letters(c.getInt(6), "ABCDEFGHIJKL")
                + ","
                + q.letters(c.getInt(7), "ABCDEFGHIJKL")
                + ","
                + (c.getInt(8) == 1 ? "正确" : "错误")
                + "\r\n");
    }
  }

  // A backup is portable data only. Restore always creates an independent bank.
  void backup(OutputStream stream, long b) throws Exception {
    try (Writer out =
        new BufferedWriter(
            new OutputStreamWriter(new GZIPOutputStream(stream), StandardCharsets.UTF_8))) {
      out.write(new JSONArray().put("SHITI-1").put(stat(b).name).toString() + "\n");
      try (Cursor c = db.rawQuery("SELECT * FROM q WHERE b=? ORDER BY id", args(b))) {
        while (c.moveToNext()) {
          JSONArray a = new JSONArray().put("q");
          for (int i = 0; i <= 12; i++) a.put(c.getString(i));
          out.write(a.toString() + "\n");
        }
      }
      try (Cursor c =
          db.rawQuery(
              "SELECT qid,t,mode,pick FROM log JOIN q ON qid=q.id WHERE b=? ORDER BY log.id",
              args(b))) {
        while (c.moveToNext())
          out.write(
              new JSONArray()
                      .put("a")
                      .put(c.getLong(0))
                      .put(c.getLong(1))
                      .put(c.getInt(2))
                      .put(c.getInt(3))
                      .toString()
                  + "\n");
      }
      out.write("end\n");
    }
  }

  long restore(InputStream stream) throws Exception {
    db.beginTransaction();
    try (BufferedReader in =
        new BufferedReader(
            new InputStreamReader(new GZIPInputStream(stream), StandardCharsets.UTF_8))) {
      JSONArray head = new JSONArray(in.readLine());
      if (!"SHITI-1".equals(head.getString(0))) throw new IOException("备份格式不匹配");
      long bank = create(head.getString(1) + "（恢复）");
      Map<Long, Long> map = new HashMap<>();
      String line;
      int n = 0;
      while ((line = in.readLine()) != null && !line.equals("end")) {
        if (++n > 1200000 || line.length() > 500000) throw new IOException("备份内容过大");
        JSONArray a = new JSONArray(line);
        if (a.getString(0).equals("q")) {
          Question q = new Question();
          q.bank = bank;
          q.row = a.getInt(3);
          q.cat = a.getString(4);
          q.type = a.getInt(5);
          q.stem = a.getString(6);
          JSONArray opts = new JSONArray(a.getString(7));
          q.opts = new String[opts.length()];
          for (int j = 0; j < opts.length(); j++) q.opts[j] = opts.getString(j);
          q.answer = a.getInt(8);
          q.extra = a.getString(9);
          q.raw = a.getString(10);
          q.issue = a.getString(11);
          q.note = a.getString(12);
          Import.reflow(q);
          upgradePending(q);
          if (q.type < 1
              || q.type > 3
              || q.answer < 0
              || q.answer != 0
                  && (q.opts.length > 12 || q.opts.length < 2 || q.answer >= 1 << q.opts.length))
            throw new IOException("备份中的题目格式有误");
          ContentValues v = values(q);
          v.put("star", a.getInt(13) == 1 ? 1 : 0);
          map.put(a.getLong(1), db.insertOrThrow("q", null, v));
        } else {
          Long id = map.get(a.getLong(1));
          int mode = a.getInt(3);
          if (id == null || mode < 0 || mode >= MODES.length) throw new IOException("记录格式有误");
          record(get(id), a.getInt(4), mode, a.getLong(2));
        }
      }
      if (line == null || map.isEmpty()) throw new IOException("备份不完整");
      db.setTransactionSuccessful();
      return bank;
    } finally {
      db.endTransaction();
    }
  }
}
