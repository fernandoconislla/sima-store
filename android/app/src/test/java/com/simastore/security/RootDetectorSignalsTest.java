package com.simastore.security;

import static org.junit.Assert.*;
import org.junit.Test;

/** Pure policy tests: userdebug on its own is not proof of root. */
public class RootDetectorSignalsTest {
    @Test public void explicitlyRootedAdbOnAndroid17Userdebug() {
        assertTrue(RootDetector.hasAdbRootEvidence("userdebug", "1", "1"));
    }
    @Test public void debugOnlyDoesNotImplyRoot() {
        assertFalse(RootDetector.hasAdbRootEvidence("userdebug", "1", "0"));
        assertFalse(RootDetector.hasAdbRootEvidence("userdebug", "1", ""));
        assertFalse(RootDetector.hasAdbRootEvidence("user", "0", "0"));
    }
    @Test public void rootedEngBuild() {
        assertTrue(RootDetector.hasAdbRootEvidence("eng", "1", "1"));
    }
}
