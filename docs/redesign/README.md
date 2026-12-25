# Redesign OptiDroid – direzione E ("Expressive con le misure di B")

Punto di partenza per chiunque (persona o agente) riprenda il lavoro. **Leggi prima questo file, poi solo il file del blocco che stai facendo.**

- Branch: `feature/expressive-redesign` (nato da `develop` @ `f135d80`), worktree `.claude/worktrees/expressive-redesign`.
- La cartella principale del repo ha un altro lavoro in corso (`bugfix/detect-shizuku-variants`): **non toccarla**.
- Design approvato: PNG in [`reference/`](reference/), HTML apribile nel browser (stessi nomi), sorgente completo con animazioni e misure in [`reference/design-e.source.html`](reference/design-e.source.html).

## Stato

| # | Blocco | File | Dipende da | Chi implementa | Stato |
|---|---|---|---|---|---|
| 0 | Fondamenta: tema, font, scala, componenti, scena | [00-foundations.md](00-foundations.md) | – | T1 | ✅ |
| 1 | Logica: calore, tempo rimasto, preferenze, notifica finale | [01-logic.md](01-logic.md) | – | T1 (codice a rischio) | ✅ |
| 2 | Setup iniziale | [02-setup.md](02-setup.md) | 0 | T2 | ✅ |
| 3 | Home, avviso calore, ottimizzazione, pausa, fine | [03-dashboard.md](03-dashboard.md) | 0, 1 | T2 | ✅ |
| 4 | Impostazioni, registro attività, navigazione | [04-settings.md](04-settings.md) | 0, 1 | T2 | ✅ |
| 5 | Review del diff finale | [05-review.md](05-review.md) | 2, 3, 4 | T1, una sola volta | ⬜ |
| 6 | Test su dispositivo | [06-device-tests.md](06-device-tests.md) | 5 | T1 su emulatore, Antonio su telefoni reali | ⬜ |

Stati: ⬜ da fare · 🟨 in corso · ✅ fatto. Chi chiude un blocco aggiorna la riga e le caselle nel suo file, **nello stesso commit**.

## Decisioni prese

1. **Proporzioni fisse.** Il design è largo 390 dp. Se il telefono è zoomato (Samsung, Oppo: spesso 320–384 dp) l'interfaccia si riduce per mantenere le proporzioni. Dettagli e limiti in 00.
2. **Colori del marchio**, non quelli dello sfondo del telefono: è ciò che è stato approvato. `dynamicColor` resta come parametro del tema, spento.
3. **Temi**: scuro e chiaro seguono il sistema.
4. **Niente barra in basso**: impostazioni dall'icona in alto a destra.
5. **Registro attività**: non è nel design, ma toglierlo sarebbe una perdita; diventa una riga in Impostazioni › About.
6. **Pausa per il caldo** solo su Android 10+ (API 29). Sotto, le voci legate alla pausa e alla temperatura non si mostrano; l'avviso resta.
7. **Testi nuovi** in file separati per blocco (`strings_setup.xml`, `strings_dashboard.xml`, `strings_settings.xml`, in `values/` e `values-it/`), per non creare conflitti con il bugfix in corso su `strings.xml`.

## Chi fa cosa (qualità senza sprecare token)

- **T1 (Opus)**: blocchi 0 e 1. Concorrenza, worker, persistenza e componenti usati ovunque: un errore qui si paga in tutte le schermate.
- **T2 (Sonnet)**: blocchi 2, 3, 4. Con i componenti pronti le schermate sono composizione. Una sessione per blocco, partendo dal solo file del blocco, su file diversi.
- **Review**: una sola, T1, sul diff completo (contiene codice a rischio e supera le 400 righe: livello R2). Niente review intermedie: ogni blocco si auto-controlla con compilazione e test mirati.
- **Regole di risparmio**: non leggere tutto il repo; ogni file di blocco elenca i file utili. Build con `rtk gradlew`, test con `--tests`. PNG di riferimento: aprirne uno, non tutti.

## Lavoro in parallelo (blocchi 2, 3, 4)

Le sessioni condividono **questa stessa cartella e questo branch**, su file diversi:
- compila spesso ma solo quando i tuoi file sono in uno stato coerente; se la compilazione fallisce in file **non tuoi**, un'altra sessione sta scrivendo: aspetta un minuto e riprova, non correggerli;
- commit con percorsi espliciti: `git add <file> && git commit -m "…" -- <file>`; se trovi `index.lock`, riprova dopo pochi secondi, non cancellarlo;
- contratto tra 3 e 4: `DashboardScreen(viewModel: MainViewModel, onOpenSettings: () -> Unit)`. Il blocco 4 lo chiama, il blocco 3 lo implementa.

## Regole per ogni blocco

- Regole di codice: `.github/copilot-instructions.md` (Clean Architecture, KDoc, anteprime, niente logica nei Composable).
- Tocca solo i file elencati nel blocco. Se serve cambiare un componente comune, annotalo nel file del blocco e fallo nel modo più piccolo possibile.
- Ogni stringa in inglese **e** italiano. Nessun testo fisso nel codice.
- Commit sul branch, solo i propri file (`git add <file>`, mai `git add -A`, mai `git stash`). Niente push.
