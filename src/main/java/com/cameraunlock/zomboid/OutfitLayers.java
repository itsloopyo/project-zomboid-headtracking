package com.cameraunlock.zomboid;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import zombie.core.opengl.SmartShader;
import zombie.core.textures.Texture;
import zombie.core.textures.TextureFBO;

/**
 * The layers of what a character wears drawn into its skin with fewer calls to the graphics driver.
 *
 * The game draws each layer as a rectangle over the skin (TextureCombiner.combine), with a program
 * and textures of its own. For each it fills two buffers with the same four corners, sets up what a
 * corner is made of, and goes back to its usual program, and for each skin it binds its framebuffer
 * twice and takes the texture off it again. A crowd come into sight has hundreds of layers, and that
 * was a quarter of the render thread's time in a full street. Here the corners are kept on the
 * graphics card, the program goes back once after the last layer, and the skin is put on a
 * framebuffer of ours once. The layers, their order, programs, textures and blending are the game's.
 *
 * Each method stands in the game's code for a call or a few of it, beside the game's own, which are
 * made while this is off: see Agent.outfitLayerPatches. Render thread only.
 */
public final class OutfitLayers {
    private OutfitLayers() {}

    private static final int GL_QUADS = 7, GL_TEXTURE_2D = 0x0DE1, GL_FRAMEBUFFER = 0x8D40, GL_COLOR_ATTACHMENT0 = 0x8CE0, GL_COLOR_BUFFER_BIT = 0x4000,
            GL_ARRAY_BUFFER = 0x8892, GL_ELEMENT_ARRAY_BUFFER = 0x8893, GL_DYNAMIC_DRAW = 0x88E8, GL_FLOAT = 0x1406, GL_VERTEX_ARRAY_BINDING = 0x85B5,
            GL_VERTEX_ARRAY = 0x8074, GL_COLOR_ARRAY = 0x8076, GL_TEXTURE_COORD_ARRAY = 0x8078;

    /** Whether the skin being composed is composed this way: asked once as each is begun. */
    public static boolean on;
    /** The program of the layer drawn last, or null before the first. */
    public static SmartShader last;
    /** Set by the dev check, which has the game compose a skin its own way to hold ours against. */
    static boolean asTheGameDoes;

    /** The texture the next skin is composed in, not yet on a framebuffer. */
    private static Texture next;
    private static boolean ours;
    /** The framebuffer the game had bound. Kept, since its logic thread sets TextureFBO.lastID to none as the window changes size. */
    private static int drewInto;
    /** Our framebuffers, one for each size of skin, so a framebuffer's size never changes. */
    private static final Map<Long, Integer> targets = new HashMap<>();

    /** Called as TextureCombiner.combine begins. */
    public static void begin() {
        on = Part.OUTFIT_LAYERS_DRAWN_TOGETHER.running() && !asTheGameDoes && GlFloor.missing() == null;
        last = null;
        next = null;
    }

    /**
     * Called on every way out of combine. One that threw on the way has ours still bound, and the game catches that and draws on.
     *
     * @return as done() does, which such a one never came to
     */
    public static boolean out() {
        boolean left = arraysBefore >= 0 && done();
        endsDrawing();
        return left;
    }

    /** In place of the game putting the texture on its framebuffer (TextureFBO.setTexture). */
    public static void into(Texture texture) {
        next = texture;
    }

