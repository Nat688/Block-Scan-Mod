# Changelog

## 2.6.0
### Added
- **Fabric** and **Forge** support (Minecraft 26.3), with the same features as NeoForge. Each loader has its own small adapter around a shared core (`common/`).
- A shared in-game settings menu for Fabric and Forge (key B; quick access to Blocks with F8): main menu, Blocks / Discord / Notifs sub-menus, list editor with an ON/OFF button per line, stats reset, debug.
- Fabric and Forge store their settings in `config/blockscan.json`.
### Changed
- Internal restructuring: loader-independent core in `common/`, thin adapters per loader. Same settings file, same menu and same behavior on NeoForge.
- GitHub Actions builds the three loaders separately, so a failure on one does not block the others.

## 2.5.0
### Added
- **Money rule** for block messages, active when the whitelist has a `$:XXX` entry. Two three-state buttons in the Discord menu:
  *Blocks without money* (default: **No ping**, yellow embed) and *Money whitelist ($:XXX)* (default: **Basic**).
  Choices: Basic (normal message) / No ping / No message. The recap counts blocks sent without a message.
### Changed
- **Code clean-up**: the sending rules (blacklist / whitelist, support blocks, money rule) moved from `Scanner` into a new
  `Filters` class with no Minecraft dependency (and tested on its own); dead code and unused helpers removed;
  outdated comments and documentation updated.
- Mod version set to 2.5.0.
