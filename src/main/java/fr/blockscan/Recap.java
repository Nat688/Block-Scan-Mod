package fr.blockscan;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.neoforged.fml.loading.FMLPaths;

/** Statistiques + récaps Discord (heure, jour avec luck, fermeture du jeu). Tout est local à ton PC. */
public final class Recap {
    private Recap() {}

    /** Données persistées. */
    static class Data {
        Map<String, Map<String, Integer>> days = new TreeMap<>();     // date -> rareté -> nombre
        Map<String, Map<String, Integer>> variants = new TreeMap<>(); // date -> variante -> nombre
        String lastDailySent = "";
        Map<String, Map<String, Integer>> allRarity = new TreeMap<>(); // date -> rareté -> nombre, blacklist comprise
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Object LOCK = new Object();

    private static Path file;
    private static Data data = new Data();
    private static final long START = System.currentTimeMillis();

    // Compteurs de l'heure en cours
    private static final Map<String, Integer> hourRarity = new LinkedHashMap<>();
    private static final Map<String, Integer> hourVariant = new LinkedHashMap<>();
    private static int hourTotal = 0;
    private static int sessionTotal = 0;
    // Diagnostic de la fenêtre en cours (remis à zéro après chaque récap)
    private static int winScans = 0, winMaxLines = 0, winMaxBlocks = 0, winMaxInCorridor = 0, winBlacklistedTotal = 0;
    private static final Map<String, Integer> winBlacklisted = new LinkedHashMap<>();
    private static String winSample = null;
    private static int winMaxUnrec = 0;
    private static int winMaxWithId = 0, winMaxIdTotal = 0;
    private static final Map<String, Integer> winSupports = new LinkedHashMap<>();
    private static final Map<String, Integer> winRescued = new LinkedHashMap<>();
    private static final java.util.Set<String> winUnrec = new java.util.LinkedHashSet<>();
    private static int lastPlayers = -1;
    private static String lastHoloSample = null;
    private static String autoNote = null;

