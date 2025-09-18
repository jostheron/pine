package io.aztechcorp.Parser;

import io.aztechcorp.Enums;
import io.aztechcorp.IStmt;
import io.aztechcorp.Lexer.Lexer;
import io.aztechcorp.Lexer.Token;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Parser {

    final List<Token> toks;
    int p = 0;

    // Pratt parser with precedence table
    Map<String, Integer> PREC = new HashMap<>();

    {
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

    public Parser(Lexer lx) {
        toks = new ArrayList<>();
        Token t;
        while ((t = lx.next()).kind != Enums.TKind.EOF) toks.add(t);
        toks.add(new Token(Enums.TKind.EOF, ""));
    }

    Token peek() {
        return toks.get(p);
    }

    Token eat() {
        return toks.get(p++);
    }

    boolean match(Enums.TKind k) {
        if (peek().kind == k) {
            p++;

            return true;
        }

        return false;
    }

    Token expect(Enums.TKind k, String who) {
        Token t = eat();
        if (t.kind != k) throw new RuntimeException("Expected " + who + ", got " + t);

        return t;
    }

    // Grammar for a line:  ID '=' expr   |   'plot' '(' ID ')'
    public IStmt parseLine() {
        while (peek().kind == Enums.TKind.NEWLINE) eat();

        if (peek().kind == Enums.TKind.EOF) return null;

        if (peek().kind == Enums.TKind.ID && peek().text.equals("plot")) {
            eat();
            expect(Enums.TKind.LPAREN, "(");
            String id = expect(Enums.TKind.ID, "identifier").text;
            expect(Enums.TKind.RPAREN, ")");
            consumeNewlines();
            return new Statement.StmtPlot(id);
        }
        // strategy.entry(name, dir, when=expr) / strategy.close(name, when=expr)
        if (peek().kind == Enums.TKind.ID && peek().text.startsWith("strategy.")) {
            String head = eat().text;
            expect(Enums.TKind.LPAREN, "(");

            if (head.equals("strategy.entry")) {
                String tag = expect(Enums.TKind.ID, "entry name").text;
                expect(Enums.TKind.COMMA, ",");
                String dir = expect(Enums.TKind.ID, "direction").text;
                expect(Enums.TKind.COMMA, ",");
                // when=expr
                String whenKey = expect(Enums.TKind.ID, "when").text;
                if (!whenKey.equals("when")) throw new RuntimeException("expected 'when='");
                expect(Enums.TKind.EQ, "=");
                INode expr = parseExpr(0);
                expect(Enums.TKind.RPAREN, ")");
                consumeNewlines();
                return new Statement.StmtEntry(tag, dir, expr);
            } else if (head.equals("strategy.close")) {
                String tag = expect(Enums.TKind.ID, "entry name").text;
                expect(Enums.TKind.COMMA, ",");
                String whenKey = expect(Enums.TKind.ID, "when").text;
                if (!whenKey.equals("when")) throw new RuntimeException("expected 'when='");
                expect(Enums.TKind.EQ, "=");
                INode expr = parseExpr(0);
                expect(Enums.TKind.RPAREN, ")");
                consumeNewlines();
                return new Statement.StmtClose(tag, expr);
            } else {
                throw new RuntimeException("Unsupported strategy call: " + head);
            }
        }
        // assignment
        String id = expect(Enums.TKind.ID, "identifier").text;
        expect(Enums.TKind.EQ, "=");
        INode rhs = parseExpr(0);
        consumeNewlines();
        return new Statement.StmtAssign(id, rhs);
    }

    void consumeNewlines() {
        while (peek().kind == Enums.TKind.NEWLINE) eat();
    }

    public INode parseExpr(int minPrec) {
        INode lhs = parseUnary();
        while (true) {
            Token t = peek();
            String op = null;
            boolean isLogic = false;

            if (t.kind == Enums.TKind.OP) {
                op = t.text;
            } else if (t.kind == Enums.TKind.KW_AND) {
                op = "and";
                isLogic = true;
            } else if (t.kind == Enums.TKind.KW_OR) {
                op = "or";
                isLogic = true;
            } else break;
            Integer prec = PREC.get(op);
            if (prec == null || prec < minPrec) break;
            eat();
            INode rhs = parseExpr(prec + (op.equals("^") ? 0 : 1));
            lhs = new AST.Binary(op, lhs, rhs, isLogic);
        }
        return lhs;
    }

    INode parseUnary() {
        Token t = peek();
        if (t.kind == Enums.TKind.OP && t.text.equals("-")) {
            eat();
            return new AST.Unary("-", parseUnary(), false);
        }
        if (t.kind == Enums.TKind.KW_NOT) {
            eat();
            return new AST.Unary("not", parseUnary(), true);
        }
        return parsePrimary();
    }

    INode parsePrimary() {
        Token t = eat();
        switch (t.kind) {
            case NUM:
                return new AST.NumLit(Double.parseDouble(t.text));
            case ID: {
                // function call or identifier
                if (peek().kind == Enums.TKind.LPAREN) {
                    eat(); // (
                    List<INode> args = new ArrayList<>();
                    if (peek().kind != Enums.TKind.RPAREN) {
                        args.add(parseExpr(0));
                        while (peek().kind == Enums.TKind.COMMA) {
                            eat();
                            args.add(parseExpr(0));
                        }
                    }
                    expect(Enums.TKind.RPAREN, ")");
                    return new AST.Call(t.text, args);
                }
                return new AST.Id(t.text);
            }
            case LPAREN: {
                INode e = parseExpr(0);
                expect(Enums.TKind.RPAREN, ")");

                return e;
            }
            default:
                throw new RuntimeException("Unexpected token: " + t);
        }
    }
}