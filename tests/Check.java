package cn.shiti.glass;

import static cn.shiti.glass.Question.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class Check {
  public static void main(String[] args) throws Exception {
    for (String path : args)
      for (Tables.Grid g : Tables.read(Files.readAllBytes(Paths.get(path)))) {
        Import.Mapping m = new Import.Mapping(g);
        Import.Batch b = new Import.Batch(m);
        System.out.println(
            g.name + " " + g.rows.size() + " " + m.first + " " + Arrays.toString(m.cols));
        System.out.println(
            "Usable "
                + (b.items.size() - b.pending)
                + ", types "
                + Arrays.toString(b.counts)
                + " pending "
                + b.pending
                + " adjusted "
                + b.changed
                + " merged "
                + b.merged
                + " dup "
                + b.duplicateRows);
        for (Question q : b.items)
          if (!Import.continuous(q.stem).equals(q.stem))
            throw new AssertionError("Unexpected break in row " + q.row);
        for (Question q : b.items)
          if (q.pending() || !q.note.isEmpty()) System.out.println(q.row + " " + q.issue + q.note);
        if (System.getenv("DUMP") != null) {
          List<String> lines = new ArrayList<>();
          for (Question q : b.items)
            lines.add(q.row + "\t" + q.answer + "\t" + q.type + "\t" + q.opts.length);
          Files.write(Paths.get(System.getenv("DUMP")), lines, StandardCharsets.UTF_8);
        }
      }
  }
}
