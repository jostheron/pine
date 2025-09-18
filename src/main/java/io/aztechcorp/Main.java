package io.aztechcorp;

import java.util.*;

/**
 * Mini PineScript-style engine (proof of concept)
 * ------------------------------------------------
 * Supports a tiny Pine-like DSL with:
 *   - Inputs: open, high, low, close, volume (series)
 *   - Assignments:   name = <expr>
 *   - io.aztechcorp.Functions:     sma(series, length), ema(series, length), rsi(series, length)
 *                    highest(series, length), lowest(series, length)
 *                    crossover(a, b), crossunder(a, b), nz(series, value)
 *   - Operators:     +, -, *, /, ^, parentheses
 *   - Comparisons:   >, >=, <, <=, ==, !=  (return boolean series)
 *   - Logical:       and, or, not          (boolean series)
 *   - Plot hint:     plot(id)              (no rendering, collects outputs)
 *   - Strategy:      strategy.entry(name, dir, when=boolExpr)
 *                    strategy.close(name, when=boolExpr)
 *                    dir is: long or short
 *
 * What this does:
 *   - Parses the DSL
 *   - Computes series for each bar
 *   - Simulates simple entries/exits (one position per direction)
 *   - Prints trade log & final P/L in main()
 *
 * Limitations:
 *   - Not full PineScript. It is a compact demo you can extend.
 *   - No security(), no time/var/barstate, etc.
 *   - No plotting UI (but collects declared plots).
 */
public class Main {

    // ======== Demo main ========
    public static void main(String[] args) throws Exception {
        // 1) Generate a toy price series (random walk) for demonstration
        List<Data.Bar> bars = LoadBars.loadBarsFromClasspath("btcusdt-price-data.json");
        System.out.println("Loaded " + bars.size() + " bars. First close: " + bars.get(0).close);

        // 2) Mini Pine-like script
        String script = String.join("\n",
                "// EMA crossover demo",
                "fast = ema(close, 12)",
                "slow = ema(close, 26)",
                "goLong = crossover(fast, slow)",
                "goFlat = crossunder(fast, slow)",
                "plot(fast)",
                "plot(slow)",
                "strategy.entry(Long, long, when=goLong)",
                "strategy.close(Long, when=goFlat)"
        );

        Program prog = Program.parse(script);
        Context ctx = prog.run(bars);
        Simulator sim = new Simulator(bars, ctx);
        sim.run();
        sim.printSummary();
    }
}
