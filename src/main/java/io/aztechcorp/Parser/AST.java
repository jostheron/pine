package io.aztechcorp.Parser;

import io.aztechcorp.*;

import java.util.Arrays;
import java.util.List;

public class AST {

    static class NumLit implements INode {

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

    static class Id implements INode {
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

    static class Unary implements INode {
        final String op;
        final INode rhs;
        final boolean isLogicNot;

        Unary(String op, INode rhs, boolean isLogicNot) {
            this.op = op;
            this.rhs = rhs;
            this.isLogicNot = isLogicNot;
        }

        public Series eval(Context ctx) {
            Series r = rhs.eval(ctx);
            if (isLogicNot) {
                if (r.type != Enums.SType.BOOL) throw new RuntimeException("not expects boolean series");
                boolean[] b = new boolean[r.bool.length];
                for (int i = 0; i < b.length; i++) b[i] = !r.bool[i];
                return new Series(b);
            }
            if (op.equals("-")) {
                if (r.type != Enums.SType.NUM) throw new RuntimeException("unary - expects numeric");
                double[] x = r.num;
                double[] y = new double[x.length];
                for (int i = 0; i < x.length; i++) y[i] = -x[i];
                return new Series(y);
            }
            throw new RuntimeException("Unknown unary op: " + op);
        }
    }

    static class Binary implements INode {
        final String op;
        final INode a, b;
        final boolean isLogic;

        Binary(String op, INode a, INode b, boolean isLogic) {
            this.op = op;
            this.a = a;
            this.b = b;
            this.isLogic = isLogic;
        }

        public Series eval(Context ctx) {
            Series A = a.eval(ctx), B = b.eval(ctx);
            int n = ctx.len;
            if (isLogic) {
                if (A.type != Enums.SType.BOOL || B.type != Enums.SType.BOOL)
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
            if (A.type != Enums.SType.NUM || B.type != Enums.SType.NUM)
                throw new RuntimeException("numeric op expects numbers");
        }
    }

    static class Call implements INode {
        final String name;
        final List<INode> args;

        Call(String n, List<INode> a) {
            this.name = n.toLowerCase();
            this.args = a;
        }

        public Series eval(Context ctx) {
            switch (name) {
                case "sma":
                    return Functions.sma(evalNum(args.get(0), ctx), (int) roundScalar(args.get(1), ctx));
                case "ema":
                    return Functions.ema(evalNum(args.get(0), ctx), (int) roundScalar(args.get(1), ctx));
                case "rsi":
                    return Functions.rsi(evalNum(args.get(0), ctx), (int) roundScalar(args.get(1), ctx));
                case "highest":
                    return Functions.highest(evalNum(args.get(0), ctx), (int) roundScalar(args.get(1), ctx));
                case "lowest":
                    return Functions.lowest(evalNum(args.get(0), ctx), (int) roundScalar(args.get(1), ctx));
                case "nz": {
                    double[] s = evalNum(args.get(0), ctx);
                    double v = args.size() > 1 ? roundScalar(args.get(1), ctx) : 0.0;
                    double[] out = s.clone();
                    for (int i = 0; i < out.length; i++) if (Double.isNaN(out[i])) out[i] = v;
                    return new Series(out);
                }
                case "crossover":
                    return Functions.crossover(evalNum(args.get(0), ctx), evalNum(args.get(1), ctx));
                case "crossunder":
                    return Functions.crossunder(evalNum(args.get(0), ctx), evalNum(args.get(1), ctx));
                default:
                    throw new RuntimeException("Unknown function: " + name);
            }
        }

        double[] evalNum(INode n, Context ctx) {
            Series s = n.eval(ctx);
            if (s.type != Enums.SType.NUM) throw new RuntimeException("function expects numeric series");
            return s.num;
        }

        double roundScalar(INode n, Context ctx) {
            Series s = n.eval(ctx);
            if (s.type != Enums.SType.NUM) throw new RuntimeException("length must be numeric");
            return s.num.length > 0 ? s.num[0] : 0;
        }
    }
}