    /**
     * In place of TextureFBO.startDrawing: binds ours with the texture on it, cleared to nothing.
     *
     * @return false for a skin whose texture came with a framebuffer of the game's made for it, which draws there
     */
    public static boolean startsDrawing() {
        ours = on && next != null;
        if (ours) {
            drewInto = TextureFBO.lastID;
            int target = targets.computeIfAbsent((long) next.getWidth() << 32 | next.getHeight(), size -> GL30.glGenFramebuffers());
            GL30.glBindFramebuffer(GL_FRAMEBUFFER, target);
            GL30.glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, next.getID(), 0);
            next = null;
            GL11.glClearColor(0f, 0f, 0f, 0f);
            GL11.glClear(GL_COLOR_BUFFER_BIT);
            GL11.glClearColor(0f, 0f, 0f, 1f);
        }
        return ours;
    }

    /** In place of TextureFBO.releaseTexture: false where the game's framebuffer was drawn into. */
    public static boolean keepsTexture() {
        return ours;
    }

    /** In place of TextureFBO.endDrawing: false where the game's framebuffer was drawn into. */
    public static boolean endsDrawing() {
        if (ours) {
            ours = false;
            GL30.glBindFramebuffer(GL_FRAMEBUFFER, drewInto);
            return true;
        }
        return false;
    }

    /** Corners kept, each a place, a colour and a place in the picture, as VBORenderer.formatPositionColorUv has them. */
    private static final int FLOATS = 9, KEPT = 64;
    private static final float[][] kept = new float[KEPT][];
    private static final float[] asked = new float[4 * FLOATS];
    private static int keptCount;
    private static int arrays, corners;
    /** The vertex array bound before the first layer, or -1 with none of ours bound. */
    private static int arraysBefore = -1;
    private static final FloatBuffer sent = ByteBuffer.allocateDirect(4 * FLOATS * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();

    /** In place of VBORenderer.addQuad and of the flush that draws it. */
    public static void quad(float x0, float y0, float z0, float u0, float v0, float x1, float y1, float z1, float u1, float v1, float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3, float r, float g, float b, float a) {
        corner(0, x0, y0, z0, u0, v0, r, g, b, a);
        corner(1, x1, y1, z1, u1, v1, r, g, b, a);
        corner(2, x2, y2, z2, u2, v2, r, g, b, a);
        corner(3, x3, y3, z3, u3, v3, r, g, b, a);
        if (arraysBefore < 0) {
            arraysBefore = GL11.glGetInteger(GL_VERTEX_ARRAY_BINDING);
            if (arrays == 0) {
                make();
            }
            GL30.glBindVertexArray(arrays);
        }
        int at = slot(asked);
        if (at < 0) {
            at = ~at;
            GL15.glBindBuffer(GL_ARRAY_BUFFER, corners);
            sent.clear();
            sent.put(asked).flip();
            GL15.glBufferSubData(GL_ARRAY_BUFFER, (long) at * asked.length * 4, sent);
        }
        GL11.glDrawArrays(GL_QUADS, at * 4, 4);
    }

    private static void corner(int corner, float x, float y, float z, float u, float v, float r, float g, float b, float a) {
        int at = corner * FLOATS;
        asked[at] = x;
        asked[at + 1] = y;
        asked[at + 2] = z;
        asked[at + 3] = r;
        asked[at + 4] = g;
        asked[at + 5] = b;
        asked[at + 6] = a;
        asked[at + 7] = u;
        asked[at + 8] = v;
    }

    /** Where a rectangle's corners are kept, or the inverse of where they are to be put. Full, it begins again from the first. */
    static int slot(float[] rectangle) {
        for (int i = 0; i < KEPT && kept[i] != null; i++) {
            if (Arrays.equals(kept[i], rectangle)) {
                return i;
            }
        }
        int at = keptCount++ % KEPT;
        kept[at] = rectangle.clone();
        return ~at;
    }

    private static void make() {
        arrays = GL30.glGenVertexArrays();
        corners = GL15.glGenBuffers();
        GL30.glBindVertexArray(arrays);
        GL15.glBindBuffer(GL_ARRAY_BUFFER, corners);
        GL15.glBufferData(GL_ARRAY_BUFFER, (long) KEPT * 4 * FLOATS * 4, GL_DYNAMIC_DRAW);
        int[] sizes = {3, 4, 2};
        int from = 0;
        for (int i = 0; i < sizes.length; i++) {
            GL20.glEnableVertexAttribArray(i);
            GL20.glVertexAttribPointer(i, sizes[i], GL_FLOAT, false, FLOATS * 4, from * 4L);
            from += sizes[i];
        }
    }

    /**
     * Called before Core.DoEndFrameStuffFx, the last layer being drawn: leaves the arrays enabled and no buffer bound, as VBORenderer.flush does.
     *
     * @return whether any layer was drawn this way, whose program is then ended and the game told its buffers are to be bound again
     */
    public static boolean done() {
        if (!on || last == null) {
            return false;
        }
        GL30.glBindVertexArray(arraysBefore);
        arraysBefore = -1;
        GL15.glBindBuffer(GL_ARRAY_BUFFER, 0);
        GL15.glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, 0);
        GL11.glDisableClientState(GL_VERTEX_ARRAY);
        GL11.glDisableClientState(GL_COLOR_ARRAY);
        GL11.glDisableClientState(GL_TEXTURE_COORD_ARRAY);
        for (int i = 0; i < 5; i++) {
            GL20.glEnableVertexAttribArray(i);
        }
        return true;
    }
}
