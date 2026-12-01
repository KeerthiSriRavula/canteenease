package com.canteenease.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class Phase1UtilTest {

    @Test
    void passwordHashAndVerifyShouldWork() {
        String hash = PasswordUtil.hashPassword("Student@123");
        assertNotNull(hash);
        assertTrue(hash.startsWith("$2a$"));
        assertTrue(PasswordUtil.verifyPassword("Student@123", hash));
        assertFalse(PasswordUtil.verifyPassword("WrongPassword", hash));
    }

    @Test
    void seedStaffHashShouldMatchDefaultPassword() {
        String seedHash = "$2a$10$8Q4zhwVqr0/h5z0mTc/iuOMGMw.VWv5i/sIZILOUH9Dv5tQeC8VyS";
        assertTrue(PasswordUtil.verifyPassword("Staff@123", seedHash));
    }

    @Test
    void validationHelpersShouldRejectInvalidInputs() {
        assertTrue(ValidationUtil.isBlank("   "));
        assertFalse(ValidationUtil.isBlank("Canteen"));
        assertTrue(ValidationUtil.isValidEmail("keerthi@college.edu"));
        assertFalse(ValidationUtil.isValidEmail("invalid-email"));
        assertTrue(ValidationUtil.isPositiveInt(3));
        assertFalse(ValidationUtil.isPositiveInt(0));
        assertTrue(ValidationUtil.isPositiveDecimal(new BigDecimal("25.50")));
        assertFalse(ValidationUtil.isPositiveDecimal(BigDecimal.ZERO));
    }
}
