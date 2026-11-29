package com.jagoo.app.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume

sealed class IdAgeResult {
    data class Adult(val age: Int, val birthDate: String) : IdAgeResult()
    data class Minor(val age: Int, val birthDate: String) : IdAgeResult()
    data class Unreadable(val reason: String) : IdAgeResult()
}

/**
 * Verificador de edad (+18) offline en el dispositivo con Google ML Kit Text Recognition.
 * Analiza la foto de una cédula y extrae la fecha de nacimiento sin consumir API externa.
 */
object IdAgeVerifier {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val monthsEs = mapOf(
        "ENE" to 1, "JAN" to 1,
        "FEB" to 2,
        "MAR" to 3,
        "ABR" to 4, "APR" to 4,
        "MAY" to 5,
        "JUN" to 6,
        "JUL" to 7,
        "AGO" to 8, "AUG" to 8,
        "SEP" to 9, "SET" to 9,
        "OCT" to 10,
        "NOV" to 11,
        "DIC" to 12, "DEC" to 12
    )

    suspend fun verifyFromUri(context: Context, uri: Uri): IdAgeResult {
        return try {
            val image = InputImage.fromFilePath(context, uri)
            processImage(image)
        } catch (_: Exception) {
            IdAgeResult.Unreadable("No se pudo abrir la imagen seleccionada.")
        }
    }

    suspend fun verifyFromBitmap(bitmap: Bitmap): IdAgeResult {
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            processImage(image)
        } catch (_: Exception) {
            IdAgeResult.Unreadable("No se pudo procesar la foto capturada.")
        }
    }

    private suspend fun processImage(image: InputImage): IdAgeResult =
        suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    if (cont.isActive) {
                        cont.resume(evaluateText(visionText.text))
                    }
                }
                .addOnFailureListener {
                    if (cont.isActive) {
                        cont.resume(
                            IdAgeResult.Unreadable("No se pudo leer el texto de la cédula. Intenta con mejor iluminación.")
                        )
                    }
                }
        }

    internal fun evaluateText(rawText: String): IdAgeResult {
        if (rawText.isBlank()) {
            return IdAgeResult.Unreadable("No se detectó texto en la imagen. Enfoca bien el frente de la cédula.")
        }

        val today = LocalDate.now()
        val birthDate = extractBirthDate(rawText, today)
            ?: return IdAgeResult.Unreadable(
                "No se encontró la fecha de nacimiento en la cédula. Asegúrate de que sea legible."
            )

        val age = Period.between(birthDate, today).years
        val formatted = birthDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US))

        return if (age >= 18) {
            IdAgeResult.Adult(age = age, birthDate = formatted)
        } else {
            IdAgeResult.Minor(age = age, birthDate = formatted)
        }
    }

    private fun extractBirthDate(rawText: String, today: LocalDate): LocalDate? {
        val upper = rawText.uppercase(Locale.ROOT)
        val candidates = mutableListOf<Pair<LocalDate, Int>>() // date to priority score

        val lines = upper.lines()
        val numericPattern = Regex("""\b(\d{2})[/\-.](\d{2})[/\-.](\d{4})\b""")
        val isoPattern = Regex("""\b(\d{4})[/\-.](\d{2})[/\-.](\d{2})\b""")
        val textMonthPattern = Regex("""\b(\d{1,2})[\s\-/]*([A-Z]{3})[\s\-/]*(\d{4})\b""")

        lines.forEachIndexed { idx, line ->
            val prevLine = lines.getOrNull(idx - 1) ?: ""
            val nearBirthKeyword = line.contains("NAC") || prevLine.contains("NAC") ||
                line.contains("BIRTH") || prevLine.contains("BIRTH")
            val nearExpiryOrIssue = line.contains("EXP") || line.contains("EMIS") ||
                line.contains("CADUC") || line.contains("VENC")

            fun addIfValid(day: Int, month: Int, year: Int) {
                if (year !in 1920..(today.year - 5)) return
                val date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return
                if (!date.isBefore(today)) return
                var score = 0
                if (nearBirthKeyword) score += 10
                if (nearExpiryOrIssue) score -= 5
                candidates.add(date to score)
            }

            numericPattern.findAll(line).forEach { m ->
                val d = m.groupValues[1].toIntOrNull() ?: return@forEach
                val mo = m.groupValues[2].toIntOrNull() ?: return@forEach
                val y = m.groupValues[3].toIntOrNull() ?: return@forEach
                addIfValid(d, mo, y)
            }

            isoPattern.findAll(line).forEach { m ->
                val y = m.groupValues[1].toIntOrNull() ?: return@forEach
                val mo = m.groupValues[2].toIntOrNull() ?: return@forEach
                val d = m.groupValues[3].toIntOrNull() ?: return@forEach
                addIfValid(d, mo, y)
            }

            textMonthPattern.findAll(line).forEach { m ->
                val d = m.groupValues[1].toIntOrNull() ?: return@forEach
                val mo = monthsEs[m.groupValues[2]] ?: return@forEach
                val y = m.groupValues[3].toIntOrNull() ?: return@forEach
                addIfValid(d, mo, y)
            }
        }

        if (candidates.isEmpty()) return null
        // Mayor prioridad primero; en empate, la fecha más antigua (nacimiento siempre precede a emisión/expiración)
        return candidates
            .sortedWith(compareByDescending<Pair<LocalDate, Int>> { it.second }.thenBy { it.first })
            .first()
            .first
    }
}
