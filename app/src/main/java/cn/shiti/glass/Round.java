package cn.shiti.glass;

import static cn.shiti.glass.Question.*;

import java.util.*;
import org.json.*;

final class Round {
  int mode, pos;
  long bank, end;
  boolean done;
  long[] ids;
  int[] picks;
  boolean[] locked;
  String[] orders;
  String category = "";
  int type;

  Round(
      long b, int mode, List<Question> list, boolean shuffle, int mins, String category, int type) {
    this.mode = mode;
    this.bank = b;
    this.category = category;
    this.type = type;
    int n = list.size();
    ids = new long[n];
    picks = new int[n];
    orders = new String[n];
    locked = new boolean[n];
    Random rand = new Random();
    for (int i = 0; i < n; i++) {
      Question q = list.get(i);
      ids[i] = q.id;
      orders[i] = q.order(shuffle, rand);
    }
    if (mode == EXAM) end = System.currentTimeMillis() + mins * 60000L;
  }

  int count() {
    int n = 0;
    for (int i = 0; i < ids.length; i++) if (mode == EXAM ? picks[i] != 0 : locked[i]) n++;
    return n;
  }

  int unanswered() {
    return ids.length - count();
  }

  String save() {
    JSONArray a = new JSONArray();
    a.put(mode).put(pos).put(end).put(done).put(category).put(type);
    for (int j = 0; j < ids.length; j++)
      a.put(new JSONArray().put(ids[j]).put(picks[j]).put(locked[j]).put(orders[j]));
    return a.toString();
  }

  Round(long b, String s) throws JSONException {
    bank = b;
    JSONArray a = new JSONArray(s);
    mode = a.getInt(0);
    pos = a.getInt(1);
    end = a.getLong(2);
    done = a.getBoolean(3);
    category = a.getString(4);
    type = a.getInt(5);
    int n = a.length() - 6;
    ids = new long[n];
    picks = new int[n];
    orders = new String[n];
    locked = new boolean[n];
    for (int j = 0; j < n; j++) {
      JSONArray item = a.getJSONArray(j + 6);
      ids[j] = item.getLong(0);
      picks[j] = item.getInt(1);
      locked[j] = item.getBoolean(2);
      orders[j] = item.getString(3);
    }
  }
}
