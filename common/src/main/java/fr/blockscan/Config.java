package fr.blockscan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Tous les réglages du mod, dans l'ordre où ils apparaissent dans le menu : sous-menu Blocs, puis Discord, puis Notifs.
 * Les clés (premier argument) sont celles du fichier de config : ne pas les renommer sans migration.
 * La description de chaque réglage est dans les fichiers de langue : "blockscan.configuration.<clé>" (+ ".tooltip").
 */
public final class Config {
    private Config() {}

    private static final List<Opt<?>> ALL = new ArrayList<>();

    private static <O extends Opt<?>> O reg(O option) {
        ALL.add(option);
        return option;
    }

    /** Tous les réglages, dans l'ordre. */
    public static List<Opt<?>> all() { return Collections.unmodifiableList(ALL); }

    private static boolean isRegex(String s) {
        try { Pattern.compile(s); return true; } catch (Exception e) { return false; }
    }

    // =============================================================== BLOCS (filtres + supports)
    /** Blocs à ignorer. Formats : Obsidian, Base:Obsidian, Golden:Obsidian, Golden:*, rarity:Common. */
    public static final ListOpt BLACKLIST = reg(new ListOpt("blacklist", List.of()));
    /** Exceptions à la blacklist (nom, id, $:500K, price:1M...). */
    public static final ListOpt WHITELIST = reg(new ListOpt("whitelist", List.of()));
    /** Blocs sur lesquels doivent être posés les blocs scannés (liste vide = pas de filtre). */
    public static final ListOpt SUPPORT_BLOCKS = reg(new ListOpt("supportBlocks", List.of()));
    /** Aucune notification si le bloc scanné est posé sur l'un de ces blocs. */
    public static final ListOpt SUPPORT_BLACKLIST = reg(new ListOpt("supportBlacklist", List.of()));
    /** false = la whitelist l'emporte sur la blacklist ; true = la blacklist l'emporte. */
    public static final BoolOpt BLACKLIST_WINS = reg(new BoolOpt("blacklistOverridesWhitelist", false));
    public static final ListOpt VARIANTS = reg(new ListOpt("variants", List.of("Golden", "Diamond", "Rainbow")));
    public static final ListOpt IGNORE_TEXTS = reg(new ListOpt("ignoreTexts", List.of("Top", "Leaderboard")));
    public static final IntOpt MIN_DISTANCE = reg(new IntOpt("minDistance", 20, 0, 200));
    public static final IntOpt MAX_DISTANCE = reg(new IntOpt("maxDistance", 60, 1, 200));
    public static final IntOpt CORRIDOR_WIDTH = reg(new IntOpt("corridorWidth", 5, 1, 64));
    public static final IntOpt SUPPORT_ABOVE = reg(new IntOpt("supportSearchUp", 1, 0, 8));
    public static final IntOpt SUPPORT_BELOW = reg(new IntOpt("supportSearchDown", 8, 1, 16));

    // =============================================================== DISCORD
    public static final StrOpt WEBHOOK = reg(new StrOpt("discordWebhook", "", List.of(), null));
    /** "@everyone" (défaut), "@here", <@ID> (personne), <@&ID> (rôle), plusieurs possibles séparés par un espace. */
    public static final StrOpt PING_TARGET = reg(new StrOpt("pingTarget", "@everyone", List.of(), null));
    public static final BoolOpt PING_BLOCKS = reg(new BoolOpt("pingEveryoneOnBlocks", true));
    public static final BoolOpt PING_WHITELIST = reg(new BoolOpt("pingEveryoneOnWhitelist", true));
    public static final BoolOpt PING_PLAYERS = reg(new BoolOpt("pingEveryoneOnPlayers", true));
    public static final BoolOpt PING_RECAPS = reg(new BoolOpt("pingEveryoneOnRecaps", false));
    /** Règle d'argent : blocs qui n'atteignent pas le revenu "$:XXX" de la whitelist. */
    public static final EnumOpt<MoneyMode> LOW_MONEY_MODE = reg(new EnumOpt<>("lowMoneyMode", MoneyMode.NO_PING, MoneyMode.class));
    /** Règle d'argent : blocs qui atteignent un "$:XXX" de la whitelist. */
    public static final EnumOpt<MoneyMode> MONEY_WHITELIST_MODE = reg(new EnumOpt<>("moneyWhitelistMode", MoneyMode.BASIC, MoneyMode.class));
    public static final StrOpt IMAGE_TEMPLATE = reg(new StrOpt("imageUrlTemplate",
            "https://minecraft.wiki/w/Special:FilePath/Invicon_{name_title}.png", List.of(), null));
    public static final ListOpt IMAGE_OVERRIDES = reg(new ListOpt("imageNameOverrides", List.of()));

    // =============================================================== NOTIFS (joueurs + récaps)
    public static final IntOpt PLAYER_THRESHOLD = reg(new IntOpt("playerAlertThreshold", 0, 0, 1000));
    public static final BoolOpt PLAYER_AUTO = reg(new BoolOpt("playerThresholdAuto", false));
    public static final StrOpt PLAYER_MODE = reg(new StrOpt("playerAlertMode", "up", List.of("up", "down", "both"), null));
    public static final IntOpt PLAYER_HOLO_MIN = reg(new IntOpt("playerHoloMinBehind", 1, 0, 50));
    public static final IntOpt PLAYER_HOLO_MAX = reg(new IntOpt("playerHoloMaxBehind", 5, 1, 50));
    public static final IntOpt PLAYER_HOLO_WIDTH = reg(new IntOpt("playerHoloWidth", 9, 1, 64));
    public static final StrOpt PLAYER_GOAL_PATTERN = reg(new StrOpt("playerGoalPattern",
            "(?i)goal:?\\s*(\\d+)", List.of(), Config::isRegex));
    public static final StrOpt PLAYER_REACHED_PATTERN = reg(new StrOpt("playerReachedPattern",
            "(?i)\\b(?:reached|completed?|achieved|done|atteint)\\b", List.of(), Config::isRegex));
    /** 0 = pas de récap périodique. */
    public static final IntOpt RECAP_MINUTES = reg(new IntOpt("recapEveryMinutes", 60, 0, 1440));
    public static final BoolOpt RECAP_ON_CLOSE = reg(new BoolOpt("recapOnClose", true));
    public static final BoolOpt RECAP_ON_OPEN = reg(new BoolOpt("recapOnOpen", true));
    public static final BoolOpt RECAP_STATS = reg(new BoolOpt("recapStats", true));
    public static final BoolOpt RECAP_PROBS = reg(new BoolOpt("recapProbabilities", true));
    public static final BoolOpt RECAP_LUCK = reg(new BoolOpt("recapLuck", true));
    public static final BoolOpt RECAP_DIAG = reg(new BoolOpt("recapDiagnostics", true));

    // =============================================================== DEBUG (bouton du menu principal)
    public static final BoolOpt DEBUG_DUMP = reg(new BoolOpt("debugDump", true));
}
