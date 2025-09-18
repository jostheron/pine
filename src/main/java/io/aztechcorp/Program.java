package io.aztechcorp;

import io.aztechcorp.Lexer.Lexer;
import io.aztechcorp.Parser.Parser;

import java.util.ArrayList;
import java.util.List;

class Program {

    final List<IStmt> stmts = new ArrayList<>();

    static Program parse(String script){
        Parser parser = new Parser(new Lexer(script));
        Program prog = new Program();
        IStmt s;
        while ((s=parser.parseLine())!=null) {
            prog.stmts.add(s);
        }

        return prog;
    }

    Context run(List<Data.Bar> bars){
        Context ctx = new Context(bars);
        for (IStmt s: stmts) {
            s.run(ctx);
        }
        return ctx;
    }
}