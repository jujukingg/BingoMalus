# CurseForge Publishing Guide & Store Description

## Project Settings Checklist (CurseForge)

- **Project Name**: `BingoMalus`
- **Summary**: `Multiplayer challenge + malus roulette mod for Forge 1.16.5 with 24 full-round curses, compact HUD, [B] GUI, and JSON customization.`
- **Primary Category**: `Server Utility` (Secondary: `Adventure and RPG`, `Cosmetic` / `Mini-Games`)
- **Avatar / Logo**: upload `docs/assets/icon.png` (512×512 PNG — meets CurseForge's 400×400 minimum square requirement)
- **Images Tab**: upload `docs/assets/banner.png` + in-game screenshots (double wheel spin, top-right HUD, `[B]` menu)
- **License**: `MIT License`
- **Source URL**: `https://github.com/jujukingg/BingoMalus`
- **Issues URL**: `https://github.com/jujukingg/BingoMalus/issues`
- **File Upload**: `build/libs/bingomalus-forge-1.16.5-1.0.0.jar`
  - **Game Version**: `1.16.5`
  - **Mod Loader**: `Forge`
  - **Side**: `Client` + `Server` (both required)
  - **Release Type**: `Release`

---

## Copy-Paste Description (Markdown)

![BingoMalus Banner](https://raw.githubusercontent.com/jujukingg/BingoMalus/main/docs/assets/banner.png)

# BingoMalus — Multiplayer Challenge & Malus Roulette (Forge 1.16.5)

Race your friends in survival Minecraft while surviving hilarious, chaotic **full-round maluses**!

Every round, a **synchronized double roulette wheel** spins simultaneously for every player on the server:
- **Wheel 1 — Shared Challenge**: collect an item, mine ores, kill mobs, or eat food (20 curated survival goals + an optional **~120-item Overworld random item pool**).
- **Wheel 2 — Full-Round Malus**: a gameplay restriction, continuous potion, client sabotage, or ambush active **until someone completes the objective**.

The first player to finish the challenge earns **+1 point**, clears the active malus for everyone, and waits for an admin to launch the next spin (or triggers the final podium!).

---

## Included Maluses (24 Built-In + Fully Customizable)

- **15 Full-Round Gameplay Rules**: *No Iron Pickaxe*, *No Wooden Tools*, *No Swords*, *No Torches*, *Hotbar Only*, *No Jumping*, *No Sprinting*, *No Crafting Table*, *Permanent Sneak*, *3 Hearts Max*, *Double Damage (×2)*, *Strict Vegetarian*, *Grass & Dirt = Lava*, *Allergic to Water*, *Butterfingers* + custom `FORBID_ITEM:<modid:item>` rules.
- **6 Continuous Potions**: *Moon Gravity (Jump IV + Slow Falling)*, *Uncontrollable Turbo (Speed X)*, *Constant Hunger II*, *Permanent Nausea*, *Permanent Slowness II*, *Mining Fatigue*.
- **2 Client Sabotages**: *Inverted Left/Right Controls* & *Blurred / 180° Flipped Camera*.
- **1 Hostile Ambush**: spawns a Charged Creeper, Witch, or 2× Skeletons 3 blocks away.

---

## Highlight Features

- **Server-Synchronized Double Wheel** with smooth 60+ FPS animations and sound effects.
- **Compact Adaptive Top-Right HUD** (never blocks chat or potion icons, scales cleanly in fullscreen).
- **Unlimited Time (`∞`) Mode** or custom round countdown timers.
- **In-Game `[B]` Menu**: round history grid, live player statuses, malus catalog, and OP editor.
- **Modpack Friendly**: add modded items, blocks, mobs, or custom server commands via GUI, `/bingo` commands, or `config/bingomalus/*.json`.
- **Full English (`en_us`) & French (`fr_fr`) Translations** per player.

---

## Installation & Quick Commands

> **Must be installed on both Client and Server.**

- `/bingo start` — Start a new game
- `/bingo spin` — Spin the wheel for the next round
- `/bingo timer off` (or `/bingo timer 180`) — Toggle unlimited time (`∞`) or set round seconds
- `/bingo config <seconds|0> <score>` — Set round timer & winning score
- `/bingo defi add ...` / `/bingo malus add ...` — Add custom challenges & maluses with full tab-completion
- `/bingo testmalus auto` — Interactive test suite with clickable chat buttons & auto-lent test items
- Press **`B`** in-game to open the BingoMalus menu.
