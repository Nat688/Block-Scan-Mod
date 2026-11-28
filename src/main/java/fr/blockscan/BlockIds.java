package fr.blockscan;

import java.lang.reflect.Method;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Devine le bloc montré par une entité (bloc qui tombe, objet, casque d'armor stand, BlockDisplay, ItemDisplay). */
final class BlockIds {
    private BlockIds() {}

    /** Identifiant du bloc/objet sans "minecraft:" (ex: black_wool), ou null si l'entité n'en montre pas. */
    static String of(Entity e) {
        try {
            if (e instanceof FallingBlockEntity fb) return ofBlock(fb.getBlockState().getBlock());
            if (e instanceof ItemEntity ie) return ofItem(ie.getItem());
            if (e instanceof Display.BlockDisplay) {
                Object st = find(e, BlockState.class);
                if (st instanceof BlockState bs) return ofBlock(bs.getBlock());
                return null;
            }
            if (e instanceof Display.ItemDisplay) {
                Object st = find(e, ItemStack.class);
                if (st instanceof ItemStack is) return ofItem(is);
                return null;
            }
            if (e instanceof LivingEntity le) { // armor stand avec un bloc sur la tête
                ItemStack head = le.getItemBySlot(EquipmentSlot.HEAD);
                return ofItem(head);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    static String typeOf(Entity e) {
        try {
            return strip(String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())));
        } catch (Throwable t) {
            return "?";
        }
    }

    private static String ofBlock(Block b) {
        String id = strip(String.valueOf(BuiltInRegistries.BLOCK.getKey(b)));
        return id.equals("air") ? null : id;
    }

    private static String ofItem(ItemStack st) {
        if (st == null || st.isEmpty()) return null;
        String id = strip(String.valueOf(BuiltInRegistries.ITEM.getKey(st.getItem())));
        return id.equals("air") ? null : id;
    }

    private static String strip(String s) {
        return s.startsWith("minecraft:") ? s.substring("minecraft:".length()) : s;
    }

    /** Cherche (sans planter) une valeur du type voulu : directement, ou dans un "render state" renvoyé par l'entité. */
    private static Object find(Object o, Class<?> wanted) {
        for (Method m : o.getClass().getDeclaredMethods()) {
            if (m.getParameterCount() != 0) continue;
            Class<?> rt = m.getReturnType();
            try {
                if (wanted.isAssignableFrom(rt)) {
                    m.setAccessible(true);
                    Object v = m.invoke(o);
                    if (v != null) return v;
                } else if (rt.getSimpleName().contains("RenderState") || rt.getSimpleName().contains("Render")) {
                    m.setAccessible(true);
                    Object state = m.invoke(o);
                    if (state == null) continue;
                    for (Method m2 : state.getClass().getDeclaredMethods()) {
                        if (m2.getParameterCount() == 0 && wanted.isAssignableFrom(m2.getReturnType())) {
                            m2.setAccessible(true);
                            Object v = m2.invoke(state);
                            if (v != null) return v;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
