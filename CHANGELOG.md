# Changelog

## 2.5.1
### Added
- Rainbow storm support: the "Lightning Storm" event is detected from the chat (start and end messages). New option in the Blocks menu, "Rainbow storm" (Basic / No ping / No message, default Basic), to quiet or silence block messages while the storm lasts. Block embeds show a storm mark, and the recap shows when a storm is active.

## 2.5.0
### Added
- **Money rule** for block messages, active when the whitelist has a `$:XXX` entry. Two three-state buttons in the Discord menu:
  *Blocks without money* (default: **No ping**, yellow embed) and *Money whitelist ($:XXX)* (default: **Basic**).
  Choices: Basic (normal message) / No ping / No message. The recap counts blocks sent without a message.
### Changed
- **Code clean-up**: the sending rules (blacklist / whitelist, support blocks, money rule) moved from `Scanner` into a new
  `Filters` class with no Minecraft dependency (and tested on its own); dead code and unused helpers removed;
  outdated comments and documentation updated.
