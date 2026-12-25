# Blocco 5 – Review (una, T1, impegno alto)

Input per il revisore: diff `develop...feature/expressive-redesign` senza `docs/`, font e file cancellati; più `00-foundations.md` e `01-logic.md`. Non modifica file. Segnala solo errori, regole violate, regressioni e casi limite mancanti; niente stile.

Da guardare con attenzione:
- `CoolingGate`: stop durante la pausa, annullamento del worker, ripresa mai raggiunta.
- `AdbRepositoryImpl`: nessuna scrittura che cancelli un "annullato".
- Listener termico: registrato e rimosso correttamente.
- Scala: rotazione, schermo diviso, dialoghi.
- Animazioni: nessuno stato letto in composizione a ogni fotogramma; ferme a schermo nascosto.
- Stringhe presenti in entrambe le lingue; accessibilità (ruoli, descrizioni, aree da 48 dp).

## Esito (25 dicembre 2026)

Nessun problema grave, 5 medi, 6 minori: **tutti corretti**.

| # | Trovato | Corretto |
|---|---|---|
| 1 | Stop ignorato mentre la corsa si sta collegando: partiva lo stesso | L'avvio è un unico lavoro annullabile (`cancelStart`), con test |
| 2 | Schermo diviso: interfaccia ridotta fino a illeggibile | Larghezza della finestra in multi-window e riduzione minima 300/390, con test |
| 3 | Analisi mai aggiornata finché l'app resta in memoria | "Controlla di nuovo" e aggiornamento al rientro se più vecchia di 30 minuti, con test |
| 4 | Errori tecnici in inglese nella schermata di errore | Testo tradotto; il dettaglio resta nel registro |
| 5 | I dialoghi ignoravano la scala del design | `DesignScale` dentro i dialoghi |
| 6 | Lancio durante un'analisi: doppia scansione | Il lancio aspetta la fine dell'analisi, con test |
| 7 | La notifica apriva una seconda copia dell'app | `launchMode="singleTop"` |
| 8 | Worker fallito prima di iniziare: nessuna spiegazione | `reportOptimizationNotStarted` |
| 9 | Due transizioni ricomponevano a ogni fotogramma | Lettura in fase di layout |
| 10 | Domande lette da TalkBack come caselle da spuntare | Azioni espandi / comprimi |
| 11 | Possibile lampo del setup all'avvio a freddo | Attesa massima di 500 ms al primo controllo |

Corretti anche: home "0 app pronte", sfondo di avvio bianco col tema scuro, testi delle notifiche non tradotti.
