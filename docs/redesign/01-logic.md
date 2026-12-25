# Blocco 1 – Logica (codice a rischio)

## Calore
- `domain/model/thermal/ThermalLevel`: `UNAVAILABLE, NORMAL, LIGHT, MODERATE, HOT`. `HOT` = `THERMAL_STATUS_SEVERE` o più.
- `domain/client/ThermalMonitor` (flusso dei livelli), implementazione con `PowerManager.addThermalStatusListener` (API 29+), altrimenti sempre `UNAVAILABLE`.
- `data/util/CoolingGate`: chiamato **tra un'app e l'altra**, mai a metà di una compilazione.
  - Entra in pausa se la preferenza è attiva e il livello è `HOT`.
  - Riparte a `LIGHT` o meno; oppure a `MODERATE` dopo almeno 2 minuti (alcuni telefoni non scendono mai oltre).
  - Esce subito se l'utente ferma tutto o spegne la preferenza.
- `OptimizationProgress.isCoolingDown` guida la schermata e la notifica.

## Tempo
- `OptimizationProgress.activeDurationMs`: tempo di compilazione effettivo, pause escluse. `estimatedRemainingMs`: media × app rimaste, disponibile dalla terza app.

## Esiti
- `failedCount` e `OptimizationResult.Failed`: senza il registro in home, un errore altrimenti riporterebbe alla home senza spiegazioni.

## Preferenze (DataStore, chiavi nuove, nessuna migrazione)
`pause_when_hot` = true · `show_heat_reminder` = true · `notify_when_done` = true · `last_optimized_at_ms` (scritta a fine corsa).

## Notifiche
- In corso: "Cooling down" durante la pausa.
- Finale: canale separato, solo se attiva e se l'app non è in primo piano.

## ViewModel principale
- Analisi automatica alla prima apertura e quando cambia la modalità.
- `isStartingOptimization`: dal tocco su Launch finché la corsa parte, fallisce o scadono 20 s.

## Fatto quando
- [x] Test `CoolingGate`: pausa, ripresa a LIGHT, ripresa ritardata a MODERATE, stop durante la pausa, preferenza spenta
- [x] Test stima del tempo, conteggio errori, analisi automatica
- [x] Tutti i test esistenti verdi

## Cosa trovano pronto le schermate
- `MainUiModel`: `optimizationProgress` (`processedCount`, `totalCount`, `skippedCount`, `failedCount`, `isCoolingDown`, `activeDurationMs`, `estimatedRemainingMs`, `result`), `optimizationAnalysis`, `thermalLevel`, `preferences`, `optimizationMode`, `isStartingOptimization`, `isCurrentResultDismissed`.
- Eventi nuovi: `MainUiEvent.OnModeSelected(type)`, `MainUiEvent.OnPreferenceChanged(toggle, enabled)`, `SettingsUiEvent.OnPreferenceChanged(toggle, enabled)`.
- `SettingsUiState`: `preferences`, `canPauseWhenHot`.
- `Context.appLabel(packageName)` in `presentation/tools`.

## Difetti preesistenti corretti qui
- Dopo uno stop la corsa successiva ricompilava tutto: ora l'analisi si aggiorna app per app e si continua da dove si era.
- Un'analisi annullata mescolava numeri parziali e vecchi.
- A fine corsa le app "usate poco" venivano contate due volte.
