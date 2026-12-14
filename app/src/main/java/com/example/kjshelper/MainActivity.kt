package com.example.kjshelper

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.kjshelper.databinding.ActivityMainBinding
import com.example.kjshelper.model.KlasaStartowa
import com.example.kjshelper.model.Zawodnik
import com.example.kjshelper.ui.KjsUiState
import com.example.kjshelper.ui.MainViewModel
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()

    private var currentZawodnicy: List<Zawodnik> = emptyList()
    private var activeTabId: Int = R.id.nav_zawodnicy
    private var syncingSpinners: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState != null) {
            activeTabId = savedInstanceState.getInt("active_tab_id", R.id.nav_zawodnicy)
        }

        setupSpinners()
        setupNavigation()
        setupActions()
        observeState()

        binding.bottomNav.selectedItemId = activeTabId
        pokazEkran(activeTabId)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("active_tab_id", activeTabId)
    }

    private fun setupSpinners() {
        val klasyLabels = KlasaStartowa.entries.map { it.displayName }
        binding.layoutZawodnicy.spKlasa.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, klasyLabels)

        val petleLabels = listOf("Petla 1", "Petla 2", "Petla 3")
        binding.layoutCzasy.spPetla.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, petleLabels)

        val odcinkiLabels = listOf("OS1", "OS2", "OS3")
        binding.layoutCzasy.spOdcinek.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, odcinkiLabels)

        val onItemSelected = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (syncingSpinners) return
                val wybrany = currentZawodnicy.getOrNull(position) ?: return
                viewModel.wybierzZawodnika(wybrany.id)
                wypelnijFormularzEdycji(wybrany)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        binding.layoutZawodnicy.spWybranyZawodnik.onItemSelectedListener = onItemSelected
        binding.layoutCzasy.spCzasyZawodnik.onItemSelectedListener = onItemSelected
    }

    private fun setupNavigation() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            activeTabId = item.itemId
            pokazEkran(item.itemId)
            true
        }
    }

    private fun pokazEkran(tabId: Int) {
        binding.layoutZawodnicy.root.visibility = if (tabId == R.id.nav_zawodnicy) View.VISIBLE else View.GONE
        binding.layoutCzasy.root.visibility = if (tabId == R.id.nav_czasy) View.VISIBLE else View.GONE
        binding.layoutWyniki.root.visibility = if (tabId == R.id.nav_wyniki) View.VISIBLE else View.GONE
        binding.layoutHistoria.root.visibility = if (tabId == R.id.nav_historia) View.VISIBLE else View.GONE
    }

    private fun setupActions() {
        binding.layoutZawodnicy.btnDodajZawodnika.setOnClickListener {
            val imie = binding.layoutZawodnicy.etImieNazwisko.text?.toString().orEmpty()
            val kod = binding.layoutZawodnicy.etKodStartowy.text?.toString().orEmpty()
            val klasa = KlasaStartowa.entries.getOrElse(binding.layoutZawodnicy.spKlasa.selectedItemPosition) {
                KlasaStartowa.FWD_STREET
            }
            viewModel.dodajZawodnika(imie, kod, klasa)
        }

        binding.layoutZawodnicy.btnEdytujZawodnika.setOnClickListener {
            val wybrany = znajdzWybranegoZawodnika() ?: run {
                pokazKomunikat("Najpierw wybierz zawodnika z listy.")
                return@setOnClickListener
            }
            val imie = binding.layoutZawodnicy.etImieNazwisko.text?.toString().orEmpty()
            val kod = binding.layoutZawodnicy.etKodStartowy.text?.toString().orEmpty()
            val klasa = KlasaStartowa.entries.getOrElse(binding.layoutZawodnicy.spKlasa.selectedItemPosition) {
                wybrany.klasa
            }
            viewModel.edytujZawodnika(
                wybrany.copy(
                    imieNazwisko = imie,
                    kodStartowy = kod,
                    klasa = klasa
                )
            )
        }

        binding.layoutZawodnicy.btnPrzejazdTestowy.setOnClickListener {
            val wybrany = znajdzWybranegoZawodnika() ?: run {
                pokazKomunikat("Najpierw wybierz zawodnika z listy.")
                return@setOnClickListener
            }
            viewModel.zmienPrzejazdTestowy(wybrany, !wybrany.testowyZaliczony)
        }

        binding.layoutZawodnicy.btnUsunZawodnika.setOnClickListener {
            val wybrany = znajdzWybranegoZawodnika() ?: run {
                pokazKomunikat("Najpierw wybierz zawodnika z listy.")
                return@setOnClickListener
            }
            viewModel.usunZawodnika(wybrany)
        }

        binding.layoutCzasy.btnZapiszCzas.setOnClickListener {
            val wybrany = znajdzWybranegoZawodnika() ?: run {
                pokazKomunikat("Najpierw dodaj i wybierz zawodnika.")
                return@setOnClickListener
            }
            val petla = binding.layoutCzasy.spPetla.selectedItemPosition + 1
            val odcinek = binding.layoutCzasy.spOdcinek.selectedItemPosition + 1
            val czasTekst = binding.layoutCzasy.etCzasSekundy.text?.toString().orEmpty()
            val slupkiTekst = binding.layoutCzasy.etSlupki.text?.toString().orEmpty()
            val szykana = binding.layoutCzasy.swSzykana.isChecked
            viewModel.zapiszPrzejazd(wybrany, petla, odcinek, czasTekst, slupkiTekst, szykana)
        }

        binding.layoutWyniki.btnUdostepnijRaport.setOnClickListener {
            lifecycleScope.launch {
                val raport = viewModel.przygotujRaportTekstowy()
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Wyniki KJS")
                    putExtra(Intent.EXTRA_TEXT, raport)
                }
                startActivity(Intent.createChooser(intent, "Udostepnij raport KJS"))
            }
        }

        binding.layoutHistoria.btnWyczyscHistorie.setOnClickListener {
            viewModel.wyczyscHistorie()
        }
    }

    private fun znajdzWybranegoZawodnika(): Zawodnik? {
        val id = viewModel.uiState.value.wybranyZawodnikId
        return currentZawodnicy.firstOrNull { it.id == id } ?: currentZawodnicy.firstOrNull()
    }

    private fun wypelnijFormularzEdycji(zawodnik: Zawodnik) {
        binding.layoutZawodnicy.etImieNazwisko.setText(zawodnik.imieNazwisko)
        binding.layoutZawodnicy.etKodStartowy.setText(zawodnik.kodStartowy)
        val idx = KlasaStartowa.entries.indexOf(zawodnik.klasa).coerceAtLeast(0)
        binding.layoutZawodnicy.spKlasa.setSelection(idx)
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderState(state)
                }
            }
        }
    }

    private fun renderState(state: KjsUiState) {
        currentZawodnicy = state.zawodnicy

        val labels = state.zawodnicy.map { z ->
            val testTag = if (z.testowyZaliczony) " [TEST OK]" else ""
            "${z.kodStartowy} - ${z.imieNazwisko} (${z.klasa.displayName})$testTag"
        }

        syncingSpinners = true
        val adapterWybor = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        val adapterCzasy = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        binding.layoutZawodnicy.spWybranyZawodnik.adapter = adapterWybor
        binding.layoutCzasy.spCzasyZawodnik.adapter = adapterCzasy

        val selectedIdx = state.zawodnicy.indexOfFirst { it.id == state.wybranyZawodnikId }
        if (selectedIdx >= 0) {
            binding.layoutZawodnicy.spWybranyZawodnik.setSelection(selectedIdx, false)
            binding.layoutCzasy.spCzasyZawodnik.setSelection(selectedIdx, false)
        }
        syncingSpinners = false

        binding.layoutZawodnicy.tvListaZawodnikow.text = if (state.zawodnicy.isEmpty()) {
            "Brak zawodnikow w bazie."
        } else {
            state.zawodnicy.joinToString("\n\n") { z ->
                val testInfo = if (z.testowyZaliczony) "Przejazd testowy: TAK" else "Przejazd testowy: NIE"
                "${z.kodStartowy} | ${z.imieNazwisko}\nKlasa: ${z.klasa.displayName} | $testInfo"
            }
        }

        binding.layoutCzasy.tvPrzejazdyZawodnika.text = if (state.przejazdyWybranego.isEmpty()) {
            "Brak zapisanych przejazdow dla wybranego zawodnika."
        } else {
            state.przejazdyWybranego.joinToString("\n") { p ->
                val c = String.format(Locale.US, "%.2f", p.czasSekundy)
                val k = String.format(Locale.US, "%.2f", p.karaSekundy)
                val l = String.format(Locale.US, "%.2f", p.czasCalkowity)
                "P${p.petla} OS${p.odcinek}: ${c}s + kara ${k}s = ${l}s"
            }
        }

        binding.layoutWyniki.tvKombinacjeStartu.text =
            "Mozliwe kolejnosci startowe (n!): ${state.liczbaKombinacjiStartu}"

        val wynikiLines = mutableListOf<String>()
        for ((klasa, lista) in state.wynikiPoKlasach) {
            if (lista.isEmpty()) continue
            wynikiLines.add("=== ${klasa.displayName} ===")
            lista.forEachIndexed { idx, w ->
                val prefix = if (w.zakwalifikowany) "${idx + 1}." else "X."
                val karyStr = String.format(Locale.US, "%.2f", w.sumaKar)
                wynikiLines.add("$prefix ${w.zawodnik.imieNazwisko} [${w.zawodnik.kodStartowy}] - ${w.statusOpis} (kary: +${karyStr}s)")
            }
            wynikiLines.add("")
        }
        binding.layoutWyniki.tvWynikiKlasyfikacji.text = if (wynikiLines.isEmpty()) {
            "Brak wynikow do wyswietlenia."
        } else {
            wynikiLines.joinToString("\n").trim()
        }

        binding.layoutHistoria.tvHistoriaLista.text = if (state.historia.isEmpty()) {
            "Brak wpisow w historii."
        } else {
            state.historia.joinToString("\n")
        }

        if (state.blad != null) {
            pokazKomunikat(state.blad)
            viewModel.wyczyscKomunikaty()
        } else if (state.komunikat != null) {
            pokazKomunikat(state.komunikat)
            viewModel.wyczyscKomunikaty()
        }
    }

    private fun pokazKomunikat(wiadomosc: String) {
        Snackbar.make(binding.mainRoot, wiadomosc, Snackbar.LENGTH_SHORT).show()
    }
}