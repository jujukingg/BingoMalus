<p align="center">
  <img src="docs/assets/banner.png" alt="BingoMalus Banner" width="100%" />
</p>

<p align="center">
  <a href="https://github.com/jujukingg/BingoMalus/releases"><img src="https://img.shields.io/github/v/release/jujukingg/BingoMalus?style=for-the-badge&color=eab308" alt="Release" /></a>
  <img src="https://img.shields.io/badge/Minecraft-1.16.5-55ff55?style=for-the-badge" alt="Minecraft 1.16.5" />
  <img src="https://img.shields.io/badge/Mod%20Loader-Forge%2036.2+-dc2626?style=for-the-badge" alt="Forge 1.16.5" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-3b82f6?style=for-the-badge" alt="MIT License" /></a>
</p>

<p align="center">
  <b>English</b> • <a href="README.fr.md">Français</a>
</p>

---

**BingoMalus** is a **Minecraft Forge 1.16.5 multiplayer challenge roulette mod** inspired by YouTube survival challenge races.

At the start of every round, a **server-synchronized double roulette wheel** spins simultaneously for all players:
1. **Wheel 1 — Shared Challenge**: find an item, mine an ore, kill a mob, or eat a food (20 curated goals + an optional **~120-item fair Overworld survival pool**).
2. **Wheel 2 — Full-Round Malus**: a gameplay restriction, continuous potion, client sabotage, or hostile ambush applied to **everyone for the entire round** (e.g., *No Iron Pickaxe*, *No Jumping*, *Hotbar Only*, *Grass & Dirt = Lava*, *Uncontrollable Speed X*, *Inverted Controls*, *180° Flipped Camera*).

The **first player** to complete the objective scores **+1 point**, clears the active malus for everyone, and pauses the game until an admin spins the next round (or triggers the final podium when the target score is reached).

---

## Features

- **Synchronized Double Roulette Wheel**: smooth 60+ FPS pixel-art animation with sound effects, lock-in flashes, and identical outcomes across all clients.
- **24 Built-In Maluses (Full-Round & Instant)**:
  - **15 Gameplay Rules (`RULE`)**: item restrictions, movement constraints, health caps, environmental hazards, and custom `FORBID_ITEM:<id>` support.
  - **6 Continuous Potions (`POTION`)**: automatically refreshed every second and re-applied on respawn until the round ends.
  - **2 Client Sabotages (`SABOTAGE`)**: inverted left/right movement and persistent screen shaders (wobble / 180° flip) that survive F5 camera toggles and respawns.
  - **1 Hostile Ambush (`AMBUSH`)**: spawns a Charged Creeper, Witch, or 2× Skeletons nearby.
- **Compact Adaptive HUD**: positioned in the top-right corner (never blocks chat or vanilla potion icons), auto-scaled for fullscreen, showing the current objective, active malus, timer (or `∞` unlimited time mode), and live leaderboard.
- **In-Game `[B]` Management Menu**:
  - **All players**: view the 5×2 round history grid (with tooltips), live player statuses, and active challenge/malus catalogs.
  - **Admins (OP level 2+)**: spin the wheel, toggle unlimited time (`∞`), toggle the random survival pool, and add/enable/disable/delete custom challenges & maluses directly from the GUI.
- **Contextual `/bingo` Commands**: rich Brigadier autocompletion with tooltips, plus an interactive `/bingo testmalus auto` test suite with clickable chat buttons and automatic temporary test kits.
- **Fully Localized (`en_us` & `fr_fr`)**: each player on the same multiplayer server sees the HUD, wheel, menu, challenges, maluses, and announcements in their own Minecraft client language.
- **Extensible JSON Config**: everything is saved under `config/bingomalus/` (`defis.json`, `malus.json`, `settings.json`) and supports modded items/blocks/entities (`modid:item_name`).

---

## Built-In Malus Roster

