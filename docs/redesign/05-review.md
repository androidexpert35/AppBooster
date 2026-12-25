# Blocco 5 – Review (una, T1, impegno alto)

Input per il revisore: diff `develop...feature/expressive-redesign` senza `docs/`, font e file cancellati; più `00-foundations.md` e `01-logic.md`. Non modifica file. Segnala solo errori, regole violate, regressioni e casi limite mancanti; niente stile.

Da guardare con attenzione:
- `CoolingGate`: stop durante la pausa, annullamento del worker, ripresa mai raggiunta.
- `AdbRepositoryImpl`: nessuna scrittura che cancelli un "annullato".
- Listener termico: registrato e rimosso correttamente.
- Scala: rotazione, schermo diviso, dialoghi.
- Animazioni: nessuno stato letto in composizione a ogni fotogramma; ferme a schermo nascosto.
- Stringhe presenti in entrambe le lingue; accessibilità (ruoli, descrizioni, aree da 48 dp).

## Esito
_(da compilare: cosa è stato trovato, cosa è stato corretto)_
