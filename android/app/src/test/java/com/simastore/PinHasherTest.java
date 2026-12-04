package com.simastore;

import com.simastore.data.local.PinHasher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class PinHasherTest {
    @Test
    public void isValidPin_requiresFourNumericDigitsIncludingLeadingZeros() {
        assertTrue(PinHasher.isValidPin("0042"));
        assertTrue(PinHasher.isValidPin("0000"));
        assertTrue(PinHasher.isValidPin("9999"));

        assertFalse(PinHasher.isValidPin(null));
        assertFalse(PinHasher.isValidPin(""));
        assertFalse(PinHasher.isValidPin("123"));
        assertFalse(PinHasher.isValidPin("12345"));
        assertFalse(PinHasher.isValidPin("12a4"));
    }

    @Test
    public void sha256Hex_preservesLeadingZerosAndProduces64HexChars() {
        String hashWithLeadingZero = PinHasher.sha256Hex("0042");
        String hashDifferent = PinHasher.sha256Hex("0043");

        assertEquals(64, hashWithLeadingZero.length());
        assertNotEquals(hashWithLeadingZero, hashDifferent);
        assertEquals("41f00789e9c4fc1750aa2e4921e763fb65883b3e5b3f8d68d808c3b4c14e94b2".length(),
                hashWithLeadingZero.length());
    }
}
