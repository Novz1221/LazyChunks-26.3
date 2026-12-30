package net.rizen.lazy_chunks.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BudgetPolicyTest {
    @Test
    void unrelatedWorkAndUnknownWeightsBypassChunkBudget() {
        assertFalse(BudgetPolicy.chunkOnly(new double[] {1, 0, 1}));
        assertFalse(BudgetPolicy.chunkOnly(new double[] {0, 1}));
        assertFalse(BudgetPolicy.chunkOnly(new double[] {1, 0}));
        assertFalse(BudgetPolicy.chunkOnly(new double[0]));
        assertFalse(BudgetPolicy.chunkOnly(new double[] {Double.NaN}));
        assertTrue(BudgetPolicy.chunkOnly(new double[] {1, 0.2, 2.6}));
    }

    @Test
    void recoveryAppliesEvenAtDefaultMinimum() {
        double normal = BudgetPolicy.budget(3, 60, 60, 3, 1, 1, 1);
        double recovery = BudgetPolicy.budget(3, 60, 60, 3, 1, 1, 0.3);
        assertEquals(3, normal);
        assertEquals(0.9, recovery, 0.000001);
        assertTrue(recovery < normal);
        assertEquals(1, BudgetPolicy.count(new double[] {1, 1, 1}, recovery));
    }

    @Test
    void oneHeavyTaskAlwaysMakesProgressAndOrderIsUnchanged() {
        assertEquals(1, BudgetPolicy.count(new double[] {2.6, 0.2, 1}, 0.05));
        assertEquals(2, BudgetPolicy.count(new double[] {1, 1, 2.6}, 2));
        assertEquals(3, BudgetPolicy.count(new double[] {1, 1, 2.6}, 10));
        assertEquals(0, BudgetPolicy.count(new double[0], 3));
    }

    @Test
    void lowFpsBudgetStaysPositive() {
        assertTrue(BudgetPolicy.budget(0.05, 1, 1000, 0.05, 0.5, 0.5, 0.3) > 0);
    }
}
