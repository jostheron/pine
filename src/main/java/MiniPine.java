import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.aztechcorp.Data;
import io.aztechcorp.LoadBars;

import java.io.InputStream;
import java.util.*;
import java.text.SimpleDateFormat;

/**
 * Mini PineScript-style engine (proof of concept)
 * ------------------------------------------------
 * Supports a tiny Pine-like DSL with:
 * - Inputs: open, high, low, close, volume (series)
 * - Assignments:   name = <expr>
 * - Functions:     sma(series, length), ema(series, length), rsi(series, length)
 * highest(series, length), lowest(series, length)
 * crossover(a, b), crossunder(a, b), nz(series, value)
 * - Operators:     +, -, *, /, ^, parentheses
 * - Comparisons:   >, >=, <, <=, ==, !=  (return boolean series)
 * - Logical:       and, or, not          (boolean series)
 * - Plot hint:     plot(id)              (no rendering, collects outputs)
 * - Strategy:      strategy.entry(name, dir, when=boolExpr)
 * strategy.close(name, when=boolExpr)
 * dir is: long or short
 * <p>
 * What this does:
 * - Parses the DSL
 * - Computes series for each bar
 * - Simulates simple entries/exits (one position per direction)
 * - Prints trade log & final P/L in main()
 * <p>
 * Limitations:
 * - Not full PineScript. It is a compact demo you can extend.
 * - No security(), no time/var/barstate, etc.
 * - No plotting UI (but collects declared plots).
 */
public class MiniPine {

    // ======== Data model for bars ========
    public static class Bar {
        public final long time; // epoch millis (optional)
        public final double open, high, low, close, volume;

        public Bar(long time, double open, double high, double low, double close, double volume) {
            this.time = time;
            this.open = open;
            this.high = high;
            this.low = low;
            this.close = close;
            this.volume = volume;
        }
    }

    // ======== Series type ========
    enum SType {NUM, BOOL}

    static class Series {
        final SType type;
        final double[] num; // used if type == NUM
        final boolean[] bool; // used if type == BOOL

        Series(double[] num) {
            this.type = SType.NUM;
            this.num = num;
            this.bool = null;
        }

        Series(boolean[] bool) {
            this.type = SType.BOOL;
            this.num = null;
            this.bool = bool;
        }

        int len() {
            return type == SType.NUM ? num.length : bool.length;
        }
    }

    // ======== Tokenizer ========
    enum TKind {ID, NUM, LPAREN, RPAREN, COMMA, EQ, OP, NEWLINE, KW_AND, KW_OR, KW_NOT, EOF}

    static class Token {
        final TKind kind;
        final String text;

        Token(TKind k, String t) {
            this.kind = k;
            this.text = t;
        }

        public String toString() {
            return kind + "(" + text + ")";
        }
    }

    static class Lexer {
        private final String src;
        private int i = 0;
        private final int n;

        Lexer(String s) {
            this.src = s.replace("\r", "");
            this.n = src.length();
        }

        boolean isWS(char c) {
            return c == ' ' || c == '\t';
        }

        boolean isIDStart(char c) {
            return Character.isLetter(c) || c == '_' || c == '.';
        }

        boolean isIDPart(char c) {
            return Character.isLetterOrDigit(c) || c == '_' || c == '.';
        }

