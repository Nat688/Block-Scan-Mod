# BlockScan 2.6.5 (NeoForge 26.3, client side)

**BlockScan** is a client-side tool for the Steal A Block server. It reads the holograms floating above the moving blocks in a
corridor in front of you (name, variant, rarity, income, price), finds the block entity and the block it stands on, filters everything
with blacklist / whitelist / support-block rules, and posts each new block to a Discord webhook as an embed with an icon and the reason
it was sent. It also follows the player-count goal, sends recaps (periodic, on start, on close), tracks rarity probabilities and luck,
and has an in-game settings menu with configurable keys.

---

## Compiler avec GitHub (sans rien installer)
1. Crée un dépôt GitHub **privé** et envoie-y tout le contenu de ce dossier.
2. Onglet **Actions** -> workflow **Build** (il se lance à chaque push, ou bouton "Run workflow").
3. Quand il est vert : exécution -> **Artifacts** -> télécharge `blockscan-jar`, dézippe, mets le `.jar` dans `mods`.
4. S'il est rouge : ouvre l'étape "Build with Gradle", l'erreur indique la ligne à corriger.

## Touches (Options > Contrôles > BlockScan, toutes modifiables, ne les laisse jamais non assignées)
| Touche | Action |
|---|---|
| **B** | Menu principal |
| **F8** | Accès rapide au sous-menu **Blocs** |
| **F9** | Lire l'objectif de joueurs sur l'hologramme derrière toi (une fois) |
| **F7** | Objectif de joueurs automatique ON/OFF |
| **F6** | Alerte joueurs ON/OFF |

## Langue
Le mod est **entièrement en anglais** (menus, messages du chat, Discord, commentaires du fichier de config, logs). Il n'y a plus de traduction française.

## Le menu
**Menu principal** : trois sous-menus, **Stats: edit numbers** (corriger les nombres à la main), un bouton **RESET** (stats, avec confirmation) et un bouton **Debug** (ON/OFF).

**Blocs (filtres + supports)** : Blacklist · Whitelist · Blocs support · Blacklist support · La blacklist l'emporte sur la whitelist ·
Variantes connues · Textes à ignorer · **Notifs Rainbow Storm / Godly / Secret** · Distance min / max · Largeur du couloir · Recherche du support (au-dessus / en dessous).
Dans l'éditeur de la blacklist, de la whitelist, des blocs support et de la blacklist support, chaque ligne a un bouton **ON/OFF**.

**Discord** : URL du webhook · Pseudo à ping · Ping sur les blocs / la whitelist / l'objectif joueurs / les récaps · Source de l'image · Corrections du nom d'image.

**Notifs** : Objectif de joueurs · Objectif auto · Mode · Hologramme (distance min / max / largeur / motifs) · **Gate notification** · **Alerte plaque en or** (On / No ping / Off) + id du bloc · Récap toutes les X minutes (0 = off) ·
Récap à la fermeture · Récap au lancement · Récap : stats · probabilités · luck · diagnostic.

## Où le mod regarde
Devant toi (la direction où tu regardes) : entre `minDistance` (20) et `maxDistance` (60) blocs, sur `corridorWidth` (5) blocs de large,
hauteur illimitée. **Derrière toi**, seul l'hologramme « Playercount Goal » est lu (1 à 5 blocs, réglable).

## Tempête arc-en-ciel
Le mod repère dans le chat les messages « Lightning Storm » (début et fin). L'option **Tempête arc-en-ciel** du menu Blocs choisit quoi faire pendant ce temps (tous les blocs sont Rainbow) :
**Basique** (rien ne change, défaut), **Sans ping** ou **Aucun message**. Si le serveur change ses textes, les motifs `stormStartPattern` et `stormEndPattern` sont dans le fichier de config.

