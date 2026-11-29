# BlockScan (NeoForge 26.3, client side)

**BlockScan** is a client-side tool for the Steal A Block server. It reads the holograms floating above the moving blocks in a
corridor in front of you (name, variant, rarity, income, price), finds the block entity and the block it stands on, filters
everything with blacklist / whitelist / support-block rules, and posts each new block to a Discord webhook as an embed with an
icon and the reason it was sent. It also follows the player-count goal, sends recaps (periodic, on start, on close), tracks rarity
probabilities and luck, and has an in-game settings menu with configurable keys.

---

## Compiler avec GitHub (sans rien installer)
1. Crée un dépôt GitHub **privé** et envoie-y tout le contenu de ce dossier.
2. Onglet **Actions** -> workflow **Build** (il se lance à chaque push, ou bouton "Run workflow").
3. Quand il est vert : exécution -> **Artifacts** -> télécharge `blockscan-jar`, dézippe, mets le `.jar` dans `mods`.
4. S'il est rouge : ouvre l'étape "Build with Gradle", l'erreur indique la ligne à corriger.

## Touches (Options > Contrôles > BlockScan, toutes modifiables ; ne les laisse pas non assignées)
| Touche | Action |
|---|---|
| **B** | Menu principal |
| **F8** | Accès rapide au sous-menu **Blocs** |
| **F9** | Lire l'objectif joueurs sur l'hologramme derrière toi et mettre l'objectif à jour tout de suite |
| **F7** | Objectif joueurs automatique ON/OFF |
| **F6** | Alerte joueurs ON/OFF |

## Le menu
**Menu principal** : trois sous-menus, un bouton **RESET** (stats, avec confirmation) et un bouton **Debug** (ON/OFF).

**Blocs (filtres + supports)** : Blacklist · Whitelist · Blocs support · Les supports contournent la blacklist · Variantes connues ·
Textes à ignorer · Distance minimale · Distance maximale · Largeur du couloir · (recherche du support : au-dessus / en dessous).
Dans l'éditeur de la blacklist, de la whitelist et des blocs support, chaque ligne a un bouton **ON/OFF** pour la désactiver sans la supprimer.

**Discord** : URL du webhook · Pseudo à ping · Ping sur les blocs · Ping sur la whitelist / supports · Ping sur l'objectif joueurs ·
Source de l'image du bloc · Corrections du nom d'image.

**Notifs (récap + joueurs)** : Objectif de joueurs · Objectif auto (hologramme) · Mode · Hologramme (distance min / max / largeur / motifs) ·
Récap toutes les X minutes (0 = off) · Récap à la fermeture · Récap au lancement · Diagnostic.

## Où le mod regarde
Uniquement dans un couloir DEVANT toi (la direction où tu regardes) : entre `minDistance` (20) et `maxDistance` (60) blocs,
sur `corridorWidth` (5) blocs de large, hauteur illimitée.

## Règles d'envoi
- Un bloc de la **blacklist** n'est jamais envoyé, SAUF s'il est dans la **whitelist** (nom, id comme `black_wool`, `$:500K` = revenu min /s,
  `price:1M` = prix min). Les **blocs support** (le bloc du monde sous le bloc détecté) font pinguer ; ils ne contournent la blacklist que
  si l'option est activée.
- Quand un message ping, le texte contient le ping, le **nom du bloc avec sa variante** (ex : « Golden Obsidian ») et la **raison**. Chaque embed a aussi son champ « Raison de l'envoi ». Le récap affiche "Sauvés de la blacklist par la whitelist" pour repérer une entrée trop large.
- **Pseudo à ping** : `@everyone`, `@here`, ou un identifiant Discord numérique (`&id` pour un rôle). Un simple pseudo ne peut pas être ping
  par un webhook : il faut son ID (Mode développeur > Copier l'identifiant).

## Objectif de joueurs
Le nombre de joueurs vient de la liste du tab (toi compris). L'hologramme "Playercount Goal" (1 à 5 blocs derrière toi) donne l'objectif :
**F9** le lit à la demande, **Objectif auto** le suit en continu et passe l'objectif à 0 quand il est atteint (REACHED ou plus de timer).

## Fichiers
`config/blockscan-client.toml` (réglages, garde ton webhook secret) · `config/blockscan-stats.json` (stats) ·
`config/blockscan-disabled.json` (lignes désactivées avec ON/OFF).