        Token next() {
            while (i < n) {
                char c = src.charAt(i);
                if (c == '/' && i + 1 < n && src.charAt(i + 1) == '/') { // comment till EOL
                    while (i < n && src.charAt(i) != '\n') i++;
                    continue;
                }
                if (c == '\n') {
                    i++;
                    return new Token(TKind.NEWLINE, "\n");
                }
                if (isWS(c)) {
                    i++;
                    continue;
                }
                if (c == '(') {
                    i++;
                    return new Token(TKind.LPAREN, "(");
                }
                if (c == ')') {
                    i++;
                    return new Token(TKind.RPAREN, ")");
                }
                if (c == ',') {
                    i++;
                    return new Token(TKind.COMMA, ",");
                }
                if (c == '=') {
                    i++;
                    return new Token(TKind.EQ, "=");
                }
                if ("+-*/^><!".indexOf(c) >= 0) {
                    int j = i + 1;
                    if (j < n) {
                        char d = src.charAt(j);
                        if ((c == '>' || c == '<' || c == '!' || c == '=') && d == '=') {
                            i += 2;
                            return new Token(TKind.OP, "" + c + d);
                        }
                    }
                    i++;
                    return new Token(TKind.OP, "" + c);
                }
                if (Character.isDigit(c) || (c == '.' && i + 1 < n && Character.isDigit(src.charAt(i + 1)))) {
                    int j = i;
                    boolean dot = false;
                    while (j < n) {
                        char d = src.charAt(j);
                        if (Character.isDigit(d)) {
                            j++;
                            continue;
                        }
                        if (d == '.' && !dot) {
                            dot = true;
                            j++;
                            continue;
                        }
                        break;
                    }
                    String num = src.substring(i, j);
                    i = j;
                    return new Token(TKind.NUM, num);
                }
                if (isIDStart(c)) {
                    int j = i + 1;
                    while (j < n && isIDPart(src.charAt(j))) j++;
                    String id = src.substring(i, j);
                    i = j;
                    String low = id.toLowerCase();
                    if (low.equals("and")) return new Token(TKind.KW_AND, id);
                    if (low.equals("or")) return new Token(TKind.KW_OR, id);
                    if (low.equals("not")) return new Token(TKind.KW_NOT, id);
                    return new Token(TKind.ID, id);
                }
                throw new RuntimeException("Unexpected char: " + c);
            }
            return new Token(TKind.EOF, "");
        }
    }

    // ======== AST ========
    interface Node {
        Series eval(Context ctx);
    }

    static class NumLit implements Node {
        final double value;

        NumLit(double v) {
            this.value = v;
        }

        public Series eval(Context ctx) {
            double[] out = new double[ctx.len];
            Arrays.fill(out, value);
            return new Series(out);
        }
    }

    static class Id implements Node {
        final String name;

        Id(String n) {
            this.name = n;
        }

        public Series eval(Context ctx) {
            Series s = ctx.vars.get(name);
            if (s == null) throw new RuntimeException("Unknown id: " + name);
            return s;
        }
    }

    static class Unary implements Node {
        final String op;
        final Node rhs;
        final boolean isLogicNot;

        Unary(String op, Node rhs, boolean isLogicNot) {
            this.op = op;
            this.rhs = rhs;
            this.isLogicNot = isLogicNot;
        }

        public Series eval(Context ctx) {
            Series r = rhs.eval(ctx);
            if (isLogicNot) {
                if (r.type != SType.BOOL) throw new RuntimeException("not expects boolean series");
                boolean[] b = new boolean[r.bool.length];
                for (int i = 0; i < b.length; i++) b[i] = !r.bool[i];
                return new Series(b);
            }
            if (op.equals("-")) {
                if (r.type != SType.NUM) throw new RuntimeException("unary - expects numeric");
                double[] x = r.num;
                double[] y = new double[x.length];
                for (int i = 0; i < x.length; i++) y[i] = -x[i];
                return new Series(y);
            }
            throw new RuntimeException("Unknown unary op: " + op);
        }
    }

    static class Binary implements Node {
        final String op;
        final Node a, b;
        final boolean isLogic;

        Binary(String op, Node a, Node b, boolean isLogic) {
            this.op = op;
            this.a = a;
            this.b = b;
            this.isLogic = isLogic;
        }

