# Blocco 6 – Test su dispositivo

`adb` sta in `%LOCALAPPDATA%\Android\Sdk\platform-tools`. Ripristinare sempre alla fine.

## A. Proporzioni (emulatore e telefoni veri)
| Caso | Comando | Atteso |
|---|---|---|
| Normale | `adb shell wm density reset` | come i PNG |
| Schermo zoomato (Samsung/Oppo) | `adb shell wm density 540` su 1080 px (= 320 dp) | **stesse proporzioni**, solo più piccolo |
| Testo grande di fabbrica | `adb shell settings put system font_scale 1.15` e `1.3` | identico a 1.0 |
| Accessibilità | `font_scale 2.0` | testo più grande, tutto raggiungibile scorrendo |
| Schermo basso | `adb shell wm size 1080x1920` | si scorre, pulsante raggiungibile |
| Tablet / orizzontale | rotazione | scena a sinistra, contenuto a destra |

Ripristino: `adb shell wm density reset; adb shell wm size reset; adb shell settings put system font_scale 1.0`

Sul telefono vero: Samsung → Schermo › Zoom schermo al massimo e Dimensione carattere; Oppo/Realme → Schermo › Dimensioni schermo e Carattere. Fotografare home e ottimizzazione prima e dopo: devono coincidere.

## B. Setup
- [ ] Shizuku non installato → passo Install
- [ ] Installato e fermo → passo Start, "Copia" mette il comando negli appunti
- [ ] Avviato senza permesso → passo Allow
- [ ] Permesso dato → razzo completo, poi home
- [ ] Riapertura con tutto pronto → home senza lampeggi

## C. Ottimizzazione
- [ ] Prima apertura: l'analisi parte da sola
- [ ] Cambio modalità: i numeri si aggiornano
- [ ] Launch → avviso → Launch: il razzo parte, nessun ritorno alla home
- [ ] "Non ora" e Indietro chiudono senza avviare
- [ ] "Non mostrare più" vale al lancio dopo e si riattiva dalle impostazioni
- [ ] Uscendo dall'app continua; la notifica mostra l'app corrente
- [ ] Stop a metà → numeri giusti, "Continua" riparte da lì
- [ ] Fine con app in secondo piano → una sola notifica

## D. Calore (Android 10+)
1. Con l'ottimizzazione in corso: `adb shell cmd thermalservice override-status 3`
   → finita l'app corrente: finestrino rame, motore spento, notifica "Raffreddamento"
2. `adb shell cmd thermalservice override-status 1` → riparte da sola
3. Di nuovo `3`, poi "Ferma qui" → si ferma subito
4. Con l'interruttore spento: `3` non mette in pausa
5. **Sempre alla fine**: `adb shell cmd thermalservice reset`

## E. Produttori
- [ ] Samsung, Oppo/Realme, Xiaomi: continua a schermo spento per almeno 5 minuti (i risparmi batteria aggressivi sono la causa più probabile di interruzioni)
- [ ] Animazioni disattivate nelle opzioni sviluppatore → scena ferma, tutto leggibile
- [ ] TalkBack: percentuale, interruttori e pulsanti letti correttamente

## Esiti
| Data | Dispositivo | Android | Sezioni | Esito |
|---|---|---|---|---|
| 2026-12-25 | Emulatore, 1080×2400 | API 37 | A (anteprime con dati di esempio) | ✅ zoom 540 dpi con testo 1,3; testo 2,0; orizzontale 1920×1080; tablet 1600×2560; italiano; chiaro e scuro |
| 2026-12-25 | Emulatore, 1080×2400 | API 37 | B, solo passo Install nell'app vera | ✅ nessun arresto anomalo |

| 2026-12-25 | Emulatore + Shizuku 13.6 | API 37 | B, C, D (app vera) | ✅ setup completo, corsa, stop, Continua, pausa per il caldo e ripresa, schermo spento per 4 minuti, notifica finale |

**Mai provati finora**: telefoni reali (Samsung, Oppo, Xiaomi), schermo diviso, TalkBack.

Trovati e corretti con la prova vera:
- Shizuku 13.6 non crea più `start.sh`: il comando ora si ricava dall'app installata (`shizukuStartCommand`).
- I pacchetti di sole risorse restavano "da fare" per sempre: ora sono esclusi (265 → 146 app sull'emulatore).
- Un'app fatta in Profilo risultava già fatta anche in Completa.
- Il pulsante diceva "Ferma dopo questa app", ma lo stop è immediato. L'app interrotta viene rifatta con Continua.

Da osservare: la prima analisi subito dopo l'accensione del dispositivo ha contato 153 app e 9 da fare, la corsa 146 e 1. Non si è ripetuto.

Simulare il caldo: `adb shell cmd thermalservice override-status 4` (pausa), `0` (ripresa), `reset` alla fine.

Per rivedere uno stato senza Shizuku (build debug):
`adb shell am start -S -n com.tony.appbooster/androidx.compose.ui.tooling.PreviewActivity --es composable com.tony.appbooster.presentation.screen.dashboard.DashBoardScreenKt.RunningPreview`
