package com.example.techminescleaner;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;

public class CleanerClient implements ClientModInitializer {
    // Open / whitelist keys work in the world. Move / Confirm / Undo work inside container GUIs.
    static KeyMapping openKey, moveKey, confirmKey, undoKey, whitelistHeldKey, whitelistAllKey;

    private static KeyMapping register(String id, int key, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.techmines_cleaner." + id, key, category));
    }

    @Override
    public void onInitializeClient() {
        Whitelist.load();

        KeyMapping.Category cat = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("techmines_cleaner", "main"));
        openKey = register("open", InputConstants.KEY_Y, cat);
        moveKey = register("move", InputConstants.KEY_U, cat);
        confirmKey = register("confirm", InputConstants.KEY_I, cat);
        undoKey = register("undo", InputConstants.KEY_O, cat);
        whitelistHeldKey = register("whitelist_held", InputConstants.KEY_K, cat);
        whitelistAllKey = register("whitelist_all", InputConstants.KEY_L, cat);

        ClientTickEvents.END_CLIENT_TICK.register(CleanerClient::tick);

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?> container)) return;
            TrashCleaner.onContainerOpened(container);
            // Vanilla only handles KeyMapping clicks with no screen open, so listen per screen.
            ScreenKeyboardEvents.allowKeyPress(screen).register(
                    (s, keyEvent) -> !TrashCleaner.handleKey(container, keyEvent));
            ScreenEvents.afterExtract(screen).register(
                    (s, graphics, mouseX, mouseY, delta) -> Panel.draw(container, graphics));
        });
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null) return;
        while (openKey.consumeClick()) TrashCleaner.openTrash(mc);
        while (whitelistHeldKey.consumeClick()) Whitelist.toggleHeld(mc);
        while (whitelistAllKey.consumeClick()) Whitelist.addAllNamed(mc);
        TrashCleaner.tickQueue(mc);
    }
}