        public Series eval(Context ctx) {
            Series A = a.eval(ctx), B = b.eval(ctx);
            int n = ctx.len;
            if (isLogic) {
                if (A.type != SType.BOOL || B.type != SType.BOOL)
                    throw new RuntimeException("logical ops expect booleans");
                boolean[] out = new boolean[n];
                switch (op) {
                    case "and":
                        for (int i = 0; i < n; i++) out[i] = A.bool[i] && B.bool[i];
                        break;
                    case "or":
                        for (int i = 0; i < n; i++) out[i] = A.bool[i] || B.bool[i];
                        break;
                    default:
                        throw new RuntimeException("bad logic op");
                }
                return new Series(out);
            }
            switch (op) {
                case "+": {
                    ensureNum(A, B);
                    double[] out = new double[n];
                    for (int i = 0; i < n; i++) out[i] = A.num[i] + B.num[i];
                    return new Series(out);
                }
                case "-": {
                    ensureNum(A, B);
                    double[] out = new double[n];
                    for (int i = 0; i < n; i++) out[i] = A.num[i] - B.num[i];
                    return new Series(out);
                }
                case "*": {
                    ensureNum(A, B);
                    double[] out = new double[n];
                    for (int i = 0; i < n; i++) out[i] = A.num[i] * B.num[i];
                    return new Series(out);
                }
                case "/": {
                    ensureNum(A, B);
                    double[] out = new double[n];
                    for (int i = 0; i < n; i++) out[i] = A.num[i] / B.num[i];
                    return new Series(out);
                }
                case "^": {
                    ensureNum(A, B);
                    double[] out = new double[n];
                    for (int i = 0; i < n; i++) out[i] = Math.pow(A.num[i], B.num[i]);
                    return new Series(out);
                }
                case ">": {
                    ensureNum(A, B);
                    boolean[] out = new boolean[n];
                    for (int i = 0; i < n; i++) out[i] = A.num[i] > B.num[i];
                    return new Series(out);
                }
                case ">=": {
                    ensureNum(A, B);
                    boolean[] out = new boolean[n];
                    for (int i = 0; i < n; i++) out[i] = A.num[i] >= B.num[i];
                    return new Series(out);
                }
                case "<": {
                    ensureNum(A, B);
                    boolean[] out = new boolean[n];
                    for (int i = 0; i < n; i++) out[i] = A.num[i] < B.num[i];
                    return new Series(out);
                }
                case "<=": {
                    ensureNum(A, B);
                    boolean[] out = new boolean[n];
                    for (int i = 0; i < n; i++) out[i] = A.num[i] <= B.num[i];
                    return new Series(out);
                }
                case "==": {
                    ensureNum(A, B);
                    boolean[] out = new boolean[n];
                    for (int i = 0; i < n; i++) out[i] = A.num[i] == B.num[i];
                    return new Series(out);
                }
                case "!=": {
                    ensureNum(A, B);
                    boolean[] out = new boolean[n];
                    for (int i = 0; i < n; i++) out[i] = A.num[i] != B.num[i];
                    return new Series(out);
                }
            }
            throw new RuntimeException("Unknown binary op: " + op);
        }

        void ensureNum(Series A, Series B) {
            if (A.type != SType.NUM || B.type != SType.NUM) throw new RuntimeException("numeric op expects numbers");
        }
    }

    static class Call implements Node {
        final String name;
        final List<Node> args;

        Call(String n, List<Node> a) {
            this.name = n.toLowerCase();
            this.args = a;
        }

        public Series eval(Context ctx) {
            switch (name) {
                case "sma":
                    return sma(evalNum(args.get(0), ctx), (int) roundScalar(args.get(1), ctx));
                case "ema":
                    return ema(evalNum(args.get(0), ctx), (int) roundScalar(args.get(1), ctx));
                case "rsi":
                    return rsi(evalNum(args.get(0), ctx), (int) roundScalar(args.get(1), ctx));
                case "highest":
                    return highest(evalNum(args.get(0), ctx), (int) roundScalar(args.get(1), ctx));
                case "lowest":
                    return lowest(evalNum(args.get(0), ctx), (int) roundScalar(args.get(1), ctx));
                case "nz": {
                    double[] s = evalNum(args.get(0), ctx);
                    double v = args.size() > 1 ? roundScalar(args.get(1), ctx) : 0.0;
                    double[] out = s.clone();
                    for (int i = 0; i < out.length; i++) if (Double.isNaN(out[i])) out[i] = v;
                    return new Series(out);
                }
                case "crossover":
                    return crossover(evalNum(args.get(0), ctx), evalNum(args.get(1), ctx));
                case "crossunder":
                    return crossunder(evalNum(args.get(0), ctx), evalNum(args.get(1), ctx));
                default:
                    throw new RuntimeException("Unknown function: " + name);
            }
        }

        double[] evalNum(Node n, Context ctx) {
            Series s = n.eval(ctx);
            if (s.type != SType.NUM) throw new RuntimeException("function expects numeric series");
            return s.num;
        }

