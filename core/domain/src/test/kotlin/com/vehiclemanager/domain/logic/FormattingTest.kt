package com.vehiclemanager.domain.logic

import org.junit.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IndianNumberFormatTest {
    @Test fun groups() {
        assertEquals("0", IndianNumberFormat.group(0))
        assertEquals("999", IndianNumberFormat.group(999))
        assertEquals("1,000", IndianNumberFormat.group(1000))
        assertEquals("1,00,000", IndianNumberFormat.group(100000))
        assertEquals("1,23,45,678", IndianNumberFormat.group(12345678))
        assertEquals("-1,000", IndianNumberFormat.group(-1000))
    }
}

class MoneyTest {
    @Test fun parse() {
        assertNull(Money.parseToPaise(""))
        assertEquals(125000, Money.parseToPaise("1250"))
        assertEquals(125050, Money.parseToPaise("1,250.5"))
        assertEquals(9999, Money.parseToPaise("₹99.99"))
        assertEquals(5, Money.parseToPaise("0.05"))
        assertNull(Money.parseToPaise("-5"))
        assertNull(Money.parseToPaise("abc"))
        assertNull(Money.parseToPaise("1.234"))
        assertEquals(Money.MAX_PAISE, Money.parseToPaise("100000000"))
        assertNull(Money.parseToPaise("100000000.01"))
    }

    @Test fun format() {
        assertEquals("₹0", Money.format(0))
        assertEquals("₹1,25,000", Money.format(12_500_000))
        assertEquals("₹1,250.50", Money.format(125050))
        assertEquals("₹19.99", Money.format(1999))
        assertEquals("₹10,00,00,000", Money.format(10_000_000_000))
    }

    @Test fun inputText() {
        assertEquals("1250", Money.toInputText(125000))
        assertEquals("1250.50", Money.toInputText(125050))
        assertEquals("0.05", Money.toInputText(5))
        assertEquals("", Money.toInputText(0))
    }
}

class OdometerTest {
    @Test fun parse() {
        assertEquals(12500, Odometer.parse("12,500"))
        assertEquals(0, Odometer.parse("0"))
        assertNull(Odometer.parse(""))
        assertNull(Odometer.parse("2000001"))
        assertNull(Odometer.parse("12.5"))
        assertNull(Odometer.parse("-1"))
    }

    @Test fun formatAndRaise() {
        assertEquals("12,500 km", Odometer.format(12500))
        assertEquals(150, Odometer.newVehicleOdometer(100, 150))
        assertNull(Odometer.newVehicleOdometer(100, 100))
        assertNull(Odometer.newVehicleOdometer(100, 50))
        assertNull(Odometer.newVehicleOdometer(100, null))
    }
}

class RegNumberTest {
    @Test fun normalizeAndValidate() {
        val n = RegNumber.normalize("kl 01-ab 1234")
        assertEquals("KL01AB1234", n)
        assertTrue(RegNumber.isValid(n))
        assertTrue(RegNumber.isValid("22BH1234AA"))
        assertFalse(RegNumber.isValid("ABCD"))
        assertFalse(RegNumber.isValid("12345"))
        assertFalse(RegNumber.isValid("KL01AB123456X"))
        assertFalse(RegNumber.isValid("K1"))
    }
}

class InviteCodeTest {
    @Test fun generatedCodesAreValid() {
        val random = Random(42)
        repeat(1000) { assertTrue(InviteCode.isValid(InviteCode.generate(random))) }
        assertTrue(InviteCode.isValid(InviteCode.generate()))
    }

    @Test fun normalizeAndValidate() {
        assertEquals("ABC234", InviteCode.normalize(" ab-c 234 "))
        assertTrue(InviteCode.isValid("ABC234"))
        assertFalse(InviteCode.isValid("ABCDE1"))
        assertFalse(InviteCode.isValid("ABCDEO"))
        assertFalse(InviteCode.isValid("ABC23"))
    }
}