    static void init() {
        file = FMLPaths.CONFIGDIR.get().resolve("blockscan-stats.json");
        try {
            if (Files.exists(file)) data = GSON.fromJson(Files.readString(file), Data.class);
        } catch (Exception e) {
            BlockScan.LOGGER.warn("[BlockScan] stats illisibles, on repart de zéro : {}", e.getMessage());
            data = null;
        }
        if (data == null) data = new Data();
        if (data.days == null) data.days = new TreeMap<>();
        if (data.variants == null) data.variants = new TreeMap<>();
        if (data.lastDailySent == null) data.lastDailySent = "";
        if (data.allRarity == null) data.allRarity = new TreeMap<>();

        ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "BlockScan-recap");
            t.setDaemon(true);
            return t;
        });
        ex.scheduleAtFixedRate(Recap::tickSafe, 10, 10, TimeUnit.SECONDS);
        ex.schedule(Recap::sendPendingDaily, 30, TimeUnit.SECONDS);
        ex.schedule(() -> {
            try { if (Config.RECAP_ON_OPEN.getAsBoolean()) sendProbabilities("Probabilités par rareté (cumul, ouverture du jeu)"); }
            catch (Throwable t) { BlockScan.LOGGER.warn("[BlockScan] erreur probabilités : {}", t.toString()); }
        }, 40, TimeUnit.SECONDS);

        // Envoyé à la fermeture du jeu (fermeture normale)
        Runtime.getRuntime().addShutdownHook(new Thread(Recap::onShutdown, "BlockScan-shutdown"));
    }

    static void record(Scanner.Parsed p) {
        synchronized (LOCK) {
            countSupports(p);
            String r = p.rarity().trim();
            String today = LocalDate.now().toString();
            hourRarity.merge(r, 1, Integer::sum);
            hourVariant.merge(p.variant(), 1, Integer::sum);
            hourTotal++;
            sessionTotal++;
            data.days.computeIfAbsent(today, k -> new TreeMap<>()).merge(r, 1, Integer::sum);
            data.variants.computeIfAbsent(today, k -> new TreeMap<>()).merge(p.variant(), 1, Integer::sum);
            data.allRarity.computeIfAbsent(today, k -> new TreeMap<>()).merge(r, 1, Integer::sum);
        }
    }

    /** Groupes de texte du couloir qui ressemblent à un bloc mais n'ont pas été reconnus. */
    static void unrecognized(int n, java.util.List<String> samples) {
        synchronized (LOCK) {
            winMaxUnrec = Math.max(winMaxUnrec, n);
            for (String s : samples) if (winUnrec.size() < 3) winUnrec.add(s);
        }
    }

    /** Un bloc de la blacklist a été envoyé quand même à cause de la whitelist (by = quelle entrée). */
    static void recordRescued(String by) {
        synchronized (LOCK) { winRescued.merge(by, 1, Integer::sum); }
    }

    /** Compte les blocs support vus sous les blocs (appelé sous LOCK) : sert à trouver les bons ids pour la whitelist. */
    private static void countSupports(Scanner.Parsed p) {
        if (p.support() == null) return;
        for (String sid : p.support()) winSupports.merge(sid, 1, Integer::sum);
    }

    /** Remet à zéro toutes les statistiques de blocs (bouton du menu) : historique, luck, probabilités, compteurs. */
    static void resetStats() {
        synchronized (LOCK) {
            data.days.clear();
            data.variants.clear();
            data.allRarity.clear();
            data.lastDailySent = "";
            hourRarity.clear();
            hourVariant.clear();
            hourTotal = 0;
            sessionTotal = 0;
            winBlacklisted.clear();
            winBlacklistedTotal = 0;
            winRescued.clear();
        }
        save();
        BlockScan.LOGGER.info("[BlockScan] statistiques remises à zéro.");
    }

    /** Combien de blocs ont un id de bloc détecté (entité sous l'hologramme). */
    static void ids(int withId, int total) {
        synchronized (LOCK) {
            winMaxWithId = Math.max(winMaxWithId, withId);
            winMaxIdTotal = Math.max(winMaxIdTotal, total);
        }
    }

    /** Dernier réglage automatique du seuil joueurs (diagnostic). */
    static void setAutoNote(String s) {
        synchronized (LOCK) { autoNote = s; }
    }

    static void setHoloSample(String s) {
        synchronized (LOCK) { lastHoloSample = s; }
    }

    static void setPlayers(int n) {
        synchronized (LOCK) { lastPlayers = n; }
    }

    /** Échantillon brut des textes lus quand rien n'est reconnu (gardé une fois par fenêtre). */
    static void sample(String s) {
        synchronized (LOCK) { if (winSample == null) winSample = s; }
    }

    /** Appelé à chaque scan : sert à savoir ce que le mod voit réellement. */
    static void scan(int lines, int blocks, int inCorridor) {
        synchronized (LOCK) {
            winScans++;
            winMaxLines = Math.max(winMaxLines, lines);
            winMaxBlocks = Math.max(winMaxBlocks, blocks);
            winMaxInCorridor = Math.max(winMaxInCorridor, inCorridor);
        }
    }

    /** Bloc vu dans le couloir mais présent dans la blacklist : compté ici seulement, jamais envoyé. */
    static void recordBlacklisted(Scanner.Parsed p) {
        synchronized (LOCK) {
            winBlacklistedTotal++;
            countSupports(p);
            winBlacklisted.merge(p.fullName(), 1, Integer::sum);
            data.allRarity.computeIfAbsent(LocalDate.now().toString(), k -> new TreeMap<>()).merge(p.rarity().trim(), 1, Integer::sum);
        }
    }

    // ---- planification ----

    private static long lastHourly = System.currentTimeMillis();
    private static LocalDate lastDay = LocalDate.now();

    private static void tickSafe() {
        try {
            save();
            long now = System.currentTimeMillis();
            int minutes = Config.RECAP_MINUTES.getAsInt();
            if (minutes <= 0) {
                lastHourly = now; // récap périodique désactivé : on repart de zéro si on le réactive
            } else if (now - lastHourly >= minutes * 60_000L - 1_000L) {
                lastHourly = now;
                sendHourly(minutes == 60 ? "Récap de l'heure" : "Récap des " + minutes + " min");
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
            if (!Config.RECAP_ON_OPEN.getAsBoolean()) return;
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
            Discord.flushAll(); // les blocs encore en attente partent toujours
            if (!Config.RECAP_ON_CLOSE.getAsBoolean()) { save(); return; } // gros récaps de fermeture désactivés
            sendHourly("Récap de fin de session");
            sendDaily(LocalDate.now().toString(), true);
            sendProbabilities("Probabilités par rareté (cumul, fermeture du jeu)");
            save();
        } catch (Throwable ignored) {
        }
    }

    // ---- messages ----

    private static void sendHourly(String title) {
        String msg;
        synchronized (LOCK) {
            StringBuilder sb = new StringBuilder("**" + title + "** - Steal A Block\n");
            sb.append("Blocs vus : ").append(hourTotal).append("\n");
            if (!hourRarity.isEmpty()) sb.append("Par rareté : ").append(join(hourRarity)).append("\n");
            if (!hourVariant.isEmpty()) sb.append("Par variante : ").append(join(hourVariant)).append("\n");
            sb.append("Durée de session : ").append((System.currentTimeMillis() - START) / 60_000L).append(" min");
            if (Config.RECAP_DIAG.getAsBoolean()) sb.append("\n").append(diagnostic());
            msg = sb.toString();
            hourRarity.clear();
            hourVariant.clear();
            hourTotal = 0;
            winScans = winMaxLines = winMaxBlocks = winMaxInCorridor = winBlacklistedTotal = 0;
            winBlacklisted.clear();
            winSample = null;
            winMaxUnrec = 0;
            winMaxWithId = 0;
            winMaxIdTotal = 0;
            winSupports.clear();
            winRescued.clear();
            winUnrec.clear();
        }
        post(msg);
    }

    /** Ce que le mod a vu pendant la fenêtre, et la raison probable quand 0 bloc est compté. Appelé sous LOCK. */
    private static String diagnostic() {
        StringBuilder d = new StringBuilder("*Diagnostic* : ");
        d.append(winScans).append(" scans, textes lus (max) ").append(winMaxLines)
                .append(", blocs reconnus (max) ").append(winMaxBlocks)
                .append(" dont ").append(winMaxInCorridor).append(" dans le couloir\n");
        d.append("ID du bloc détecté (max sur un scan) : ").append(winMaxWithId).append("/").append(winMaxIdTotal).append("\n");
        if (!winSupports.isEmpty()) {
            java.util.List<Map.Entry<String, Integer>> sup = new java.util.ArrayList<>(winSupports.entrySet());
            sup.sort((a, b) -> b.getValue() - a.getValue());
            d.append("Blocs support vus : ").append(String.join(", ", sup.stream().limit(8)
                    .map(e -> e.getKey() + " x" + e.getValue()).toList())).append("\n");
        }
        d.append("Blacklist (vus mais non envoyés) : ").append(winBlacklistedTotal);
        if (!winBlacklisted.isEmpty()) {
            java.util.List<Map.Entry<String, Integer>> sorted = new java.util.ArrayList<>(winBlacklisted.entrySet());
            sorted.sort((a, b) -> b.getValue() - a.getValue());
            StringBuilder names = new StringBuilder();
            int shown = 0;
            for (Map.Entry<String, Integer> e : sorted) {
                String item = e.getKey() + " x" + e.getValue();
                if (names.length() + item.length() > 600) break; // reste sous la limite d'un message Discord
                if (names.length() > 0) names.append(", ");
                names.append(item);
                shown++;
            }
            d.append(" (").append(names);
            if (shown < sorted.size()) d.append(", +").append(sorted.size() - shown).append(" autres noms");
            d.append(")");
        }
        if (!winRescued.isEmpty()) {
            java.util.List<Map.Entry<String, Integer>> resc = new java.util.ArrayList<>(winRescued.entrySet());
            resc.sort((a, b) -> b.getValue() - a.getValue());
            int total = resc.stream().mapToInt(Map.Entry::getValue).sum();
            d.append("\nSauvés de la blacklist par la whitelist : ").append(total).append(" (")
                    .append(String.join(", ", resc.stream().limit(6).map(e -> e.getKey() + " x" + e.getValue()).toList()))
                    .append(")");
        }
        if (winMaxUnrec > 0) {
            d.append("\nNon reconnus dans le couloir (max sur un scan) : ").append(winMaxUnrec);
            if (!winUnrec.isEmpty()) d.append("\n```").append(String.join("\n", winUnrec)).append("```");
        }
        if (lastPlayers >= 0) {
            d.append("\nJoueurs en ligne (").append("liste du tab, toi compris").append(") : ").append(lastPlayers);
        }
        d.append("\nSeuil joueurs : ").append(Config.PLAYER_THRESHOLD.getAsInt())
                .append(Config.PLAYER_AUTO.getAsBoolean() ? " (automatique" + (autoNote != null ? ", dernier : " + autoNote : "") + ")" : " (manuel)");
        if (Config.PLAYER_AUTO.getAsBoolean()) {
            d.append("\nHologramme joueurs (derrière toi) : ").append(lastHoloSample == null ? "aucun texte trouvé dans la zone" : lastHoloSample);
        }
        if (winSample != null && winMaxBlocks == 0) d.append("\nTextes lus (exemples) :\n```").append(winSample).append("```");
        if (hourTotal == 0) {
            d.append("\nPiste : ");
            if (winScans == 0) d.append("aucun scan, tu n'étais pas dans un monde ou le mod ne tourne pas.");
            else if (winMaxLines == 0) d.append("aucun texte lu, les hologrammes ne sont pas lisibles par le mod (ou hors portée). Envoie logs/latest.log.");
            else if (winMaxBlocks == 0) d.append("des textes sont lus mais aucun bloc reconnu, le format du texte diffère de ce que le mod attend.");
            else if (winMaxInCorridor == 0) d.append("des blocs sont reconnus mais aucun dans le couloir : vérifie ta distance (min/max) et ton orientation.");
            else if (winBlacklistedTotal > 0) d.append("tout ce qui est passé dans le couloir était dans ta blacklist.");
            else d.append("des blocs étaient dans le couloir mais déjà comptés avant cette fenêtre.");
        }
        return d.toString();
    }

    /**
     * Récap "luck" : part de blocs avec une variante (Golden / Diamond / Rainbow) du jour,
     * comparée à la moyenne des jours précédents.
     */
    private static void sendDaily(String date, boolean partial) {
        String msg;
        synchronized (LOCK) {
            Map<String, Integer> rar = data.days.get(date);
            Map<String, Integer> var = data.variants.get(date);
            if (rar == null || rar.isEmpty()) return;
            int total = sum(rar);
            int special = special(var);
            double share = total == 0 ? 0 : 100.0 * special / total;

            int hTotal = 0, hSpecial = 0;
            for (Map.Entry<String, Map<String, Integer>> e : data.days.entrySet()) {
                if (e.getKey().equals(date)) continue;
                hTotal += sum(e.getValue());
                hSpecial += special(data.variants.get(e.getKey()));
            }
            StringBuilder sb = new StringBuilder("**Récap luck " + date + (partial ? " (jusqu'ici)" : "") + "** - Steal A Block\n");
            sb.append("Blocs vus : ").append(total).append("\n");
            sb.append("Blocs avec variante (Golden/Diamond/Rainbow) : ").append(special)
                    .append(" (").append(String.format(Locale.ROOT, "%.1f", share)).append(" %)\n");
            if (hTotal >= 50 && hSpecial > 0) {
                double baseline = 100.0 * hSpecial / hTotal;
                sb.append("Moyenne des jours précédents : ").append(String.format(Locale.ROOT, "%.1f", baseline)).append(" %\n");
                sb.append("Luck : x").append(String.format(Locale.ROOT, "%.2f", share / baseline)).append("\n");
            } else {
                sb.append("Luck : pas assez d'historique pour comparer (il faut ~50 blocs sur les jours précédents).\n");
            }
            sb.append("Par rareté : ").append(join(rar)).append("\n");
            if (var != null) sb.append("Par variante : ").append(join(var));
            msg = sb.toString();
            if (!partial) data.lastDailySent = date;
        }
        post(msg);
    }

    /** Probabilité observée de chaque rareté sur tout l'historique (tous les blocs vus dans le couloir, blacklist comprise). */
    private static void sendProbabilities(String title) {
        String msg;
        synchronized (LOCK) {
            Map<String, Integer> total = new TreeMap<>();
            for (Map<String, Integer> day : data.allRarity.values()) {
                for (Map.Entry<String, Integer> e : day.entrySet()) total.merge(e.getKey(), e.getValue(), Integer::sum);
            }
            int all = sum(total);
            if (all == 0) return;

            java.util.List<Map.Entry<String, Integer>> sorted = new java.util.ArrayList<>(total.entrySet());
            sorted.sort((a, b) -> b.getValue() - a.getValue());

            StringBuilder sb = new StringBuilder("**" + title + "** - Steal A Block\n");
            sb.append("Blocs vus au total : ").append(all).append(" (sur ").append(data.allRarity.size()).append(" jour(s))\n");
            for (Map.Entry<String, Integer> e : sorted) {
                sb.append("- ").append(e.getKey()).append(" : ").append(e.getValue()).append(" (")
                        .append(String.format(Locale.ROOT, "%.2f", 100.0 * e.getValue() / all)).append(" %)\n");
            }
            if (all < 200) sb.append("*Peu de données : ces pourcentages ne sont pas encore fiables.*");
            msg = sb.toString();
        }
        post(msg);
    }

    private static int sum(Map<String, Integer> m) {
        return m == null ? 0 : m.values().stream().mapToInt(Integer::intValue).sum();
    }

    private static int special(Map<String, Integer> variants) {
        if (variants == null) return 0;
        int n = 0;
        for (Map.Entry<String, Integer> e : variants.entrySet()) if (!e.getKey().equalsIgnoreCase("Base")) n += e.getValue();
        return n;
    }

    private static String join(Map<String, Integer> m) {
        return String.join(", ", m.entrySet().stream().map(e -> e.getKey() + " x" + e.getValue()).toList());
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
