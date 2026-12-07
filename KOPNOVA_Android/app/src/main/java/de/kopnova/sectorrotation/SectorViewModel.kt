package de.kopnova.sectorrotation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class UiState(
    val data: List<SectorResult> = emptyList(),
    val status: String = "Kurse werden geladen …",
    val loading: Boolean = true,
)

class SectorViewModel : ViewModel() {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var loop: Job? = null
    private var lastGoodStamp = ""

    init {
        restartLoop()
    }

    /** Manuelles Aktualisieren; der 12-Stunden-Takt beginnt danach neu. */
    fun refresh() {
        if (_state.value.loading) return
        restartLoop()
    }

    private fun restartLoop() {
        loop?.cancel()
        loop = viewModelScope.launch {
            while (true) {
                load()
                delay(12L * 60 * 60 * 1000)
            }
        }
    }

    private suspend fun load() {
        _state.value = _state.value.copy(loading = true, status = "Kurse werden geladen …")
        val gate = Semaphore(4)
        val result = kotlinx.coroutines.coroutineScope {
            SECTORS.keys.map { sym ->
                async(Dispatchers.IO) { gate.withPermit { SectorData.fetch(sym) } }
            }.awaitAll()
        }
        val valid = result.filter { it.value != null }
        if (valid.isNotEmpty()) {
            // Häufigster Zeitraum (bei Gleichstand der jüngste) gilt, Abweichler werden zu "keine Daten".
            val counts: Map<Pair<String, String>, Int> = valid.groupingBy { it.from to it.to }.eachCount()
            val period: Pair<String, String> = counts.keys.maxWithOrNull(
                compareBy<Pair<String, String>>({ counts.getValue(it) }, { it.first }, { it.second })
            )!!
            val cleaned = result.map {
                if (it.value != null && (it.from to it.to) == period) it
                else SectorResult(it.symbol, null, "", "")
            }
            val sorted = cleaned.sortedWith(
                compareByDescending<SectorResult> { it.value != null }.thenByDescending { it.value ?: 0.0 }
            )
            val abruf = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM. HH:mm"))
            lastGoodStamp = "${period.first} bis ${period.second} | Abruf $abruf"
            _state.value = UiState(sorted, lastGoodStamp, false)
        } else {
            val old = _state.value.data
            val msg = if (old.isNotEmpty())
                "Abruf fehlgeschlagen. Letzte Daten bleiben sichtbar. $lastGoodStamp"
            else
                "Abruf fehlgeschlagen. Internet prüfen."
            _state.value = UiState(old, msg, false)
        }
    }
}
