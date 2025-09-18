package io.aztechcorp.Parser;


import io.aztechcorp.*;

public class Statement {

    public static class StmtAssign implements IStmt {
        final String name;
        final INode expr;

        public StmtAssign(String n, INode e) {
            this.name = n;
            this.expr = e;
        }

        public void run(Context ctx) {
            ctx.vars.put(name, expr.eval(ctx));
        }
    }

    public static class StmtPlot implements IStmt {

        final String id;

        public StmtPlot(String id) {
            this.id = id;
        }

        public void run(Context ctx) {
            ctx.plots.add(id);
        }
    }

    public static class StmtEntry implements IStmt {

        final String tag;
        final String dir;
        final INode cond;

        public StmtEntry(String tag, String dir, INode cond) {
            this.tag = tag;
            this.dir = dir.toLowerCase();
            this.cond = cond;
        }

        public void run(Context ctx) {
            Series s = cond.eval(ctx);
            if (s.type != Enums.SType.BOOL) throw new RuntimeException("entry when= must be boolean series");
            ctx.entries.add(new EntryDef(tag, dir, s.bool));
        }
    }

    public static class StmtClose implements IStmt {
        final String tag;
        final INode cond;

        public StmtClose(String tag, INode cond) {
            this.tag = tag;
            this.cond = cond;
        }

        public void run(Context ctx) {
            Series s = cond.eval(ctx);
            if (s.type != Enums.SType.BOOL) throw new RuntimeException("close when= must be boolean series");
            ctx.closes.add(new Statement.CloseDef(tag, s.bool));
        }
    }

    public static class EntryDef {
        public final String tag;
        public final String dir;
        public final boolean[] when;

        EntryDef(String t, String d, boolean[] w) {
            tag = t;
            dir = d;
            when = w;
        }
    }

    public static class CloseDef {
        public final String tag;
        public final boolean[] when;

        CloseDef(String t, boolean[] w) {
            tag = t;
            when = w;
        }
    }

}
