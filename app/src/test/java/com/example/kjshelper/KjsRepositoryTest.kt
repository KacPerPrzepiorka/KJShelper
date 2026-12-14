package com.example.kjshelper

import com.example.kjshelper.data.KjsDbHelper
import com.example.kjshelper.data.KjsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.Mockito.mock
import java.math.BigInteger

class KjsRepositoryTest {

    private val repo = KjsRepository(mock(KjsDbHelper::class.java))

    @Test
    fun walidacjaZawodnikaPoprawneDane() {
        assertNull(repo.walidujZawodnika("Jan Kowalski", "KJS-01"))
    }

    @Test
    fun walidacjaZawodnikaNiepoprawnyKod() {
        assertNotNull(repo.walidujZawodnika("Jan Kowalski", "A"))
    }

    @Test
    fun parsowanieCzasuZPrzecinkiemIKropka() {
        assertEquals(24.5, repo.sparsujCzasSekundy("24,5") ?: -1.0, 0.001)
        assertEquals(24.5, repo.sparsujCzasSekundy("24.5") ?: -1.0, 0.001)
        assertNull(repo.sparsujCzasSekundy("-3.0"))
    }

    @Test
    fun obliczanieKarZaSlupkiISzykane() {
        assertEquals(15.0, repo.obliczKare(3), 0.001)
        assertEquals(20.0, repo.obliczKare(2, true), 0.001)
    }

    @Test
    fun obliczanieSilniKolejnosciStartu() {
        assertEquals(BigInteger.ONE, repo.obliczSilnieKolejnosci(0))
        assertEquals(BigInteger.valueOf(24), repo.obliczSilnieKolejnosci(4))
    }
}