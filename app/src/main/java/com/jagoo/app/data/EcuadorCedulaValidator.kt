package com.jagoo.app.data

import java.time.LocalDate
import java.time.Period

/**
 * Validador oficial de cédula ecuatoriana (algoritmo Módulo 10 del Registro Civil)
 * y verificación estricta de mayoría de edad (+18 años) para compras en Licorería.
 */
object EcuadorCedulaValidator {

    sealed class ValidationResult {
        data class ValidAdult(val cedula: String, val birthDate: LocalDate, val age: Int) : ValidationResult()
        data class InvalidCedula(val reason: String) : ValidationResult()
        data class InvalidBirthDate(val reason: String) : ValidationResult()
        data class UnderAge(val age: Int) : ValidationResult()
    }

    /**
     * Valida una cédula ecuatoriana de 10 dígitos según el algoritmo oficial Módulo 10:
     * - Exactamente 10 dígitos numéricos
     * - Código de provincia válido: 01..24 o 30 (ecuatorianos en el exterior)
     * - Tercer dígito < 6 (persona natural)
     * - Dígito verificador (10º dígito) coincide con Módulo 10 (coeficientes 2,1,2,1,2,1,2,1,2)
     */
    fun isValidEcuadorCedula(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        if (digits.length != 10) return false
        if (digits.all { it == digits[0] }) return false

        val province = digits.substring(0, 2).toIntOrNull() ?: return false
        if (province !in 1..24 && province != 30) return false

        val thirdDigit = digits[2].digitToInt()
        if (thirdDigit !in 0..5) return false

        val coefficients = intArrayOf(2, 1, 2, 1, 2, 1, 2, 1, 2)
        var sum = 0
        for (i in 0 until 9) {
            var prod = digits[i].digitToInt() * coefficients[i]
            if (prod >= 10) prod -= 9
            sum += prod
        }
        val expectedCheck = (10 - (sum % 10)) % 10
        val actualCheck = digits[9].digitToInt()
        return expectedCheck == actualCheck
    }

    /**
     * Verifica conjuntamente cédula ecuatoriana válida + fecha de nacimiento real + edad >= 18.
     */
    fun verifyAdult(
        cedulaRaw: String,
        dayRaw: String,
        monthRaw: String,
        yearRaw: String,
        today: LocalDate = LocalDate.now()
    ): ValidationResult {
        val cedula = cedulaRaw.filter { it.isDigit() }
        if (cedula.length != 10) {
            return ValidationResult.InvalidCedula("Ingresa los 10 dígitos de tu cédula ecuatoriana.")
        }
        if (!isValidEcuadorCedula(cedula)) {
            return ValidationResult.InvalidCedula("Número de cédula ecuatoriana no válido. Verifica los dígitos.")
        }

        val day = dayRaw.trim().toIntOrNull()
        val month = monthRaw.trim().toIntOrNull()
        val year = yearRaw.trim().toIntOrNull()
        if (day == null || month == null || year == null || year !in 1910..today.year) {
            return ValidationResult.InvalidBirthDate("Ingresa una fecha de nacimiento válida (DD / MM / AAAA).")
        }

        val birthDate = try {
            LocalDate.of(year, month, day)
        } catch (_: Exception) {
            return ValidationResult.InvalidBirthDate("La fecha ingresada no existe en el calendario.")
        }

        if (birthDate.isAfter(today)) {
            return ValidationResult.InvalidBirthDate("La fecha de nacimiento no puede ser futura.")
        }

        val age = Period.between(birthDate, today).years
        if (age < 18) {
            return ValidationResult.UnderAge(age)
        }

        return ValidationResult.ValidAdult(cedula = cedula, birthDate = birthDate, age = age)
    }
}
