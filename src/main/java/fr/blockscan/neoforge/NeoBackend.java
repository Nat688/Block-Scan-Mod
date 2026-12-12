package fr.blockscan.neoforge;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import fr.blockscan.BlockScan;
import fr.blockscan.Config;
import fr.blockscan.EnumOpt;
import fr.blockscan.Opt;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Branche les réglages communs (fr.blockscan.Config) sur la config NeoForge (NeoConfig) : même fichier, mêmes valeurs
 * et même menu qu'avant. Les deux sont reliés par la clé de chaque réglage.
 */
final class NeoBackend {
    private NeoBackend() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void bind() {
        Map<String, ModConfigSpec.ConfigValue> byKey = new HashMap<>();
        for (Field f : NeoConfig.class.getDeclaredFields()) {
            if (!ModConfigSpec.ConfigValue.class.isAssignableFrom(f.getType())) continue;
            try {
                ModConfigSpec.ConfigValue cv = (ModConfigSpec.ConfigValue) f.get(null);
                byKey.put((String) cv.getPath().get(0), cv);
            } catch (IllegalAccessException e) {
                BlockScan.LOGGER.warn("[BlockScan] réglage illisible {} : {}", f.getName(), e.getMessage());
            }
        }
        for (Opt<?> opt : Config.all()) {
            ModConfigSpec.ConfigValue cv = byKey.get(opt.key);
            if (cv == null) {
                BlockScan.LOGGER.warn("[BlockScan] réglage \"{}\" absent de la config NeoForge : valeur par défaut utilisée", opt.key);
                continue;
            }
            if (opt instanceof EnumOpt<?> eo) bindEnum(eo, cv);
            else ((Opt) opt).bind((Supplier) cv::get, (Consumer) cv::set, (Runnable) cv::save);
        }
    }

    /** Les choix (MoneyMode) existent des deux côtés avec les mêmes noms : on convertit par le nom. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void bindEnum(EnumOpt eo, ModConfigSpec.ConfigValue cv) {
        Class specType = ((Enum) cv.getDefault()).getDeclaringClass();
        eo.bind(() -> Enum.valueOf(eo.type, ((Enum) cv.get()).name()),
                v -> cv.set(Enum.valueOf(specType, ((Enum) v).name())),
                () -> cv.save());
    }
}
