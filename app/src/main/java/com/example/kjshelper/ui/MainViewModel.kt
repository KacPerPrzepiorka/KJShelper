package com.example.kjshelper.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kjshelper.data.KjsDbHelper
import com.example.kjshelper.data.KjsRepository
import com.example.kjshelper.model.KlasaStartowa
import com.example.kjshelper.model.Przejazd
import com.example.kjshelper.model.WynikKlasyfikacji
import com.example.kjshelper.model.Zawodnik
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigInteger

data class KjsUiState(
    val zawodnicy: List<Zawodnik> = emptyList(),
    val wybranyZawodnikId: Long? = null,
    val przejazdyWybranego: List<Przejazd> = emptyList(),
    val wynikiPoKlasach: Map<KlasaStartowa, List<WynikKlasyfikacji>> = emptyMap(),
    val historia: List<String> = emptyList(),
    val liczbaKombinacjiStartu: BigInteger = BigInteger.ONE,
    val komunikat: String? = null,
    val blad: String? = null,
    val ladowanie: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val dbHelper = KjsDbHelper(application.applicationContext)
    private val repository = KjsRepository(dbHelper)

    private val _uiState = MutableStateFlow(KjsUiState())
    val uiState: StateFlow<KjsUiState> = _uiState.asStateFlow()

    init {
        odswiezWszystko()
    }

    fun wyczyscKomunikaty() {
        _uiState.update { it.copy(komunikat = null, blad = null) }
    }

    fun wybierzZawodnika(zawodnikId: Long?) {
        _uiState.update { it.copy(wybranyZawodnikId = zawodnikId) }
        odswiezPrzejazdyWybranego(zawodnikId)
    }

    fun odswiezWszystko() {
        viewModelScope.launch {
            _uiState.update { it.copy(ladowanie = true, blad = null) }
            val dane = withContext(Dispatchers.IO) {
                val lista = repository.pobierzZawodnikow()
                val aktywneId = _uiState.value.wybranyZawodnikId?.takeIf { id -> lista.any { it.id == id } }
                    ?: lista.firstOrNull()?.id
                val przejazdy = aktywneId?.let { repository.pobierzPrzejazdyZawodnika(it) }.orEmpty()
                val wyniki = repository.obliczWyniki()
                val historia = repository.pobierzHistorie()
                val kombinacje = repository.obliczSilnieKolejnosci(lista.size)
                QuadrupleData(lista, aktywneId, przejazdy, wyniki, historia, kombinacje)
            }
            _uiState.update {
                it.copy(
                    zawodnicy = dane.zawodnicy,
                    wybranyZawodnikId = dane.aktywneId,
                    przejazdyWybranego = dane.przejazdy,
                    wynikiPoKlasach = dane.wyniki,
                    historia = dane.historia,
                    liczbaKombinacjiStartu = dane.kombinacje,
                    ladowanie = false
                )
            }
        }
    }

    private fun odswiezPrzejazdyWybranego(zawodnikId: Long?) {
        viewModelScope.launch {
            val przejazdy = withContext(Dispatchers.IO) {
                zawodnikId?.let { repository.pobierzPrzejazdyZawodnika(it) }.orEmpty()
            }
            _uiState.update { it.copy(przejazdyWybranego = przejazdy) }
        }
    }

    fun dodajZawodnika(imieNazwisko: String, kodStartowy: String, klasa: KlasaStartowa) {
        viewModelScope.launch {
            val wynik = withContext(Dispatchers.IO) {
                repository.dodajZawodnika(imieNazwisko, kodStartowy, klasa)
            }
            wynik.onSuccess { created ->
                _uiState.update { it.copy(wybranyZawodnikId = created.id, komunikat = "Dodano zawodnika ${created.imieNazwisko}") }
                odswiezWszystko()
            }.onFailure { err ->
                _uiState.update { it.copy(blad = err.message ?: "Blad dodawania zawodnika") }
            }
        }
    }

    fun edytujZawodnika(zawodnik: Zawodnik) {
        viewModelScope.launch {
            val wynik = withContext(Dispatchers.IO) {
                repository.edytujZawodnika(zawodnik)
            }
            wynik.onSuccess {
                _uiState.update { it.copy(komunikat = "Zapisano zmiany dla ${zawodnik.imieNazwisko}") }
                odswiezWszystko()
            }.onFailure { err ->
                _uiState.update { it.copy(blad = err.message ?: "Blad edycji zawodnika") }
            }
        }
    }

    fun usunZawodnika(zawodnik: Zawodnik) {
        viewModelScope.launch {
            val wynik = withContext(Dispatchers.IO) {
                repository.usunZawodnika(zawodnik)
            }
            wynik.onSuccess {
                _uiState.update { it.copy(komunikat = "Usunieto zawodnika ${zawodnik.imieNazwisko}") }
                odswiezWszystko()
            }.onFailure { err ->
                _uiState.update { it.copy(blad = err.message ?: "Blad usuwania zawodnika") }
            }
        }
    }

    fun zmienPrzejazdTestowy(zawodnik: Zawodnik, zaliczony: Boolean) {
        viewModelScope.launch {
            val wynik = withContext(Dispatchers.IO) {
                repository.oznaczPrzejazdTestowy(zawodnik, zaliczony)
            }
            wynik.onSuccess {
                _uiState.update { it.copy(komunikat = "Zaktualizowano przejazd testowy") }
                odswiezWszystko()
            }.onFailure { err ->
                _uiState.update { it.copy(blad = err.message ?: "Blad aktualizacji przejazdu testowego") }
            }
        }
    }

    fun zapiszPrzejazd(
        zawodnik: Zawodnik,
        petla: Int,
        odcinek: Int,
        czasTekst: String,
        potraconeSlupkiTekst: String,
        ominietoSzykane: Boolean
    ) {
        val czas = repository.sparsujCzasSekundy(czasTekst)
        if (czas == null) {
            _uiState.update { it.copy(blad = "Niepoprawny format czasu (np. 24.50 lub 0).") }
            return
        }
        val slupki = potraconeSlupkiTekst.trim().ifEmpty { "0" }.toIntOrNull()
        if (slupki == null || slupki < 0) {
            _uiState.update { it.copy(blad = "Liczba straconych slupkow musi byc liczba calkowita >= 0.") }
            return
        }
        val kara = repository.obliczKare(slupki, ominietoSzykane)

        viewModelScope.launch {
            val wynik = withContext(Dispatchers.IO) {
                repository.zapiszPrzejazd(zawodnik, petla, odcinek, czas, kara)
            }
            wynik.onSuccess {
                _uiState.update { it.copy(komunikat = "Zapisano przejazd P$petla OS$odcinek") }
                odswiezWszystko()
            }.onFailure { err ->
                _uiState.update { it.copy(blad = err.message ?: "Blad zapisu przejazdu") }
            }
        }
    }

    fun wyczyscHistorie() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.wyczyscHistorie()
            }
            _uiState.update { it.copy(komunikat = "Wyczyszczono historie") }
            odswiezWszystko()
        }
    }

    suspend fun przygotujRaportTekstowy(): String {
        return withContext(Dispatchers.IO) {
            repository.zbudujRaportTekstowy()
        }
    }

    private data class QuadrupleData(
        val zawodnicy: List<Zawodnik>,
        val aktywneId: Long?,
        val przejazdy: List<Przejazd>,
        val wyniki: Map<KlasaStartowa, List<WynikKlasyfikacji>>,
        val historia: List<String>,
        val kombinacje: BigInteger
    )
}