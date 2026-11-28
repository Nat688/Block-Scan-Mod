# BlockScan (NeoForge 26.3, client)

Lit les hologrammes de blocs de Steal A Block (nom / variante / rareté / revenu / prix) et envoie sur Discord
un message (embed avec image) pour chaque bloc vu, sauf ceux de ta blacklist. Récaps toutes les heures,
chaque jour (avec "luck") et à la fermeture du jeu. Tout tourne sur ton PC.

## Où il regarde
Uniquement dans un couloir DEVANT toi (la direction où tu regardes, à plat) :
- à plus de `minDistance` (20) blocs de toi et à moins de `maxDistance` (60) ;
- sur `corridorWidth` (5) blocs de large, jamais sur les côtés ;
- hauteur illimitée (en haut comme en bas).

## Compiler avec GitHub (sans rien installer)
1. Crée un dépôt GitHub **privé** et envoie-y tout le contenu de ce dossier.
2. Onglet **Actions** -> workflow **Build** (il se lance tout seul à chaque push, ou bouton "Run workflow").
3. Quand il est vert, ouvre l'exécution -> section **Artifacts** -> télécharge `blockscan-jar` (zip).
4. Dézippe et mets le `.jar` dans le dossier `mods` de ton instance NeoForge 26.3.

Si le build échoue (rouge), ouvre le détail de l'étape "Build with Gradle" : l'erreur indique la ligne à corriger.

## Menu en jeu
Appuie sur **B** (touche modifiable dans Options > Contrôles > BlockScan) pour ouvrir le menu de réglages.
Il est aussi accessible via Mods > BlockScan > Config.
En bas de la liste, le bouton **Réinitialiser** (avec confirmation) remet à zéro les stats de blocs
(luck, probabilités par rareté, compteurs) sans toucher à tes réglages. Les changements sont enregistrés et appliqués tout de suite.

## Réglages
Au premier lancement, `config/blockscan-client.toml` est créé :
- `discordWebhook` : ton URL de webhook Discord (à garder secrète, ne la mets jamais dans le dépôt).
- `minDistance`, `maxDistance`, `corridorWidth` : le couloir de scan.
- `whitelist` : exceptions à la blacklist (même format) : ces blocs sont envoyés même s'ils sont blacklistés.
  Seuils d'argent (K, M, B, T, Q) : `"$:500K"` = revenu d'au moins 500K/s, `"price:1M"` = prix d'au moins 1M.
- Le mod lit aussi le bloc (entité) sous chaque hologramme : la whitelist/blacklist accepte donc un id comme
  `black_wool` ou `block:black_wool`. Si "ID du bloc détecté" reste à 0 dans le récap, regarde `logs/latest.log`
  (lignes "sous ... : entite ...") pour voir ce que le serveur utilise.
- `supportWhitelist` : whitelist des blocs SUPPORT, c'est-à-dire les blocs du monde sous le bloc détecté (ex : `black_wool`). Un bloc posé sur un support ping, mais ne contourne la blacklist que si `supportOverridesBlacklist` est activé.
  Chaque message Discord indique sa "Raison de l'envoi", et le récap affiche "Sauvés de la blacklist par la whitelist".. Le diagnostic du récap liste les "Blocs support vus" pour trouver les bons ids.
- Dans l'éditeur de chaque liste (whitelist, supportWhitelist, blacklist), un petit bouton **ON / OFF** sur chaque ligne
  désactive l'entrée sans la supprimer (état gardé dans `config/blockscan-disabled.json`).
- `imageNameOverrides` : corrige le nom d'image du wiki (`Diamond Block=Block of Diamond`) ; les blocs de minerai sont déjà corrigés.
- `ignoreTexts` : mots qui font ignorer tout un texte (leaderboard : "Top", "Leaderboard"...).
- `variants` : variantes reconnues (Golden, Diamond, Rainbow). Un bloc sans variante est "Base".
- `blacklist` : blocs à ignorer, à modifier à la main. Tout le reste est envoyé.
  `"Obsidian"` (toutes variantes), `"Base:Obsidian"`, `"Golden:Obsidian"`, `"Golden:*"` (toute une variante),
  `"rarity:Common"` (toute une rareté).
- `imageUrlTemplate` : source de l'image du bloc dans le message Discord (vide = pas d'image).
- `recapEveryMinutes` : intervalle du récap Discord (60 par défaut, 1 pour tester, **0 = désactivé**).
- `recapOnClose` (ON/OFF) : gros récaps à la fermeture du jeu (fin de session, luck du jour, probabilités par rareté).
- `recapOnOpen` (ON/OFF) : au lancement, probabilités par rareté et luck de la veille.
- `recapDiagnostics` : ajoute au récap ce que le mod voit (textes lus, blocs reconnus, blocs hors couloir, blocs de la
  blacklist vus mais non envoyés) et une piste quand 0 bloc est compté.
- `playerSource` : `hologram` (par défaut) lit le nombre sur un hologramme situé 1 à 5 blocs DERRIÈRE toi
  (`playerHoloMinBehind`, `playerHoloMaxBehind`, `playerHoloWidth`), `tab` lit la liste du tab.
  `playerHoloPattern` indique comment lire le nombre dans le texte (défaut : `11` dans `11/100`).
  La touche **F9** (modifiable dans Contrôles) active / désactive l'alerte joueurs.
- `playerAlertThreshold` / `playerAlertMode` : message Discord quand le nombre de joueurs (liste du tab) atteint
  (`up`), repasse sous (`down`) ou les deux (`both`) ce nombre. 0 = désactivé.
- `pingEveryoneOnWhitelist` : les blocs de la whitelist pinguent @everyone même si `pingEveryoneOnBlocks` est coupé
  (pour ne pinguer que la whitelist : `pingEveryoneOnBlocks = false`).
- `pingEveryoneOnBlocks` / `pingEveryoneOnPlayers` : ajoute @everyone aux messages de blocs / de joueurs.
  (Le webhook ne peut pinguer @everyone que si le rôle @everyone a la permission "Mentionner @everyone" dans le salon.)
- `debugDump` : écrit dans `logs/latest.log` les textes lus et, pour chaque bloc, sa distance devant toi / sur le côté
  et s'il est dans le couloir.

## Probabilités par rareté
À l'ouverture et à la fermeture du jeu, un message Discord donne, pour chaque rareté, le nombre de blocs vus et le
pourcentage sur tout l'historique. Tous les blocs qui passent dans le couloir comptent, blacklist comprise.
Ces comptes démarrent avec cette version (ils sont dans `config/blockscan-stats.json`).

## Premier test
1. Mets ton webhook dans la config, lance le jeu avec `debugDump = true`.
2. Place-toi face au tapis, à plus de 20 blocs, et regarde `logs/latest.log` (cherche `[BlockScan]`).
3. Tu dois voir tes blocs reconnus avec "DANS le couloir". Les messages Discord arrivent par paquets toutes les 3 s.

Les stats sont dans `config/blockscan-stats.json`.
