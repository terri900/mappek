package com.example.mappeek;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.MapRenderer;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.joml.Matrix3x2fStack;

public class MapPeekClient implements ClientModInitializer {
    private static final String MOD_ID = "mappeek";
    private static final int[] SIZES = {64, 128, 192};

    private KeyMapping toggleKey;
    private KeyMapping sizeKey;

    private boolean visible = true;
    private int sizeIndex = 1;

    // Reused every frame; vanilla fills it from the live map data.
    private final MapRenderState renderState = new MapRenderState();

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main"));

        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.mappeek.toggle", InputConstants.Type.KEYBOARD, InputConstants.KEY_M, category));
        sizeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.mappeek.size", InputConstants.Type.KEYBOARD, InputConstants.KEY_N, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.consumeClick()) {
                visible = !visible;
            }
            while (sizeKey.consumeClick()) {
                sizeIndex = (sizeIndex + 1) % SIZES.length;
            }
        });

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(MOD_ID, "map_overlay"),
                (graphics, deltaTracker) -> extract(graphics));
    }

    private void extract(GuiGraphicsExtractor graphics) {
        if (!visible) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;

        ItemStack mapStack = findMap(mc.player);
        if (mapStack.isEmpty()) return;

        MapId mapId = mapStack.get(DataComponents.MAP_ID);
        if (mapId == null) return;

        // Map data the server has already synced to this client
        MapItemSavedData data = mc.level.getMapData(mapId);
        if (data == null) return;

        MapRenderer mapRenderer = mc.getMapRenderer();
        mapRenderer.extractRenderState(mapId, data, renderState);

        // Vanilla hides your own arrow and off-map markers in GUI previews; show them like a held map does.
        for (MapRenderState.MapDecorationRenderState decoration : renderState.decorations) {
            decoration.renderOnFrame = true;
        }

        int size = SIZES[sizeIndex];
        int x = mc.getWindow().getGuiScaledWidth() - size - 8;
        int y = 8;

        // Simple frame behind the map
        graphics.fill(x - 2, y - 2, x + size + 2, y + size + 2, 0xFF3B2A1A);

        // graphics.map() draws a 128x128 map at the current origin, so move and scale the pose.
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        float scale = size / 128.0f;
        pose.scale(scale, scale);
        graphics.map(renderState);
        pose.popMatrix();
    }

    /** First filled map in the inventory (hotbar first, then main inventory, then offhand). */
    private static ItemStack findMap(Player player) {
        int slots = player.getInventory().getContainerSize();
        for (int i = 0; i < slots; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(Items.FILLED_MAP)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }
}
