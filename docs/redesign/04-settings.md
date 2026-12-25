# Blocco 4 – Impostazioni, registro, navigazione

Riferimento: `reference/3-settings-light.png` (prime due).

**File**: `presentation/screen/settings/**`, `presentation/screen/main/MainScreen.kt`, `presentation/navigation/Screen.kt`, `presentation/viewmodel/settings/**` (solo se manca qualcosa), sezione *settings* di `strings_redesign.xml`.

## Passi
1. `MainScreen`: `NavHost` interno Dashboard → Settings → Activity log, senza barra in basso, rail o drawer. Transizione laterale 350 ms. `DashboardScreen` riceve `onOpenSettings`.
2. Impostazioni, nell'ordine:
   - Stato Shizuku con `ScallopBadge`: pronto = `secondaryContainer`, problema = `tertiaryContainer` con il motivo.
   - Modalità: due `ChoiceRow`.
   - Calore e notifiche: tre `SwitchRow`. "Pausa se scotta" solo se la temperatura è disponibile. "Avvisami alla fine" chiede il permesso notifiche se manca.
   - Buono a sapersi: quattro `ExpandRow`, la prima aperta.
   - About: versione, registro attività, codice su GitHub.
3. Registro attività: header con Indietro e `OptimizationActivityFeed` esistente a tutta altezza.
4. Tablet: contenuto centrato, larghezza massima 600 dp.
5. Eliminare i componenti rimasti senza usi.

## Da chiarire con Antonio
La cosa che "gli utenti dicono spesso" e che voleva nelle impostazioni non è stata specificata. Per ora la copre "Buono a sapersi"; aggiungerla è una voce in più nell'elenco.

## Fatto quando
- [ ] `--tests "*SettingsViewModelTest"` verdi
- [ ] Indietro di sistema: registro → impostazioni → home
- [ ] Ruotando si resta sulla schermata aperta
