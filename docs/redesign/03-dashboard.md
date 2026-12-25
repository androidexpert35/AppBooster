# Blocco 3 – Home, avviso calore, ottimizzazione, fine

Riferimenti: `reference/1-setup-home.png` (ultima), `reference/2-heat-run-done.png`.

**File**: `presentation/screen/dashboard/**` (componenti vecchi da sostituire, tranne `OptimizationActivityFeed.kt` e `LogEntryStyle.kt`, che servono al blocco 4), `strings_dashboard.xml`.

Una sola `ExpressiveScreen`: la scena resta la stessa istanza e cambia fase, così il razzo parte davvero dalla home. Cambia solo il contenuto sotto (`AnimatedContent`).

## Stati (funzione pura `MainUiModel.toDashboardPhase()`, con test)
| Stato | Condizione | Scena |
|---|---|---|
| Fine / interrotto / errore | `result` ≠ `None` e non chiuso | `ORBIT` (interrotto o errore: `READY`) |
| Pausa | in corso e `isCoolingDown` | `COOLING` |
| In corso | in corso o `isStartingOptimization` | `FLYING` |
| Analisi | `isScanning` | `READY` + barra |
| Tutto a posto | `allOptimized` | `READY` |
| Pronto | analisi fatta | `READY` |
| Da analizzare | altrimenti | `READY` |

`isStartingOptimization` ha la precedenza su Analisi: dopo Launch non si torna indietro.

## Contenuti
- **Pronto**: titolo "N app pronte / al lancio", ultima ottimizzazione (nascosta se mai fatta), tre riquadri, `ModeToggle`, Launch.
- **Tutto a posto**: titolo, spiegazione, riquadri, "Ri-ottimizza tutto" (forzato).
- **Analisi**: titolo, app controllate / totale, `WavyProgress`, Annulla.
- **Avviso calore**: foglio dentro la schermata (non `ModalBottomSheet`, vedi scala in 00), velo, chiusura con Indietro e tocco sul velo. "Non mostrare più" salva **solo** se poi si lancia. Riquadro pausa nascosto se la temperatura non è disponibile. Vale anche per "Ri-ottimizza" e "Continua".
- **In corso**: percentuale, N di M, onda, app corrente (nome leggibile da `PackageManager`, altrimenti pacchetto), tempo e temperatura, curiosità con freccia (cambia anche ogni 20 s).
- **Pausa**: onda ferma in `tertiaryContainer`, "Raffreddamento in corso", pulsante "Ferma qui".
- Se `result` è `Completed` ma `totalCount` = 0 (non c'era nulla da fare) mostrare "Tutto a posto", non "Tutte le 0 app".
- "Continua" (avvio non forzato) solo se `optimizationAnalysis.appsNeedingOptimization` > 0; dopo una corsa forzata fermata a metà può non esserci altro da fare.
- **Fine**: titolo, testo, riquadri (ottimizzate, saltate, durata). Se `failedCount` > 0 una riga lo dice. Interrotto: "Continua". Errore: motivo e "Riprova".

## Fatto quando
- [x] Test di `toDashboardPhase()` per ogni riga della tabella
- [x] `NotificationPermissionGate` continua a precedere l'avvio
- [x] Anteprime di ogni stato, scuro; home e in corso anche chiaro

## Note di implementazione
- La schermata non sta dentro `AppBaseScreen`: quello ricostruisce il contenuto a ogni cambio di stato e ricreerebbe il razzo. Resta solo per caricamento e dialogo d'errore.
- Componenti comuni invariati. I riquadri di tempo e temperatura sono locali (`LiveContent`), perché nel design il valore è più piccolo di quello di `TileRow`.
- Stato "da analizzare": testi nuovi (il design non lo prevede) con pulsante "Controlla le app".
