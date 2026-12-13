package fr.blockscan;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.Gson;

import net.neoforged.fml.loading.FMLPaths;

/**
 * Entrées de liste désactivées sans les supprimer (boutons ON / OFF du menu).
 * Stocké à part dans config/blockscan-disabled.json, sous la forme "liste|entrée".
 */
final class Toggles {
    private Toggles() {}

    private static final Gson GSON = new Gson();
    private static final Set<String> DISABLED = ConcurrentHashMap.newKeySet();
    private static Path file;

    static void init() {
        file = FMLPaths.CONFIGDIR.get().resolve("blockscan-disabled.json");
        try {
            if (Files.exists(file)) {
                String[] a = GSON.fromJson(Files.readString(file), String[].class);
                if (a != null) DISABLED.addAll(Arrays.asList(a));
            }
        } catch (Exception e) {
            BlockScan.LOGGER.warn("[BlockScan] blockscan-disabled.json illisible, on repart de zéro : {}", e.getMessage());
        }
    }

    static boolean isDisabled(String list, String entry) {
        return DISABLED.contains(list + "|" + entry);
    }

    /** Inverse l'état d'une entrée. Renvoie true si elle est maintenant désactivée. */
    static boolean toggle(String list, String entry) {
        String key = list + "|" + entry;
        boolean nowDisabled = !DISABLED.remove(key);
        if (nowDisabled) DISABLED.add(key);
        save();
        return nowDisabled;
    }

    private static void save() {
        if (file == null) return;
        try {
            Files.writeString(file, GSON.toJson(DISABLED.toArray(new String[0])), StandardCharsets.UTF_8);
        } catch (Exception e) {
            BlockScan.LOGGER.warn("[BlockScan] sauvegarde des entrées désactivées impossible : {}", e.getMessage());
        }
    }
}
