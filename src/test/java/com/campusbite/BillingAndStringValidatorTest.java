package com.campusbite;

import com.campusbite.interfaces.Payable;
import com.campusbite.interfaces.Printable;
import com.campusbite.interfaces.Searchable;
import com.campusbite.util.StringValidator;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link StringValidator}, wrapper classes, and interface default/static/private methods.
 */
class BillingAndStringValidatorTest {

    @Test
    void testPasswordAndRollValidation() {
        assertTrue(StringValidator.isValidPassword("pass123".toCharArray()));
        assertFalse(StringValidator.isValidPassword("abcdef".toCharArray())); // missing digit
        assertFalse(StringValidator.isValidPassword("12345".toCharArray()));  // too short

        assertTrue(StringValidator.isValidRollNumber("CS202501"));
        assertFalse(StringValidator.isValidRollNumber("12345"));
    }

    @Test
    void testTokenAndStringTransformations() {
        assertTrue(StringValidator.isValidTokenCode("CB-20261215-001"));
        assertFalse(StringValidator.isValidTokenCode("TK-20261215-001"));

        assertEquals("AS", StringValidator.extractInitials("Ananya Sharma"));
        assertEquals("Masala Dosa...", StringValidator.truncateWithGetChars("Masala Dosa Special", 14));
        assertEquals("CB_2026_001.txt", StringValidator.sanitizeFilename("CB 2026/001"));

        Set<String> tags = StringValidator.parseDietaryTags(" spicy, veg , VEG, popular ");
        assertEquals(3, tags.size());
        assertTrue(tags.contains("VEG"));
    }

    @Test
    void testInterfaceStaticAndDefaultHelpers() {
        assertEquals(10.56, Payable.roundCurrency(10.556), 0.0001);
        assertEquals("dosa", Searchable.normalizeQuery("  DOSA  "));
        assertEquals("----", Printable.repeatDash(4));
    }
}
