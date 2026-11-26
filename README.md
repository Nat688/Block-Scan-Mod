# BlockScan (NeoForge 26.3, client)

Lit les hologrammes de blocs de Steal A Block (nom / rareté / revenu), alerte en jeu
et envoie des récaps Discord (heure, jour avec "luck", fermeture du jeu). Tout tourne sur ton PC.

## Compiler
Prérequis : JDK 25. Dans ce dossier :

    gradlew build

Le jar est dans `build/libs/blockscan-1.0.0.jar` -> à mettre dans le dossier `mods` de ton instance NeoForge 26.3.
(Pour tester sans installer : `gradlew runClient`.)

## Réglages
Au premier lancement, le fichier `config/blockscan-client.toml` est créé :
- `discordWebhook` : ton URL de webhook Discord (à garder secrète).
- `variants` : variantes reconnues (Golden, Diamond, Rainbow). Un bloc sans variante est "Base".
- `blacklist` : blocs à ignorer, à modifier à la main : `"Obsidian"` (toutes variantes), `"Base:Obsidian"`,
  `"Golden:Obsidian"`, `"Golden:*"` (toute une variante), `"rarity:Common"` (toute une rareté).
- `alertRarities` / `alertVariants` / `alertNameContains` : ce qui envoie un message Discord (et compte comme "rare" pour la luck, pour les raretés).
- `discordEveryBlock` : true = un message pour chaque bloc vu (attention au spam).
- `imageUrlTemplate` : source de l'image du bloc dans le message Discord (vide = pas d'image).
- `includeBoxes` : zone à scanner (le couloir du tapis), format "x1,y1,z1,x2,y2,z2".
- `excludeBoxes` : zones à ignorer (tes blocs sur les côtés).
- `debugDump` : écrit dans `logs/latest.log` les textes lus avec leurs coordonnées (toutes les 5 s).

## Premier réglage (important)
1. Lance le jeu avec `debugDump = true`, place-toi près du tapis.
2. Ouvre `logs/latest.log`, cherche `[BlockScan]` : tu y vois chaque ligne de texte avec ses coordonnées.
3. Si les noms/raretés/revenus apparaissent, la lecture marche. Choisis ensuite les coordonnées du couloir
   pour `includeBoxes`, ou celles de tes socles pour `excludeBoxes`.
4. Mets `debugDump = false` quand c'est réglé.

Les stats sont dans `config/blockscan-stats.json`.