## Notifications Rainbow Storm / Godly / Secret / Gate
Trois options du menu Blocs (Rainbow Storm, Godly, Secret) et une du menu Notifs (Gate), chacune **On / No ping / Off** (Off par défaut) : **Rainbow Storm notification** (début d'une tempête), **Godly notification** (« Godly Block Spawned! »),
**Secret notification** (« Secret Block Spawned! ») et **Gate notification** (« Your gate has opened »). On = message Discord avec ping, No ping = sans ping, Off = rien.
**Aucun rapport avec la whitelist.** Sur le serveur, le chat des joueurs arrive aussi comme un message du serveur (`VIP NOM | texte`) : une annonce n'est donc acceptée que si
**rien ne la précède** (ni nom, ni rang, ni séparateur `|` `:` `>` `»`), ce qui empêche un joueur de la fabriquer en la tapant. Un même message reçu deux fois en 3 s n'est envoyé qu'une fois.
Ces annonces ne sont pas comptées dans les stats.

## Alerte plaque de pression en or
Option **Gold plate alert** du menu Notifs, juste sous **Gate notification**, en **On / No ping / Off** (Off par défaut ; il n'y a plus d'option de ping à part). Quand tu as été sur la plaque puis que tu la quittes plus de ~2 secondes : message Discord (avec ping si On, sans ping si No ping). Le mod n'écrit plus aucun message dans le chat de Minecraft. Une seule alerte par départ, elle se réarme quand tu reviens sur la plaque. L'id du bloc est réglable
(`light_weighted_pressure_plate` par défaut).

## Stats : corriger les nombres à la main
Menu principal > **Stats: edit numbers** : les **totaux** de toutes les stats, un champ par nombre (blocs par rareté, par variante, probabilités). Un nombre saisi est appliqué tout de suite
(0 ou champ vide = on le retire) et sauvegardé dans `config/blockscan-stats.json` dans les 10 secondes. Si tu augmentes un total, la différence est ajoutée à aujourd'hui ; si tu le baisses,
elle est retirée en commençant par le jour le plus récent. Les stats ne contiennent que les blocs voulus : un bloc refusé à cause de son bloc support n'est plus compté
(les blocs de la blacklist, eux, comptent toujours dans les probabilités).

## Règles d'envoi
1. **Blacklist / whitelist.** Un bloc blacklisté est bloqué, sauf s'il est aussi dans la whitelist. Par défaut **la whitelist l'emporte**
   (OFF) ; avec « La blacklist l'emporte sur la whitelist » (ON), c'est la blacklist. La whitelist accepte un nom, un id (`black_wool`),
   `$:500K` (revenu min /s) et `price:1M` (prix min).
2. **Blocs support** = les blocs du monde sur lesquels sont posés les blocs scannés (le premier bloc non vide sous le bloc).
   - **Liste des blocs support** (si elle n'est pas vide) : un bloc n'est notifié que s'il est posé sur l'un d'eux, sinon rien.
   - **Blacklist support** : aucune notification si le bloc est posé sur l'un de ces blocs (souvent le plus pratique).
   - Le champ « Posé sur » de chaque message montre ce que le mod a trouvé ; le récap liste les blocs support vus.
3. Les filtres de support s'appliquent en plus de la blacklist / whitelist.

## Règle d'argent (Discord)
Active seulement si la **whitelist contient une entrée `$:XXX`** (ex. `$:500K` = revenu d'au moins 500K/s). Sans entrée `$:`, rien ne change.
Deux boutons à trois états, dans le sous-menu Discord :
- **Blocs sans argent** (revenu sous le seuil, et pas whitelistés autrement) : **Basique** (message normal) · **Sans ping** (message sans ping,
  embed **jaune**, **par défaut**) · **Aucun message** (compté dans les stats mais rien n'est envoyé).
- **Whitelist argent ($:XXX)** (blocs qui atteignent le seuil) : mêmes trois choix, **Basique** par défaut.

Un bloc whitelisté par une entrée **autre que l'argent** (rareté, nom, id, variante...) reste toujours en message normal **avec ping**, même s'il atteint aussi un `$:XXX` : cette entrée prime sur la règle d'argent. Les récaps indiquent le nombre de blocs « Sans message ».

## Messages Discord
- **Bloc** : `<ping> <nom du bloc avec sa variante>` + un embed (image, Rarity, Variant, Income, Price, « Stands on », « Reason »).
- **Objectif de joueurs** : `<ping> Playercount GOAL has been reached!`
- **Récap** : `<ping> Recap STATS` + un embed avec les stats (ping seulement si « Ping sur les récaps » est activé, une fois par série).

## Tuto : pinguer une personne ou un rôle
Par défaut le ping est `@everyone`. Pour pinguer quelqu'un de précis, mets dans « Pseudo à ping » :
- une **personne** : `<@ID_DE_LA_PERSONNE>`
- un **rôle** : `<@&ID_DU_ROLE>`
- tu peux en mettre plusieurs séparés par un espace : `<@123456789012345678> <@&987654321098765432>`

Trouver un ID : Discord > Paramètres > Avancés > active le **Mode développeur**. Puis clic droit sur la personne (ou, pour un rôle,
Paramètres du serveur > Rôles > clic droit sur le rôle) > **Copier l'identifiant**. Un simple pseudo ne peut pas être ping par un webhook.

## Objectif de joueurs
Le nombre de joueurs vient de la liste du tab (toi compris). L'hologramme « Playercount Goal » donne l'objectif : **F9** le lit à la
demande, **Objectif auto** le suit en continu et passe l'objectif à 0 quand il est atteint (REACHED ou plus de timer).

## Fichiers
`config/blockscan-client.toml` (réglages, garde ton webhook secret) · `config/blockscan-stats.json` (stats) ·
`config/blockscan-disabled.json` (lignes désactivées avec ON/OFF).