        double roundScalar(Node n, Context ctx) {
            Series s = n.eval(ctx);
            if (s.type != SType.NUM) throw new RuntimeException("length must be numeric");
            return s.num.length > 0 ? s.num[0] : 0;
        }
    }

    // ======== Parser (Pratt) ========
    static class Parser {
        final List<Token> toks;
        int p = 0;

        Parser(Lexer lx) {
            toks = new ArrayList<>();
            Token t;
            while ((t = lx.next()).kind != TKind.EOF) toks.add(t);
            toks.add(new Token(TKind.EOF, ""));
        }

        Token peek() {
            return toks.get(p);
        }

        Token eat() {
            return toks.get(p++);
        }

        boolean match(TKind k) {
            if (peek().kind == k) {
                p++;
                return true;
            }
            return false;
        }

        Stmt parseLine() {
            while (peek().kind == TKind.NEWLINE) eat();
            if (peek().kind == TKind.EOF) return null;
            if (peek().kind == TKind.ID && peek().text.equals("plot")) {
                eat();
                expect(TKind.LPAREN, "(");
                String id = expect(TKind.ID, "identifier").text;
                expect(TKind.RPAREN, ")");
                consumeNewlines();
                return new StmtPlot(id);
            }
            if (peek().kind == TKind.ID && peek().text.startsWith("strategy.")) {
                String head = eat().text;
                expect(TKind.LPAREN, "(");
                if (head.equals("strategy.entry")) {
                    String tag = expect(TKind.ID, "entry name").text;
                    expect(TKind.COMMA, ",");
                    String dir = expect(TKind.ID, "direction").text;
                    expect(TKind.COMMA, ",");
                    String whenKey = expect(TKind.ID, "when").text;
                    if (!whenKey.equals("when")) throw new RuntimeException("expected 'when='");
                    expect(TKind.EQ, "=");
                    Node expr = parseExpr(0);
                    expect(TKind.RPAREN, ")");
                    consumeNewlines();
                    return new StmtEntry(tag, dir, expr);
                } else if (head.equals("strategy.close")) {
                    String tag = expect(TKind.ID, "entry name").text;
                    expect(TKind.COMMA, ",");
                    String whenKey = expect(TKind.ID, "when").text;
                    if (!whenKey.equals("when")) throw new RuntimeException("expected 'when='");
                    expect(TKind.EQ, "=");
                    Node expr = parseExpr(0);
                    expect(TKind.RPAREN, ")");
                    consumeNewlines();
                    return new StmtClose(tag, expr);
                } else {
                    throw new RuntimeException("Unsupported strategy call: " + head);
                }
            }
            String id = expect(TKind.ID, "identifier").text;
            expect(TKind.EQ, "=");
            Node rhs = parseExpr(0);
            consumeNewlines();
            return new StmtAssign(id, rhs);
        }

        void consumeNewlines() {
            while (peek().kind == TKind.NEWLINE) eat();
        }

        Token expect(TKind k, String who) {
            Token t = eat();
            if (t.kind != k) throw new RuntimeException("Expected " + who + ", got " + t);
            return t;
        }

        static Map<String, Integer> PREC = new HashMap<>();

        static {
            PREC.put("or", 1);
            PREC.put("and", 2);
            PREC.put("==", 3);
            PREC.put("!=", 3);
            PREC.put(">", 3);
            PREC.put(">=", 3);
            PREC.put("<", 3);
            PREC.put("<=", 3);
            PREC.put("+", 4);
            PREC.put("-", 4);
            PREC.put("*", 5);
            PREC.put("/", 5);
            PREC.put("^", 6);
        }

        Node parseExpr(int minPrec) {
            Node lhs = parseUnary();
            while (true) {
                Token t = peek();
                String op = null;
                boolean isLogic = false;
                if (t.kind == TKind.OP) op = t.text;
                else if (t.kind == TKind.KW_AND) {
                    op = "and";
                    isLogic = true;
                } else if (t.kind == TKind.KW_OR) {
                    op = "or";
                    isLogic = true;
                } else break;
                Integer prec = PREC.get(op);
                if (prec == null || prec < minPrec) break;
                eat();
                Node rhs = parseExpr(prec + (op.equals("^") ? 0 : 1));
                lhs = new Binary(op, lhs, rhs, isLogic);
            }
            return lhs;
        }

