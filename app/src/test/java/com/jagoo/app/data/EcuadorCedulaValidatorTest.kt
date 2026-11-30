package com.jagoo.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EcuadorCedulaValidatorTest {

    @Test
    fun validEcuadorianCedulasPassModulo10() {
        // Cédulas válidas de ejemplo (Loja 11, Pichincha 17, Guayas 09)
        assertTrue(EcuadorCedulaValidator.isValidEcuadorCedula("1710034065"))
        assertTrue(EcuadorCedulaValidator.isValidEcuadorCedula("1104680135"))
    }

    @Test
    fun fakeOrMalformedCedulasAreRejected() {
        assertFalse(EcuadorCedulaValidator.isValidEcuadorCedula("1234567890"))
        assertFalse(EcuadorCedulaValidator.isValidEcuadorCedula("0000000000"))
        assertFalse(EcuadorCedulaValidator.isValidEcuadorCedula("1111111111"))
        assertFalse(EcuadorCedulaValidator.isValidEcuadorCedula("9910034065")) // provincia inválida
        assertFalse(EcuadorCedulaValidator.isValidEcuadorCedula("1760034065")) // tercer dígito >= 6
        assertFalse(EcuadorCedulaValidator.isValidEcuadorCedula("1710034064")) // dígito verificador incorrecto
    }

    @Test
    fun minorIsBlockedEvenWithValidCedula() {
        val today = LocalDate.of(2026, 11, 29)
        val result = EcuadorCedulaValidator.verifyAdult("1710034065", "10", "03", "2010", today)
        assertTrue(result is EcuadorCedulaValidator.ValidationResult.UnderAge)
        assertEquals(16, (result as EcuadorCedulaValidator.ValidationResult.UnderAge).age)
    }

    @Test
    fun adultWithValidCedulaIsApproved() {
        val today = LocalDate.of(2026, 11, 29)
        val result = EcuadorCedulaValidator.verifyAdult("1710034065", "15", "05", "1995", today)
        assertTrue(result is EcuadorCedulaValidator.ValidationResult.ValidAdult)
        assertEquals(31, (result as EcuadorCedulaValidator.ValidationResult.ValidAdult).age)
    }
}
