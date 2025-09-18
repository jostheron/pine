package io.aztechcorp.Parser;

import io.aztechcorp.IStmt;
import io.aztechcorp.Lexer.Lexer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ParserTest {

    private IStmt parseLine(String src) {
        Lexer lx = new Lexer(src);
        Parser parser = new Parser(lx);
        return parser.parseLine();
    }

    // Utility: run the parser on an expression
    private INode parseExpr(String src) {
        Lexer lx = new Lexer(src);
        Parser parser = new Parser(lx);
        return parser.parseExpr(0);
    }

    @Test
    void testAssignmentSimple() {
        IStmt IStmt = parseLine("x = 42");
        assertTrue(IStmt instanceof Statement.StmtAssign);
        Statement.StmtAssign assign = (Statement.StmtAssign) IStmt;
        assertEquals("x", assign.name);
        assertTrue(assign.expr instanceof AST.NumLit);
        assertEquals(42.0, ((AST.NumLit) assign.expr).value);
    }

    @Test
    void testAssignmentWithExpression() {
        IStmt IStmt = parseLine("y = 1 + 2 * 3");
        assertTrue(IStmt instanceof Statement.StmtAssign);
        INode expr = ((Statement.StmtAssign) IStmt).expr;

        assertTrue(expr instanceof AST.Binary);
        AST.Binary plus = (AST.Binary) expr;
        assertEquals("+", plus.op);
        assertTrue(plus.b instanceof AST.Binary);

        INode lhs = plus.a;
        assertTrue(lhs instanceof AST.NumLit);
        assertEquals(1.0, ((AST.NumLit) lhs).value);

        INode rhs = plus.b;
        assertTrue(rhs instanceof AST.Binary);
        AST.Binary mul = (AST.Binary) rhs;
        assertEquals("*", mul.op);
        assertTrue(mul.a instanceof AST.NumLit);
        assertEquals(2.0, ((AST.NumLit) mul.a).value);
        assertTrue(mul.b instanceof AST.NumLit);
        assertEquals(3.0, ((AST.NumLit) mul.b).value);
    }

    @Test
    void testFunctionCall() {
        INode node = parseExpr("foo(1, 2)");
        assertTrue(node instanceof AST.Call);
        AST.Call call = (AST.Call) node;
        assertEquals("foo", call.name);
        assertEquals(2, call.args.size());
    }

    @Test
    void testParenthesizedExpression() {
        INode node = parseExpr("(1 + 2) * 3");
        assertTrue(node instanceof AST.Binary);
        AST.Binary mul = (AST.Binary) node;
        assertEquals("*", mul.op);
        assertTrue(mul.a instanceof AST.Binary);
        assertEquals("+", ((AST.Binary) mul.a).op);
    }

    @Test
    void testUnaryMinus() {
        INode node = parseExpr("-5");
        assertTrue(node instanceof AST.Unary);
        AST.Unary u = (AST.Unary) node;
        assertEquals("-", u.op);
        assertTrue(u.rhs instanceof AST.NumLit);
    }

    @Test
    void testLogicalExpression() {
        INode node = parseExpr("a and not b");
        assertTrue(node instanceof AST.Binary);
        AST.Binary and = (AST.Binary) node;
        assertEquals("and", and.op);
        assertTrue(and.b instanceof AST.Unary);
    }

    @Test
    void testPlotStatement() {
        IStmt IStmt = parseLine("plot(x)");
        assertTrue(IStmt instanceof Statement.StmtPlot);
        Statement.StmtPlot plot = (Statement.StmtPlot) IStmt;
        assertEquals("x", plot.id);
    }

    @Test
    void testStrategyEntry() {
        IStmt IStmt = parseLine("strategy.entry(myTrade, long, when=1+2)");
        assertTrue(IStmt instanceof Statement.StmtEntry);
        Statement.StmtEntry entry = (Statement.StmtEntry) IStmt;
        assertEquals("myTrade", entry.tag);
        assertEquals("long", entry.dir);
        assertTrue(entry.cond instanceof AST.Binary);
    }

    @Test
    void testStrategyClose() {
        IStmt IStmt = parseLine("strategy.close(myTrade, when=foo > 1)");
        assertTrue(IStmt instanceof Statement.StmtClose);
        Statement.StmtClose close = (Statement.StmtClose) IStmt;
        assertEquals("myTrade", close.tag);
        assertTrue(close.cond instanceof AST.Binary);
    }
}
