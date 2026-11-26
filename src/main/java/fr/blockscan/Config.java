package fr.blockscan;

import java.util.List;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.ConfigValue<String> WEBHOOK = B
            .comment("URL du webhook Discord. Garde-la secrète.")
            .define("discordWebhook", "");

    public static final ModConfigSpec.IntValue RANGE = B
            .comment("Rayon de scan autour de toi (en blocs).")
            .defineInRange("scanRange", 48, 8, 128);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> VARIANTS = B
            .comment("Variantes reconnues devant le nom du bloc. Sans variante = \"Base\".")
            .defineListAllowEmpty("variants", List.of("Golden", "Diamond", "Rainbow"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> BLACKLIST = B
            .comment("Blocs à ignorer (rien n'est compté ni envoyé). Une entrée par ligne, au choix :",
                    "  \"Obsidian\"           -> toutes les variantes d'Obsidian",
                    "  \"Base:Obsidian\"      -> seulement l'Obsidian sans variante",
                    "  \"Golden:Obsidian\"    -> seulement le Golden Obsidian (idem Diamond, Rainbow)",
                    "  \"Golden:*\"           -> tous les blocs Golden",
                    "  \"rarity:Common\"      -> toute une rareté")
            .defineListAllowEmpty("blacklist", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> ALERT_RARITIES = B
            .comment("Raretés qui déclenchent un message Discord (insensible à la casse).")
            .defineListAllowEmpty("alertRarities", List.of("Mythic"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> ALERT_VARIANTS = B
            .comment("Variantes qui déclenchent un message Discord (Golden, Diamond, Rainbow, Base).")
            .defineListAllowEmpty("alertVariants", List.of("Rainbow"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> ALERT_NAME_CONTAINS = B
            .comment("Mots dans le nom qui déclenchent aussi un message Discord (ex: Lodestone).")
            .defineListAllowEmpty("alertNameContains", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.BooleanValue NOTIFY_ALL = B
            .comment("true = un message Discord pour CHAQUE bloc vu (risque de spam). false = seulement les alertes.")
            .define("discordEveryBlock", false);

    public static final ModConfigSpec.ConfigValue<String> IMAGE_TEMPLATE = B
            .comment("URL de l'image du bloc dans le message Discord.",
                    "{name_title} = nom avec majuscules et underscores (Crying_Obsidian), {id} = en minuscules (crying_obsidian).",
                    "Laisse vide pour ne pas mettre d'image.")
            .define("imageUrlTemplate", "https://minecraft.wiki/w/Special:FilePath/Invicon_{name_title}.png");

    public static final ModConfigSpec.ConfigValue<List<? extends String>> INCLUDE_BOXES = B
            .comment("Zones à scanner, format \"x1,y1,z1,x2,y2,z2\". Vide = partout.",
                    "Mets ici le couloir du tapis pour ne voir que les blocs qui passent.")
            .defineListAllowEmpty("includeBoxes", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDE_BOXES = B
            .comment("Zones à ignorer (tes propres blocs sur les socles), même format.")
            .defineListAllowEmpty("excludeBoxes", List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.BooleanValue DEBUG_DUMP = B
            .comment("Écrit dans les logs les textes lus et leurs coordonnées (toutes les 5 s).",
                    "Utile pour régler includeBoxes / excludeBoxes et vérifier la lecture.")
            .define("debugDump", true);

    public static final ModConfigSpec SPEC = B.build();
}
