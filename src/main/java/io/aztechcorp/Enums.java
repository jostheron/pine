package io.aztechcorp;

public class Enums {
    public enum SType {
        NUM,
        BOOL,
        LONG
    }

    public enum TKind {
        ID,
        NUM,
        LPAREN,
        RPAREN,
        COMMA,
        EQ,
        OP,
        NEWLINE,
        KW_AND,
        KW_OR,
        KW_NOT,
        EOF
    }
}
