package fr.blockscan;

import java.util.List;
import java.util.regex.Pattern;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Settings. Options are declared in the order they appear in the menu:
 * Blocks submenu, then Discord, then Notifs (see Groups). The file structure stays flat
 * so that already saved values are not lost.
 */
public class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    // =============================================================== BLOCS (filtres + supports)
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BLACKLIST = B
            .comment("Blocks to ignore (nothing is sent to Discord). Everything else is sent.",
                    "One entry per line, any of:",
                    "  \"Obsidian\"           -> every variant of Obsidian",
                    "  \"Base:Obsidian\"      -> only the Obsidian without a variant",
                    "  \"Golden:Obsidian\"    -> only the Golden Obsidian (same for Diamond, Rainbow)",
                    "  \"Golden:*\"           -> every Golden block",
                    "  \"rarity:Common\"      -> a whole rarity")
            .defineListAllowEmpty("blacklist", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> WHITELIST = B
            .comment("Exceptions to the blacklist: a block that matches here is sent even if it is blacklisted.",
                    "By default the whitelist beats the blacklist; blacklistOverridesWhitelist reverses that priority.",
                    "Same format as the blacklist. Example: blacklist \"Dirt Block\" + whitelist \"Rainbow:Dirt Block\"",
                    "ignores every Dirt Block except the Rainbow one. An empty whitelist changes nothing.",
                    "A block name or id works too: \"black_wool\" (or \"block:black_wool\" to accept the id only).",
                    "Money thresholds (K, M, B, T, Q): \"$:500K\" = income of at least 500K/s, \"price:1M\" = price of at least 1M.",
                    "Chat announcements (see chatBlocks) are only sent when an enabled whitelist entry matches them.")
            .defineListAllowEmpty("whitelist", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> SUPPORT_BLOCKS = B
            .comment("Support blocks: the world blocks the scanned blocks stand on (the first block under them).",
                    "Block ids, e.g. black_wool. If this list is NOT empty, a block is only notified when it stands on one",
                    "of them; otherwise nothing is sent. Empty list = no filter.")
            .defineListAllowEmpty("supportBlocks", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> SUPPORT_BLACKLIST = B
            .comment("Support blacklist: if the scanned block stands on one of these blocks, nothing is sent.",
                    "Block ids, e.g. stone. Can be used alone or together with the support block list.")
            .defineListAllowEmpty("supportBlacklist", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.BooleanValue BLACKLIST_WINS = B
            .comment("Priority between blacklist and whitelist for a block that is in both:",
                    "false (default) = the whitelist wins (the block is sent); true = the blacklist wins (the block is blocked).")
            .define("blacklistOverridesWhitelist", false);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> VARIANTS = B
            .comment("Variants recognised in front of the block name. No variant = \"Base\".")
            .defineListAllowEmpty("variants", List.of("Golden", "Diamond", "Rainbow"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORE_TEXTS = B
            .comment("Texts to ignore completely (leaderboards, signs...): any text group that contains",
                    "one of these words (whole word, case-insensitive) is never read as a block.")
            .defineListAllowEmpty("ignoreTexts", List.of("Top", "Leaderboard"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.EnumValue<MoneyMode> STORM_MODE = B
            .comment("Rainbow storm (\"Lightning Storm\" announced in the chat: every block is Rainbow for ~5 minutes).",
                    "BASIC = nothing changes (default), NO_PING = messages without ping (yellow embed), NO_MESSAGE = no message during the storm.")
            .defineEnum("rainbowStormMode", MoneyMode.BASIC);

    public static final ModConfigSpec.ConfigValue<String> STORM_START_PATTERN = B
            .comment("Chat text that announces the start of the storm (regular expression).")
            .define("stormStartPattern", "(?i)lightning\\s+storm\\s+event", o -> {
                if (!(o instanceof String str)) return false;
                try { Pattern.compile(str); return true; } catch (Exception e) { return false; }
            });

    public static final ModConfigSpec.ConfigValue<String> STORM_END_PATTERN = B
            .comment("Chat text that announces the end of the storm (regular expression).")
            .define("stormEndPattern", "(?i)lightning\\s+storm\\s+has\\s+ended", o -> {
                if (!(o instanceof String str)) return false;
                try { Pattern.compile(str); return true; } catch (Exception e) { return false; }
            });

    public static final ModConfigSpec.BooleanValue CHAT_BLOCKS = B
            .comment("Chat support: read block announcements in the chat (Godly and other rarities listed in chatRarities).",
                    "A chat announcement is only sent to Discord when an ENABLED whitelist entry matches it",
                    "(e.g. \"rarity:Godly\", a block name, \"Golden:*\"...). Default OFF.")
            .define("chatBlocks", false);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> CHAT_RARITIES = B
            .comment("Rarities announced in the chat that BlockScan listens to (whole word, case-insensitive).",
                    "Default: Godly and Secret (\"<Rarity> Block Spawned!\"). Add the other rarities your server announces.")
            .defineListAllowEmpty("chatRarities", List.of("Godly", "Secret"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<String> CHAT_PATTERN = B
            .comment("Optional: regular expression to read the block out of an announcement. Leave empty for automatic mode",
                    "(rarity + variant found in the message, block name matched against the whitelist inside the message).",
                    "Named groups (all optional): (?<name>...) block name, (?<variant>...), (?<rarity>...), (?<income>...), (?<price>...).",
                    "If the pattern is set and does not match, the message is ignored.")
            .define("chatPattern", "", o -> {
                if (!(o instanceof String str)) return false;
                if (str.isEmpty()) return true;
                try { Pattern.compile(str); return true; } catch (Exception e) { return false; }
            });

    public static final ModConfigSpec.BooleanValue CHAT_PLAYER_MESSAGES = B
            .comment("false (default) = only server messages are read (players cannot fake an announcement).",
                    "true = also read messages that arrive as player chat (needed only if the server announces blocks that way).")
            .define("chatIncludePlayerMessages", false);

    public static final ModConfigSpec.IntValue MIN_DISTANCE = B
            .comment("Blocks closer to you than this (horizontally) are ignored. Height does not matter.")
            .defineInRange("minDistance", 20, 0, 200);

    public static final ModConfigSpec.IntValue MAX_DISTANCE = B
            .comment("Blocks farther in front of you than this are ignored. Height does not matter.")
            .defineInRange("maxDistance", 60, 1, 200);

    public static final ModConfigSpec.IntValue CORRIDOR_WIDTH = B
            .comment("Width of the scanned corridor in front of you (5 = 5 blocks wide, never on the sides).")
            .defineInRange("corridorWidth", 5, 1, 64);

    public static final ModConfigSpec.IntValue SUPPORT_ABOVE = B
            .comment("Support: number of blocks checked ABOVE the detected block position (useful if the entity sits lower than the floor).")
            .defineInRange("supportSearchUp", 1, 0, 8);

    public static final ModConfigSpec.IntValue SUPPORT_BELOW = B
            .comment("Support: number of blocks checked BELOW the detected block position.")
            .defineInRange("supportSearchDown", 8, 1, 16);

    // =============================================================== DISCORD
    public static final ModConfigSpec.ConfigValue<String> WEBHOOK = B
            .comment("Discord webhook URL. Keep it secret.")
            .define("discordWebhook", "");

    public static final ModConfigSpec.ConfigValue<String> PING_TARGET = B
            .comment("Who to ping. Default: \"@everyone\" (also \"@here\"). For a person: <@PERSON_ID>; for a role:",
                    "<@&ROLE_ID>. You can put several, separated by spaces.",
                    "To find an ID: Discord > Settings > Advanced > enable Developer Mode, then right-click the person",
                    "(or the role in Server Settings > Roles) > Copy ID. A plain username cannot be pinged.")
            .define("pingTarget", "@everyone");

    public static final ModConfigSpec.BooleanValue PING_BLOCKS = B
            .comment("Ping the target (pingTarget) on new-block messages.")
            .define("pingEveryoneOnBlocks", true);

    public static final ModConfigSpec.BooleanValue PING_WHITELIST = B
            .comment("Ping the target on blocks that match the whitelist, even if ping on blocks is off.")
            .define("pingEveryoneOnWhitelist", true);

    public static final ModConfigSpec.BooleanValue PING_PLAYERS = B
            .comment("Ping the target on player-goal messages.")
            .define("pingEveryoneOnPlayers", true);

    public static final ModConfigSpec.BooleanValue PING_RECAPS = B
            .comment("Ping the target on recaps (one ping per series of recaps, e.g. when the game closes). Off by default.")
            .define("pingEveryoneOnRecaps", false);

    public static final ModConfigSpec.EnumValue<MoneyMode> LOW_MONEY_MODE = B
            .comment("Money rule (only active if the whitelist has an enabled \"$:XXX\" entry).",
                    "Blocks that do NOT reach the requested income (and are not whitelisted otherwise):",
                    "BASIC = normal message, NO_PING = message without ping (yellow embed, default), NO_MESSAGE = nothing is sent.")
            .defineEnum("lowMoneyMode", MoneyMode.NO_PING);

    public static final ModConfigSpec.EnumValue<MoneyMode> MONEY_WHITELIST_MODE = B
            .comment("Money rule: what to do with blocks that reach a \"$:XXX\" threshold of the whitelist.",
                    "BASIC (default), NO_PING or NO_MESSAGE.")
            .defineEnum("moneyWhitelistMode", MoneyMode.BASIC);

    public static final ModConfigSpec.ConfigValue<String> IMAGE_TEMPLATE = B
            .comment("URL of the block image in the Discord message.",
                    "{name_title} = name with capitals and underscores (Crying_Obsidian), {id} = lowercase (crying_obsidian).",
                    "Leave empty for no image.")
            .define("imageUrlTemplate", "https://minecraft.wiki/w/Special:FilePath/Invicon_{name_title}.png");

    public static final ModConfigSpec.ConfigValue<List<? extends String>> IMAGE_OVERRIDES = B
            .comment("Fixes the name used for the image when the wiki calls the block something else.",
                    "Format \"Block name=Wiki name\", e.g. \"Diamond Block=Block of Diamond\".",
                    "Ore blocks (Diamond/Gold/Emerald/Iron/Netherite/Amethyst... Block) and the Spawner are already fixed automatically.")
            .defineListAllowEmpty("imageNameOverrides", List.of(), () -> "", o -> o instanceof String);

    // =============================================================== NOTIFS (players + recaps)
    public static final ModConfigSpec.IntValue PLAYER_THRESHOLD = B
            .comment("Online player goal (tab list, you included) that triggers a Discord message. 0 = off.")
            .defineInRange("playerAlertThreshold", 0, 0, 1000);

    public static final ModConfigSpec.BooleanValue PLAYER_AUTO = B
            .comment("ON = the goal automatically follows the \"Playercount Goal\" hologram behind you (Goal: 11 Players),",
                    "and goes to 0 once the goal is reached (REACHED, no more timer). OFF = you set it yourself (or with F9).")
            .define("playerThresholdAuto", false);

    public static final ModConfigSpec.ConfigValue<String> PLAYER_MODE = B
            .comment("up = alert when the goal is reached, down = when the count falls back below it, both = either.")
            .define("playerAlertMode", "up", o -> o instanceof String v && (v.equals("up") || v.equals("down") || v.equals("both")));

    public static final ModConfigSpec.IntValue PLAYER_HOLO_MIN = B
            .comment("Player hologram: minimum distance BEHIND you, in blocks.")
            .defineInRange("playerHoloMinBehind", 1, 0, 50);

    public static final ModConfigSpec.IntValue PLAYER_HOLO_MAX = B
            .comment("Player hologram: maximum distance BEHIND you, in blocks.")
            .defineInRange("playerHoloMaxBehind", 5, 1, 50);

    public static final ModConfigSpec.IntValue PLAYER_HOLO_WIDTH = B
            .comment("Player hologram: width of the zone behind you (left to right), in blocks.")
            .defineInRange("playerHoloWidth", 9, 1, 64);

    public static final ModConfigSpec.ConfigValue<String> PLAYER_GOAL_PATTERN = B
            .comment("How to read the requested player count in the hologram: the 1st group () is the number.",
                    "Default: reads 11 in \"Goal: 11 Players\".")
            .define("playerGoalPattern", "(?i)goal:?\\s*(\\d+)", o -> {
                if (!(o instanceof String str)) return false;
                try { Pattern.compile(str); return true; } catch (Exception e) { return false; }
            });

    public static final ModConfigSpec.ConfigValue<String> PLAYER_REACHED_PATTERN = B
            .comment("Words that mean the goal is reached (the goal then goes to 0).",
                    "A \"Time Remaining:\" without digits also counts as reached.")
            .define("playerReachedPattern", "(?i)\\b(?:reached|completed?|achieved|done|atteint)\\b", o -> {
                if (!(o instanceof String str)) return false;
                try { Pattern.compile(str); return true; } catch (Exception e) { return false; }
            });

    public static final ModConfigSpec.BooleanValue PLATE_ALERT = B
            .comment("Gold pressure plate alert: sends a message when you are no longer standing on the plate",
                    "(only after you have stood on it once, and after ~2 seconds away from it). Default OFF.")
            .define("plateAlert", false);

    public static final ModConfigSpec.BooleanValue PLATE_PING = B
            .comment("Ping the target (pingTarget) on the plate alert.")
            .define("plateAlertPing", true);

    public static final ModConfigSpec.ConfigValue<String> PLATE_BLOCK = B
            .comment("Block id of the plate to stand on. The gold pressure plate is \"light_weighted_pressure_plate\".")
            .define("plateBlock", "light_weighted_pressure_plate", o -> o instanceof String s && !s.isBlank());

    public static final ModConfigSpec.IntValue RECAP_MINUTES = B
            .comment("Discord recap interval, in minutes (60 = one per hour, 1 = one per minute to test).",
                    "0 = off (no periodic recap).")
            .defineInRange("recapEveryMinutes", 60, 0, 1440);

    public static final ModConfigSpec.BooleanValue RECAP_ON_CLOSE = B
            .comment("ON = when the game closes, sends the big recaps (end of session, luck, probabilities, depending on the settings below).")
            .define("recapOnClose", true);

    public static final ModConfigSpec.BooleanValue RECAP_ON_OPEN = B
            .comment("ON = when the game starts, sends rarity probabilities and yesterday's luck if it was not sent.")
            .define("recapOnOpen", true);

    public static final ModConfigSpec.BooleanValue RECAP_STATS = B
            .comment("ON = recaps contain the stats: blocks seen by rarity and by variant.")
            .define("recapStats", true);

    public static final ModConfigSpec.BooleanValue RECAP_PROBS = B
            .comment("ON = sends the rarity probabilities (total) when the game starts and closes.")
            .define("recapProbabilities", true);

    public static final ModConfigSpec.BooleanValue RECAP_LUCK = B
            .comment("ON = sends today's luck (share of blocks with a variant, compared to the average of previous days).")
            .define("recapLuck", true);

    public static final ModConfigSpec.BooleanValue RECAP_DIAG = B
            .comment("Adds diagnostic info to the recap: texts read, blocks out of the corridor, blacklisted blocks (not sent)...")
            .define("recapDiagnostics", true);

    // =============================================================== DEBUG (bouton du menu principal)
    public static final ModConfigSpec.BooleanValue DEBUG_DUMP = B
            .comment("Writes the texts read and the block positions relative to you to the logs (every 5 s).",
                    "Useful to check the reading and the corridor.")
            .define("debugDump", true);

    public static final ModConfigSpec SPEC = B.build();
}
