package io.aztechcorp.Lexer;

import io.aztechcorp.Enums;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LexerTest {

    @Test
    void testAssignment() {
        String script = "fast = ema(close, 12)\n";
        Lexer lexer = new Lexer(script);

        Token t1 = lexer.next();
        assertEquals(Enums.TKind.ID, t1.kind);
        assertEquals("fast", t1.text);

        Token t2 = lexer.next();
        assertEquals(Enums.TKind.EQ, t2.kind);
        assertEquals("=", t2.text);

        Token t3 = lexer.next();
        assertEquals(Enums.TKind.ID, t3.kind);
        assertEquals("ema", t3.text);

        Token t4 = lexer.next();
        assertEquals(Enums.TKind.LPAREN, t4.kind);
        assertEquals("(", t4.text);

        Token t5 = lexer.next();
        assertEquals(Enums.TKind.ID, t5.kind);
        assertEquals("close", t5.text);

        Token t6 = lexer.next();
        assertEquals(Enums.TKind.COMMA, t6.kind);
        assertEquals(",", t6.text);

        Token t7 = lexer.next();
        assertEquals(Enums.TKind.NUM, t7.kind);
        assertEquals("12", t7.text);

        Token t8 = lexer.next();
        assertEquals(Enums.TKind.RPAREN, t8.kind);
        assertEquals(")", t8.text);

        Token t9 = lexer.next();
        assertEquals(Enums.TKind.NEWLINE, t9.kind);
        assertEquals("\n", t9.text);

        Token t10 = lexer.next();
        assertEquals(Enums.TKind.EOF, t10.kind);
        assertEquals("   ", t10.text);
    }

    @Test
    void testAssignmentMultipleNewLine() {
        String script = "fast = ema(close, 12)\n\nslow = ema(close, 24)\n";
        Lexer lexer = new Lexer(script);

        Token t1 = lexer.next();
        assertEquals(Enums.TKind.ID, t1.kind);
        assertEquals("fast", t1.text);

        Token t2 = lexer.next();
        assertEquals(Enums.TKind.EQ, t2.kind);
        assertEquals("=", t2.text);

        Token t3 = lexer.next();
        assertEquals(Enums.TKind.ID, t3.kind);
        assertEquals("ema", t3.text);

        Token t4 = lexer.next();
        assertEquals(Enums.TKind.LPAREN, t4.kind);
        assertEquals("(", t4.text);

        Token t5 = lexer.next();
        assertEquals(Enums.TKind.ID, t5.kind);
        assertEquals("close", t5.text);

        Token t6 = lexer.next();
        assertEquals(Enums.TKind.COMMA, t6.kind);
        assertEquals(",", t6.text);

        Token t7 = lexer.next();
        assertEquals(Enums.TKind.NUM, t7.kind);
        assertEquals("12", t7.text);

        Token t8 = lexer.next();
        assertEquals(Enums.TKind.RPAREN, t8.kind);
        assertEquals(")", t8.text);

        Token t9 = lexer.next();
        assertEquals(Enums.TKind.NEWLINE, t9.kind);
        assertEquals("\n", t9.text);

        Token t10 = lexer.next();
        assertEquals(Enums.TKind.NEWLINE, t10.kind);
        assertEquals("\n", t10.text);

        Token t11 = lexer.next();
        assertEquals(Enums.TKind.ID, t11.kind);
        assertEquals("slow", t11.text);

        Token t12 = lexer.next();
        assertEquals(Enums.TKind.EQ, t12.kind);
        assertEquals("=", t12.text);

        Token t13 = lexer.next();
        assertEquals(Enums.TKind.ID, t13.kind);
        assertEquals("ema", t13.text);

        Token t14 = lexer.next();
        assertEquals(Enums.TKind.LPAREN, t14.kind);
        assertEquals("(", t14.text);

        Token t15 = lexer.next();
        assertEquals(Enums.TKind.ID, t15.kind);
        assertEquals("close", t15.text);

        Token t16 = lexer.next();
        assertEquals(Enums.TKind.COMMA, t16.kind);
        assertEquals(",", t16.text);

        Token t17 = lexer.next();
        assertEquals(Enums.TKind.NUM, t17.kind);
        assertEquals("24", t17.text);

        Token t18 = lexer.next();
        assertEquals(Enums.TKind.RPAREN, t18.kind);
        assertEquals(")", t18.text);

        Token t19 = lexer.next();
        assertEquals(Enums.TKind.NEWLINE, t19.kind);
        assertEquals("\n", t19.text);

        Token t20 = lexer.next();
        assertEquals(Enums.TKind.EOF, t20.kind);
        assertEquals("   ", t20.text);
    }

    @Test
    void testPlot() {
        String script = "plot(fast)";
        Lexer lexer = new Lexer(script);

        Token t1 = lexer.next();
        assertEquals(Enums.TKind.ID, t1.kind);
        assertEquals("plot", t1.text);

        Token t2 = lexer.next();
        assertEquals(Enums.TKind.LPAREN, t2.kind);
        assertEquals("(", t2.text);

        Token t3 = lexer.next();
        assertEquals(Enums.TKind.ID, t3.kind);
        assertEquals("fast", t3.text);

        Token t4 = lexer.next();
        assertEquals(Enums.TKind.RPAREN, t4.kind);
        assertEquals(")", t4.text);

        Token t5 = lexer.next();
        assertEquals(Enums.TKind.EOF, t5.kind);
        assertEquals("   ", t5.text);
    }

    @Test
    void testOperator() {
        String script = "myVar = b * 3";
        Lexer lexer = new Lexer(script);

        Token t1 = lexer.next();
        assertEquals(Enums.TKind.ID, t1.kind);
        assertEquals("myVar", t1.text);

        Token t2 = lexer.next();
        assertEquals(Enums.TKind.EQ, t2.kind);
        assertEquals("=", t2.text);

        Token t3 = lexer.next();
        assertEquals(Enums.TKind.ID, t3.kind);
        assertEquals("b", t3.text);

        Token t4 = lexer.next();
        assertEquals(Enums.TKind.OP, t4.kind);
        assertEquals("*", t4.text);

        Token t5 = lexer.next();
        assertEquals(Enums.TKind.NUM, t5.kind);
        assertEquals("3", t5.text);

        Token t6 = lexer.next();
        assertEquals(Enums.TKind.EOF, t6.kind);
        assertEquals("   ", t6.text);
    }

    @Test
    void testComment() {
        String script = "//myVar = b * 3";
        Lexer lexer = new Lexer(script);

        Token t1 = lexer.next();
        assertEquals(Enums.TKind.EOF, t1.kind);
        assertEquals("   ", t1.text);
    }
}
