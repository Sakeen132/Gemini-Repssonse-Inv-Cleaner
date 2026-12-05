package com.example.techminescleaner;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Core logic. Only ever sends ordinary slot clicks (shift-click), one per tick. */
final class TrashCleaner {
    /** Never touch hotbar slots (your pickaxe lives there). */
    static final boolean PROTECT_HOTBAR = true;
    private static final long ARM_MS = 5000;

    private enum Mode { MOVE, UNDO }

    private static long armedUntil;
    private static Screen trashScreen;
    private static final ArrayDeque<Integer> QUEUE = new ArrayDeque<>();
    private static Mode mode;
    private static AbstractContainerMenu queueMenu;

    private TrashCleaner() {}

    static void say(Minecraft mc, String msg) {
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal("[Cleaner] " + msg));
    }

    static void openTrash(Minecraft mc) {
        mc.player.connection.sendCommand("trash");
        armedUntil = System.currentTimeMillis() + ARM_MS;
    }

    /** Called whenever a container screen initialises. */
    static void onContainerOpened(AbstractContainerScreen<?> screen) {
        if (System.currentTimeMillis() < armedUntil) {
            trashScreen = screen;
            armedUntil = 0;
        }
    }

    /** A chest-style GUI opened right after our /trash, or whose title contains "trash". */
    static boolean isTrash(AbstractContainerScreen<?> screen) {
        if (!(screen.getMenu() instanceof ChestMenu)) return false;
        return screen == trashScreen || screen.getTitle().getString().toLowerCase().contains("trash");
    }

    /** Inventory (main 9-35 and, if allowed, hotbar) stacks that are NOT whitelisted. */
    static List<Slot> junkSlots(AbstractContainerMenu menu) {
        List<Slot> out = new ArrayList<>();
        for (Slot s : menu.slots) {
            if (!(s.container instanceof Inventory)) continue;
            int cs = s.getContainerSlot();
            if (cs < 0 || cs >= 36) continue;
            if (PROTECT_HOTBAR && cs < 9) continue;
            ItemStack st = s.getItem();
            if (st.isEmpty() || Whitelist.contains(st)) continue;
            out.add(s);
        }
        return out;
    }

    /** Stacks currently sitting in the chest part of a chest GUI. */
    static List<Slot> trashSlots(AbstractContainerMenu menu) {
        List<Slot> out = new ArrayList<>();
        for (Slot s : menu.slots) {
            if (s.container instanceof Inventory) continue;
            if (!s.getItem().isEmpty()) out.add(s);
        }
        return out;
    }

    /** @return true if the key was ours (and should be consumed). */
    static boolean handleKey(AbstractContainerScreen<?> screen, KeyEvent e) {
        if (CleanerClient.moveKey.matches(e)) { start(screen, Mode.MOVE); return true; }
        if (CleanerClient.undoKey.matches(e)) { start(screen, Mode.UNDO); return true; }
        if (CleanerClient.confirmKey.matches(e)) { confirm(screen); return true; }
        return false;
    }

    private static void start(AbstractContainerScreen<?> screen, Mode m) {
        Minecraft mc = Minecraft.getInstance();
        if (!isTrash(screen)) { say(mc, "This is not the trash GUI - nothing moved."); return; }
        if (!QUEUE.isEmpty()) { say(mc, "Still working, wait a moment."); return; }
        AbstractContainerMenu menu = screen.getMenu();
        if (!menu.getCarried().isEmpty()) { say(mc, "Put down the item on your cursor first."); return; }
        List<Slot> slots = (m == Mode.MOVE) ? junkSlots(menu) : trashSlots(menu);
        if (slots.isEmpty()) { say(mc, m == Mode.MOVE ? "Nothing to move." : "Trash is empty."); return; }
        for (Slot s : slots) QUEUE.add(s.index);
        mode = m;
        queueMenu = menu;
        say(mc, (m == Mode.MOVE ? "Moving " : "Moving back ") + slots.size() + " stack(s)...");
    }

    private static void confirm(AbstractContainerScreen<?> screen) {
        Minecraft mc = Minecraft.getInstance();
        if (!isTrash(screen)) { say(mc, "This is not the trash GUI - not closing."); return; }
        if (!QUEUE.isEmpty()) { say(mc, "Still moving items, wait a moment."); return; }
        mc.player.closeContainer(); // the server deletes the contents and reports the count in chat
    }

    /** One click per tick, re-validating every stack right before clicking. */
    static void tickQueue(Minecraft mc) {
        if (QUEUE.isEmpty()) return;
        if (mc.player == null || mc.gameMode == null) { QUEUE.clear(); return; }
        AbstractContainerMenu m = mc.player.containerMenu;
        if (m != queueMenu || m == mc.player.inventoryMenu) { QUEUE.clear(); return; }

        int idx = QUEUE.poll();
        if (idx >= 0 && idx < m.slots.size()) {
            Slot s = m.slots.get(idx);
            ItemStack st = s.getItem();
            boolean ok = !st.isEmpty();
            if (ok && mode == Mode.MOVE) ok = (s.container instanceof Inventory) && !Whitelist.contains(st);
            if (ok && mode == Mode.UNDO) ok = !(s.container instanceof Inventory);
            if (ok) {
                mc.gameMode.handleContainerInput(m.containerId, idx, 0, ContainerInput.QUICK_MOVE, mc.player);
            }
        }
        if (QUEUE.isEmpty()) {
            say(mc, mode == Mode.MOVE
                    ? "Done. Check the panel, then press Confirm (or Undo)."
                    : "Done. Items moved back.");
        }
    }
}
