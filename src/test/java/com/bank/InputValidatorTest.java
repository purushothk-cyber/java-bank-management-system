package com.bank;

import com.bank.exception.InvalidAmountException;
import com.bank.util.InputValidator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class InputValidatorTest {

    @Test
    void validatesAndNormalizesPositiveAmounts() {
        assertEquals(new BigDecimal("100.00"), InputValidator.parsePositiveAmount("100"));
        assertEquals(new BigDecimal("45.50"), InputValidator.parsePositiveAmount(" 45.5 "));
        assertEquals(new BigDecimal("0.01"), InputValidator.validatePositiveAmount(new BigDecimal("0.01")));
    }

    @Test
    void rejectsZeroNegativeMalformedAndExcessScaleAmounts() {
        assertThrows(InvalidAmountException.class, () -> InputValidator.parsePositiveAmount("0"));
        assertThrows(InvalidAmountException.class, () -> InputValidator.parsePositiveAmount("-10.00"));
        assertThrows(InvalidAmountException.class, () -> InputValidator.parsePositiveAmount("abc"));
        assertThrows(InvalidAmountException.class, () -> InputValidator.parsePositiveAmount(""));
        assertThrows(InvalidAmountException.class, () -> InputValidator.parsePositiveAmount("12.345"));
    }

    @Test
    void validatesHolderNameAndAccountNumber() {
        assertEquals("Jane Doe", InputValidator.validateHolderName("  Jane Doe  "));
        assertEquals("ACC100001", InputValidator.validateAccountNumber(" acc100001 "));

        assertThrows(IllegalArgumentException.class, () -> InputValidator.validateHolderName(" "));
        assertThrows(IllegalArgumentException.class, () -> InputValidator.validateHolderName("A"));
        assertThrows(IllegalArgumentException.class, () -> InputValidator.validateAccountNumber(""));
    }
}
