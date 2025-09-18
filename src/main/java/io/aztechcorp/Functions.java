package io.aztechcorp;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

public class Functions {
    // ======== Built-ins (vectorized) ========
    public static Series sma(double[] s, int len){
        int n = s.length; double[] out = new double[n]; Arrays.fill(out, Double.NaN);
        if (len<=0) return new Series(out);
        double sum=0; for (int i=0;i<n;i++){ sum+=s[i]; if (i>=len) sum-=s[i-len]; if (i>=len-1) out[i]=sum/len; }
        return new Series(out);
    }
    public static Series ema(double[] s, int len){
        int n = s.length; double[] out = new double[n]; Arrays.fill(out, Double.NaN);
        if (len<=0) return new Series(out);
        double k = 2.0/(len+1.0);
        double prev = s[0];
        for (int i=0;i<n;i++){
            if (i==0) { out[i]=s[i]; prev=s[i]; }
            else { prev = s[i]*k + prev*(1.0-k); out[i]=prev; }
        }
        return new Series(out);
    }
    public static Series highest(double[] s, int len){
        int n = s.length; double[] out = new double[n]; Arrays.fill(out, Double.NaN);
        if (len<=0) return new Series(out);
        Deque<Integer> dq = new ArrayDeque<>();
        for (int i=0;i<n;i++){
            while (!dq.isEmpty() && dq.peekFirst() <= i-len) dq.pollFirst();
            while (!dq.isEmpty() && s[dq.peekLast()] <= s[i]) dq.pollLast();
            dq.addLast(i);
            if (i>=len-1) out[i] = s[dq.peekFirst()];
        }
        return new Series(out);
    }
    public static Series lowest(double[] s, int len){
        int n = s.length; double[] out = new double[n]; Arrays.fill(out, Double.NaN);
        if (len<=0) return new Series(out);
        Deque<Integer> dq = new ArrayDeque<>();
        for (int i=0;i<n;i++){
            while (!dq.isEmpty() && dq.peekFirst() <= i-len) dq.pollFirst();
            while (!dq.isEmpty() && s[dq.peekLast()] >= s[i]) dq.pollLast();
            dq.addLast(i);
            if (i>=len-1) out[i] = s[dq.peekFirst()];
        }
        return new Series(out);
    }
    public static Series rsi(double[] close, int len){
        int n = close.length; double[] out = new double[n]; Arrays.fill(out, Double.NaN);
        if (len<=0) return new Series(out);
        double avgGain=0, avgLoss=0;
        for (int i=1;i<=len && i<n;i++){
            double ch = close[i]-close[i-1];
            avgGain += Math.max(0, ch);
            avgLoss += Math.max(0, -ch);
        }
        avgGain/=len; avgLoss/=len;
        for (int i=len;i<n;i++){
            if (i>len){
                double ch = close[i]-close[i-1];
                double gain = Math.max(0, ch), loss = Math.max(0, -ch);
                avgGain = (avgGain*(len-1)+gain)/len;
                avgLoss = (avgLoss*(len-1)+loss)/len;
            }
            double rs = avgLoss==0 ? 100 : avgGain/avgLoss;
            out[i] = 100.0 - (100.0/(1.0+rs));
        }
        return new Series(out);
    }
    public static Series crossover(double[] a, double[] b){
        int n=a.length; boolean[] out=new boolean[n];
        for (int i=1;i<n;i++) out[i] = (a[i-1] <= b[i-1]) && (a[i] > b[i]);
        return new Series(out);
    }
    public static Series crossunder(double[] a, double[] b){
        int n=a.length; boolean[] out=new boolean[n];
        for (int i=1;i<n;i++) out[i] = (a[i-1] >= b[i-1]) && (a[i] < b[i]);
        return new Series(out);
    }
}
