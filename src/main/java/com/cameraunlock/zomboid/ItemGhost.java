package com.cameraunlock.zomboid;

import java.util.ArrayList;
import java.util.List;
import se.krka.kahlua.vm.KahluaTable;
import zombie.core.textures.Texture;
import zombie.inventory.InventoryItem;
import zombie.iso.IsoGridSquare;

/**
 * What the game's Place Item cursor would put down, as models where they would lie. The game draws
 * them into its own view (ISPlace3DItemCursor.renderOpaqueObjectsInWorld), which is under the
 * picture. Unlike a piece of furniture (DragAim.Ghost) an item follows the aim across a square, so it
 * is drawn on its own each frame (ItemGhostDraw) and no chunk is built again for it.
 */
final class ItemGhost {
    private ItemGhost() {}

    /** The most items shown at once: Place Item with Shift held puts down all that were chosen, in one place. */
    static final int MOST = 8;

    /** One item: its model, its texture's name and span, its colour, and where it lies. */
    record Item(ItemModels.Shape shape, int texture, float uStart, float vStart, float uSpan, float vSpan, float red, float green, float blue,
            float x, float y, float up, float[] placing) {}

    /** The items as one picture shows them, and whether the game would put them down there. */
    record Frame(List<Item> items, boolean fits) {}

    private static final ItemModels.Placed placed = new ItemModels.Placed();

    /** Whether a drag is Place Item's. */
    static boolean places(KahluaTable drag) {
        return drag != null && "ISPlace3DItemCursor".equals(drag.rawget("Type"));
    }

    /** What a drag cursor would put down, or null where it is not Place Item's, is on no square yet, or none of its models is loaded. Logic thread. */
    static Frame of(KahluaTable drag, Terrain terrain) {
        if (!places(drag) || !Part.PLACED_ITEM_SHOWN.on() || !ItemModels.shown()
                || !(drag.rawget("selectedSqDrop") instanceof IsoGridSquare square) || !(drag.rawget("items") instanceof KahluaTable chosen)) {
            return null;
        }
        float x = square.getX() + number(drag, "render3DItemXOffset"), y = square.getY() + number(drag, "render3DItemYOffset");
        float z = square.getZ() + number(drag, "render3DItemZOffset"), turned = turned(number(drag, "render3DItemRot"));
        int count = Boolean.TRUE.equals(drag.rawget("placeAll")) ? Math.min(chosen.len(), MOST) : 1;
        List<Item> items = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            if (chosen.rawget(i) instanceof InventoryItem item && ItemModels.placeAt(item, square, x, y, z, turned, placed)) {
                Texture texture = placed.texture;
                items.add(new Item(placed.shape, texture.getID(), texture.getXStart(), texture.getYStart(), texture.getXEnd() - texture.getXStart(),
                        texture.getYEnd() - texture.getYStart(), placed.red, placed.green, placed.blue, placed.x, placed.y,
                        placed.up + terrain.lift(placed.x, placed.y, square.getZ()), placed.placing.clone()));
            }
        }
        return items.isEmpty() ? null : new Frame(items, DragAim.fitsOf(drag));
    }

    /** The turn in degrees as the game's cursor rounds it, to steps of five. */
    static float turned(float degrees) {
        return Math.round(degrees / 5f) * 5f;
    }

    private static float number(KahluaTable drag, String key) {
        return ((Number) drag.rawget(key)).floatValue();
    }
}
