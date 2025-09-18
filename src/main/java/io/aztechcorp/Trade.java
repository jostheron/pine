package io.aztechcorp;

// ======== Strategy io.aztechcorp.Simulator (very simple) ========
class Trade {
    final String tag;
    final String dir;
    final int entryIdx;
    final double entryPrice;
    int exitIdx = -1;
    double exitPrice;
    long dateInstant;

    Trade(String tag, String dir, int entryIdx, double entryPrice, long dateInstant) {
        this.tag = tag;
        this.dir = dir;
        this.entryIdx = entryIdx;
        this.entryPrice = entryPrice;
        this.dateInstant = dateInstant;
    }
}