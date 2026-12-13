package fr.blockscan;

import java.util.List;
import java.util.regex.Pattern;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Réglages. Les options sont définies dans l'ordre où elles apparaissent dans le menu :
 * sous-menu Blocs, puis Discord, puis Notifs (voir Groups). La structure du fichier reste "à plat"
 * pour ne pas perdre les valeurs déjà enregistrées.
 */
public class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    // =============================================================== BLOCS (filtres + supports)
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BLACKLIST = B
            .comment("Blocs à ignorer (rien n'est compté ni envoyé). Tout le reste est envoyé sur Discord.",
                    "Une entrée par ligne, au choix :",
                    "  \"Obsidian\"           -> toutes les variantes d'Obsidian",
                    "  \"Base:Obsidian\"      -> seulement l'Obsidian sans variante",
                    "  \"Golden:Obsidian\"    -> seulement le Golden Obsidian (idem Diamond, Rainbow)",
                    "  \"Golden:*\"           -> tous les blocs Golden",
                    "  \"rarity:Common\"      -> toute une rareté")
            .defineListAllowEmpty("blacklist", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> WHITELIST = B
            .comment("Exceptions à la blacklist : un bloc qui correspond ici est envoyé même s'il est dans la blacklist.",
                    "Par défaut la whitelist l'emporte sur la blacklist ; blacklistOverridesWhitelist inverse cette priorité.",
                    "Même format que la blacklist. Exemple : blacklist \"Dirt Block\" + whitelist \"Rainbow:Dirt Block\"",
                    "ignore tous les Dirt Block sauf le Rainbow. Une whitelist vide ne change rien.",
                    "Un nom ou un id de bloc marche aussi : \"black_wool\" (ou \"block:black_wool\" pour n'accepter que l'id).",
                    "Seuils d'argent (K, M, B, T, Q) : \"$:500K\" = revenu d'au moins 500K/s, \"price:1M\" = prix d'au moins 1M.")
            .defineListAllowEmpty("whitelist", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> SUPPORT_BLOCKS = B
            .comment("Blocs support : les blocs du monde sur lesquels sont posés les blocs scannés (le premier bloc sous eux).",
                    "Ids de blocs, ex : black_wool. Si cette liste N'EST PAS vide, un bloc n'est notifié que s'il est posé sur l'un",
                    "d'eux ; sinon rien n'est envoyé. Liste vide = pas de filtre.")
            .defineListAllowEmpty("supportBlocks", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> SUPPORT_BLACKLIST = B
            .comment("Blacklist des blocs support : si le bloc scanné est posé sur l'un de ces blocs, aucune notification.",
                    "Ids de blocs, ex : stone. Utilisable seule ou avec la liste des blocs support.")
            .defineListAllowEmpty("supportBlacklist", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.BooleanValue BLACKLIST_WINS = B
            .comment("Priorité entre blacklist et whitelist pour un bloc qui est dans les deux :",
                    "false (défaut) = la whitelist l'emporte (le bloc est envoyé) ; true = la blacklist l'emporte (le bloc est bloqué).")
            .define("blacklistOverridesWhitelist", false);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> VARIANTS = B
            .comment("Variantes reconnues devant le nom du bloc. Sans variante = \"Base\".")
            .defineListAllowEmpty("variants", List.of("Golden", "Diamond", "Rainbow"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORE_TEXTS = B
            .comment("Textes à ignorer complètement (leaderboards, panneaux...) : tout groupe de texte qui contient",
                    "l'un de ces mots (mot entier, sans tenir compte de la casse) n'est jamais lu comme un bloc.")
            .defineListAllowEmpty("ignoreTexts", List.of("Top", "Leaderboard"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.EnumValue<MoneyMode> STORM_MODE = B
            .comment("Tempête arc-en-ciel (\"Lightning Storm\" annoncée dans le chat : tous les blocs sont Rainbow pendant ~5 minutes).",
                    "BASIC = rien ne change (défaut), NO_PING = messages sans ping (embed jaune), NO_MESSAGE = aucun message pendant la tempête.")
            .defineEnum("rainbowStormMode", MoneyMode.BASIC);

    public static final ModConfigSpec.ConfigValue<String> STORM_START_PATTERN = B
            .comment("Texte du chat qui annonce le début de la tempête (expression régulière).")
            .define("stormStartPattern", "(?i)lightning\\s+storm\\s+event", o -> {
                if (!(o instanceof String str)) return false;
                try { Pattern.compile(str); return true; } catch (Exception e) { return false; }
            });

    public static final ModConfigSpec.ConfigValue<String> STORM_END_PATTERN = B
            .comment("Texte du chat qui annonce la fin de la tempête (expression régulière).")
            .define("stormEndPattern", "(?i)lightning\\s+storm\\s+has\\s+ended", o -> {
                if (!(o instanceof String str)) return false;
                try { Pattern.compile(str); return true; } catch (Exception e) { return false; }
            });

    public static final ModConfigSpec.IntValue MIN_DISTANCE = B
            .comment("Les blocs plus près que ça de toi (en horizontal) sont ignorés. La hauteur ne compte pas.")
            .defineInRange("minDistance", 20, 0, 200);

    public static final ModConfigSpec.IntValue MAX_DISTANCE = B
            .comment("Les blocs plus loin que ça devant toi sont ignorés. La hauteur ne compte pas.")
            .defineInRange("maxDistance", 60, 1, 200);

    public static final ModConfigSpec.IntValue CORRIDOR_WIDTH = B
            .comment("Largeur du couloir scanné devant toi (5 = 5 blocs de large, jamais sur les côtés).")
            .defineInRange("corridorWidth", 5, 1, 64);

    public static final ModConfigSpec.IntValue SUPPORT_ABOVE = B
            .comment("Support : nombre de blocs regardés AU-DESSUS de la position du bloc détecté (utile si l'entité est posée plus bas que le sol).")
            .defineInRange("supportSearchUp", 1, 0, 8);

    public static final ModConfigSpec.IntValue SUPPORT_BELOW = B
            .comment("Support : nombre de blocs regardés EN DESSOUS de la position du bloc détecté.")
            .defineInRange("supportSearchDown", 8, 1, 16);

    // =============================================================== DISCORD
    public static final ModConfigSpec.ConfigValue<String> WEBHOOK = B
            .comment("URL du webhook Discord. Garde-la secrète.")
            .define("discordWebhook", "");

    public static final ModConfigSpec.ConfigValue<String> PING_TARGET = B
            .comment("Qui pinguer. Défaut : \"@everyone\" (aussi \"@here\"). Pour une personne : <@ID_DE_LA_PERSONNE> ; pour un rôle :",
                    "<@&ID_DU_ROLE>. Tu peux en mettre plusieurs, séparés par des espaces.",
                    "Pour trouver un ID : Discord > Paramètres > Avancés > active le Mode développeur, puis clic droit sur la personne",
                    "(ou le rôle dans Paramètres du serveur > Rôles) > Copier l'identifiant. Un simple pseudo ne peut pas être ping.")
            .define("pingTarget", "@everyone");

    public static final ModConfigSpec.BooleanValue PING_BLOCKS = B
            .comment("Ping la cible (pingTarget) sur les messages de nouveaux blocs.")
            .define("pingEveryoneOnBlocks", true);

    public static final ModConfigSpec.BooleanValue PING_WHITELIST = B
            .comment("Ping la cible sur les blocs qui correspondent à la whitelist, même si le ping sur les blocs est coupé.")
            .define("pingEveryoneOnWhitelist", true);

    public static final ModConfigSpec.BooleanValue PING_PLAYERS = B
            .comment("Ping la cible sur les messages d'objectif de joueurs.")
            .define("pingEveryoneOnPlayers", true);

    public static final ModConfigSpec.BooleanValue PING_RECAPS = B
            .comment("Ping la cible sur les récaps (un seul ping par série de récaps, ex. à la fermeture du jeu). Désactivé par défaut.")
            .define("pingEveryoneOnRecaps", false);

    public static final ModConfigSpec.EnumValue<MoneyMode> LOW_MONEY_MODE = B
            .comment("Règle d'argent (active seulement si la whitelist contient une entrée \"$:XXX\" activée).",
                    "Blocs qui n'atteignent PAS le revenu demandé (et ne sont pas whitelistés autrement) :",
                    "BASIC = message normal, NO_PING = message sans ping (embed jaune, défaut), NO_MESSAGE = rien n'est envoyé.")
            .defineEnum("lowMoneyMode", MoneyMode.NO_PING);

    public static final ModConfigSpec.EnumValue<MoneyMode> MONEY_WHITELIST_MODE = B
            .comment("Règle d'argent : que faire des blocs qui atteignent un seuil \"$:XXX\" de la whitelist.",
                    "BASIC (défaut), NO_PING ou NO_MESSAGE.")
            .defineEnum("moneyWhitelistMode", MoneyMode.BASIC);

    public static final ModConfigSpec.ConfigValue<String> IMAGE_TEMPLATE = B
            .comment("URL de l'image du bloc dans le message Discord.",
                    "{name_title} = nom avec majuscules et underscores (Crying_Obsidian), {id} = en minuscules (crying_obsidian).",
                    "Laisse vide pour ne pas mettre d'image.")
            .define("imageUrlTemplate", "https://minecraft.wiki/w/Special:FilePath/Invicon_{name_title}.png");

    public static final ModConfigSpec.ConfigValue<List<? extends String>> IMAGE_OVERRIDES = B
            .comment("Corrige le nom utilisé pour l'image quand le wiki l'appelle autrement.",
                    "Format \"Nom du bloc=Nom sur le wiki\", ex : \"Diamond Block=Block of Diamond\".",
                    "Les blocs de minerai (Diamond/Gold/Emerald/Iron/Netherite/Amethyst... Block) sont déjà corrigés automatiquement.")
            .defineListAllowEmpty("imageNameOverrides", List.of(), () -> "", o -> o instanceof String);

    // =============================================================== NOTIFS (joueurs + récaps)
    public static final ModConfigSpec.IntValue PLAYER_THRESHOLD = B
            .comment("Objectif de joueurs en ligne (liste du tab, toi compris) qui déclenche un message Discord. 0 = désactivé.")
            .defineInRange("playerAlertThreshold", 0, 0, 1000);

    public static final ModConfigSpec.BooleanValue PLAYER_AUTO = B
            .comment("ON = l'objectif suit automatiquement l'hologramme \"Playercount Goal\" derrière toi (Goal: 11 Players),",
                    "et passe à 0 quand l'objectif est atteint (REACHED, plus de timer). OFF = tu le règles toi-même (ou avec F9).")
            .define("playerThresholdAuto", false);

    public static final ModConfigSpec.ConfigValue<String> PLAYER_MODE = B
            .comment("up = prévenir quand l'objectif est atteint, down = quand on repasse dessous, both = les deux.")
            .define("playerAlertMode", "up", o -> o instanceof String v && (v.equals("up") || v.equals("down") || v.equals("both")));

    public static final ModConfigSpec.IntValue PLAYER_HOLO_MIN = B
            .comment("Hologramme des joueurs : distance minimale DERRIÈRE toi, en blocs.")
            .defineInRange("playerHoloMinBehind", 1, 0, 50);

    public static final ModConfigSpec.IntValue PLAYER_HOLO_MAX = B
            .comment("Hologramme des joueurs : distance maximale DERRIÈRE toi, en blocs.")
            .defineInRange("playerHoloMaxBehind", 5, 1, 50);

    public static final ModConfigSpec.IntValue PLAYER_HOLO_WIDTH = B
            .comment("Hologramme des joueurs : largeur de la zone derrière toi (de gauche à droite), en blocs.")
            .defineInRange("playerHoloWidth", 9, 1, 64);

    public static final ModConfigSpec.ConfigValue<String> PLAYER_GOAL_PATTERN = B
            .comment("Comment lire le nombre de joueurs demandé dans l'hologramme : le 1er groupe () est le nombre.",
                    "Défaut : lit 11 dans \"Goal: 11 Players\".")
            .define("playerGoalPattern", "(?i)goal:?\\s*(\\d+)", o -> {
                if (!(o instanceof String str)) return false;
                try { Pattern.compile(str); return true; } catch (Exception e) { return false; }
            });

    public static final ModConfigSpec.ConfigValue<String> PLAYER_REACHED_PATTERN = B
            .comment("Mots qui indiquent que l'objectif est atteint (l'objectif passe alors à 0).",
                    "Un \"Time Remaining:\" sans chiffre compte aussi comme atteint.")
            .define("playerReachedPattern", "(?i)\\b(?:reached|completed?|achieved|done|atteint)\\b", o -> {
                if (!(o instanceof String str)) return false;
                try { Pattern.compile(str); return true; } catch (Exception e) { return false; }
            });

    public static final ModConfigSpec.IntValue RECAP_MINUTES = B
            .comment("Intervalle du récap Discord, en minutes (60 = un par heure, 1 = un par minute pour tester).",
                    "0 = désactivé (plus de récap périodique).")
            .defineInRange("recapEveryMinutes", 60, 0, 1440);

    public static final ModConfigSpec.BooleanValue RECAP_ON_CLOSE = B
            .comment("ON = à la fermeture du jeu, envoie les gros récaps (fin de session, luck, probabilités selon les réglages ci-dessous).")
            .define("recapOnClose", true);

    public static final ModConfigSpec.BooleanValue RECAP_ON_OPEN = B
            .comment("ON = au lancement du jeu, envoie les probabilités par rareté et la luck de la veille si elle n'a pas été envoyée.")
            .define("recapOnOpen", true);

    public static final ModConfigSpec.BooleanValue RECAP_STATS = B
            .comment("ON = les récaps contiennent les stats : blocs vus par rareté et par variante.")
            .define("recapStats", true);

    public static final ModConfigSpec.BooleanValue RECAP_PROBS = B
            .comment("ON = envoie les probabilités par rareté (cumul), à l'ouverture et à la fermeture du jeu.")
            .define("recapProbabilities", true);

    public static final ModConfigSpec.BooleanValue RECAP_LUCK = B
            .comment("ON = envoie la luck du jour (part de blocs avec variante, comparée à la moyenne des jours précédents).")
            .define("recapLuck", true);

    public static final ModConfigSpec.BooleanValue RECAP_DIAG = B
            .comment("Ajoute au récap des infos de diagnostic : textes lus, blocs hors couloir, blocs de la blacklist (non envoyés)...")
            .define("recapDiagnostics", true);

    // =============================================================== DEBUG (bouton du menu principal)
    public static final ModConfigSpec.BooleanValue DEBUG_DUMP = B
            .comment("Écrit dans les logs les textes lus et la position des blocs par rapport à toi (toutes les 5 s).",
                    "Utile pour vérifier la lecture et le couloir.")
            .define("debugDump", true);

    public static final ModConfigSpec SPEC = B.build();
}
