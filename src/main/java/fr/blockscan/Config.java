package fr.blockscan;

import java.util.List;
import java.util.regex.Pattern;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    // ---- Discord ----
    public static final ModConfigSpec.ConfigValue<String> WEBHOOK = B
            .comment("URL du webhook Discord. Garde-la secrète.")
            .define("discordWebhook", "");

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

    public static final ModConfigSpec.BooleanValue PING_BLOCKS = B
            .comment("Ajoute @everyone aux messages de nouveaux blocs.")
            .define("pingEveryoneOnBlocks", true);

    public static final ModConfigSpec.BooleanValue PING_WHITELIST = B
            .comment("Les blocs qui correspondent à la whitelist pinguent @everyone, même si pingEveryoneOnBlocks est coupé.")
            .define("pingEveryoneOnWhitelist", true);

    public static final ModConfigSpec.BooleanValue PING_PLAYERS = B
            .comment("Ajoute @everyone aux messages de nombre de joueurs.")
            .define("pingEveryoneOnPlayers", true);

    // ---- Récaps ----
    public static final ModConfigSpec.IntValue RECAP_MINUTES = B
            .comment("Intervalle du récap Discord, en minutes (60 = un par heure, 1 = un par minute pour tester).",
                    "0 = désactivé (plus de récap périodique).")
            .defineInRange("recapEveryMinutes", 60, 0, 1440);

    public static final ModConfigSpec.BooleanValue RECAP_ON_CLOSE = B
            .comment("ON = à la fermeture du jeu, envoie les gros récaps : fin de session, luck du jour et probabilités par rareté.")
            .define("recapOnClose", true);

    public static final ModConfigSpec.BooleanValue RECAP_ON_OPEN = B
            .comment("ON = au lancement du jeu, envoie les probabilités par rareté et la luck de la veille si elle n'a pas été envoyée.")
            .define("recapOnOpen", true);

    public static final ModConfigSpec.BooleanValue RECAP_DIAG = B
            .comment("Ajoute au récap des infos de diagnostic : textes lus, blocs hors couloir, blocs de la blacklist (non envoyés)...")
            .define("recapDiagnostics", true);

    // ---- Zone de scan ----
    public static final ModConfigSpec.IntValue MIN_DISTANCE = B
            .comment("Les blocs plus près que ça de toi (en horizontal) sont ignorés. La hauteur ne compte pas.")
            .defineInRange("minDistance", 20, 0, 200);

    public static final ModConfigSpec.IntValue MAX_DISTANCE = B
            .comment("Les blocs plus loin que ça devant toi sont ignorés. La hauteur ne compte pas.")
            .defineInRange("maxDistance", 60, 1, 200);

    public static final ModConfigSpec.IntValue CORRIDOR_WIDTH = B
            .comment("Largeur du couloir scanné devant toi (5 = 5 blocs de large, jamais sur les côtés).")
            .defineInRange("corridorWidth", 5, 1, 64);

    // ---- Filtres ----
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
                    "Même format que la blacklist. Exemple : blacklist \"Dirt Block\" + whitelist \"Rainbow:Dirt Block\"",
                    "ignore tous les Dirt Block sauf le Rainbow. Une whitelist vide ne change rien.",
                    "Un nom ou un id de bloc marche aussi : \"black_wool\" (ou \"block:black_wool\" pour n'accepter que l'id).",
                    "Seuils d'argent (K, M, B, T, Q) : \"$:500K\" = revenu d'au moins 500K/s, \"price:1M\" = prix d'au moins 1M.")
            .defineListAllowEmpty("whitelist", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> SUPPORT_WHITELIST = B
            .comment("Blocs SUPPORT : les blocs du monde sous le bloc détecté (là où il se trouve). Ids de blocs, ex : black_wool.",
                    "Un bloc posé sur l'un d'eux ping (selon pingEveryoneOnWhitelist). Il ne contourne la blacklist que si",
                    "supportOverridesBlacklist est activé. Le mod regarde les 3 premiers blocs sous lui. Vide par défaut.")
            .defineListAllowEmpty("supportWhitelist", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.BooleanValue SUPPORT_OVERRIDES = B
            .comment("true = un bloc posé sur un support listé est envoyé même s'il est blacklisté.",
                    "ATTENTION : si tous les blocs glissent sur ce matériau, la blacklist ne filtre plus rien. false par défaut.")
            .define("supportOverridesBlacklist", false);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORE_TEXTS = B
            .comment("Textes à ignorer complètement (leaderboards, panneaux...) : tout groupe de texte qui contient",
                    "l'un de ces mots (mot entier, sans tenir compte de la casse) n'est jamais lu comme un bloc.")
            .defineListAllowEmpty("ignoreTexts", List.of("Top", "Leaderboard"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> VARIANTS = B
            .comment("Variantes reconnues devant le nom du bloc. Sans variante = \"Base\".")
            .defineListAllowEmpty("variants", List.of("Golden", "Diamond", "Rainbow"), () -> "", o -> o instanceof String);

    // ---- Joueurs ----
    public static final ModConfigSpec.IntValue PLAYER_THRESHOLD = B
            .comment("Nombre de joueurs en ligne (liste du tab, toi compris) qui déclenche un message Discord. 0 = désactivé.")
            .defineInRange("playerAlertThreshold", 0, 0, 1000);

    public static final ModConfigSpec.ConfigValue<String> PLAYER_MODE = B
            .comment("up = prévenir quand le seuil est atteint, down = quand on repasse dessous, both = les deux.")
            .define("playerAlertMode", "up", o -> o instanceof String v && (v.equals("up") || v.equals("down") || v.equals("both")));

    public static final ModConfigSpec.ConfigValue<String> PLAYER_SOURCE = B
            .comment("D'où vient le nombre de joueurs : \"hologram\" = hologramme derrière toi, \"tab\" = liste du tab.")
            .define("playerSource", "hologram", o -> o instanceof String v && (v.equals("hologram") || v.equals("tab")));

    public static final ModConfigSpec.IntValue PLAYER_HOLO_MIN = B
            .comment("Hologramme des joueurs : distance minimale DERRIÈRE toi, en blocs.")
            .defineInRange("playerHoloMinBehind", 1, 0, 50);

    public static final ModConfigSpec.IntValue PLAYER_HOLO_MAX = B
            .comment("Hologramme des joueurs : distance maximale DERRIÈRE toi, en blocs.")
            .defineInRange("playerHoloMaxBehind", 5, 1, 50);

    public static final ModConfigSpec.IntValue PLAYER_HOLO_WIDTH = B
            .comment("Hologramme des joueurs : largeur de la zone derrière toi (de gauche à droite), en blocs.")
            .defineInRange("playerHoloWidth", 9, 1, 64);

    public static final ModConfigSpec.ConfigValue<String> PLAYER_HOLO_PATTERN = B
            .comment("Comment lire le nombre dans le texte de l'hologramme : expression régulière dont le 1er groupe () est le nombre.",
                    "Par défaut \"(\\d+)\\s*/\\s*\\d+\" lit 11 dans \"11/100\". Pour \"Players: 11\" : \"(\\d+)\".")
            .define("playerHoloPattern", "(\\d+)\\s*/\\s*\\d+", o -> {
                if (!(o instanceof String str)) return false;
                try { Pattern.compile(str); return true; } catch (Exception e) { return false; }
            });

    // ---- Debug ----
    public static final ModConfigSpec.BooleanValue DEBUG_DUMP = B
            .comment("Écrit dans les logs les textes lus et la position des blocs par rapport à toi (toutes les 5 s).",
                    "Utile pour vérifier la lecture et le couloir.")
            .define("debugDump", true);

    public static final ModConfigSpec SPEC = B.build();
}
