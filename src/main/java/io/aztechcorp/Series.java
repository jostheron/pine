package io.aztechcorp;

public class Series {

    public final Enums.SType type;

    public final double[] num; // used if type == NUM

    public final boolean[] bool; // used if type == BOOL

    final long[] l; // used if type == LONG
    
    public Series(double[] num) {
        this.type = Enums.SType.NUM;
        this.num = num;
        this.bool = null;
        this.l = null;
    }

    public Series(boolean[] bool) {
        this.type = Enums.SType.BOOL;
        this.num = null;
        this.bool = bool;
        this.l = null;
    }

    public Series(long[] l) {
        this.type = Enums.SType.LONG;
        this.num = null;
        this.bool = null;
        this.l = l;
    }

    int len() {
        return type == Enums.SType.NUM ? num.length : bool.length;
    }
}


