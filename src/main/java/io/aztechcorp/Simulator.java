package io.aztechcorp;

import io.aztechcorp.Parser.Statement;

import java.text.SimpleDateFormat;
import java.util.*;

class Simulator {
    final List<Data.Bar> bars;
    final Context ctx;
    final Map<String, Trade> openLong = new HashMap<>();
    final Map<String, Trade> openShort = new HashMap<>();
    final List<Trade> closed = new ArrayList<>();

    Simulator(List<Data.Bar> bars, Context ctx) {
        this.bars = bars;
        this.ctx = ctx;
    }

    void run() {
        int n = bars.size();
        for (int i = 0; i < n; i++) {
            double price = bars.get(i).close;
            long time = bars.get(i).time;

            // handle closes first
            for (Statement.CloseDef c : ctx.closes) {
                if (c.when[i]) {
                    Trade tL = openLong.remove(c.tag);
                    if (tL != null) { tL.exitIdx = i; tL.exitPrice = price; closed.add(tL); }
                    Trade tS = openShort.remove(c.tag);
                    if (tS != null) { tS.exitIdx = i; tS.exitPrice = price; closed.add(tS); }
                }
            }

            // then entries
            for (Statement.EntryDef e : ctx.entries) {
                if (e.when[i]) {
                    if (e.dir.equals("long") && !openLong.containsKey(e.tag)) {
                        Trade t = new Trade(e.tag, "long", i, price, time);
                        openLong.put(e.tag, t);
                    } else if (e.dir.equals("short") && !openShort.containsKey(e.tag)) {
                        Trade t = new Trade(e.tag, "short", i, price, time);
                        openShort.put(e.tag, t);
                    }
                }
            }
        }

        // close any open at last bar
        int last = bars.size() - 1;
        double px = bars.get(last).close;
        long lastTime = bars.get(last).time;
        for (Trade t : openLong.values()) { t.exitIdx = last; t.exitPrice = px; closed.add(t); }
        for (Trade t : openShort.values()) { t.exitIdx = last; t.exitPrice = px; closed.add(t); }
        openLong.clear(); openShort.clear();
    }

    double pnl() {
        double p = 0;
        for (Trade t : closed) {
            double r = t.dir.equals("long") ? (t.exitPrice - t.entryPrice) : (t.entryPrice - t.exitPrice);
            p += r;
        }
        return p;
    }

    void printSummary() {
        System.out.println("==== Trades ====");
        for (Trade t : closed) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'");
            sdf.setTimeZone(TimeZone.getTimeZone("UTC"));

            System.out.printf(Locale.US, "%s %s entry=%d @%.2f (time=%s) exit=%d @%.2f PnL=%.2f\n",
                    t.tag, t.dir, t.entryIdx, t.entryPrice, sdf.format(new Date(t.dateInstant)),
                    t.exitIdx, t.exitPrice,
                    t.dir.equals("long") ? (t.exitPrice - t.entryPrice) : (t.entryPrice - t.exitPrice));
        }
        System.out.printf(Locale.US, "Total PnL: %.2f (per 1 unit)\n", pnl());
    }
}