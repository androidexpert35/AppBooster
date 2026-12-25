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
- `isPreparing`: dal tocco su Launch finché la corsa parte, fallisce o scadono 20 s.

## Fatto quando
- [ ] Test `CoolingGate`: pausa, ripresa a LIGHT, ripresa ritardata a MODERATE, stop durante la pausa, preferenza spenta
- [ ] Test stima del tempo, conteggio errori, analisi automatica
- [ ] Tutti i test esistenti verdi
