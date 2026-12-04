package com.simastore.ui;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

/** Pure Java date-display checks: safe to run with testDebugUnitTest. */
public class PurchasedDateFormatterTest {
    @Test public void formatsIsoDate() {
        assertEquals("Dec 4, 2026", PurchasedDateFormatter.format("2026-12-04"));
    }
    @Test public void formatsIsoTimestampWithoutTimezoneDrift() {
        assertEquals("Dec 4, 2026",
                PurchasedDateFormatter.format("2026-12-04T23:50:30Z"));
    }
    @Test public void handlesMissingAndUnknownValues() {
        assertEquals("", PurchasedDateFormatter.format(""));
        assertEquals("", PurchasedDateFormatter.format(null));
        assertEquals("unknown", PurchasedDateFormatter.format("unknown"));
    }
}
