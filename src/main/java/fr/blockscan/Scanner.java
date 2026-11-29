package fr.blockscan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Lit les hologrammes (entités avec un nom affiché) dans un couloir devant le joueur, regroupe les lignes
 * empilées (ou une entité multi-lignes), puis reconnaît : [variante] nom / rareté / "$X/s" / "$prix".
 */
@EventBusSubscriber(modid = BlockScan.MODID, value = Dist.CLIENT)
public class Scanner {
    private static final Pattern INCOME = Pattern.compile("\\$\\s*[\\d.,]+\\s*[KMBTQkmbtq]?\\s*/\\s*[sS]\\b");
    private static final Pattern MONEY = Pattern.compile("\\$\\s*[\\d.,]+\\s*[KMBTQkmbtq]?");
    // Un bloc = une entité : compté une seule fois tant qu'il existe, puis oublié quand il disparaît.
    private static final Set<String> SEEN = new HashSet<>();
    private static final Set<String> SEEN_BLACK = new HashSet<>(); // blocs de la blacklist, comptés à part (jamais envoyés)
    private static int tick = 0;

    record Line(int id, double x, double y, double z, String text) {}

    record Parsed(int id, String variant, String base, String rarity, String income, String price,
                  double x, double y, double z, String blockId, List<String> support) {
        String fullName() { return variant.equals("Base") ? base : variant + " " + base; }
        Parsed withBlock(String b) { return new Parsed(id, variant, base, rarity, income, price, x, y, z, b, support); }
        Parsed withSupport(List<String> s) { return new Parsed(id, variant, base, rarity, income, price, x, y, z, blockId, s); }
    }

    /** Une entité autour de toi : sa position, le bloc qu'elle montre (peut être null) et son type (debug). */
    record Ent(double x, double y, double z, String blockId, String type) {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        // Les touches ne sont pas transmises au jeu quand un écran est ouvert : pas besoin de le vérifier.
        while (Keys.OPEN_BLOCKS.get().consumeClick()) {
            mc.gui.setScreen(BlockScan.blocksMenu(null));
        }
        while (Keys.OPEN_MENU.get().consumeClick()) {
            mc.gui.setScreen(BlockScan.menu(null));
        }
        while (Keys.TOGGLE_PLAYERS.get().consumeClick()) Players.toggle(mc);
        while (Keys.SYNC_GOAL.get().consumeClick()) Players.syncGoalNow(mc);
        while (Keys.TOGGLE_AUTO.get().consumeClick()) Players.toggleAuto(mc);
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            Players.reset();
            return;
        }
        tick++;
        if (tick % 20 == 0) Players.check(mc); // nombre de joueurs : 1 fois par seconde
        if (tick % 10 != 0) return;            // scan des blocs : 2 fois par seconde

        double px = player.getX(), pz = player.getZ();
        double yaw = Math.toRadians(player.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw); // devant toi (à plat)
        double rx = Math.cos(yaw), rz = Math.sin(yaw);  // ta droite (à plat)
        double minD = Config.MIN_DISTANCE.getAsInt();
        double maxD = Config.MAX_DISTANCE.getAsInt();
        double halfW = Config.CORRIDOR_WIDTH.getAsInt() / 2.0;
        double reach = maxD + 4;
        boolean dump = Config.DEBUG_DUMP.getAsBoolean() && tick % 100 == 0;
        List<Ent> ents = new ArrayList<>();

