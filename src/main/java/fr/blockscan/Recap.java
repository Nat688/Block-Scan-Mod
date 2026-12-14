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
    private static final Map<String, Integer> winSupportBlocked = new LinkedHashMap<>();
    private static int winSilent = 0;
    private static final java.util.Set<String> winUnrec = new java.util.LinkedHashSet<>();
    private static int lastPlayers = -1;
    private static String lastHoloSample = null;
    private static boolean recapPinged = false; // un seul ping par série de récaps
    private static String autoNote = null;

    static void init() {
        file = FMLPaths.CONFIGDIR.get().resolve("blockscan-stats.json");
        try {
            if (Files.exists(file)) data = GSON.fromJson(Files.readString(file), Data.class);
        } catch (Exception e) {
            BlockScan.LOGGER.warn("[BlockScan] stats unreadable, starting from scratch: {}", e.getMessage());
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
            try { if (Config.RECAP_ON_OPEN.getAsBoolean()) sendProbabilities("Rarity probabilities (total, game start)"); }
            catch (Throwable t) { BlockScan.LOGGER.warn("[BlockScan] probabilities error: {}", t.toString()); }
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

    /** Bloc compté mais sans message Discord (règle d'argent). */
    static void recordSilent() {
        synchronized (LOCK) { winSilent++; }
    }

    /**
     * Bloc refusé à cause de son bloc support (liste de supports ou blacklist support).
     * Compté seulement dans le diagnostic : ce n'est pas un bloc que le joueur veut, donc il n'entre ni dans les
     * probabilités ni dans la luck (avant la 2.6.0 il entrait dans les probabilités).
     */
    static void recordSupportBlocked(Scanner.Parsed p, String reason) {
        synchronized (LOCK) {
            countSupports(p);
            winSupportBlocked.merge(reason, 1, Integer::sum);
        }
    }

    /** Un bloc de la blacklist a été envoyé quand même à cause de la whitelist (by = quelle entrée). */
    static void recordRescued(String by) {
        synchronized (LOCK) { winRescued.merge(by, 1, Integer::sum); }
    }

    /** Compte les blocs support vus sous les blocs (appelé sous LOCK) : sert à trouver les bons ids pour la whitelist. */
    private static void countSupports(Scanner.Parsed p) {
        if (p.support() == null) return;
        if (!p.support().isEmpty()) winSupports.merge(p.support().get(0), 1, Integer::sum);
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
            winSupportBlocked.clear();
            winSilent = 0;
        }
        save();
        BlockScan.LOGGER.info("[BlockScan] stats reset.");
    }

    // ---- édition manuelle des nombres (menu Stats) ----

    /** Les trois séries de nombres que le menu permet de corriger à la main (par total). */
    enum StatKind {
        RARITY,   // blocs par rareté et par jour (récaps + luck)
        VARIANT,  // blocs par variante et par jour (luck)
        PROBS     // blocs par rareté et par jour pour les probabilités
    }

    private static Map<String, Map<String, Integer>> table(StatKind kind) {
        return switch (kind) {
            case RARITY -> data.days;
            case VARIANT -> data.variants;
            case PROBS -> data.allRarity;
        };
    }

    /** Les noms proposés dans l'éditeur : tout ce qui a déjà été vu, plus les variantes de la config (et Base). */
    static java.util.List<String> statKeys(StatKind kind) {
        java.util.TreeSet<String> keys = new java.util.TreeSet<>();
        synchronized (LOCK) {
            for (Map<String, Integer> day : table(kind).values()) keys.addAll(day.keySet());
            if (kind == StatKind.RARITY || kind == StatKind.PROBS) {
                // une rareté vue dans un des deux tableaux est proposée dans l'autre
                Map<String, Map<String, Integer>> other = table(kind == StatKind.RARITY ? StatKind.PROBS : StatKind.RARITY);
                for (Map<String, Integer> day : other.values()) keys.addAll(day.keySet());
            }
        }
        if (kind == StatKind.VARIANT) {
            keys.add("Base");
            for (String v : Config.VARIANTS.get()) if (!v.isBlank()) keys.add(v.trim());
        }
        return new java.util.ArrayList<>(keys);
    }

    /** Le total d'un nom sur tout l'historique (tous les jours additionnés). */
    static int getTotal(StatKind kind, String key) {
        synchronized (LOCK) {
            int sum = 0;
            for (Map<String, Integer> day : table(kind).values()) {
                Integer n = day.get(key);
                if (n != null) sum += n;
            }
            return sum;
        }
    }

    /** Les nombres de ce nom, jour par jour (photo prise à l'ouverture de l'éditeur, voir setTotal). */
    static Map<String, Integer> snapshot(StatKind kind, String key) {
        synchronized (LOCK) {
            Map<String, Integer> out = new TreeMap<>();
            for (Map.Entry<String, Map<String, Integer>> e : table(kind).entrySet()) {
                Integer n = e.getValue().get(key);
                if (n != null) out.put(e.getKey(), n);
            }
            return out;
        }
    }

    /**
     * Fixe le TOTAL d'un nom (0 = on le retire partout). On part toujours de la photo "base" prise à l'ouverture,
     * donc taper 1 puis 12 donne bien 12 sans abîmer l'historique entre-temps.
     * Si le total monte, la différence est ajoutée à aujourd'hui ; s'il baisse, elle est retirée en commençant par
     * le jour le plus récent. La sauvegarde dans blockscan-stats.json se fait dans les 10 secondes.
     */
    static void setTotal(StatKind kind, String key, Map<String, Integer> base, int n) {
        synchronized (LOCK) {
            Map<String, Map<String, Integer>> t = table(kind);
            for (Map<String, Integer> day : t.values()) day.remove(key);
            int baseTotal = 0;
            for (Map.Entry<String, Integer> e : base.entrySet()) {
                t.computeIfAbsent(e.getKey(), k -> new TreeMap<>()).put(key, e.getValue());
                baseTotal += e.getValue();
            }
            int delta = Math.max(0, n) - baseTotal;
            if (delta > 0) {
                t.computeIfAbsent(LocalDate.now().toString(), k -> new TreeMap<>()).merge(key, delta, Integer::sum);
            } else if (delta < 0) {
                int remove = -delta;
                java.util.List<String> dates = new java.util.ArrayList<>(t.keySet());
                java.util.Collections.sort(dates, java.util.Comparator.reverseOrder()); // dates ISO : le plus récent d'abord
                for (String date : dates) {
                    Map<String, Integer> day = t.get(date);
                    Integer v = day.get(key);
                    if (v == null) continue;
                    int take = Math.min(v, remove);
                    if (v - take <= 0) day.remove(key); else day.put(key, v - take);
                    remove -= take;
                    if (remove == 0) break;
                }
            }
        }
    }

    /** Combien de blocs ont un id de bloc détecté (entité sous l'hologramme). */
    static void ids(int withId, int total) {
        synchronized (LOCK) {
            winMaxWithId = Math.max(winMaxWithId, withId);
            winMaxIdTotal = Math.max(winMaxIdTotal, total);
        }
    }

    /** Dernier réglage automatique de l'objectif de joueurs (diagnostic). */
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
                recapPinged = false;
                sendHourly(minutes == 60 ? "Hourly recap" : "Recap (" + minutes + " min)");
            }
            LocalDate today = LocalDate.now();
            if (!today.equals(lastDay)) {
                recapPinged = false;
                sendDaily(lastDay.toString(), false);
                lastDay = today;
            }
        } catch (Throwable t) {
            BlockScan.LOGGER.warn("[BlockScan] recap error: {}", t.toString());
        }
    }

    private static void sendPendingDaily() {
        try {
            if (!Config.RECAP_ON_OPEN.getAsBoolean()) return;
            recapPinged = false;
            String today = LocalDate.now().toString();
            String latest = null;
            synchronized (LOCK) {
                for (String d : data.days.keySet()) if (d.compareTo(today) < 0 && d.compareTo(data.lastDailySent) > 0) latest = d;
            }
            if (latest != null) sendDaily(latest, false);
        } catch (Throwable t) {
            BlockScan.LOGGER.warn("[BlockScan] pending recap error: {}", t.toString());
        }
    }

    private static void onShutdown() {
        try {
            synchronized (LOCK) { if (sessionTotal == 0) { save(); return; } }
            Discord.flushAll(); // les blocs encore en attente partent toujours
            if (!Config.RECAP_ON_CLOSE.getAsBoolean()) { save(); return; } // gros récaps de fermeture désactivés
            recapPinged = false;
            sendHourly("End-of-session recap");
            sendDaily(LocalDate.now().toString(), true);
            sendProbabilities("Rarity probabilities (total, game close)");
            save();
        } catch (Throwable ignored) {
        }
    }

    // ---- messages ----

    private static void sendHourly(String title) {
        java.util.List<String[]> fields = new java.util.ArrayList<>();
        String description = null;
        synchronized (LOCK) {
            fields.add(new String[]{"Blocks seen", String.valueOf(hourTotal), "true"});
            fields.add(new String[]{"Session", (System.currentTimeMillis() - START) / 60_000L + " min", "true"});
            if (Config.RECAP_STATS.getAsBoolean()) {
                if (!hourRarity.isEmpty()) fields.add(new String[]{"By rarity", join(hourRarity), "false"});
                if (!hourVariant.isEmpty()) fields.add(new String[]{"By variant", join(hourVariant), "false"});
            }
            if (Config.RECAP_DIAG.getAsBoolean()) description = diagnostic();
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
            winSupportBlocked.clear();
            winSilent = 0;
            winUnrec.clear();
        }
        postRecap(title, description, fields);
    }

    /** Ce que le mod a vu pendant la fenêtre, et la raison probable quand 0 bloc est compté. Appelé sous LOCK. */
    private static String diagnostic() {
        StringBuilder d = new StringBuilder("*Diagnostics*: ");
        d.append(winScans).append(" scans, texts read (max) ").append(winMaxLines)
                .append(", blocks recognised (max) ").append(winMaxBlocks)
                .append(" of which ").append(winMaxInCorridor).append(" in the corridor\n");
        d.append("Block id detected (max in one scan): ").append(winMaxWithId).append("/").append(winMaxIdTotal).append("\n");
        if (!winSupports.isEmpty()) {
            java.util.List<Map.Entry<String, Integer>> sup = new java.util.ArrayList<>(winSupports.entrySet());
            sup.sort((a, b) -> b.getValue() - a.getValue());
            d.append("Support blocks seen (what the blocks stand on): ").append(String.join(", ", sup.stream().limit(8)
                    .map(e -> e.getKey() + " x" + e.getValue()).toList())).append("\n");
        }
        d.append("Blacklist (seen but not sent): ").append(winBlacklistedTotal);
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
            if (shown < sorted.size()) d.append(", +").append(sorted.size() - shown).append(" other names");
            d.append(")");
        }
        if (winSilent > 0) d.append("\nNo message (money rule): ").append(winSilent);
        if (!winSupportBlocked.isEmpty()) {
            java.util.List<Map.Entry<String, Integer>> sb2 = new java.util.ArrayList<>(winSupportBlocked.entrySet());
            sb2.sort((a, b) -> b.getValue() - a.getValue());
            d.append("\nRefused because of the support block: ").append(sb2.stream().mapToInt(Map.Entry::getValue).sum()).append(" (")
                    .append(String.join(", ", sb2.stream().limit(3).map(e -> e.getKey() + " x" + e.getValue()).toList())).append(")");
        }
        if (!winRescued.isEmpty()) {
            java.util.List<Map.Entry<String, Integer>> resc = new java.util.ArrayList<>(winRescued.entrySet());
            resc.sort((a, b) -> b.getValue() - a.getValue());
            int total = resc.stream().mapToInt(Map.Entry::getValue).sum();
            d.append("\nRescued from the blacklist by the whitelist: ").append(total).append(" (")
                    .append(String.join(", ", resc.stream().limit(6).map(e -> e.getKey() + " x" + e.getValue()).toList()))
                    .append(")");
        }
        if (winMaxUnrec > 0) {
            d.append("\nNot recognised in the corridor (max in one scan): ").append(winMaxUnrec);
            if (!winUnrec.isEmpty()) d.append("\n```").append(String.join("\n", winUnrec)).append("```");
        }
        if (lastPlayers >= 0) d.append("\nPlayers online (tab list, you included): ").append(lastPlayers);
        d.append("\nPlayer goal: ").append(Config.PLAYER_THRESHOLD.getAsInt())
                .append(Config.PLAYER_AUTO.getAsBoolean() ? " (automatic" + (autoNote != null ? ", last: " + autoNote : "") + ")" : " (manual)");
        if (Storm.active()) d.append("\nRainbow storm: active");
        if (lastHoloSample != null) d.append("\nPlayer hologram (behind you): ").append(lastHoloSample);
        if (winSample != null && winMaxBlocks == 0) d.append("\nTexts read (examples):\n```").append(winSample).append("```");
        if (hourTotal == 0) {
            d.append("\nHint: ");
            if (winScans == 0) d.append("no scan, you were not in a world or the mod is not running.");
            else if (winMaxLines == 0) d.append("no text read, the holograms cannot be read by the mod (or are out of range). Send logs/latest.log.");
            else if (winMaxBlocks == 0) d.append("texts are read but no block is recognised, the text format differs from what the mod expects.");
            else if (winMaxInCorridor == 0) d.append("blocks are recognised but none in the corridor: check your distance (min/max) and your heading.");
            else if (winBlacklistedTotal > 0) d.append("everything that went through the corridor was in your blacklist.");
            else d.append("blocks were in the corridor but already counted before this window.");
        }
        return d.toString();
    }

    /**
     * Récap "luck" : part de blocs avec une variante (Golden / Diamond / Rainbow) du jour,
     * comparée à la moyenne des jours précédents.
     */
    private static void sendDaily(String date, boolean partial) {
        java.util.List<String[]> fields = new java.util.ArrayList<>();
        synchronized (LOCK) {
            Map<String, Integer> rar = data.days.get(date);
            Map<String, Integer> var = data.variants.get(date);
            if (rar == null || rar.isEmpty()) return;
            if (!partial) data.lastDailySent = date;
            if (!Config.RECAP_LUCK.getAsBoolean()) return;
            int total = sum(rar);
            int special = special(var);
            double share = total == 0 ? 0 : 100.0 * special / total;

            int hTotal = 0, hSpecial = 0;
            for (Map.Entry<String, Map<String, Integer>> e : data.days.entrySet()) {
                if (e.getKey().equals(date)) continue;
                hTotal += sum(e.getValue());
                hSpecial += special(data.variants.get(e.getKey()));
            }
            fields.add(new String[]{"Blocks seen", String.valueOf(total), "true"});
            fields.add(new String[]{"With variant", special + " (" + String.format(Locale.ROOT, "%.1f", share) + " %)", "true"});
            if (hTotal >= 50 && hSpecial > 0) {
                double baseline = 100.0 * hSpecial / hTotal;
                fields.add(new String[]{"Previous average", String.format(Locale.ROOT, "%.1f", baseline) + " %", "true"});
                fields.add(new String[]{"Luck", "x" + String.format(Locale.ROOT, "%.2f", share / baseline), "true"});
            } else {
                fields.add(new String[]{"Luck", "not enough history (~50 blocks needed on previous days)", "false"});
            }
            if (Config.RECAP_STATS.getAsBoolean()) {
                fields.add(new String[]{"By rarity", join(rar), "false"});
                if (var != null) fields.add(new String[]{"By variant", join(var), "false"});
            }
        }
        postRecap("Luck " + date + (partial ? " (so far)" : ""), null, fields);
    }

    /**
     * Probabilité observée de chaque rareté sur tout l'historique : les blocs que tu veux + ceux de la blacklist.
     * Les blocs refusés à cause de leur bloc support n'y sont PAS comptés (depuis la 2.6.0).
     */
    private static void sendProbabilities(String title) {
        if (!Config.RECAP_PROBS.getAsBoolean()) return;
        java.util.List<String[]> fields = new java.util.ArrayList<>();
        StringBuilder desc = new StringBuilder();
        synchronized (LOCK) {
            Map<String, Integer> total = new TreeMap<>();
            for (Map<String, Integer> day : data.allRarity.values()) {
                for (Map.Entry<String, Integer> e : day.entrySet()) total.merge(e.getKey(), e.getValue(), Integer::sum);
            }
            int all = sum(total);
            if (all == 0) return;

            java.util.List<Map.Entry<String, Integer>> sorted = new java.util.ArrayList<>(total.entrySet());
            sorted.sort((a, b) -> b.getValue() - a.getValue());

            fields.add(new String[]{"Total blocks seen", String.valueOf(all), "true"});
            fields.add(new String[]{"Days", String.valueOf(data.allRarity.size()), "true"});
            for (Map.Entry<String, Integer> e : sorted) {
                desc.append("**").append(e.getKey()).append("** : ").append(e.getValue()).append(" (")
                        .append(String.format(Locale.ROOT, "%.2f", 100.0 * e.getValue() / all)).append(" %)\n");
            }
            if (all < 200) desc.append("*Little data: these percentages are not reliable yet.*");
        }
        postRecap(title, desc.toString(), fields);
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
            BlockScan.LOGGER.warn("[BlockScan] cannot save: {}", e.getMessage());
        }
    }

    /** Envoie un récap : "<ping> Récap STATS" + embed. Le ping n'est mis qu'une fois par série de récaps. */
    private static void postRecap(String title, String description, java.util.List<String[]> fields) {
        boolean mention = Config.PING_RECAPS.getAsBoolean() && !recapPinged;
        if (mention) recapPinged = true;
        Discord.sendNow(Discord.recapPayload(title, description, fields, mention));
    }
}
