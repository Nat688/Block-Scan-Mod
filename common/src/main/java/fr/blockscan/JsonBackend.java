package fr.blockscan;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Stockage des réglages dans un fichier JSON (config/blockscan.json) : utilisé par Fabric et Forge.
 * Une valeur absente ou invalide est remplacée par la valeur par défaut ; le fichier est (ré)écrit complet.
 */
public final class JsonBackend {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final Map<String, Object> values = new ConcurrentHashMap<>();

    private JsonBackend(Path file) { this.file = file; }

    /** Branche tous les réglages sur ce fichier (à appeler avant BlockScan.init()). */
    public static void bind(Path file) { new JsonBackend(file).bindAll(); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void bindAll() {
        JsonObject root = read();
        for (Opt<?> opt : Config.all()) {
            values.put(opt.key, parse(opt, root.get(opt.key)));
            ((Opt) opt).bind(() -> values.get(opt.key), v -> values.put(opt.key, clean(opt, v)), this::write);
        }
        write(); // crée le fichier avec les valeurs par défaut au premier lancement
    }

    private JsonObject read() {
        try {
            if (Files.exists(file)) {
                JsonElement e = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (e.isJsonObject()) return e.getAsJsonObject();
            }
        } catch (Exception ex) {
            BlockScan.LOGGER.warn("[BlockScan] {} illisible, valeurs par défaut utilisées : {}", file.getFileName(), ex.getMessage());
        }
        return new JsonObject();
    }

    private static Object parse(Opt<?> opt, JsonElement e) {
        Object def = opt.defaultValue();
        if (e == null || e.isJsonNull()) return def;
        try {
            if (opt instanceof IntOpt i) return Math.max(i.min, Math.min(i.max, e.getAsInt()));
            if (opt instanceof BoolOpt) return e.getAsBoolean();
            if (opt instanceof StrOpt s) {
                String t = e.getAsString();
                return s.isValid(t) ? t : def;
            }
            if (opt instanceof EnumOpt<?> eo) {
                String t = e.getAsString();
                for (Object c : eo.type.getEnumConstants()) if (((Enum<?>) c).name().equalsIgnoreCase(t)) return c;
                return def;
            }
            if (opt instanceof ListOpt) {
                List<String> out = new ArrayList<>();
                for (JsonElement x : e.getAsJsonArray()) if (x.isJsonPrimitive()) out.add(x.getAsString());
                return out;
            }
        } catch (RuntimeException ex) {
            BlockScan.LOGGER.warn("[BlockScan] réglage \"{}\" invalide, valeur par défaut utilisée : {}", opt.key, ex.getMessage());
        }
        return def;
    }

    /** Valeur normalisée avant stockage (bornes des nombres, copie des listes). */
    private static Object clean(Opt<?> opt, Object v) {
        if (v == null) return opt.defaultValue();
        if (opt instanceof IntOpt i) return Math.max(i.min, Math.min(i.max, ((Number) v).intValue()));
        if (opt instanceof ListOpt) {
            List<String> out = new ArrayList<>();
            for (Object o : (List<?>) v) out.add(String.valueOf(o));
            return out;
        }
        return v;
    }

    private synchronized void write() {
        JsonObject root = new JsonObject();
        for (Opt<?> opt : Config.all()) {
            Object v = values.get(opt.key);
            if (v instanceof Number n) root.addProperty(opt.key, n);
            else if (v instanceof Boolean b) root.addProperty(opt.key, b);
            else if (v instanceof Enum<?> en) root.addProperty(opt.key, en.name());
            else if (v instanceof List<?> l) {
                JsonArray a = new JsonArray();
                for (Object o : l) a.add(String.valueOf(o));
                root.add(opt.key, a);
            } else if (v != null) root.addProperty(opt.key, v.toString());
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            BlockScan.LOGGER.warn("[BlockScan] écriture de {} impossible : {}", file.getFileName(), e.getMessage());
        }
    }
}