        // On ne regarde que ce qui est dans un rayon horizontal (la hauteur est illimitée).
        List<Line> lines = new ArrayList<>();
        List<Line> singles = new ArrayList<>();
        List<List<Line>> groups = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) {
            double dx = e.getX() - px, dz = e.getZ() - pz;
            if (dx * dx + dz * dz > reach * reach) continue;
            String bid = BlockIds.of(e);
            if (bid != null || dump) ents.add(new Ent(e.getX(), e.getY(), e.getZ(), bid, dump ? BlockIds.typeOf(e) : ""));
            String text = Texts.of(e);
            if (text == null || text.isBlank()) continue;
            if (text.indexOf('\n') >= 0) {
                // Une seule entité avec plusieurs lignes : c'est déjà un groupe complet, de haut en bas
                List<Line> g = new ArrayList<>();
                for (String part : text.split("\n")) {
                    if (!part.isBlank()) g.add(new Line(e.getId(), e.getX(), e.getY(), e.getZ(), part.trim()));
                }
                if (!g.isEmpty()) {
                    groups.add(g);
                    lines.addAll(g);
                }
            } else {
                Line l = new Line(e.getId(), e.getX(), e.getY(), e.getZ(), text.trim());
                singles.add(l);
                lines.add(l);
            }
        }
        groups.addAll(group(singles));
        groups.removeIf(Scanner::ignoredText); // leaderboards, panneaux...

        // Nombre de joueurs lu sur un hologramme situé derrière toi
        readPlayersHologram(groups, px, pz, fx, fz, rx, rz);

        List<Parsed> blocks = new ArrayList<>();
        List<List<Line>> unparsed = new ArrayList<>();
        for (List<Line> g : groups) {
            Parsed p = parse(g);
            if (p != null) blocks.add(p);
            else if (looksLikeBlock(g)) unparsed.add(g);
        }

        // Bloc (entité) juste sous chaque hologramme
        int withId = 0;
        for (int i = 0; i < blocks.size(); i++) {
            Parsed bp = blocks.get(i);
            Ent be = nearestBlock(bp, ents);
            if (be != null) {
                bp = bp.withBlock(be.blockId);
                withId++;
            }
            // Blocs du monde sous le bloc (le support : laine, béton...) : depuis l'entité si on l'a, sinon depuis le texte
            double sx = be != null ? be.x : bp.x, sy = be != null ? be.y : bp.y, sz = be != null ? be.z : bp.z;
            List<String> sup = blocksUnder(level, sx, sy, sz);          // sous l'entité du bloc, sinon...
            if (sup.isEmpty() && be != null) sup = blocksUnder(level, bp.x, bp.y, bp.z); // ...sous le texte
            bp = bp.withSupport(sup); // le 1er élément est le bloc support (sur lequel il est posé)
            blocks.set(i, bp);
            if (dump) logEntitiesUnder(bp, ents);
        }
        Recap.ids(withId, blocks.size());

        // Rien de reconnu : on garde un échantillon brut des textes pour le récap Discord
        if (blocks.isEmpty() && !lines.isEmpty()) Recap.sample(describe(groups, lines));

        if (dump) {
            BlockScan.LOGGER.info("[BlockScan] {} lignes de texte, {} blocs reconnus (cap {} deg) :", lines.size(), blocks.size(),
                    fmt(player.getYRot()));
            for (Line l : lines) BlockScan.LOGGER.info("  texte id={} ({}, {}, {}) \"{}\"", l.id, fmt(l.x), fmt(l.y), fmt(l.z), esc(l.text));
        }

        Set<String> current = new HashSet<>();
        int inCorr = 0;
        for (Parsed p : blocks) {
            double dx = p.x - px, dz = p.z - pz;
            double forward = dx * fx + dz * fz;
            double lateral = dx * rx + dz * rz;
            boolean inCorridor = forward >= minD && forward <= maxD && Math.abs(lateral) <= halfW;
            if (inCorridor) inCorr++;
            if (dump) {
                BlockScan.LOGGER.info("  bloc {} | {} | {} | {} | id={} | support={} | devant={} cote={} -> {}", p.fullName(), p.rarity, p.income, p.price, p.blockId, p.support,
                        fmt(forward), fmt(lateral), (inCorridor ? "DANS le couloir" : "hors couloir") + (ignored(p) ? " [blacklist]" : ""));
            }

            String key = p.id + "|" + p.fullName() + "|" + p.rarity;
            current.add(key);
            if (!inCorridor) continue;
            if (SEEN.contains(key) || SEEN_BLACK.contains(key)) continue;
            Decision dec = decide(p);
            if (!dec.send()) {
                SEEN_BLACK.add(key);
                if (dec.bySupport()) Recap.recordSupportBlocked(p, dec.reason()); // refusé à cause du bloc support
                else Recap.recordBlacklisted(p); // vu, compté dans le diagnostic, mais jamais envoyé
                continue;
            }
            if (dec.rescued()) Recap.recordRescued(dec.rescueBy()); // la blacklist le voulait, une whitelist l'a sauvé : on le note
            SEEN.add(key);
            Recap.record(p);
            Discord.enqueueBlock(p, dec.ping(), dec.reason());
        }
        SEEN.retainAll(current);       // oublie les blocs qui ont disparu
        SEEN_BLACK.retainAll(current);

        // Groupes de texte avec un "$" que le mod n'a pas su lire, dans le couloir
        int unrec = 0;
        List<String> unrecSamples = new ArrayList<>();
        for (List<Line> g : unparsed) {
            Line ref = g.get(0);
            double dx = ref.x - px, dz = ref.z - pz;
            double forward = dx * fx + dz * fz;
            double lateral = dx * rx + dz * rz;
            if (forward >= minD && forward <= maxD && Math.abs(lateral) <= halfW) {
                unrec++;
                String d = describeGroup(g);
                if (unrecSamples.size() < 3) unrecSamples.add(d);
                if (dump) BlockScan.LOGGER.info("  NON RECONNU devant={} cote={} : {}", fmt(forward), fmt(lateral), d);
            }
        }
        Recap.unrecognized(unrec, unrecSamples);
        Recap.scan(lines.size(), blocks.size(), inCorr);
    }

    /** Regroupe les lignes empilées verticalement au même (x, z), triées de haut en bas. */
    private static List<List<Line>> group(List<Line> lines) {
        List<Line> sorted = new ArrayList<>(lines);
        sorted.sort(Comparator.comparingDouble((Line l) -> l.x).thenComparingDouble(l -> l.z)
                .thenComparingDouble(l -> -l.y));
        List<List<Line>> groups = new ArrayList<>();
        for (Line l : sorted) {
            List<Line> target = null;
            for (List<Line> g : groups) {
                Line last = g.get(g.size() - 1);
                if (Math.abs(last.x - l.x) < 0.5 && Math.abs(last.z - l.z) < 0.5
                        && last.y - l.y > 0.02 && last.y - l.y < 0.9) {
                    target = g;
                    break;
                }
            }
            if (target == null) {
                target = new ArrayList<>();
                groups.add(target);
            }
            target.add(l);
        }
        return groups;
    }

    /**
     * Reconnaît un bloc. Tolère : lignes empilées ("Mythic" puis "$2.4K/s"), tout sur une ligne
     * ("Rainbow Lodestone Mythic $2.4K/s"), symboles autour des mots, prix sur la même ligne ou la suivante.
     */
    private static Parsed parse(List<Line> g) {
        int inc = -1;
        Matcher m = null;
        for (int i = 0; i < g.size(); i++) {
            Matcher mm = INCOME.matcher(g.get(i).text);
            if (mm.find()) { inc = i; m = mm; break; }
        }
        if (inc < 0) return null;

        String line = g.get(inc).text;
        String before = line.substring(0, m.start()).trim();
        String income = m.group().replaceAll("\\s+", "");
        String after = line.substring(m.end()).trim();

        String rarity;
        List<String> nameLines = new ArrayList<>();
        if (before.isEmpty()) {
            if (inc < 1) return null;
            rarity = g.get(inc - 1).text;            // la ligne juste avant le revenu
            for (int i = 0; i < inc - 1; i++) nameLines.add(g.get(i).text);
        } else {
            for (int i = 0; i < inc; i++) nameLines.add(g.get(i).text);
            int sp = before.lastIndexOf(' ');
            if (sp < 0) {
                rarity = before;                     // seulement la rareté avant le revenu
            } else {
                rarity = before.substring(sp + 1);   // dernier mot avant le revenu
                nameLines.add(before.substring(0, sp));
            }
        }
        rarity = tidy(rarity);
        List<String> names = new ArrayList<>();
        for (String n : nameLines) {
            String t = tidy(n);
            if (!t.isEmpty()) names.add(t);
        }
        if (rarity.isEmpty() || names.isEmpty()) return null;

        // Variante (Golden, Diamond, Rainbow), sinon "Base".
        // 1) Ligne à part : la 1re ligne est exactement une variante et il reste un nom en dessous.
        // 2) Sinon, 1er mot du nom, sauf si le reste n'est qu'un mot générique ("Diamond Block" reste un bloc Base).
        String variant = "Base";
        String base;
        String firstVariant = variantOf(names.get(0));
        if (names.size() >= 2 && firstVariant != null) {
            variant = firstVariant;
            base = String.join(" ", names.subList(1, names.size()));
        } else {
            String full = String.join(" ", names);
            base = full;
            int sp = full.indexOf(' ');
            if (sp > 0) {
                String fv = variantOf(full.substring(0, sp));
                String rest = full.substring(sp + 1).trim();
                if (fv != null && !GENERIC_SUFFIX.contains(rest.toLowerCase(Locale.ROOT))) {
                    variant = fv;
                    base = rest;
                }
            }
        }

        String price = "?";
        Matcher pm = MONEY.matcher(after);
        if (pm.find()) {
            price = pm.group().replaceAll("\\s+", "");
        } else {
            for (int i = inc + 1; i < g.size(); i++) {
                String t = g.get(i).text;
                Matcher pm2 = MONEY.matcher(t);
                if (pm2.find() && !INCOME.matcher(t).find()) { price = pm2.group().replaceAll("\\s+", ""); break; }
            }
        }
        Line ref = g.get(0);
        return new Parsed(ref.id, variant, base, rarity, income, price, ref.x, ref.y, ref.z, null, List.of());
    }

    private static final Set<String> GENERIC_SUFFIX = Set.of("block", "ore", "bricks", "brick", "plank", "planks", "log", "stone");

    /** Renvoie la variante (avec la casse de la config) si le mot en est une, sinon null. */
    private static String variantOf(String word) {
        for (String v : Config.VARIANTS.get()) if (!v.isBlank() && v.equalsIgnoreCase(word)) return v;
        return null;
    }

    private static String joinLines(List<Line> g, int from, int to) {
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < to && i < g.size(); i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(g.get(i).text);
        }
        return sb.toString();
    }

    /** Garde lettres, chiffres, espaces, apostrophe, point et tiret : enlève les symboles décoratifs. */
    private static String tidy(String s) {
        return s.replaceAll("[^\\p{L}\\p{N} '.\\-]", " ").replaceAll("\\s+", " ").trim();
    }

    /** Entrées activées d'une liste (celles mises sur OFF avec le bouton du menu sont ignorées). */
    private static List<String> enabledEntries(String listName, List<? extends String> entries) {
        List<String> out = new ArrayList<>();
        for (String raw : entries) {
            String e = raw.trim();
            if (!e.isEmpty() && !Toggles.isDisabled(listName, e)) out.add(e);
        }
        return out;
    }

    /** Le bloc sur lequel il est posé (le premier bloc non vide sous lui), ou null si on n'en a pas trouvé. */
    private static String immediateSupport(Parsed p) {
        return p.support == null || p.support.isEmpty() ? null : p.support.get(0);
    }

    /**
     * Filtres sur le bloc support. null = le bloc passe, sinon la raison du refus :
     * - blacklist support : posé sur l'un de ces blocs -> aucune notification ;
     * - blocs support (si la liste n'est pas vide) : il faut être posé sur l'un d'eux, sinon rien.
     */
    private static String supportBlockedBy(Parsed p) {
        String on = immediateSupport(p);
        if (on != null) {
            for (String d : enabledEntries("supportBlacklist", Config.SUPPORT_BLACKLIST.get())) {
                if (sameName(on, d)) return "Posé sur un bloc de la blacklist support (" + d + ")";
            }
        }
        List<String> allow = enabledEntries("support", Config.SUPPORT_BLOCKS.get());
        if (allow.isEmpty()) return null;
        if (on == null) return "Aucun bloc support trouvé (la liste des blocs support n'est pas vide)";
        for (String a : allow) if (sameName(on, a)) return null;
        return "Pas posé sur un bloc support de la liste (posé sur " + on + ")";
    }

    /**
     * Les blocs du monde dans la colonne du bloc, de supportAbove au-dessus à supportBelow en dessous
     * (sans doublons, du haut vers le bas). Le 1er est le bloc support : le premier bloc non vide sous le bloc scanné.
     */
    private static List<String> blocksUnder(ClientLevel level, double x, double y, double z) {
        List<String> out = new ArrayList<>();
        try {
            int bx = Mth.floor(x), bz = Mth.floor(z), y0 = Mth.floor(y);
            int up = Config.SUPPORT_ABOVE.getAsInt(), down = Config.SUPPORT_BELOW.getAsInt();
            for (int by = y0 + up; by >= y0 - down && out.size() < 8; by--) {
                BlockState st = level.getBlockState(new BlockPos(bx, by, bz));
                if (st.isAir()) continue;
                String id = String.valueOf(BuiltInRegistries.BLOCK.getKey(st.getBlock()));
                if (id.startsWith("minecraft:")) id = id.substring("minecraft:".length());
                if (!out.contains(id)) out.add(id);
            }
        } catch (Throwable ignored) {
            // chunk non chargé ou API différente : pas de support détecté
        }
        return out;
    }

    /** Décision pour un bloc : envoyé ou non, avec ping ou non, et la raison (affichée dans le message Discord). */
    record Decision(boolean send, boolean ping, String reason, boolean rescued, String rescueBy, boolean bySupport) {}

    /**
     * Règles :
     * 1) Blacklist / whitelist : un bloc blacklisté est bloqué, SAUF si la whitelist le contourne (nom, id, seuil d'argent).
     *    La priorité s'inverse avec blacklistOverridesWhitelist (ON = la blacklist l'emporte).
     * 2) Filtres de bloc support (en plus) : blacklist support, et liste des blocs support si elle n'est pas vide.
     * Un bloc de la whitelist ping selon pingEveryoneOnWhitelist.
     */
    static Decision decide(Parsed p) {
        String wlEntry = matchingEntry("whitelist", Config.WHITELIST.get(), p);
        boolean blacklisted = matches("blacklist", Config.BLACKLIST.get(), p);
        boolean blacklistWins = Config.BLACKLIST_WINS.getAsBoolean();
        if (blacklisted && (wlEntry == null || blacklistWins)) {
            return new Decision(false, false, "Blacklist", false, null, false);
        }
        String refused = supportBlockedBy(p);
        if (refused != null) return new Decision(false, false, refused, false, null, true);

        boolean rescued = blacklisted; // ici : blacklisté, mais la whitelist l'emporte
        String on = immediateSupport(p);
        String reason = rescued ? "Blacklist contournée par la whitelist (" + wlEntry + ")"
                : wlEntry != null ? "Whitelist (" + wlEntry + ")"
                : "Nouveau bloc";
        if (on != null && !enabledEntries("support", Config.SUPPORT_BLOCKS.get()).isEmpty()) reason += " — posé sur " + on;
        return new Decision(true, wlEntry != null, reason, rescued, rescued ? "whitelist:" + wlEntry : null, false);
    }

    static boolean ignored(Parsed p) {
        return !decide(p).send();
    }

    /** Renvoie l'entrée de la liste qui correspond au bloc (pour savoir laquelle), ou null. */
    private static String matchingEntry(String listName, List<? extends String> entries, Parsed p) {
        for (String raw : entries) {
            String e = raw.trim();
            if (e.isEmpty() || Toggles.isDisabled(listName, e)) continue; // désactivée dans le menu
            int i = e.indexOf(':');
            boolean plainId = e.regionMatches(true, 0, "minecraft:", 0, 10); // "minecraft:black_wool" = entrée simple
            if (i > 0 && !plainId) {
                String key = e.substring(0, i).trim();
                String val = e.substring(i + 1).trim();
                if (key.equals("$") || key.equalsIgnoreCase("price")) {
                    // "$:500K" = revenu d'au moins 500K/s ; "price:1M" = prix d'au moins 1M
                    double min = parseMoney(val);
                    double have = parseMoney(key.equals("$") ? p.income : p.price);
                    if (min >= 0 && have >= min) return e;
                    continue;
                }
                if (key.equalsIgnoreCase("block") || key.equalsIgnoreCase("id")) {
                    if (sameName(p.blockId, val)) return e; // "block:black_wool"
                    continue;
                }
                if (key.equalsIgnoreCase("rarity")) {
                    if (p.rarity.equalsIgnoreCase(val)) return e;
                } else if (key.equalsIgnoreCase(p.variant)
                        && (val.equals("*") || sameName(p.base, val) || sameName(p.blockId, val))) {
                    return e;
                }
            } else if (sameName(p.base, e) || sameName(p.blockId, e)) {
                return e; // nom affiché ("Black Wool") ou id du bloc ("black_wool")
            }
        }
        return null;
    }

    private static boolean matches(String listName, List<? extends String> entries, Parsed p) {
        return matchingEntry(listName, entries, p) != null;
    }

    /** Compare deux noms sans tenir compte de la casse, de "minecraft:", des espaces, "_" et "-". */
    private static boolean sameName(String a, String b) {
        return a != null && b != null && norm(a).equals(norm(b));
    }

    private static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replace("minecraft:", "").replaceAll("[_\\s-]+", "");
    }

    /** Le bloc (entité) le plus proche juste sous le texte : à moins d'un bloc à l'horizontale, en dessous. */
    private static Ent nearestBlock(Parsed p, List<Ent> ents) {
        Ent best = null;
        double bestD = Double.MAX_VALUE;
        for (Ent e : ents) {
            if (e.blockId == null) continue;
            double dx = e.x - p.x, dz = e.z - p.z;
            if (dx * dx + dz * dz > 1.0) continue;
            double dy = p.y - e.y;
            if (dy < -0.5 || dy > 8) continue;
            double d = dx * dx + dz * dz + dy * dy;
            if (d < bestD) { bestD = d; best = e; }
        }
        return best;
    }

    /** Debug : toutes les entités autour de l'hologramme, avec leur type, pour voir ce que le serveur utilise. */
    private static void logEntitiesUnder(Parsed p, List<Ent> ents) {
        for (Ent e : ents) {
            double dx = e.x - p.x, dz = e.z - p.z;
            if (dx * dx + dz * dz > 2.25) continue;
            double dy = e.y - p.y;
            if (dy > 1 || dy < -9) continue;
            BlockScan.LOGGER.info("    sous {} : entite {} dx={} dy={} dz={} bloc={}", p.fullName(), e.type, fmt(dx), fmt(dy), fmt(dz), e.blockId);
        }
    }

    private static final Pattern MONEY_VALUE = Pattern.compile("^(\\d+(?:\\.\\d+)?)([KMBTQ]?)$");

    /** Transforme "$2.4K/s", "500K", "1.3T"... en nombre. Renvoie -1 si illisible. */
    static double parseMoney(String s) {
        if (s == null) return -1;
        String t = s.trim().toUpperCase(Locale.ROOT).replace("$", "").replace(",", "").replace(" ", "");
        if (t.endsWith("/S")) t = t.substring(0, t.length() - 2);
        Matcher m = MONEY_VALUE.matcher(t);
        if (!m.matches()) return -1;
        double v = Double.parseDouble(m.group(1));
        switch (m.group(2)) {
            case "K" -> v *= 1e3;
            case "M" -> v *= 1e6;
            case "B" -> v *= 1e9;
            case "T" -> v *= 1e12;
            case "Q" -> v *= 1e15;
            default -> { }
        }
        return v;
    }

    /** Groupe de texte à ne jamais lire (leaderboard...) : un des mots de ignoreTexts apparaît (mot entier). */
    private static boolean ignoredText(List<Line> g) {
        for (String raw : Config.IGNORE_TEXTS.get()) {
            if (raw.isBlank()) continue;
            Pattern pt = Pattern.compile("\\b" + Pattern.quote(raw.trim()) + "\\b", Pattern.CASE_INSENSITIVE);
            for (Line l : g) if (pt.matcher(l.text).find()) return true;
        }
        return false;
    }

    /**
     * Lit les textes situés entre minBehind et maxBehind blocs derrière toi (l'hologramme "Playercount Goal") :
     * ils servent à la touche F9 et à l'objectif automatique.
     */
    private static void readPlayersHologram(List<List<Line>> groups, double px, double pz,
                                            double fx, double fz, double rx, double rz) {
        double minB = Config.PLAYER_HOLO_MIN.getAsInt();
        double maxB = Config.PLAYER_HOLO_MAX.getAsInt();
        double halfW = Config.PLAYER_HOLO_WIDTH.getAsInt() / 2.0;
        List<String> texts = new ArrayList<>();
        for (List<Line> g : groups) {
            Line ref = g.get(0);
            double dx = ref.x - px, dz = ref.z - pz;
            double forward = dx * fx + dz * fz;   // négatif = derrière toi
            double lateral = dx * rx + dz * rz;
            if (forward > -minB || forward < -maxB || Math.abs(lateral) > halfW) continue;
            StringBuilder sb = new StringBuilder();
            for (Line l : g) {
                if (sb.length() > 0) sb.append(" / ");
                sb.append(l.text);
            }
            if (Players.looksLikeGoal(sb.toString())) texts.add(sb.toString()); // UNIQUEMENT l'hologramme d'objectif
        }
        Players.setZoneTexts(texts);

        // Pour le diagnostic du récap : ce que le mod lit derrière toi
        String sample = null;
        if (!texts.isEmpty()) {
            sample = esc(String.join(" || ", texts));
            if (sample.length() > 260) sample = sample.substring(0, 260);
        }
        Recap.setHoloSample(sample);
        Players.autoGoal(); // objectif automatique (si activé)
    }

    /** Un groupe d'au moins 2 lignes avec un "$" : ça ressemble à un bloc (ça exclut les prix isolés des socles). */
    private static boolean looksLikeBlock(List<Line> g) {
        if (g.size() < 2 || g.size() > 8) return false;
        for (Line l : g) if (l.text.indexOf('$') >= 0) return true;
        return false;
    }

    private static String describeGroup(List<Line> g) {
        List<String> parts = new ArrayList<>();
        for (Line l : g) parts.add(esc(l.text));
        return "[" + String.join(" / ", parts) + "]";
    }

    /** Montre les textes bruts (caractères spéciaux visibles) : pour comprendre pourquoi rien n'est reconnu. */
    private static String describe(List<List<Line>> groups, List<Line> lines) {
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (List<Line> g : groups) {
            boolean hasMoney = false;
            for (Line l : g) if (l.text.indexOf('$') >= 0) hasMoney = true;
            if (!hasMoney) continue;
            List<String> parts = new ArrayList<>();
            for (Line l : g) parts.add(esc(l.text));
            sb.append('[').append(String.join(" / ", parts)).append("] ");
            if (++shown >= 3) break;
        }
        if (shown == 0) {
            for (int i = 0; i < Math.min(8, lines.size()); i++) sb.append('[').append(esc(lines.get(i).text)).append("] ");
        }
        return sb.length() > 700 ? sb.substring(0, 700) : sb.toString();
    }

    private static String esc(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '`') sb.append('\'');
            else if (c < 32 || c > 126) sb.append(String.format("\\u%04x", (int) c));
            else sb.append(c);
        }
        return sb.toString();
    }

    private static String fmt(double d) { return String.format(Locale.ROOT, "%.1f", d); }
}
