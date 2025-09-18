package io.aztechcorp.Lexer;

import io.aztechcorp.Enums;

public class Lexer {

    private final String src;
    private int i = 0;
    private final int n;

    public Lexer(String s) {
        this.src = s.replace("\r", "");
        this.n = src.length();
    }

    boolean isWS(char c){ return c==' ' || c=='\t'; }

    boolean isIDStart(char c){ return Character.isLetter(c) || c=='_' || c=='.'; }

    boolean isIDPart(char c){ return Character.isLetterOrDigit(c) || c=='_' || c=='.'; }

    public Token next(){
        while (i<n) {
            char c = src.charAt(i);
            if (c=='/' && i+1<n && src.charAt(i+1)=='/') { // comment till EOL
                while (i<n && src.charAt(i)!='\n') i++;
                continue;
            }
            if (c=='\n') { i++; return new Token(Enums.TKind.NEWLINE, "\n"); }
            if (isWS(c)) { i++; continue; }
            if (c=='(') { i++; return new Token(Enums.TKind.LPAREN, "("); }
            if (c==')') { i++; return new Token(Enums.TKind.RPAREN, ")"); }
            if (c==',') { i++; return new Token(Enums.TKind.COMMA, ","); }
            if (c=='=') { i++; return new Token(Enums.TKind.EQ, "="); }
            if ("+-*/^><!".indexOf(c)>=0) {
                // Could be >=, <=, ==, !=, &&, || handled as OP tokens (text as given)
                int j=i+1;
                if (j<n) {
                    char d = src.charAt(j);
                    if ((c=='>'||c=='<'||c=='!'||c=='=') && d=='=') { i+=2; return new Token(Enums.TKind.OP, ""+c+d); }
                }
                i++; return new Token(Enums.TKind.OP, ""+c);
            }
            if (Character.isDigit(c) || (c=='.' && i+1<n && Character.isDigit(src.charAt(i+1)))) {
                int j=i; boolean dot=false;
                while (j<n) {
                    char d = src.charAt(j);
                    if (Character.isDigit(d)) { j++; continue; }
                    if (d=='.' && !dot) { dot=true; j++; continue; }
                    break;
                }
                String num = src.substring(i,j);
                i=j; return new Token(Enums.TKind.NUM, num);
            }
            if (isIDStart(c)) {
                int j=i+1;
                while (j<n && isIDPart(src.charAt(j))) j++;
                String id = src.substring(i,j);
                i=j;
                String low = id.toLowerCase();
                if (low.equals("and")) return new Token(Enums.TKind.KW_AND, id);
                if (low.equals("or"))  return new Token(Enums.TKind.KW_OR, id);
                if (low.equals("not")) return new Token(Enums.TKind.KW_NOT, id);
                return new Token(Enums.TKind.ID, id);
            }
            throw new RuntimeException("Unexpected char: "+c);
        }
        return new Token(Enums.TKind.EOF, "   ");
    }
}