<p align="center">
  <img src="docs/assets/banner.png" alt="Bannière BingoMalus" width="100%" />
</p>

<p align="center">
  <a href="https://github.com/jujukingg/BingoMalus/releases"><img src="https://img.shields.io/github/v/release/jujukingg/BingoMalus?style=for-the-badge&color=eab308" alt="Release" /></a>
  <img src="https://img.shields.io/badge/Minecraft-1.16.5-55ff55?style=for-the-badge" alt="Minecraft 1.16.5" />
  <img src="https://img.shields.io/badge/Mod%20Loader-Forge%2036.2+-dc2626?style=for-the-badge" alt="Forge 1.16.5" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/Licence-MIT-3b82f6?style=for-the-badge" alt="Licence MIT" /></a>
</p>

<p align="center">
  <a href="README.md">English</a> • <b>Français</b>
</p>

---

**BingoMalus** est un **mod multijoueur de roue de défis + malus pour Minecraft Forge 1.16.5**, inspiré des défis survie YouTube.

Au début de chaque manche, une **double roue synchronisée côté serveur** tourne en même temps pour tous les joueurs :
1. **Roue 1 — Défi commun** : récupérer un item, miner un minerai, tuer un mob ou manger un aliment (20 défis équilibrés + un **pool aléatoire de ~120 items survie Overworld** activable).
2. **Roue 2 — Malus de toute la manche** : une contrainte de gameplay, potion continue, sabotage client ou embuscade appliquée à **tout le monde pendant toute la durée du défi** (ex. *Pas de pioche en fer*, *Interdiction de sauter*, *Hotbar uniquement*, *Herbe & Terre = Lave*, *Turbo incontrôlable Vitesse X*, *Inversion G/D*, *Caméra retournée 180°*).

Le **premier joueur** qui réussit le défi marque **+1 point**, nettoie immédiatement le malus pour tout le monde et met la partie en attente jusqu'à ce qu'un admin relance la roue (ou déclenche le podium final une fois le score objectif atteint).

---

## Fonctionnalités

- **Double roue multijoueur synchronisée** : animation pixel-art fluide 60+ FPS avec sons NoteBlock, effets de verrouillage et tirage identique sur tous les clients.
- **24 malus intégrés (Toute la manche & Instantanés)** :
  - **15 règles de gameplay (`RULE`)** : restrictions d'outils/items, contraintes de mouvement, limite de PV, dangers environnementaux + support personnalisé `FORBID_ITEM:<id>`.
  - **6 potions continues (`POTION`)** : rafraîchies automatiquement chaque seconde et réappliquées après respawn jusqu'à la fin de la manche.
  - **2 sabotages client (`SABOTAGE`)** : inversion gauche/droite et shaders persistants (flou / caméra 180°) résistants au F5 et au respawn.
  - **1 embuscade hostile (`AMBUSH`)** : Creeper chargé, Sorcière ou 2× Squelettes à 3 blocs.
- **HUD compact et adaptatif** : placé en haut à droite (ne gêne jamais le chat ni les icônes de potions vanilla), redimensionné automatiquement en plein écran, avec objectif, malus actif, chrono (ou mode `∞` sans limite de temps) et classement en direct.
- **Menu en jeu `[B]`** :
  - **Tous les joueurs** : historique des manches (grille 5×2 avec info-bulles), statut des joueurs en direct et catalogue des défis/malus.
  - **Admins (OP niveau 2+)** : lancer la roue, basculer le mode temps illimité (`∞`), activer/désactiver le pool survie aléatoire, et ajouter/activer/supprimer des défis & malus directement dans l'interface.
- **Commandes `/bingo` avec pré-autocomplétion** : suggestions contextuelles Brigadier avec info-bulles, plus une suite `/bingo testmalus auto` avec boutons cliquables dans le chat et prêt/nettoyage automatique des items de test.
- **Traduction complète FR + EN (`fr_fr` & `en_us`)** : chaque joueur sur le même serveur voit tout le mod dans la langue de son client Minecraft.
- **Configuration JSON persistante** dans `config/bingomalus/` (`defis.json`, `malus.json`, `settings.json`), compatible avec les items/blocs/mobs d'autres mods (`modid:nom`).

---

## Installation

> **Requis côté Client ET Serveur** (en multijoueur serveur dédié ou LAN).

1. Installe **Minecraft 1.16.5** avec **Minecraft Forge 36.2.42+** (Java 8).
2. Télécharge le dernier fichier `bingomalus-forge-1.16.5-x.y.z.jar` depuis [GitHub Releases](https://github.com/jujukingg/BingoMalus/releases) (ou Modrinth / CurseForge).
3. Place le `.jar` dans le dossier `mods/` de **ton client Minecraft** et de **ton serveur Forge**.
4. Lance le jeu ! Appuie sur **`B`** en jeu pour ouvrir le menu BingoMalus (touche configurable dans Contrôles).

---

## Commandes principales (OP niveau 2+)

| Commande | Description |
| :--- | :--- |
| `/bingo help` | Affiche l'aide des commandes dans le chat |
| `/bingo start` | Réinitialise les scores et démarre une partie |
| `/bingo spin` | Lance la roue synchronisée pour la manche suivante |
| `/bingo skip` | Passe la manche actuelle sans pénalité |
| `/bingo stop` | Termine la partie et affiche le podium final |
| `/bingo timer <off\|secondes>` | Active le mode sans limite (`off`) ou définit la durée par manche |
| `/bingo config <sec\|0> <score>` | Configure la durée (`0` = illimité `∞`) et le score de victoire |
| `/bingo defi add <ITEM\|KILL\|MINE\|EAT> <id> <qte> [titre]` | Ajoute un défi personnalisé à la roue |
| `/bingo malus add <RULE\|POTION\|SABOTAGE\|DROP\|AMBUSH\|COMMAND> <sec> <nom> <param>` | Ajoute un malus personnalisé (`0` = toute la manche) |
| `/bingo testmalus auto [delai_sec]` | Teste tous les malus à la suite avec boutons `[✔ BON]` / `[✖ BUG]` et prêt auto d'items |
| `/bingo reload` | Recharge les fichiers JSON de `config/bingomalus/` |

---

## Compilation depuis les sources

Nécessite **JDK 8** (toolchain Minecraft 1.16.5) et **JDK 17** (exécution Gradle 8.4).

```bash
git clone https://github.com/jujukingg/BingoMalus.git
cd BingoMalus
./gradlew build -x test
```

Le `.jar` compilé se trouve dans `build/libs/bingomalus-forge-1.16.5-1.0.0.jar`.

---

## Licence

Sous licence [MIT](LICENSE) © 2026 **jujukingg**.
