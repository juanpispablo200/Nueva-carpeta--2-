package com.jagoo.driver.data

import com.jagoo.core.data.IdAgeResult
import com.jagoo.core.data.IdAgeVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class IdAgeVerifierTest {

    @Test
    fun `adulto con fecha numerica dd-MM-yyyy es reconocido como Adult`() {
        val text = """
            REPUBLICA DEL ECUADOR
            FECHA DE NACIMIENTO
            15/03/1995
            FECHA DE EXPEDICION 10/01/2020
        """.trimIndent()

        val result = IdAgeVerifier.evaluateText(text)
        assertTrue("Se esperaba Adult pero fue $result", result is IdAgeResult.Adult)
        val adult = result as IdAgeResult.Adult
        assertEquals("15/03/1995", adult.birthDate)
        assertTrue(adult.age >= 18)
    }

    @Test
    fun `adulto con mes en espanol ENE es reconocido`() {
        val text = """
            NACIMIENTO
            12 ENE 1998
        """.trimIndent()

        val result = IdAgeVerifier.evaluateText(text)
        assertTrue(result is IdAgeResult.Adult)
        assertEquals("12/01/1998", (result as IdAgeResult.Adult).birthDate)
    }

    @Test
    fun `adulto con fecha ISO yyyy-MM-dd es reconocido`() {
        val text = "BIRTH DATE: 1992-08-21"
        val result = IdAgeVerifier.evaluateText(text)
        assertTrue(result is IdAgeResult.Adult)
        assertEquals("21/08/1992", (result as IdAgeResult.Adult).birthDate)
    }

    @Test
    fun `menor de edad es reconocido como Minor`() {
        val minorDate = LocalDate.now().minusYears(16)
        val formatted = minorDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        val text = "FECHA DE NACIMIENTO\n$formatted"

        val result = IdAgeVerifier.evaluateText(text)
        assertTrue("Se esperaba Minor pero fue $result", result is IdAgeResult.Minor)
        assertEquals(formatted, (result as IdAgeResult.Minor).birthDate)
    }

    @Test
    fun `texto vacio o sin fecha devuelve Unreadable`() {
        assertTrue(IdAgeVerifier.evaluateText("") is IdAgeResult.Unreadable)
        assertTrue(IdAgeVerifier.evaluateText("CEDULA SIN FECHAS LEGIBLES") is IdAgeResult.Unreadable)
    }
}
