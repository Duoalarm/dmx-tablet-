# LightDeck

Android aplikace pro tablet na řízení DMX světel přes Art-Net (Wi-Fi → Art-Net převodník → DMX).

## Zařízení a výchozí adresy

| Zařízení | Kanály | Adresy |
|---|---|---|
| 4× Skystar Thunder 150 | 16 | 1, 17, 33, 49 |
| 4× LED Beam (Wash) | 11 | 101, 121, 141, 161 |
| 4× BeamZ LED PAR 64 RGB | 6 | 201, 211, 221, 231 |
| Mlha ADJ | 2 | 301 |
| 2× Spray the Fire | 2 | 311, 321 |
| Reléový spínač 8ch | 8 | 401 |

Adresy jdou změnit v aplikaci v záložce **Nastavení**.
Kanálové mapy jsou ve složce `profiles/` (převedeno z vlastních profilů .ssl2).

## Obrazovky

- **Živě** – barvy, barevné efekty, pohybové efekty (kruh, osmička, vlny…), gobo, hranol, strobo; pro každou skupinu zvlášť nebo pro všechny.
- **Presety** – 50 pozic pro uložení a vyvolání stavu.
- **Speciály** – oheň (jen po odjištění a jen při držení tlačítka), mlha, 8 relé.
- **Test** – fadery pro každý kanál vybraného zařízení.
- **Nastavení** – IP převodníku, universe, DMX adresy.

## Sestavení

Každý push do větve `main` spustí GitHub Actions, které sestaví `LightDeck.apk`
a přiloží ho k nové verzi v sekci **Releases**.
