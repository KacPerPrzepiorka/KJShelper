package com.example.kjshelper.data

import com.example.kjshelper.model.KlasaStartowa
import com.example.kjshelper.model.Przejazd
import com.example.kjshelper.model.WynikKlasyfikacji
import com.example.kjshelper.model.Zawodnik
import java.math.BigInteger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KjsRepository(private val dbHelper: KjsDbHelper) {

    private val nameRegex = Regex("^[\\p{L} .-]{3,60}$")
    private val codeRegex = Regex("^[A-Za-z0-9_-]{2,15}$")

    fun walidujZawodnika(imieNazwisko: String, kodStartowy: String): String? {
        val cleanName = imieNazwisko.trim()
        val cleanCode = kodStartowy.trim().uppercase()
        if (!nameRegex.matches(cleanName)) {
            return "Podaj poprawne imie i nazwisko (min. 3 znaki)."
        }
        if (!codeRegex.matches(cleanCode)) {
            return "Kod startowy powinien miec 2-15 znakow (litery, cyfry, - lub _)."
        }
        return null
    }

    fun sparsujCzasSekundy(tekst: String): Double? {
        val normalized = tekst.trim().replace(',', '.')
        if (normalized.isEmpty()) return 0.0
        val value = normalized.toDoubleOrNull() ?: return null
        if (value < 0.0 || value > 3600.0) return null
        return value
    }

    fun obliczKare(potraconeSlupki: Int): Double {
        val safeSlupki = potraconeSlupki.coerceAtLeast(0)
        return safeSlupki * 5.0
    }

    fun obliczKare(potraconeSlupki: Int, ominietoSzykane: Boolean): Double {
        val basePenalty = obliczKare(potraconeSlupki)
        val chicanePenalty = if (ominietoSzykane) 10.0 else 0.0
        return basePenalty + chicanePenalty
    }

    fun obliczSilnieKolejnosci(liczbaZawodnikow: Int): BigInteger {
        if (liczbaZawodnikow <= 1) return BigInteger.ONE
        var result = BigInteger.ONE
        for (i in 2..liczbaZawodnikow) {
            result = result.multiply(BigInteger.valueOf(i.toLong()))
        }
        return result
    }

    fun dodajZawodnika(imieNazwisko: String, kodStartowy: String, klasa: KlasaStartowa): Result<Zawodnik> {
        val validationError = walidujZawodnika(imieNazwisko, kodStartowy)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        return try {
            val cleanCode = kodStartowy.trim().uppercase()
            val zawodnik = Zawodnik(
                imieNazwisko = imieNazwisko.trim(),
                kodStartowy = cleanCode,
                klasa = klasa,
                testowyZaliczony = false
            )
            val id = dbHelper.insertZawodnik(zawodnik)
            val created = zawodnik.copy(id = id)
            dbHelper.addLog("${terazGodzina()} Dodano: ${created.imieNazwisko} [${created.kodStartowy}] (${created.klasa.displayName})")
            Result.success(created)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Nie udalo sie dodac zawodnika (sprawdz czy kod jest unikalny)."))
        }
    }

    fun edytujZawodnika(zawodnik: Zawodnik): Result<Unit> {
        val validationError = walidujZawodnika(zawodnik.imieNazwisko, zawodnik.kodStartowy)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        return try {
            val updated = zawodnik.copy(
                imieNazwisko = zawodnik.imieNazwisko.trim(),
                kodStartowy = zawodnik.kodStartowy.trim().uppercase()
            )
            val rows = dbHelper.updateZawodnik(updated)
            if (rows <= 0) {
                return Result.failure(IllegalStateException("Nie znaleziono zawodnika do edycji."))
            }
            dbHelper.addLog("${terazGodzina()} Edytowano: ${updated.imieNazwisko} [${updated.kodStartowy}]")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Blad podczas aktualizacji zawodnika."))
        }
    }

    fun usunZawodnika(zawodnik: Zawodnik): Result<Unit> {
        return try {
            val rows = dbHelper.deleteZawodnik(zawodnik.id)
            if (rows <= 0) {
                return Result.failure(IllegalStateException("Nie udalo sie usunac zawodnika."))
            }
            dbHelper.addLog("${terazGodzina()} Usunieto zawodnika: ${zawodnik.imieNazwisko} [${zawodnik.kodStartowy}]")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Blad podczas usuwania z bazy."))
        }
    }

    fun oznaczPrzejazdTestowy(zawodnik: Zawodnik, zaliczony: Boolean): Result<Unit> {
        return try {
            val updated = zawodnik.copy(testowyZaliczony = zaliczony)
            dbHelper.updateZawodnik(updated)
            val statusText = if (zaliczony) "Zaliczono przejazd testowy" else "Cofnieto przejazd testowy"
            dbHelper.addLog("${terazGodzina()} $statusText: ${zawodnik.imieNazwisko}")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Nie udalo sie zmienic statusu przejazdu testowego."))
        }
    }

    fun zapiszPrzejazd(
        zawodnik: Zawodnik,
        petla: Int,
        odcinek: Int,
        czasSekundy: Double,
        karaSekundy: Double
    ): Result<Unit> {
        if (petla !in 1..3 || odcinek !in 1..3) {
            return Result.failure(IllegalArgumentException("Petla i odcinek musza byc w zakresie 1..3."))
        }
        if (czasSekundy < 0.0 || karaSekundy < 0.0) {
            return Result.failure(IllegalArgumentException("Czas i kara nie moga byc ujemne."))
        }
        return try {
            val przejazd = Przejazd(
                zawodnikId = zawodnik.id,
                petla = petla,
                odcinek = odcinek,
                czasSekundy = czasSekundy,
                karaSekundy = karaSekundy
            )
            dbHelper.upsertPrzejazd(przejazd)
            dbHelper.addLog(
                "${terazGodzina()} P$petla OS$odcinek (${zawodnik.kodStartowy}): ${formatSekundy(czasSekundy)} + kara ${formatSekundy(karaSekundy)}"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Blad zapisu przejazdu do bazy."))
        }
    }

    fun pobierzZawodnikow(): List<Zawodnik> = dbHelper.getAllZawodnicy()

    fun pobierzPrzejazdyZawodnika(zawodnikId: Long): List<Przejazd> = dbHelper.getPrzejazdyDlaZawodnika(zawodnikId)

    fun pobierzHistorie(): List<String> = dbHelper.getHistoria()

    fun wyczyscHistorie() {
        dbHelper.clearHistoria()
    }

    fun obliczWyniki(): Map<KlasaStartowa, List<WynikKlasyfikacji>> {
        val zawodnicy = dbHelper.getAllZawodnicy()
        val wszystkiePrzejazdy = dbHelper.getAllPrzejazdy().groupBy { it.zawodnikId }

        return KlasaStartowa.entries.associateWith { klasa ->
            val wKlasie = zawodnicy.filter { it.klasa == klasa }
            wKlasie.map { z ->
                val przejazdy = wszystkiePrzejazdy[z.id].orEmpty()
                val sumaKar = przejazdy.sumOf { it.karaSekundy }
                val maPrzejazdy = przejazdy.isNotEmpty()
                val maZeroLubBrak = przejazdy.any { it.czasSekundy <= 0.0 }

                if (!maPrzejazdy) {
                    WynikKlasyfikacji(
                        zawodnik = z,
                        zakwalifikowany = false,
                        sredniaCzas = null,
                        sumaKar = sumaKar,
                        liczbaPrzejazdow = 0,
                        statusOpis = "POZA KLASYFIKACJA (brak czasow)"
                    )
                } else if (maZeroLubBrak) {
                    WynikKlasyfikacji(
                        zawodnik = z,
                        zakwalifikowany = false,
                        sredniaCzas = null,
                        sumaKar = sumaKar,
                        liczbaPrzejazdow = przejazdy.size,
                        statusOpis = "POZA KLASYFIKACJA (czas 0)"
                    )
                } else {
                    val srednia = przejazdy.map { it.czasCalkowity }.average()
                    WynikKlasyfikacji(
                        zawodnik = z,
                        zakwalifikowany = true,
                        sredniaCzas = srednia,
                        sumaKar = sumaKar,
                        liczbaPrzejazdow = przejazdy.size,
                        statusOpis = "Srednia: ${formatSekundy(srednia)}"
                    )
                }
            }.sortedWith(
                compareBy<WynikKlasyfikacji> { !it.zakwalifikowany }
                    .thenBy { it.sredniaCzas ?: Double.MAX_VALUE }
                    .thenBy { it.zawodnik.kodStartowy }
            )
        }
    }

    fun zbudujRaportTekstowy(): String {
        val wyniki = obliczWyniki()
        val zawodnicy = dbHelper.getAllZawodnicy()
        val kombinacje = obliczSilnieKolejnosci(zawodnicy.size)
        val sb = StringBuilder()
        sb.appendLine("RAPORT KJS")
        sb.appendLine("Liczba zawodnikow: ${zawodnicy.size} | Mozliwe kolejnosci startowe (n!): $kombinacje")
        sb.appendLine()
        for ((klasa, lista) in wyniki) {
            if (lista.isEmpty()) continue
            sb.appendLine("=== ${klasa.displayName} ===")
            lista.forEachIndexed { idx, w ->
                val pozycja = if (w.zakwalifikowany) "#${idx + 1}" else "[POZA KLAS.]"
                sb.appendLine("$pozycja ${w.zawodnik.imieNazwisko} [${w.zawodnik.kodStartowy}] -> ${w.statusOpis} (kary: +${formatSekundy(w.sumaKar)})")
            }
            sb.appendLine()
        }
        return sb.toString().trim()
    }

    private fun formatSekundy(value: Double): String {
        return String.format(Locale.US, "%.2f s", value)
    }

    private fun terazGodzina(): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return "[${sdf.format(Date())}]"
    }
}