| Category | Malus | Effect (Full Round unless noted) |
| :--- | :--- | :--- |
| `RULE` | **No Iron Pickaxe** | Cannot mine or use iron pickaxes |
| `RULE` | **No Wooden Tools** | Cannot use wooden tools or weapons |
| `RULE` | **No Swords** | Swords blocked — fight with axes, bows, or fists |
| `RULE` | **In the Dark (No Torches)** | Cannot place torches or lanterns |
| `RULE` | **Hotbar Only** | Inventory locked to the 9 hotbar slots (extra items drop) |
| `RULE` | **No Jumping** | Jumping disabled all round |
| `RULE` | **No Sprinting** | Sprinting disabled all round |
| `RULE` | **No Crafting Table** | Crafting tables blocked (2×2 inventory grid only) |
| `RULE` | **Permanent Sneak** | Forced to stay crouched all round |
| `RULE` | **3 Hearts Max** | Max HP capped at 3 hearts (restored on round end) |
| `RULE` | **Double Damage (×2)** | All incoming damage is doubled |
| `RULE` | **Strict Vegetarian** | Cannot eat meat or fish |
| `RULE` | **Grass & Dirt = Lava** | Standing on grass or dirt deals fire damage |
| `RULE` | **Allergic to Water** | Water and rain deal continuous damage |
| `RULE` | **Butterfingers** | Taking damage drops your held item |
| `POTION` | **Moon Gravity** | Jump Boost IV + Slow Falling all round |
| `POTION` | **Uncontrollable Turbo** | Speed X (+200%) all round |
| `POTION` | **Constant Hunger** | Hunger II all round |
| `POTION` | **Permanent Nausea** | Nausea all round |
| `POTION` | **Permanent Slowness II** | Slowness II all round |
| `POTION` | **Mining Fatigue** | Mining Fatigue I all round |
| `SABOTAGE` | **Inverted L/R Controls** | Left and right movement keys inverted |
| `SABOTAGE` | **Blurred / Flipped Screen** | Wobble distortion or 180° flipped camera shader |
| `AMBUSH` | **Hostile Ambush** | Spawns a Charged Creeper, Witch, or 2× Skeletons 3 blocks away |

---

## Installation

> **Required on both Client and Server** (for dedicated servers and LAN multiplayer).

1. Install **Minecraft 1.16.5** with **Minecraft Forge 36.2.42+** (Java 8).
2. Download the latest `bingomalus-forge-1.16.5-x.y.z.jar` from [GitHub Releases](https://github.com/jujukingg/BingoMalus/releases) (or Modrinth / CurseForge).
3. Drop the `.jar` file into the `mods/` folder of **your Minecraft client** and **your Forge server**.
4. Launch the game! Press **`B`** in-game to open the BingoMalus menu (rebindable in Controls).

---

## Commands (OP Level 2+)

| Command | Description |
| :--- | :--- |
| `/bingo help` | Show command summary in chat |
| `/bingo start` | Reset scores and start a new game |
| `/bingo spin` | Spin the synchronized wheel for the next round |
| `/bingo skip` | Skip the current round without penalty |
| `/bingo stop` | End the game and broadcast the final podium |
| `/bingo timer <off\|seconds>` | Enable unlimited time (`off`) or set round timer (e.g. `180`) |
| `/bingo config <seconds\|0> <target_score>` | Set round duration (`0` = unlimited `∞`) and target points to win |
| `/bingo defi add <ITEM\|KILL\|MINE\|EAT> <target_id> <count> [title]` | Add a custom challenge to the wheel |
| `/bingo defi list \| toggle <id> \| remove <id>` | Manage wheel challenges |
| `/bingo defi survival <on\|off>` | Toggle the ~120-item random Overworld survival pool |
| `/bingo malus add <RULE\|POTION\|SABOTAGE\|DROP\|AMBUSH\|COMMAND> <sec> <name> <param>` | Add a custom malus (`0`s = full round for continuous categories) |
| `/bingo malus list \| toggle <id> \| remove <id>` | Manage wheel maluses |
| `/bingo testmalus <id>` | Instantly test a specific malus (lends matching `[TEST]` items) |
| `/bingo testmalus auto [delay_sec]` | Run an interactive test suite through every malus with clickable chat buttons (`0` = manual click-only, default `20`s) |
| `/bingo reload` | Reload JSON files from `config/bingomalus/` |

### Custom Malus Examples

```mcfunction
# Forbid any vanilla or modded item for the entire round
/bingo malus add RULE 0 "No Shields" FORBID_ITEM:minecraft:shield

# Custom server command with placeholders ({player}, {x}, {y}, {z})
/bingo malus add COMMAND 0 "Lightning Scare" summon minecraft:lightning_bolt {x} {y} {z}
```

---

## Building from Source

Requires **JDK 8** (target toolchain) and **JDK 17** (Gradle 8.4 runtime).

```bash
git clone https://github.com/jujukingg/BingoMalus.git
cd BingoMalus
./gradlew build -x test
```

Output JAR: `build/libs/bingomalus-forge-1.16.5-1.0.0.jar`. See [CONTRIBUTING.md](CONTRIBUTING.md) for dev server/client setup details.

---

## License

Licensed under the [MIT License](LICENSE) © 2026 **jujukingg**.
