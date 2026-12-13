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
    /** label = texte du ping : le nom du bloc, ex. "**Golden Obsidian**". */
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
            try { flushOne(); } catch (Throwable t) { BlockScan.LOGGER.warn("[BlockScan] discord: {}", t.toString()); }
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

    private static void addToken(StringBuilder sb, String t) {
        if (sb.length() > 0) sb.append(' ');
        sb.append(t);
    }

    /**
     * Ajoute au message la ou les mentions choisies dans pingTarget, séparées par des espaces :
     * "@everyone", "@here", <@ID> (personne), <@&ID> (rôle) ou un simple ID. Un simple pseudo est écrit tel quel
     * mais ne ping personne (Discord veut un identifiant).
     */
    private static void applyMention(JsonObject o, String content) {
        String raw = Config.PING_TARGET.get().trim();
        if (raw.isEmpty()) raw = "@everyone";
        StringBuilder text = new StringBuilder();
        JsonArray users = new JsonArray();
        JsonArray roles = new JsonArray();
        JsonArray parse = new JsonArray();
        for (String tok : raw.split("[\\s,;]+")) {
            if (tok.isEmpty()) continue;
            String low = tok.toLowerCase(Locale.ROOT);
            String digits = tok.replaceAll("[^0-9]", "");
            if (low.equals("@everyone") || low.equals("@here")) {
                if (parse.size() == 0) parse.add("everyone");
                addToken(text, tok);
            } else if (digits.length() >= 15) {
                boolean role = tok.startsWith("&") || tok.startsWith("<@&") || tok.startsWith("@&");
                addToken(text, role ? "<@&" + digits + ">" : "<@" + digits + ">");
                (role ? roles : users).add(digits);
            } else {
                addToken(text, tok.startsWith("@") ? tok : "@" + tok); // simple texte : ne ping personne
            }
        }
        JsonObject allowed = new JsonObject();
        allowed.add("parse", parse);
        if (users.size() > 0) allowed.add("users", users);
        if (roles.size() > 0) allowed.add("roles", roles);
        String body = content == null || content.isBlank() ? text.toString()
                : text + (content.contains("\n") ? "\n" : " ") + content;
        o.addProperty("content", body.length() > 1900 ? body.substring(0, 1900) : body);
        o.add("allowed_mentions", allowed);
    }

    static void enqueueBlock(Scanner.Parsed p, boolean whitelisted, String reason, boolean quiet) {
        // quiet = règle d'argent "sans ping" : le message part sans ping, avec un embed jaune
        boolean ping = !quiet && (Config.PING_BLOCKS.getAsBoolean() || (whitelisted && Config.PING_WHITELIST.getAsBoolean()));
        PENDING.add(new Pending(blockEmbed(p, reason, quiet, null, true), ping, "**" + p.fullName() + "**"));
        while (PENDING.size() > MAX_QUEUE) PENDING.poll(); // sécurité anti-emballement
    }

    /** Annonce du chat (Godly...) : toujours whitelistée (voir Filters.decideChat), donc ping selon les mêmes réglages. */
    static void enqueueChat(Scanner.Parsed p, String message, String reason, boolean nameKnown) {
        boolean ping = Config.PING_BLOCKS.getAsBoolean() || Config.PING_WHITELIST.getAsBoolean();
        PENDING.add(new Pending(blockEmbed(p, reason, false, message, nameKnown), ping, "**" + p.fullName() + "**"));
        while (PENDING.size() > MAX_QUEUE) PENDING.poll();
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
                BlockScan.LOGGER.warn("[BlockScan] discordWebhook is empty: blocks are not sent.");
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
        if (anyPing) applyMention(o, String.join(", ", labels)); // "<ping> <bloc>" + l'embed
        o.add("embeds", embeds);
        sendNow(o);
    }

    /** Récap : "<ping> Récap STATS" + un embed avec les stats. fields = {nom, valeur, "true"/"false" pour côte à côte}. */
    static JsonObject recapPayload(String title, String description, java.util.List<String[]> fields, boolean mention) {
        JsonObject embed = new JsonObject();
        embed.addProperty("title", title);
        embed.addProperty("color", 0x3498DB);
        embed.addProperty("timestamp", Instant.now().toString());
        if (description != null && !description.isBlank()) {
            embed.addProperty("description", description.length() > 3800 ? description.substring(0, 3800) : description);
        }
        JsonArray arr = new JsonArray();
        for (String[] f : fields) {
            String v = f[1] == null || f[1].isBlank() ? "?" : f[1];
            arr.add(field(f[0], v.length() > 1000 ? v.substring(0, 1000) : v, Boolean.parseBoolean(f[2])));
        }
        embed.add("fields", arr);
        JsonObject footer = new JsonObject();
        footer.addProperty("text", "Steal A Block");
        embed.add("footer", footer);
        JsonArray embeds = new JsonArray();
        embeds.add(embed);
        JsonObject o = new JsonObject();
        o.addProperty("username", "BlockScan");
        if (mention) applyMention(o, "Recap STATS");
        else o.addProperty("content", "Recap STATS");
        o.add("embeds", embeds);
        return o;
    }

    private static final int QUIET_COLOR = 0xFEE75C; // jaune : message sans ping

    /** chatMessage != null : annonce du chat (pas de revenu/prix/support). withImage : false si le nom du bloc est inconnu. */
    private static JsonObject blockEmbed(Scanner.Parsed p, String reason, boolean quiet, String chatMessage, boolean withImage) {
        JsonObject embed = new JsonObject();
        embed.addProperty("title", p.fullName());
        embed.addProperty("color", quiet ? QUIET_COLOR : color(p.variant()));
        embed.addProperty("timestamp", Instant.now().toString());

        JsonArray fields = new JsonArray();
        fields.add(field("Rarity", p.rarity(), true));
        fields.add(field("Variant", p.variant(), true));
        if (chatMessage == null || !"?".equals(p.income())) fields.add(field("Income", p.income(), true));
        if (chatMessage == null || !"?".equals(p.price())) fields.add(field("Price", p.price(), true));
        if (p.blockId() != null) fields.add(field("Block", p.blockId(), true));
        if (p.support() != null) {
            fields.add(field("Stands on", p.support().isEmpty() ? "no block found" : p.support().get(0)
                    + (p.support().size() > 1 ? " (then " + String.join(", ", p.support().subList(1, Math.min(4, p.support().size()))) + ")" : ""), false));
        }
        if (chatMessage != null) fields.add(field("Chat message", chatMessage.length() > 900 ? chatMessage.substring(0, 900) : chatMessage, false));
        fields.add(field("Reason", reason, false));
        embed.add("fields", fields);

        JsonObject footer = new JsonObject();
        String footerText = chatMessage != null ? "Steal A Block • Chat" : "Steal A Block";
        footer.addProperty("text", Storm.active() ? footerText + " • ⚡ Lightning Storm" : footerText);
        embed.add("footer", footer);

        String img = withImage ? imageUrl(p.blockId() != null ? p.blockId() : p.base()) : null;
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

    /** Noms d'icône du wiki qui diffèrent du nom du bloc (clé = nom sans espaces ni "_", en minuscules). */
    private static final java.util.Map<String, String> BUILTIN_WIKI_NAMES = java.util.Map.of(
            "spawner", "Monster Spawner",
            "mobspawner", "Monster Spawner");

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
        String builtin = BUILTIN_WIKI_NAMES.get(key); // Spawner -> Monster Spawner (the wiki has no "Invicon Spawner")
        if (builtin != null) return builtin;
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
            BlockScan.LOGGER.info("[BlockScan] (no webhook) {}", payload);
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
                if (res.statusCode() >= 300) BlockScan.LOGGER.warn("[BlockScan] Discord answered {}: {}", res.statusCode(), res.body());
                return;
            } catch (Exception e) {
                BlockScan.LOGGER.warn("[BlockScan] Discord send failed: {}", e.getMessage());
                return;
            }
        }
    }
}
