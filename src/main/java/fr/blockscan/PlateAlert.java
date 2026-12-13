package fr.blockscan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Alerte "plus sur la plaque de pression en or" : une fois que tu as été sur la plaque, si tu la quittes plus de ~2 secondes,
 * un message part sur Discord (avec ping si plateAlertPing) et un message s'affiche dans ton chat.
 * Une seule alerte par départ : elle se réarme quand tu reviens sur la plaque.
 */
final class PlateAlert {
    private PlateAlert() {}

    private static final int OFF_CHECKS_BEFORE_ALERT = 4; // 4 vérifications espacées de 0,5 s = 2 secondes
    private static final double HALF_WIDTH = 0.3;         // demi-largeur du joueur : la plaque se déclenche au contact

    private static boolean wasOn = false;
    private static boolean alerted = false;
    private static int offChecks = 0;

    /** Monde quitté, option coupée... : on repart de zéro (aucune alerte tant qu'on n'a pas été sur la plaque). */
    static void reset() {
        wasOn = false;
        alerted = false;
        offChecks = 0;
    }

    /** Appelé 2 fois par seconde. */
    static void check(ClientLevel level, LocalPlayer player) {
        if (!Config.PLATE_ALERT.getAsBoolean()) {
            reset();
            return;
        }
        if (onPlate(level, player)) {
            wasOn = true;
            alerted = false;
            offChecks = 0;
            return;
        }
        if (!wasOn || alerted) return;
        if (++offChecks < OFF_CHECKS_BEFORE_ALERT) return;
        alerted = true;
        BlockScan.LOGGER.info("[BlockScan] no longer on the plate ({})", Config.PLATE_BLOCK.get());
        Players.chat(Minecraft.getInstance(), Component.literal("[BlockScan] You are no longer on the gold pressure plate!"));
        Discord.sendAsync(Discord.ping("You are no longer on the gold pressure plate!", Config.PLATE_PING.getAsBoolean()));
    }

    /** La plaque est dans la case des pieds (ou juste en dessous), sous n'importe quel coin du joueur. */
    private static boolean onPlate(ClientLevel level, LocalPlayer player) {
        try {
            String wanted = norm(Config.PLATE_BLOCK.get());
            int y0 = Mth.floor(player.getY());
            int x1 = Mth.floor(player.getX() - HALF_WIDTH), x2 = Mth.floor(player.getX() + HALF_WIDTH);
            int z1 = Mth.floor(player.getZ() - HALF_WIDTH), z2 = Mth.floor(player.getZ() + HALF_WIDTH);
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    for (int y = y0; y >= y0 - 1; y--) {
                        BlockState st = level.getBlockState(new BlockPos(x, y, z));
                        if (st.isAir()) continue;
                        if (norm(String.valueOf(BuiltInRegistries.BLOCK.getKey(st.getBlock()))).equals(wanted)) return true;
                    }
                }
            }
        } catch (Throwable ignored) {
            // chunk non chargé ou API différente : on considère qu'on n'est pas sur la plaque
        }
        return false;
    }

    private static String norm(String id) {
        String s = id == null ? "" : id.trim().toLowerCase(java.util.Locale.ROOT);
        return s.startsWith("minecraft:") ? s.substring("minecraft:".length()) : s;
    }
}
