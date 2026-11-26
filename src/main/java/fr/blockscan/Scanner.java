package fr.blockscan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Lit les hologrammes (entités avec un nom affiché) autour du joueur, regroupe les lignes
 * empilées, puis reconnaît : [variante] nom / rareté / "$X/s" / "$prix".
 */
@EventBusSubscriber(modid = BlockScan.MODID, value = Dist.CLIENT)
public class Scanner {
    private static final Pattern INCOME = Pattern.compile("^\\$[\\d.,]+\\s?[KMBTQkmbtq]?\\s*/\\s*s$");
    // Blocs déjà comptés. Un bloc = une entité : compté une seule fois tant qu'il existe, puis oublié quand il disparaît.
    private static final Set<String> SEEN = new HashSet<>();
    private static int tick = 0;

    record Line(int id, double x, double y, double z, String text) {}

    record Parsed(int id, String variant, String base, String rarity, String income, String price,
                  double x, double y, double z) {
        String fullName() { return variant.equals("Base") ? base : variant + " " + base; }
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) return;
        if (++tick % 10 != 0) return; // 2 scans par seconde

        double range = Config.RANGE.getAsInt();
        List<Line> lines = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) {
            if (e.distanceToSqr(player) > range * range) continue;
            String text = Texts.of(e);
            if (text == null || text.isBlank()) continue;
            lines.add(new Line(e.getId(), e.getX(), e.getY(), e.getZ(), text.trim()));
        }

        if (Config.DEBUG_DUMP.getAsBoolean() && tick % 100 == 0) {
            BlockScan.LOGGER.info("[BlockScan] {} lignes de texte autour de toi :", lines.size());
            for (Line l : lines) BlockScan.LOGGER.info("  id={} ({}, {}, {}) \"{}\"", l.id, fmt(l.x), fmt(l.y), fmt(l.z), l.text);
        }

        Set<String> current = new HashSet<>();
        for (List<Line> group : group(lines)) {
            Parsed p = parse(group);
            if (p == null) continue;
            String key = p.id + "|" + p.fullName() + "|" + p.rarity;
            current.add(key);
            if (SEEN.contains(key)) continue;
            if (!inZone(p.x, p.y, p.z)) continue;
            if (blacklisted(p)) continue;
            SEEN.add(key);
            Recap.record(p);
            boolean alert = isAlert(p);
            if (alert) BlockScan.LOGGER.info("[BlockScan] ALERTE : {} ({}) {}", p.fullName(), p.rarity, p.income);
            if (alert || Config.NOTIFY_ALL.getAsBoolean()) Discord.enqueueBlock(p);
        }
        SEEN.retainAll(current); // oublie les blocs qui ont disparu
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
                if (Math.abs(last.x - l.x) < 0.35 && Math.abs(last.z - l.z) < 0.35
                        && last.y - l.y > 0.05 && last.y - l.y < 0.6) {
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

    private static Parsed parse(List<Line> g) {
        int inc = -1;
        for (int i = 0; i < g.size(); i++) {
            String t = g.get(i).text;
            if (INCOME.matcher(t).matches() || INCOME.matcher(t.replace(" ", "")).matches()) {
                inc = i;
                break;
            }
        }
        if (inc < 1) return null; // il faut au moins une ligne avant le revenu (la rareté)
        String rarity = g.get(inc - 1).text;
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < inc - 1; i++) {
            if (name.length() > 0) name.append(' ');
            name.append(g.get(i).text);
        }
        if (name.length() == 0) return null;

        // Variante = premier mot du nom s'il fait partie de la liste (Golden, Diamond, Rainbow), sinon "Base"
        String full = name.toString().trim();
        String variant = "Base";
        String base = full;
        int sp = full.indexOf(' ');
        if (sp > 0) {
            String first = full.substring(0, sp);
            for (String v : Config.VARIANTS.get()) {
                if (!v.isBlank() && v.equalsIgnoreCase(first)) {
                    variant = v;
                    base = full.substring(sp + 1).trim();
                    break;
                }
            }
        }

        String price = "?";
        if (inc + 1 < g.size() && g.get(inc + 1).text.startsWith("$")) price = g.get(inc + 1).text;
        Line ref = g.get(0);
        return new Parsed(ref.id, variant, base, rarity, g.get(inc).text, price, ref.x, ref.y, ref.z);
    }

    static boolean blacklisted(Parsed p) {
        for (String raw : Config.BLACKLIST.get()) {
            String e = raw.trim();
            if (e.isEmpty()) continue;
            int i = e.indexOf(':');
            if (i > 0) {
                String key = e.substring(0, i).trim();
                String val = e.substring(i + 1).trim();
                if (key.equalsIgnoreCase("rarity")) {
                    if (p.rarity.equalsIgnoreCase(val)) return true;
                } else if (key.equalsIgnoreCase(p.variant) && (val.equals("*") || p.base.equalsIgnoreCase(val))) {
                    return true;
                }
            } else if (p.base.equalsIgnoreCase(e)) {
                return true;
            }
        }
        return false;
    }

    static boolean isAlert(Parsed p) {
        String r = p.rarity.toLowerCase(Locale.ROOT);
        String n = p.fullName().toLowerCase(Locale.ROOT);
        for (String a : Config.ALERT_RARITIES.get()) if (!a.isBlank() && r.contains(a.toLowerCase(Locale.ROOT))) return true;
        for (String a : Config.ALERT_VARIANTS.get()) if (!a.isBlank() && p.variant.equalsIgnoreCase(a.trim())) return true;
        for (String a : Config.ALERT_NAME_CONTAINS.get()) if (!a.isBlank() && n.contains(a.toLowerCase(Locale.ROOT))) return true;
        return false;
    }

    private static boolean inZone(double x, double y, double z) {
        List<? extends String> inc = Config.INCLUDE_BOXES.get();
        if (!inc.isEmpty()) {
            boolean ok = false;
            for (String b : inc) if (inBox(b, x, y, z)) { ok = true; break; }
            if (!ok) return false;
        }
        for (String b : Config.EXCLUDE_BOXES.get()) if (inBox(b, x, y, z)) return false;
        return true;
    }

    private static boolean inBox(String s, double x, double y, double z) {
        try {
            String[] p = s.split(",");
            double[] v = new double[6];
            for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(p[i].trim());
            return x >= Math.min(v[0], v[3]) && x <= Math.max(v[0], v[3])
                    && y >= Math.min(v[1], v[4]) && y <= Math.max(v[1], v[4])
                    && z >= Math.min(v[2], v[5]) && z <= Math.max(v[2], v[5]);
        } catch (Exception ex) {
            return false;
        }
    }

    private static String fmt(double d) { return String.format(Locale.ROOT, "%.1f", d); }
}
