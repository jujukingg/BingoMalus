# Changelog

All notable changes to **BingoMalus** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-12-17

### Added
- **Synchronized Multiplayer Challenge + Malus Roulette**: every round spins two synchronized reels for all connected players — one shared survival objective and one full-round malus.
- **24 Built-in Full-Round Maluses** across gameplay rules, continuous potions, client sabotages, and hostile ambushes:
  - Gameplay rules (`RULE`): No Iron Pickaxe, No Wooden Tools, No Swords, No Torches, Hotbar Only, No Jumping, No Sprinting, No Crafting Table, Permanent Sneak, 3 Hearts Max, Double Damage (×2), Strict Vegetarian, Grass & Dirt = Lava, Allergic to Water, Butterfingers, plus custom `FORBID_ITEM:<id>` support.
  - Continuous potions (`POTION`): Moon Gravity, Uncontrollable Turbo (Speed X), Constant Hunger, Permanent Nausea, Permanent Slowness II, Mining Fatigue.
  - Client sabotages (`SABOTAGE`): Inverted Left/Right Controls, Blurred / 180° Flipped Screen shaders.
  - Hostile ambush (`AMBUSH`): Charged Creeper, Witch, or 2× Skeletons.
- **Balanced Challenge Pool**: 20 curated challenges (`ITEM`, `MINE`, `KILL`, `EAT`) + an optional ~120-item Overworld survival random pool.
- **No Time Limit (`∞`) Mode**: toggleable via `/bingo timer off`, `/bingo config 0 <score>`, or the `[B]` admin button.
- **Compact Adaptive Top-Right HUD**: fullscreen-friendly scaling, automatic offset below vanilla potion icons, live leaderboard, smooth progress bar, and animated alert banners.
- **`[B]` In-Game Management Menu**: round history grid, live player statuses, malus catalog, and OP-only editor to add/toggle/delete challenges and maluses on the fly.
- **Contextual `/bingo` Commands**: full Brigadier autocompletion with tooltips, including `/bingo testmalus auto` with clickable chat validation buttons and automatic temporary test kits.
- **Full English (`en_us`) & French (`fr_fr`) Localization**: automatic per-player translation in multiplayer.
- **Persistent JSON Configuration** in `config/bingomalus/` (`defis.json`, `malus.json`, `settings.json`).
