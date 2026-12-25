# Blocco 0 – Fondamenta

## Scala: stesse proporzioni su ogni telefono
`presentation/ui/theme/DesignScale.kt`, applicato in `AppBoosterTheme` sostituendo `LocalDensity`:

- **Larghezza**: solo se il lato corto è < 600 dp (telefono). Se la larghezza è < 390 dp, densità = `larghezzaPx / 390`. Tra 390 e 600 dp resta quella di sistema (il layout si allarga da sé).
- **Orizzontale**: si usa il lato corto, così ruotando non cambia la scala.
- **Testo**: gli ingrandimenti tipici dei produttori (fino a 1,3×) vengono assorbiti e il testo resta a 1,0. Oltre 1,3× è una scelta di accessibilità: si applica `scala / 1,3`, così chi ne ha bisogno ottiene comunque testo più grande.
- Ogni schermata **deve scorrere** se non entra in altezza.
- ⚠️ `Dialog` e `Popup` ricreano `LocalDensity`: dentro va richiamato `DesignScale { }`.

## Token
| Ruolo | Scuro | Chiaro | Ruolo Material |
|---|---|---|---|
| Sfondo | `#11131C` | `#FAF8FF` | `surface`, `background` |
| Riquadri | `#1F212C` | `#EEEDF7` | `surfaceContainer` |
| Testo | `#E4E3EE` | `#1A1B23` | `onSurface` |
| Testo secondario | `#C5C6D4` | `#454651` | `onSurfaceVariant` |
| Azione | `#B9C3FF` / `#14226B` | `#3D50B5` / `#FFFFFF` | `primary` / `onPrimary` |
| Selezione | `#414664` / `#E0E3FF` | `#DBE0FF` / `#111B4F` | `secondaryContainer` / `on…` |
| App corrente, calore | `#FFB68E` / `#4A1D00` | `#FFDCC7` / `#4A1D00` | `tertiaryContainer` / `on…` |
| Traccia barra | `#3A3D4F` | `#D3D5E8` | `outlineVariant` |

**Font** Lexend variabile (`res/font/lexend.ttf`, licenza in `third_party/lexend`). Stili in `Type.kt`:
titolo 34/40 600 · percentuale 48/54 600 · titolo foglio 26/32 600 · sottotitolo 18/24 600 · pulsante 18 600 · corpo 16/25 · riga 16/22 500 · nota 14/20 · etichetta 13/18.

**Misure**: margini 24, pulsante 64 (raggio 32), pulsante testo 52, icona tonda 48, riga impostazioni ≥ 72, raggi gruppo 24 fuori / 8 dentro, distanza tra riquadri uniti 3.

## Componenti (`presentation/ui/components/`)
Vedi la KDoc di ogni funzione: `ExpressiveScreen`, `ScreenHeader`, `RoundIconButton`, `PrimaryButton`, `SecondaryButton`, `QuietButton`, `TileRow`, `SwitchRow`, `ChoiceRow`, `ExpandRow`, `LinkRow`, `SectionTitle`, `ModeToggle`, `WavyProgress`, `ScallopBadge`, `RocketScene`.

## Animazioni
Tutte lette in fase di disegno (nessuna ricomposizione per fotogramma) e ferme quando le animazioni di sistema sono disattivate.

## Fatto quando
- [x] Compila, con anteprime scuro/chiaro della scena in ogni fase
- [x] Test unitari della scala: 320, 360, 390, 411, 600 dp e testo 1,0 / 1,15 / 1,3 / 2,0
