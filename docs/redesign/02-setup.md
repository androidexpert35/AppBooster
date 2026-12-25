# Blocco 2 – Setup iniziale

Riferimento: `reference/1-setup-home.png` (prime tre schermate).

**File**: `presentation/screen/shizuku/ShizukuSetupScreen.kt`, `presentation/screen/shizuku/components/*` (da sostituire), `presentation/viewmodel/shizuku/*`, sezione *setup* di `strings_redesign.xml`.

## Passi
1. `ExpressiveScreen` con `ScreenHeader`: a destra l'icona di aggiornamento (chiama `refreshState`), non le impostazioni, che prima del setup non servono.
2. Scena: `SETUP_INSTALL` → `SETUP_START` → `SETUP_ALLOW` → `READY`. Il razzo si completa a ogni passo. Con il comando visibile la scena è compatta.
3. Tre segmenti Install / Start / Allow: fatto = selezione con spunta, corrente = `tertiaryContainer` a pillola, successivo = riquadro.
4. Titolo, testo, pulsante unico in basso. Nel passo Start, riquadro con il comando adb e "Copia" (dagli appunti di sistema, con conferma "Copiato").
5. Finché il primo controllo non è finito: scena `READY` e nessun testo. Se Shizuku è già pronto si va subito alla home, senza ritardo; se diventa pronto durante il setup, si mostra il razzo completo per 800 ms.
6. `ShizukuState.Error`: titolo, motivo e "Riprova".
7. Eliminare i componenti rimasti senza usi.

## Fatto quando
- [ ] `rtk gradlew :app:compileDebugKotlin` e `--tests "*ShizukuSetupViewModelTest"` verdi
- [ ] Anteprime: tre passi scuro, uno chiaro, uno 390×600