        Node parseUnary() {
            Token t = peek();
            if (t.kind == TKind.OP && t.text.equals("-")) {
                eat();
                return new Unary("-", parseUnary(), false);
            }
            if (t.kind == TKind.KW_NOT) {
                eat();
                return new Unary("not", parseUnary(), true);
            }
            return parsePrimary();
        }

        Node parsePrimary() {
            Token t = eat();
            switch (t.kind) {
                case NUM:
                    return new NumLit(Double.parseDouble(t.text));
                case ID: {
                    if (peek().kind == TKind.LPAREN) {
                        eat();
                        List<Node> args = new ArrayList<>();
                        if (peek().kind != TKind.RPAREN) {
                            args.add(parseExpr(0));
                            while (peek().kind == TKind.COMMA) {
                                eat();
                                args.add(parseExpr(0));
                            }
                        }
                        expect(TKind.RPAREN, ")");
                        return new Call(t.text, args);
                    }
                    return new Id(t.text);
                }
                case LPAREN: {
                    Node e = parseExpr(0);
                    expect(TKind.RPAREN, ")");
                    return e;
                }
                default:
                    throw new RuntimeException("Unexpected token: " + t);
            }
        }
    }

    // ======== Statements ========
    interface Stmt {
        void run(Context ctx);
    }

    static class StmtAssign implements Stmt {
        final String name;
        final Node expr;

        StmtAssign(String n, Node e) {
            this.name = n;
            this.expr = e;
        }

        public void run(Context ctx) {
            ctx.vars.put(name, expr.eval(ctx));
        }
    }

    static class StmtPlot implements Stmt {
        final String id;

        StmtPlot(String id) {
            this.id = id;
        }

        public void run(Context ctx) {
            ctx.plots.add(id);
        }
    }

    static class StmtEntry implements Stmt {
        final String tag;
        final String dir;
        final Node cond;

        StmtEntry(String tag, String dir, Node cond) {
            this.tag = tag;
            this.dir = dir.toLowerCase();
            this.cond = cond;
        }

        public void run(Context ctx) {
            Series s = cond.eval(ctx);
            if (s.type != SType.BOOL) throw new RuntimeException("entry when= must be boolean series");
            ctx.entries.add(new EntryDef(tag, dir, s.bool));
        }
    }

    static class StmtClose implements Stmt {
        final String tag;
        final Node cond;

        StmtClose(String tag, Node cond) {
            this.tag = tag;
            this.cond = cond;
        }

        public void run(Context ctx) {
            Series s = cond.eval(ctx);
            if (s.type != SType.BOOL) throw new RuntimeException("close when= must be boolean series");
            ctx.closes.add(new CloseDef(tag, s.bool));
        }
    }

    static class EntryDef {
        final String tag, dir;
        final boolean[] when;

        EntryDef(String t, String d, boolean[] w) {
            tag = t;
            dir = d;
            when = w;
        }
    }

    static class CloseDef {
        final String tag;
        final boolean[] when;

        CloseDef(String t, boolean[] w) {
            tag = t;
            when = w;
        }
    }

    // ======== Execution Context ========
    static class Context {
        final int len;
        final Map<String, Series> vars = new HashMap<>();
        final List<String> plots = new ArrayList<>();
        final List<EntryDef> entries = new ArrayList<>();
        final List<CloseDef> closes = new ArrayList<>();

        Context(List<Bar> bars) {
            this.len = bars.size();
            double[] open = new double[len], high = new double[len], low = new double[len], close = new double[len], vol = new double[len];
            long[] time = new long[len];
            for (int i = 0; i < len; i++) {
                Bar b = bars.get(i);
                time[i] = b.time;
                open[i] = b.open;
                high[i] = b.high;
                low[i] = b.low;
                close[i] = b.close;
                vol[i] = b.volume;
            }
            vars.put("open", new Series(open));
            vars.put("high", new Series(high));
            vars.put("low", new Series(low));
            vars.put("close", new Series(close));
            vars.put("volume", new Series(vol));
            vars.put("time", new Series(open.clone()));
            // numeric placeholder
        }
    }

