package io.aztechcorp;

public class Data {

    public static class Bar {
        public final long time; // epoch millis (optional)
        public final double open, high, low, close, volume;
        public Bar(long time, double open, double high, double low, double close, double volume) {
            this.time = time; this.open = open; this.high = high; this.low = low; this.close = close; this.volume = volume;
        }
    }
}
