package net.rizen.lazy_chunks.util;

/** Pure scheduling rules; negative weights denote non-chunk work. */
public final class BudgetPolicy {
    private BudgetPolicy() { }

    public static boolean chunkOnly(double[] weights) {
        if (weights.length == 0) return false;
        for (double weight : weights) {
            if (!Double.isFinite(weight) || weight <= 0) return false;
        }
        return true;
    }

    public static double budget(double base, double fps, double target, double minimum,
                                double stability, double growth, double recovery) {
        // Apply recovery AFTER the normal minimum, otherwise the default minimum
        // silently cancels teleport protection. One heavy task may exceed a budget.
        return Math.max(0.05, Math.max(base * fps / target * stability * growth, minimum) * recovery);
    }

    public static int count(double[] weights, double budget) {
        double used = 0;
        for (int i = 0; i < weights.length; i++) {
            if (i > 0 && used + weights[i] > budget) return i;
            used += weights[i];
        }
        return weights.length;
    }
}
