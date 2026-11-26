package fr.blockscan;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.neoforged.fml.loading.FMLPaths;

/** Statistiques + récaps Discord (heure, jour, fermeture du jeu). Tout est local à ton PC. */
public final class Recap {
    private Recap() {}

    /** Données persistées. */
    static class Data {
        // date -> rareté -> nombre
        Map<String, Map<String, Integer>> days = new TreeMap<>();
        String lastDailySent = "";
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Object LOCK = new Object();

    private static Path file;
    private static Data data = new Data();
    private static final long START = System.currentTimeMillis();

    // Compteurs de l'heure en cours
    private static final Map<String, Integer> hourRarity = new LinkedHashMap<>();
    private static final Map<String, Integer> hourVariant = new LinkedHashMap<>();
    private static final List<String> hourNotable = new ArrayList<>();
    private static int hourTotal = 0;
    // Compteurs de la session
    private static int sessionTotal = 0;

    static void init() {
        file = FMLPaths.CONFIGDIR.get().resolve("blockscan-stats.json");
        try {
            if (Files.exists(file)) data = GSON.fromJson(Files.readString(file), Data.class);
            if (data == null || data.days == null) data = new Data();
        } catch (Exception e) {
            BlockScan.LOGGER.warn("[BlockScan] stats illisibles, on repart de zéro : {}", e.getMessage());
            data = new Data();
        }

        ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "BlockScan-recap");
            t.setDaemon(true);
            return t;
        });
        ex.scheduleAtFixedRate(Recap::tickSafe, 1, 1, TimeUnit.MINUTES);
        ex.schedule(Recap::sendPendingDaily, 30, TimeUnit.SECONDS);

        // Envoyé à la fermeture du jeu (fermeture normale)
        Runtime.getRuntime().addShutdownHook(new Thread(Recap::onShutdown, "BlockScan-shutdown"));
    }

    static void record(Scanner.Parsed p) {
        synchronized (LOCK) {
            String r = p.rarity().trim();
            hourRarity.merge(r, 1, Integer::sum);
            hourVariant.merge(p.variant(), 1, Integer::sum);
            hourTotal++;
            sessionTotal++;
            data.days.computeIfAbsent(LocalDate.now().toString(), k -> new TreeMap<>()).merge(r, 1, Integer::sum);
            if (Scanner.isAlert(p) && hourNotable.size() < 15) hourNotable.add(p.fullName() + " (" + r + ", " + p.income() + ")");
        }
    }

    // ---- planification ----

    private static long lastHourly = System.currentTimeMillis();
    private static LocalDate lastDay = LocalDate.now();

    private static void tickSafe() {
        try {
            save();
            long now = System.currentTimeMillis();
            if (now - lastHourly >= 3_600_000L) {
                lastHourly = now;
                sendHourly();
            }
            LocalDate today = LocalDate.now();
            if (!today.equals(lastDay)) {
                sendDaily(lastDay.toString(), false);
                lastDay = today;
            }
        } catch (Throwable t) {
            BlockScan.LOGGER.warn("[BlockScan] erreur récap : {}", t.toString());
        }
    }

    private static void sendPendingDaily() {
        try {
            String today = LocalDate.now().toString();
            String latest = null;
            synchronized (LOCK) {
                for (String d : data.days.keySet()) if (d.compareTo(today) < 0 && d.compareTo(data.lastDailySent) > 0) latest = d;
            }
            if (latest != null) sendDaily(latest, false);
        } catch (Throwable t) {
            BlockScan.LOGGER.warn("[BlockScan] erreur récap en attente : {}", t.toString());
        }
    }

    private static void onShutdown() {
        try {
            synchronized (LOCK) { if (sessionTotal == 0) { save(); return; } }
            sendHourly("Récap de fin de session");
            sendDaily(LocalDate.now().toString(), true);
            save();
        } catch (Throwable ignored) {
        }
    }

    // ---- messages ----

    private static void sendHourly() { sendHourly("Récap de l'heure"); }

    private static void sendHourly(String title) {
        String msg;
        synchronized (LOCK) {
            StringBuilder sb = new StringBuilder("**" + title + "** - Steal A Block\n");
            sb.append("Blocs vus : ").append(hourTotal).append("\n");
            if (!hourRarity.isEmpty()) {
                sb.append("Par rareté : ");
                sb.append(String.join(", ", hourRarity.entrySet().stream().map(e -> e.getKey() + " x" + e.getValue()).toList()));
                sb.append("\n");
            }
            if (!hourVariant.isEmpty()) {
                sb.append("Par variante : ");
                sb.append(String.join(", ", hourVariant.entrySet().stream().map(e -> e.getKey() + " x" + e.getValue()).toList()));
                sb.append("\n");
            }
            if (!hourNotable.isEmpty()) sb.append("À noter :\n- ").append(String.join("\n- ", hourNotable)).append("\n");
            sb.append("Durée de session : ").append((System.currentTimeMillis() - START) / 60_000L).append(" min");
            msg = sb.toString();
            hourRarity.clear();
            hourVariant.clear();
            hourNotable.clear();
            hourTotal = 0;
        }
        post(msg);
    }

    /** Récap "luck" : part de raretés d'alerte du jour comparée à la moyenne des jours précédents. */
    private static void sendDaily(String date, boolean partial) {
        String msg;
        synchronized (LOCK) {
            Map<String, Integer> day = data.days.get(date);
            if (day == null || day.isEmpty()) return;
            int total = day.values().stream().mapToInt(Integer::intValue).sum();
            int rare = rareCount(day);
            double share = total == 0 ? 0 : 100.0 * rare / total;

            int hTotal = 0, hRare = 0;
            for (Map.Entry<String, Map<String, Integer>> e : data.days.entrySet()) {
                if (e.getKey().equals(date)) continue;
                hTotal += e.getValue().values().stream().mapToInt(Integer::intValue).sum();
                hRare += rareCount(e.getValue());
            }
            StringBuilder sb = new StringBuilder("**Récap luck " + date + (partial ? " (jusqu'ici)" : "") + "** - Steal A Block\n");
            sb.append("Blocs vus : ").append(total).append("\n");
            sb.append("Raretés d'alerte : ").append(rare).append(" (").append(String.format(Locale.ROOT, "%.1f", share)).append(" %)\n");
            if (hTotal >= 50 && hRare > 0) {
                double baseline = 100.0 * hRare / hTotal;
                sb.append("Moyenne des jours précédents : ").append(String.format(Locale.ROOT, "%.1f", baseline)).append(" %\n");
                sb.append("Luck : x").append(String.format(Locale.ROOT, "%.2f", share / baseline)).append("\n");
            } else {
                sb.append("Luck : pas assez d'historique pour comparer (il faut ~50 blocs sur les jours précédents).\n");
            }
            sb.append("Détail : ").append(String.join(", ", day.entrySet().stream().map(e -> e.getKey() + " x" + e.getValue()).toList()));
            msg = sb.toString();
            if (!partial) data.lastDailySent = date;
        }
        post(msg);
    }

    private static int rareCount(Map<String, Integer> day) {
        int n = 0;
        for (Map.Entry<String, Integer> e : day.entrySet()) {
            String r = e.getKey().toLowerCase(Locale.ROOT);
            for (String a : Config.ALERT_RARITIES.get()) if (!a.isBlank() && r.contains(a.toLowerCase(Locale.ROOT))) { n += e.getValue(); break; }
        }
        return n;
    }

    // ---- E/S ----

    private static void save() {
        try {
            String json;
            synchronized (LOCK) { json = GSON.toJson(data); }
            Files.writeString(file, json, StandardCharsets.UTF_8);
        } catch (Exception e) {
            BlockScan.LOGGER.warn("[BlockScan] sauvegarde impossible : {}", e.getMessage());
        }
    }

    private static void post(String content) {
        Discord.sendNow(Discord.text(content));
    }
}
