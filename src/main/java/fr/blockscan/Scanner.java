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
 * Lit les hologrammes (entités avec un nom affiché) dans un couloir devant le joueur, regroupe les lignes
 * empilées, puis reconnaît : [variante] nom / rareté / "$X/s" / "$prix".
 */
@EventBusSubscriber(modid = BlockScan.MODID, value = Dist.CLIENT)
public class Scanner {
    private static final Pattern INCOME = Pattern.compile("^\\$[\\d.,]+\\s?[KMBTQkmbtq]?\\s*/\\s*s$");
    // Un bloc = une entité : compté une seule fois tant qu'il existe, puis oublié quand il disparaît.
    private static final Set<String> SEEN = new HashSet<>();
    private static final Set<String> SEEN_BLACK = new HashSet<>(); // blocs de la blacklist, comptés à part (jamais envoyés)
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

        double px = player.getX(), pz = player.getZ();
        double yaw = Math.toRadians(player.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw); // devant toi (à plat)
        double rx = Math.cos(yaw), rz = Math.sin(yaw);  // ta droite (à plat)
        double minD = Config.MIN_DISTANCE.getAsInt();
        double maxD = Config.MAX_DISTANCE.getAsInt();
        double halfW = Config.CORRIDOR_WIDTH.getAsInt() / 2.0;
        double reach = maxD + 4;

        // On ne regarde que ce qui est dans un rayon horizontal (la hauteur est illimitée).
        List<Line> lines = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) {
            double dx = e.getX() - px, dz = e.getZ() - pz;
            if (dx * dx + dz * dz > reach * reach) continue;
            String text = Texts.of(e);
            if (text == null || text.isBlank()) continue;
            lines.add(new Line(e.getId(), e.getX(), e.getY(), e.getZ(), text.trim()));
        }

        List<Parsed> blocks = new ArrayList<>();
        for (List<Line> group : group(lines)) {
            Parsed p = parse(group);
            if (p != null) blocks.add(p);
        }

        boolean dump = Config.DEBUG_DUMP.getAsBoolean() && tick % 100 == 0;
        if (dump) {
            BlockScan.LOGGER.info("[BlockScan] {} lignes de texte, {} blocs reconnus (cap {} deg) :", lines.size(), blocks.size(),
                    fmt(player.getYRot()));
            for (Line l : lines) BlockScan.LOGGER.info("  texte id={} ({}, {}, {}) \"{}\"", l.id, fmt(l.x), fmt(l.y), fmt(l.z), l.text);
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
                BlockScan.LOGGER.info("  bloc {} | {} | {} | {} | devant={} cote={} -> {}", p.fullName(), p.rarity, p.income, p.price,
                        fmt(forward), fmt(lateral), (inCorridor ? "DANS le couloir" : "hors couloir") + (blacklisted(p) ? " [blacklist]" : ""));
            }

            String key = p.id + "|" + p.fullName() + "|" + p.rarity;
            current.add(key);
            if (!inCorridor) continue;
            if (SEEN.contains(key) || SEEN_BLACK.contains(key)) continue;
            if (blacklisted(p)) {
                SEEN_BLACK.add(key);
                Recap.recordBlacklisted(p); // vu, compté dans le diagnostic, mais jamais envoyé
                continue;
            }
            SEEN.add(key);
            Recap.record(p);
            Discord.enqueueBlock(p);
        }
        SEEN.retainAll(current);       // oublie les blocs qui ont disparu
        SEEN_BLACK.retainAll(current);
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

    private static String fmt(double d) { return String.format(Locale.ROOT, "%.1f", d); }
}