    // ======== Built-ins (vectorized) ========
    static Series sma(double[] s, int len) {
        int n = s.length;
        double[] out = new double[n];
        Arrays.fill(out, Double.NaN);
        if (len <= 0) return new Series(out);
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += s[i];
            if (i >= len) sum -= s[i - len];
            if (i >= len - 1) out[i] = sum / len;
        }
        return new Series(out);
    }

    static Series ema(double[] s, int len) {
        int n = s.length;
        double[] out = new double[n];
        Arrays.fill(out, Double.NaN);
        if (len <= 0) return new Series(out);
        double k = 2.0 / (len + 1.0);
        double prev = s[0];
        for (int i = 0; i < n; i++) {
            if (i == 0) {
                out[i] = s[i];
                prev = s[i];
            } else {
                prev = s[i] * k + prev * (1.0 - k);
                out[i] = prev;
            }
        }
        return new Series(out);
    }

    static Series highest(double[] s, int len) {
        int n = s.length;
        double[] out = new double[n];
        Arrays.fill(out, Double.NaN);
        if (len <= 0) return new Series(out);
        Deque<Integer> dq = new ArrayDeque<>();
        for (int i = 0; i < n; i++) {
            while (!dq.isEmpty() && dq.peekFirst() <= i - len) dq.pollFirst();
            while (!dq.isEmpty() && s[dq.peekLast()] <= s[i]) dq.pollLast();
            dq.addLast(i);
            if (i >= len - 1) out[i] = s[dq.peekFirst()];
        }
        return new Series(out);
    }

    static Series lowest(double[] s, int len) {
        int n = s.length;
        double[] out = new double[n];
        Arrays.fill(out, Double.NaN);
        if (len <= 0) return new Series(out);
        Deque<Integer> dq = new ArrayDeque<>();
        for (int i = 0; i < n; i++) {
            while (!dq.isEmpty() && dq.peekFirst() <= i - len) dq.pollFirst();
            while (!dq.isEmpty() && s[dq.peekLast()] >= s[i]) dq.pollLast();
            dq.addLast(i);
            if (i >= len - 1) out[i] = s[dq.peekFirst()];
        }
        return new Series(out);
    }

    static Series rsi(double[] close, int len) {
        int n = close.length;
        double[] out = new double[n];
        Arrays.fill(out, Double.NaN);
        if (len <= 0) return new Series(out);
        double avgGain = 0, avgLoss = 0;
        for (int i = 1; i <= len && i < n; i++) {
            double ch = close[i] - close[i - 1];
            avgGain += Math.max(0, ch);
            avgLoss += Math.max(0, -ch);
        }
        avgGain /= len;
        avgLoss /= len;
        for (int i = len; i < n; i++) {
            if (i > len) {
                double ch = close[i] - close[i - 1];
                double gain = Math.max(0, ch), loss = Math.max(0, -ch);
                avgGain = (avgGain * (len - 1) + gain) / len;
                avgLoss = (avgLoss * (len - 1) + loss) / len;
            }
            double rs = avgLoss == 0 ? 100 : avgGain / avgLoss;
            out[i] = 100.0 - (100.0 / (1.0 + rs));
        }
        return new Series(out);
    }

    static Series crossover(double[] a, double[] b) {
        int n = a.length;
        boolean[] out = new boolean[n];
        for (int i = 1; i < n; i++) out[i] = (a[i - 1] <= b[i - 1]) && (a[i] > b[i]);
        return new Series(out);
    }

    static Series crossunder(double[] a, double[] b) {
        int n = a.length;
        boolean[] out = new boolean[n];
        for (int i = 1; i < n; i++) out[i] = (a[i - 1] >= b[i - 1]) && (a[i] < b[i]);
        return new Series(out);
    }

    // ======== Strategy Simulator (very simple) ========
    static class Trade {
        final String tag;
        final String dir;
        final int entryIdx;
        final double entryPrice;
        int exitIdx = -1;
        double exitPrice;
        long dateInstant;

        Trade(String tag, String dir, int entryIdx, double entryPrice, long dateInstant) {
            this.tag = tag;
            this.dir = dir;
            this.entryIdx = entryIdx;
            this.entryPrice = entryPrice;
            this.dateInstant = dateInstant;
        }
    }

    static class Simulator {
        final List<Bar> bars;
        final Context ctx;
        final Map<String, Trade> openLong = new HashMap<>();
        final Map<String, Trade> openShort = new HashMap<>();
        final List<Trade> closed = new ArrayList<>();

        Simulator(List<Bar> bars, Context ctx) {
            this.bars = bars;
            this.ctx = ctx;
        }

        void run() {
            int n = bars.size();
            for (int i = 0; i < n; i++) {
                double price = bars.get(i).close;
                long time = bars.get(i).time;
                // handle closes first
                for (CloseDef c : ctx.closes) {
                    if (c.when[i]) {
                        Trade tL = openLong.remove(c.tag);
                        if (tL != null) {
                            tL.exitIdx = i;
                            tL.exitPrice = price;
                            closed.add(tL);
                        }
                        Trade tS = openShort.remove(c.tag);
                        if (tS != null) {
                            tS.exitIdx = i;
                            tS.exitPrice = price;
                            closed.add(tS);
                        }
                    }
                }
                // then entries
                for (EntryDef e : ctx.entries) {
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
            for (Trade t : openLong.values()) {
                t.exitIdx = last;
                t.exitPrice = px;
                closed.add(t);
            }
            for (Trade t : openShort.values()) {
                t.exitIdx = last;
                t.exitPrice = px;
                closed.add(t);
            }
            openLong.clear();
            openShort.clear();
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
                System.out.printf(Locale.US, "%s %s entry=%d @%.2f (time=%s) exit=%d @%.2f PnL=%.2f\n", t.tag, t.dir, t.entryIdx, t.entryPrice, sdf.format(new Date(t.dateInstant)), t.exitIdx, t.exitPrice, t.dir.equals("long") ? (t.exitPrice - t.entryPrice) : (t.entryPrice - t.exitPrice));
            }
            System.out.printf(Locale.US, "Total PnL: %.2f (per 1 unit)\n", pnl());
        }
    }

    // ======== Program ========
    static class Program {
        final List<Stmt> stmts = new ArrayList<>();

        static Program parse(String script) {
            Parser p = new Parser(new Lexer(script));
            Program prog = new Program();
            Stmt s;
            while ((s = p.parseLine()) != null) prog.stmts.add(s);
            return prog;
        }

        Context run(List<Bar> bars) {
            Context ctx = new Context(bars);
            for (Stmt s : stmts) s.run(ctx);
            return ctx;
        }
    }

    //load data
    public static List<Bar> loadBarsFromClasspath(String resource) throws Exception {
        List<Bar> bars = new ArrayList<>();
        ObjectMapper mapper = new ObjectMapper();

        try (InputStream in = LoadBars.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) throw new RuntimeException("Resource not found: " + resource);
            JsonNode arr = mapper.readTree(in);
            for (JsonNode node : arr) {
                JsonNode k = node.get("k");
                if (k != null) {
                    long t = k.get("t").asLong();
                    double o = Double.parseDouble(k.get("o").asText());
                    double h = Double.parseDouble(k.get("h").asText());
                    double l = Double.parseDouble(k.get("l").asText());
                    double c = Double.parseDouble(k.get("c").asText());
                    double v = Double.parseDouble(k.get("v").asText());
                    bars.add(new Bar(t, o, h, l, c, v));
                }
            }
        }
        return bars;
    }
// ======== Demo main ========

    public static void main(String[] args) throws Exception {
        // 1) Generate a toy price series (random walk) for demonstration
        List<Bar> bars = loadBarsFromClasspath("btcusdt-price-data.json");
        System.out.println("Loaded " + bars.size() + " bars. First close: " + bars.get(0).close);
        // 2) Mini Pine-like script
        String script = String.join("\n", "// EMA crossover demo", "fast = ema(close, 12)", "slow = ema(close, 26)", "goLong = crossover(fast, slow)", "goFlat = crossunder(fast, slow)", "plot(fast)", "plot(slow)", "strategy.entry(Long, long, when=goLong)", "strategy.close(Long, when=goFlat)");
        // 3) Run
        Program prog = Program.parse(script);
        Context ctx = prog.run(bars);
        Simulator sim = new Simulator(bars, ctx);
        sim.run();
        sim.printSummary();
    }
}
