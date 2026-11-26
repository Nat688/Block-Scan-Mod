package fr.blockscan;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Envoi vers le webhook Discord. Les embeds de blocs passent par une file pour ne jamais bloquer le jeu. */
final class Discord {
    private Discord() {}

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "BlockScan-discord");
        t.setDaemon(true);
        return t;
    });

    static void enqueueBlock(Scanner.Parsed p) {
        JsonObject payload = blockEmbed(p);
        QUEUE.execute(() -> {
            sendNow(payload);
            try { Thread.sleep(1200); } catch (InterruptedException ignored) { } // reste sous la limite de Discord
        });
    }

    static JsonObject text(String content) {
        JsonObject o = new JsonObject();
        o.addProperty("username", "BlockScan");
        o.addProperty("content", content.length() > 1900 ? content.substring(0, 1900) : content);
        return o;
    }

    private static JsonObject blockEmbed(Scanner.Parsed p) {
        JsonObject embed = new JsonObject();
        embed.addProperty("title", p.fullName());
        embed.addProperty("color", color(p.variant()));
        embed.addProperty("timestamp", Instant.now().toString());

        JsonArray fields = new JsonArray();
        fields.add(field("Rareté", p.rarity(), true));
        fields.add(field("Variante", p.variant(), true));
        fields.add(field("Revenu", p.income(), true));
        fields.add(field("Prix", p.price(), true));
        embed.add("fields", fields);

        JsonObject footer = new JsonObject();
        footer.addProperty("text", "Steal A Block");
        embed.add("footer", footer);

        String img = imageUrl(p.base());
        if (img != null) {
            JsonObject thumb = new JsonObject();
            thumb.addProperty("url", img);
            embed.add("thumbnail", thumb);
        }

        JsonArray embeds = new JsonArray();
        embeds.add(embed);
        JsonObject o = new JsonObject();
        o.addProperty("username", "BlockScan");
        o.add("embeds", embeds);
        return o;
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

    private static String imageUrl(String baseName) {
        String tpl = Config.IMAGE_TEMPLATE.get();
        if (tpl == null || tpl.isBlank()) return null;
        String clean = baseName.replaceAll("[^A-Za-z0-9 ]", "").trim();
        if (clean.isEmpty()) return null;
        StringBuilder title = new StringBuilder();
        for (String w : clean.split("\\s+")) {
            if (title.length() > 0) title.append('_');
            title.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1).toLowerCase(Locale.ROOT));
        }
        String id = title.toString().toLowerCase(Locale.ROOT);
        return tpl.replace("{name_title}", title).replace("{id}", id);
    }

    /** Envoi bloquant (à appeler depuis un thread à part, ou à la fermeture du jeu). Un seul nouvel essai si Discord limite le débit. */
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
