package io.aztechcorp;

import io.aztechcorp.Parser.Statement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// ======== Execution io.aztechcorp.Context ========
public class Context {

        public final int len;
        public final Map<String, Series> vars = new HashMap<>();
        public final List<String> plots = new ArrayList<>();
        public final List<Statement.EntryDef> entries = new ArrayList<>();
        public final List<Statement.CloseDef> closes = new ArrayList<>();

        Context(List<Data.Bar> bars){
            this.len = bars.size();
            double[] open=new double[len], high=new double[len], low=new double[len], close=new double[len], vol=new double[len];
            long[] time=new long[len];

            for (int i=0;i<len;i++){
                Data.Bar b = bars.get(i);
                time[i]=b.time;
                open[i]=b.open;
                high[i]=b.high;
                low[i]=b.low;
                close[i]=b.close;
                vol[i]=b.volume;
            }

            vars.put("open", new Series(open));
            vars.put("high", new Series(high));
            vars.put("low", new Series(low));
            vars.put("close", new Series(close));
            vars.put("volume", new Series(vol));
            vars.put("time", new Series(time));
        }
}
