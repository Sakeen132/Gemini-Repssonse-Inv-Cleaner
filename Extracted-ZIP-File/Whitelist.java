package com.example.techminescleaner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Protected items, matched by item id + plain display name (colour/format codes stripped).
 * If two items differ only by colour they count as the same item, which errs on the side of KEEPING.
 * File: config/techmines_cleaner_whitelist.txt, one "item_id<TAB>display name" per line (hand-editable).
 */
final class Whitelist {
    private static final Set<String> KEYS = new LinkedHashSet<>();

    private Whitelist() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("techmines_cleaner_whitelist.txt");
    }

    static String key(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()) + "\t" + s.getHoverName().getString();
    }

    static boolean contains(ItemStack s) {
        return KEYS.contains(key(s));
    }

    static void load() {
        try {
            if (Files.exists(file())) {
                for (String line : Files.readAllLines(file())) {
                    if (!line.isBlank() && !line.startsWith("#")) KEYS.add(line);
                }
            }
        } catch (IOException e) {
            System.err.println("[TechMinesCleaner] Could not read whitelist: " + e);
        }
    }

    private static void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.write(file(), KEYS);
        } catch (IOException e) {
            System.err.println("[TechMinesCleaner] Could not save whitelist: " + e);
        }
    }

    /** Add the held item, or remove it if it is already protected. */
    static void toggleHeld(Minecraft mc) {
        ItemStack held = mc.player.getMainHandItem();
        if (held.isEmpty()) {
            TrashCleaner.say(mc, "Hold the item you want to protect.");
            return;
        }
        String k = key(held);
        String shown = held.getHoverName().getString();
        if (KEYS.remove(k)) {
            save();
            TrashCleaner.say(mc, "Removed from whitelist: " + shown);
        } else {
            KEYS.add(k);
            save();
            TrashCleaner.say(mc, "Whitelisted: " + shown);
        }
    }

    /** Protect every item in the inventory that has a custom/item name set (server items). */
    static void addAllNamed(Minecraft mc) {
        Inventory inv = mc.player.getInventory();
        int added = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            if (s.has(DataComponents.CUSTOM_NAME) || s.has(DataComponents.ITEM_NAME)) {
                if (KEYS.add(key(s))) added++;
            }
        }
        if (added > 0) save();
        TrashCleaner.say(mc, "Whitelisted " + added + " new named item type(s). Total: " + KEYS.size());
    }
}
