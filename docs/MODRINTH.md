# Modrinth Publishing Guide & Store Description

## Project Settings Checklist (Modrinth)

- **Name**: `BingoMalus`
- **URL / Slug**: `bingomalus`
- **Summary (max 150 chars)**:
  `Multiplayer challenge + malus roulette for Forge 1.16.5: synchronized wheel, 24 full-round curses, compact HUD & customizable JSON/GUI.`
- **Project Type**: Mod
- **Categories**: `Game Mechanics`, `Minigame`, `Adventure`, `Social`
- **Environments**:
  - **Client**: `Required`
  - **Server**: `Required`
- **License**: `MIT`
- **Icon**: upload `docs/assets/icon.png` (512×512 PNG, ~124 KB — under Modrinth's 256 KB limit)
- **Gallery**: upload `docs/assets/banner.png` (and in-game screenshots of the wheel, HUD, and `[B]` menu!)
- **Links**:
  - Source: `https://github.com/jujukingg/BingoMalus`
  - Issues: `https://github.com/jujukingg/BingoMalus/issues`
- **Version Upload**: `build/libs/bingomalus-forge-1.16.5-1.0.0.jar` (`Forge`, `1.16.5`, Release `1.0.0`)

---

## Copy-Paste Description (Markdown)

![BingoMalus Banner](https://raw.githubusercontent.com/jujukingg/BingoMalus/main/docs/assets/banner.png)

**BingoMalus** turns survival Minecraft into a chaotic multiplayer challenge race inspired by YouTube survival challenges!

Every round, a **server-synchronized double roulette wheel** spins for all players at once:
1. **Wheel 1 — Shared Survival Goal**: find an item, mine an ore, kill a mob, or eat a food (20 balanced goals + an optional **~120-item Overworld survival random pool**).
2. **Wheel 2 — Full-Round Malus**: a gameplay restriction, continuous potion, client sabotage, or ambush applied to **everyone for the entire round**.

First player to complete the goal scores **+1 point**, clears the curse for everyone, and pauses until an admin spins the next wheel!

### Key Features

- **24 Built-In Maluses**:
  - **15 Gameplay Rules**: *No Iron Pickaxe*, *No Wooden Tools*, *No Swords*, *In the Dark (No Torches)*, *Hotbar Only*, *No Jumping*, *No Sprinting*, *No Crafting Table*, *Permanent Sneak*, *3 Hearts Max*, *Double Damage (×2)*, *Strict Vegetarian*, *Grass & Dirt = Lava*, *Allergic to Water*, *Butterfingers* — plus custom `FORBID_ITEM:<id>` rules!
  - **6 Continuous Potions**: *Moon Gravity*, *Uncontrollable Turbo (Speed X)*, *Constant Hunger*, *Permanent Nausea*, *Permanent Slowness II*, *Mining Fatigue* — refreshed continuously and re-applied on respawn until the round ends.
  - **2 Client Sabotages**: *Inverted L/R Controls* and *Blurred / 180° Flipped Camera* shaders.
  - **1 Hostile Ambush**: spawns a Charged Creeper, Witch, or 2× Skeletons 3 blocks away.
- **No Time Limit (`∞`) or Timed Rounds**: play with a countdown timer or switch to unlimited time (`∞`) in 1 click.
- **Compact Adaptive HUD**: sits cleanly in the top-right corner (never overlaps chat or vanilla potion icons) and scales smoothly in fullscreen.
- **In-Game `[B]` Menu**: round history grid, live player status, malus catalog, and OP-only editor to add/toggle/delete custom challenges and maluses (supports modded items too!).
- **Bilingual (`English` & `Français`)**: automatically translates per player on the same multiplayer server.

### Quick Start (OP Level 2+)

1. Install **BingoMalus** on **both the Client and the Server** (Forge 1.16.5).
2. Run `/bingo start` to begin a match (or press **`B`** to open the menu and click **Spin Wheel**).
3. Optional: `/bingo timer off` for unlimited round time (`∞`), or `/bingo config 180 5` for 3-minute rounds and 5 points to win.
4. Customize everything via `/bingo defi add`, `/bingo malus add`, the `[B]` GUI, or `config/bingomalus/*.json`.

---

### Version Française (Résumé)

**BingoMalus** est un mod multijoueur de **roue de défis + malus** pour Minecraft Forge 1.16.5 ! À chaque manche, la double roue synchronisée tire un **objectif commun** (20 défis + ~120 items survie aléatoires) et un **malus actif pendant toute la manche** parmi **24 malus** (*Pas de pioche en fer*, *Sans saut*, *Hotbar uniquement*, *Herbe = Lave*, *Turbo Vitesse X*, *Inversion G/D*, *Caméra 180°*, etc.). Le mod est entièrement traduit en **français et en anglais**, personnalisable via le menu **`[B]`**, les commandes `/bingo` et `config/bingomalus/*.json`.
