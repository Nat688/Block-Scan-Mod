package fr.blockscan;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Envoi vers le webhook Discord. Les blocs sont mis en file et envoyés par paquets (jusqu'à 10 embeds par message)
 * toutes les 3 secondes : ça respecte les limites de Discord et ne bloque jamais le jeu.
 */
final class Discord {
    private Discord() {}

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    /** label = texte du ping : "**Golden Obsidian** — raison". */
    private record Pending(JsonObject embed, boolean ping, String label) {}

    private static final ConcurrentLinkedQueue<Pending> PENDING = new ConcurrentLinkedQueue<>();
    private static final int MAX_QUEUE = 300;
    private static ScheduledExecutorService ex;
    private static boolean started = false;
    private static boolean warnedNoWebhook = false;

    static synchronized void start() {
        if (started) return;
        started = true;
        ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "BlockScan-discord");
            t.setDaemon(true);
            return t;
        });
        ex.scheduleWithFixedDelay(() -> {
            try { flushOne(); } catch (Throwable t) { BlockScan.LOGGER.warn("[BlockScan] discord : {}", t.toString()); }
        }, 3, 3, TimeUnit.SECONDS);
    }

    /** Envoi immédiat mais hors du thread du jeu. */
    static void sendAsync(JsonObject payload) {
        if (ex != null) ex.execute(() -> sendNow(payload));
    }

    /** Message texte avec (ou sans) la mention configurée (pingTarget). */
    static JsonObject ping(String content, boolean mention) {
        JsonObject o = new JsonObject();
        o.addProperty("username", "BlockScan");
        if (mention) applyMention(o, content);
        else o.addProperty("content", content);
        return o;
    }

    /**
     * Ajoute au message la mention choisie dans pingTarget : "@everyone", "@here", un identifiant d'utilisateur,
     * "&id" pour un rôle. Un simple pseudo est écrit tel quel mais ne ping personne (Discord veut un identifiant).
     */
    private static void applyMention(JsonObject o, String content) {
        String raw = Config.PING_TARGET.get().trim();
        String digits = raw.replaceAll("[^0-9]", "");
        boolean role = raw.startsWith("&") || raw.startsWith("<@&") || raw.startsWith("@&");
        JsonObject allowed = new JsonObject();
        JsonArray list = new JsonArray();
        String text;
        if (raw.isEmpty() || raw.equalsIgnoreCase("@everyone")) {
            text = "@everyone";
            list.add("everyone");
            allowed.add("parse", list);
        } else if (raw.equalsIgnoreCase("@here")) {
            text = "@here";
            list.add("everyone");
            allowed.add("parse", list);
        } else if (digits.length() >= 15) {
            text = role ? "<@&" + digits + ">" : "<@" + digits + ">";
            list.add(digits);
            allowed.add(role ? "roles" : "users", list);
        } else {
            text = raw.startsWith("@") ? raw : "@" + raw;
            allowed.add("parse", list); // aucune mention autorisée : texte simple
        }
        String body = content == null || content.isBlank() ? text : text + (content.contains("\n") ? "\n" : " ") + content;
        o.addProperty("content", body.length() > 1900 ? body.substring(0, 1900) : body);
        o.add("allowed_mentions", allowed);
    }

    static void enqueueBlock(Scanner.Parsed p, boolean whitelisted, String reason) {
        boolean ping = Config.PING_BLOCKS.getAsBoolean() || (whitelisted && Config.PING_WHITELIST.getAsBoolean());
        PENDING.add(new Pending(blockEmbed(p, reason), ping, "**" + p.fullName() + "** — " + reason));
        while (PENDING.size() > MAX_QUEUE) PENDING.poll(); // sécurité anti-emballement
    }

    /** Envoie ce qui reste en file (utilisé à la fermeture du jeu). */
    static void flushAll() {
        for (int i = 0; i < 3 && !PENDING.isEmpty(); i++) flushOne();
    }

    private static void flushOne() {
        if (PENDING.isEmpty()) return;
        String url = Config.WEBHOOK.get();
        if (url == null || url.isBlank()) {
            if (!warnedNoWebhook) {
                BlockScan.LOGGER.warn("[BlockScan] discordWebhook est vide : les blocs ne sont pas envoyés.");
                warnedNoWebhook = true;
            }
            PENDING.clear();
            return;
        }
        JsonArray embeds = new JsonArray();
        boolean anyPing = false;
        java.util.List<String> labels = new java.util.ArrayList<>();
        Pending pe;
        while (embeds.size() < 10 && (pe = PENDING.poll()) != null) {
            embeds.add(pe.embed());
            if (pe.ping()) {
                anyPing = true;
                labels.add(pe.label());
            }
        }
        JsonObject o = new JsonObject();
        o.addProperty("username", "BlockScan");
        if (anyPing) applyMention(o, String.join("\n", labels)); // ping + nom du bloc + raison, visibles dans la notification
        o.add("embeds", embeds);
        sendNow(o);
    }

    static JsonObject text(String content) {
        JsonObject o = new JsonObject();
        o.addProperty("username", "BlockScan");
        o.addProperty("content", content.length() > 1900 ? content.substring(0, 1900) : content);
        return o;
    }

    private static JsonObject blockEmbed(Scanner.Parsed p, String reason) {
        JsonObject embed = new JsonObject();
        embed.addProperty("title", p.fullName());
        embed.addProperty("color", color(p.variant()));
        embed.addProperty("timestamp", Instant.now().toString());

        JsonArray fields = new JsonArray();
        fields.add(field("Rareté", p.rarity(), true));
        fields.add(field("Variante", p.variant(), true));
        fields.add(field("Revenu", p.income(), true));
        fields.add(field("Prix", p.price(), true));
        if (p.blockId() != null) fields.add(field("Bloc", p.blockId(), true));
        fields.add(field("Raison de l'envoi", reason, false));
        embed.add("fields", fields);

        JsonObject footer = new JsonObject();
        footer.addProperty("text", "Steal A Block");
        embed.add("footer", footer);

        String img = imageUrl(p.blockId() != null ? p.blockId() : p.base());
        if (img != null) {
            JsonObject thumb = new JsonObject();
            thumb.addProperty("url", img);
            embed.add("thumbnail", thumb);
        }
        return embed;
    }

    private static JsonObject field(String name, String value, boolean inline) {
        JsonObject f = new JsonObject();
        f.addProperty("name", name);
        f.addProperty("value", value == null || value.isBlank() ? "?" : value);
        f.addProperty("inline", inline);
        return f;
    }

    private static int color(String variant) {
        return switch (variant.toLowerCase(Locale.ROOT)) {
            case "golden" -> 0xF1C40F;
            case "diamond" -> 0x4AEDD9;
            case "rainbow" -> 0xFF55FF;
            default -> 0x95A5A6;
        };
    }

    private static final java.util.Set<String> MINERAL_BLOCKS = java.util.Set.of(
            "iron", "gold", "diamond", "emerald", "netherite", "copper", "amethyst", "lapis", "redstone", "coal",
            "quartz", "raw iron", "raw gold", "raw copper", "resin");

    /** Sur le wiki, "Diamond Block" s'appelle "Block of Diamond" : on corrige le nom pour trouver l'icône. */
    private static String wikiName(String clean) {
        String key = clean.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
        for (String raw : Config.IMAGE_OVERRIDES.get()) {
            int eq = raw.indexOf('=');
            if (eq <= 0) continue;
            if (raw.substring(0, eq).toLowerCase(Locale.ROOT).replaceAll("[_\\s]+", "").equals(key)) {
                String v = raw.substring(eq + 1).trim();
                if (!v.isEmpty()) return v;
            }
        }
        String lower = clean.toLowerCase(Locale.ROOT);
        if (lower.endsWith(" block")) {
            String mat = lower.substring(0, lower.length() - " block".length()).trim();
            if (MINERAL_BLOCKS.contains(mat)) {
                return "Block of " + (mat.equals("lapis") ? "Lapis Lazuli" : titleCase(mat));
            }
        }
        return clean;
    }

    private static String titleCase(String s) {
        StringBuilder sb = new StringBuilder();
        for (String w : s.split("\\s+")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1).toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }

    private static String imageUrl(String baseName) {
        String tpl = Config.IMAGE_TEMPLATE.get();
        if (tpl == null || tpl.isBlank()) return null;
        String clean = baseName.replace('_', ' ').replaceAll("[^A-Za-z0-9 ]", "").trim();
        if (clean.isEmpty()) return null;
        StringBuilder title = new StringBuilder();
        for (String w : wikiName(clean).split("\\s+")) {
            if (w.isEmpty()) continue;
            if (title.length() > 0) title.append('_');
            if (w.equalsIgnoreCase("of")) title.append("of"); // "Block_of_Diamond"
            else title.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1).toLowerCase(Locale.ROOT));
        }
        String id = clean.toLowerCase(Locale.ROOT).replaceAll("\\s+", "_");
        return tpl.replace("{name_title}", title).replace("{id}", id);
    }

    /** Envoi bloquant (thread à part, ou fermeture du jeu). Un seul nouvel essai si Discord limite le débit. */
    static void sendNow(JsonObject payload) {
        String url = Config.WEBHOOK.get();
        if (url == null || url.isBlank()) {
            BlockScan.LOGGER.info("[BlockScan] (pas de webhook) {}", payload);
            return;
        }
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                        .build();
                HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() == 429 && attempt == 0) {
                    double wait = 2;
                    try { wait = JsonParser.parseString(res.body()).getAsJsonObject().get("retry_after").getAsDouble(); } catch (Exception ignored) { }
                    Thread.sleep((long) (Math.min(wait, 5) * 1000));
                    continue;
                }
                if (res.statusCode() >= 300) BlockScan.LOGGER.warn("[BlockScan] Discord a répondu {} : {}", res.statusCode(), res.body());
                return;
            } catch (Exception e) {
                BlockScan.LOGGER.warn("[BlockScan] envoi Discord échoué : {}", e.getMessage());
                return;
            }
        }
    }
}
