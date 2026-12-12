package fr.blockscan;

import java.util.Set;

/** Quelles options apparaissent dans quel sous-menu (par nom de clé). */
public final class Groups {
    private Groups() {}

    public static final Set<String> BLOCKS = Set.of(
            "blacklist", "whitelist", "supportBlocks", "supportBlacklist", "blacklistOverridesWhitelist",
            "variants", "ignoreTexts", "minDistance", "maxDistance", "corridorWidth",
            "supportSearchUp", "supportSearchDown");

    public static final Set<String> DISCORD = Set.of(
            "discordWebhook", "pingTarget", "pingEveryoneOnBlocks", "pingEveryoneOnWhitelist", "pingEveryoneOnPlayers",
            "pingEveryoneOnRecaps", "lowMoneyMode", "moneyWhitelistMode", "imageUrlTemplate", "imageNameOverrides");

    public static final Set<String> NOTIFS = Set.of(
            "playerAlertThreshold", "playerThresholdAuto", "playerAlertMode", "playerHoloMinBehind", "playerHoloMaxBehind",
            "playerHoloWidth", "playerGoalPattern", "playerReachedPattern",
            "recapEveryMinutes", "recapOnClose", "recapOnOpen",
            "recapStats", "recapProbabilities", "recapLuck", "recapDiagnostics");
}
