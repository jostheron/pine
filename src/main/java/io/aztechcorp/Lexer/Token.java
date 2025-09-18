package io.aztechcorp.Lexer;

import io.aztechcorp.Enums;

public class Token {
    public final Enums.TKind kind;
    public final String text;

    public Token(Enums.TKind k, String t) {
        this.kind = k;
        this.text = t;
    }

    public String toString(){ return kind+"("+text+")"; }
}
