package ru.mirea.pool.android.util;

import org.junit.Test;
import static org.junit.Assert.*;

public class PoolRulesTest {
    @Test public void passwordMatchesBackendRules() {
        assertTrue(PoolRules.validPassword("Pool1234"));
        assertTrue(PoolRules.validPassword("Бассейн9"));
        assertFalse(PoolRules.validPassword("Short1"));
        assertFalse(PoolRules.validPassword("onlyLetters"));
        assertFalse(PoolRules.validPassword("12345678"));
        assertFalse(PoolRules.validPassword("я".repeat(36) + "9"));
    }

    @Test public void visitDurationDateAndTimeAreValidated() {
        assertTrue(PoolRules.validDuration(30));
        assertTrue(PoolRules.validDuration(180));
        assertFalse(PoolRules.validDuration(29));
        assertFalse(PoolRules.validDuration(181));
        assertTrue(PoolRules.validDate("2028-02-29"));
        assertFalse(PoolRules.validDate("2026-02-29"));
        assertTrue(PoolRules.validTime("14:30"));
        assertFalse(PoolRules.validTime("25:10"));
    }

    @Test public void statusesAndPrioritiesHaveReadableLabels() {
        assertEquals("Запланировано", PoolRules.statusLabels().get(0));
        assertEquals("Отменено", PoolRules.display("CANCELLED"));
        assertEquals("Высокий", PoolRules.display("HIGH"));
        assertEquals("Дорожка 1", PoolRules.display("Дорожка 1"));
    }
}
