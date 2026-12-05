package com.example.techminescleaner;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Side panel drawn on the right of every container screen. */
final class Panel {
    private static final int COLS = 9, CELL = 18, MAX_ICONS = 36, WIDTH = 168;

    private Panel() {}

    private static List<ItemStack> aggregate(List<Slot> slots) {
        Map<String, ItemStack> merged = new LinkedHashMap<>();
        for (Slot s : slots) {
            ItemStack st = s.getItem();
            ItemStack existing = merged.get(Whitelist.key(st));
            if (existing == null) merged.put(Whitelist.key(st), st.copy());
            else existing.grow(st.getCount());
        }
        return List.copyOf(merged.values());
    }

    private static int gridHeight(int n) {
        return Math.min((n + COLS - 1) / COLS, MAX_ICONS / COLS) * CELL;
    }

    static void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        AbstractContainerMenu menu = screen.getMenu();
        boolean trash = TrashCleaner.isTrash(screen);

        List<ItemStack> toMove = aggregate(TrashCleaner.junkSlots(menu));
        List<ItemStack> inTrash = menu instanceof ChestMenu
                ? aggregate(TrashCleaner.trashSlots(menu)) : List.of();
        boolean showTrashSection = menu instanceof ChestMenu;

        int x = screen.width - WIDTH - 4;
        int y = 4;
        int height = 14 + (trash ? 11 : 0)
                + 12 + Math.max(gridHeight(toMove.size()), 8) + 6
                + (showTrashSection ? 12 + Math.max(gridHeight(inTrash.size()), 8) + 6 : 0);

        g.fill(x, y, x + WIDTH, y + height, 0xCC000000);

        int cy = y + 3;
        g.text(font, trash ? "TRASH MODE" : "Preview (not the trash GUI)", x + 4, cy,
                trash ? 0xFFFF5555 : 0xFFAAAAAA);
        cy += 11;
        if (trash) {
            g.text(font, "Move " + CleanerClient.moveKey.getTranslatedKeyMessage().getString()
                    + "  Confirm " + CleanerClient.confirmKey.getTranslatedKeyMessage().getString()
                    + "  Undo " + CleanerClient.undoKey.getTranslatedKeyMessage().getString(),
                    x + 4, cy, 0xFFAAAAAA);
            cy += 11;
        }

        g.text(font, "Will be moved (not whitelisted)", x + 4, cy, 0xFFFFD700);
        cy += 12;
        cy = drawGrid(g, font, x + 4, cy, toMove);
        cy += 6;

        if (showTrashSection) {
            g.text(font, "In trash (deleted on close)", x + 4, cy, 0xFFFF5555);
            cy += 12;
            drawGrid(g, font, x + 4, cy, inTrash);
        }
    }

    private static int drawGrid(GuiGraphicsExtractor g, Font font, int x, int y, List<ItemStack> stacks) {
        int shown = Math.min(stacks.size(), MAX_ICONS);
        for (int i = 0; i < shown; i++) {
            int ix = x + (i % COLS) * CELL;
            int iy = y + (i / COLS) * CELL;
            ItemStack st = stacks.get(i);
            g.item(st, ix, iy);
            g.itemDecorations(font, st, ix, iy);
        }
        int h = Math.max(gridHeight(stacks.size()), 8);
        if (stacks.size() > MAX_ICONS) {
            g.text(font, "+" + (stacks.size() - MAX_ICONS) + " more", x, y + h - 8, 0xFFAAAAAA);
        } else if (stacks.isEmpty()) {
            g.text(font, "(none)", x, y, 0xFF777777);
        }
        return y + h;
    }
}
