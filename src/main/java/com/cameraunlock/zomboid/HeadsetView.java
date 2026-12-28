package com.cameraunlock.zomboid;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjglx.opengl.Display;
import zombie.core.Core;
import zombie.core.SpriteRenderer;
import zombie.core.textures.Texture;
import zombie.core.textures.TextureDraw;
import zombie.ui.UIManager;

/**
 * The game shown in a VR headset, when there is one: what the render thread does round each picture for it, and what
 * the logic thread is told of the head.
 *
 * In play in first person the world is drawn once for each eye into a texture each, and the window is left clear where
 * the world would have been. What the game then draws, its text and its panels, is alone in the window with its alpha,
 * which is the HUD's picture. The window is given the left eye with the HUD over it as the picture ends. Anything else
 * the window holds as a picture ends, a menu, the map or the game's own view, goes to the headset whole, as a flat screen.
 */
public final class HeadsetView {
    private static final int GL_TEXTURE_2D = 0x0DE1, GL_RGBA = 0x1908, GL_RGBA8 = 0x8058, GL_UNSIGNED_BYTE = 0x1401;
    private static final int GL_TEXTURE_MIN_FILTER = 0x2801, GL_TEXTURE_MAG_FILTER = 0x2800, GL_LINEAR = 0x2601;
    private static final int GL_TEXTURE_WRAP_S = 0x2802, GL_TEXTURE_WRAP_T = 0x2803, GL_CLAMP_TO_EDGE = 0x812F;
    private static final int GL_FRAMEBUFFER = 0x8D40, GL_DRAW_FRAMEBUFFER = 0x8CA9, GL_READ_FRAMEBUFFER = 0x8CA8;
    private static final int GL_COLOR_ATTACHMENT0 = 0x8CE0, GL_FRAMEBUFFER_COMPLETE = 0x8CD5;
    private static final int GL_DRAW_FRAMEBUFFER_BINDING = 0x8CA6, GL_READ_FRAMEBUFFER_BINDING = 0x8CAA, GL_CURRENT_PROGRAM = 0x8B8D;
    private static final int GL_VERTEX_ARRAY_BINDING = 0x85B5, GL_ARRAY_BUFFER = 0x8892, GL_ARRAY_BUFFER_BINDING = 0x8894;
    private static final int GL_ACTIVE_TEXTURE = 0x84E0, GL_TEXTURE0 = 0x84C0, GL_ALL_ATTRIB_BITS = 0x000FFFFF, GL_COLOR_BUFFER_BIT = 0x4000;
    private static final int GL_NEAREST = 0x2600, GL_SCISSOR_TEST = 0x0C11, GL_BLEND = 0x0BE2, GL_DEPTH_TEST = 0x0B71, GL_STENCIL_TEST = 0x0B90;
    private static final int GL_CULL_FACE = 0x0B44, GL_ALPHA_TEST = 0x0BC0, GL_ONE = 1, GL_SRC_ALPHA = 0x0302, GL_ONE_MINUS_SRC_ALPHA = 0x0303, GL_TRIANGLE_STRIP = 0x0005;

    /** Lays the HUD's picture over the left eye's in the window: its colour is times its cover, and its alpha the cover or the square of it. */
    private static final String OVER = """
            #version 120
            uniform sampler2D uHud;
            uniform vec2 uSize;
            uniform float uSquared;

            void main() {
                vec4 hud = texture2D(uHud, gl_FragCoord.xy / uSize);
                gl_FragColor = vec4(hud.rgb, uSquared > 0.5 ? sqrt(hud.a) : hud.a);
            }
            """;
    static final SmallProgram over = new SmallProgram("headset's HUD in the window", SmallProgram.FLAT_VERTEX, OVER);

    /** The pictures begun later than this before they are drawn are begun again: the head has moved on. */
    private static final long STALE_NANOS = 25_000_000L;
    /** How long after a headset's frame begins its picture is taken to be seen, for what moves by itself in it. */
    private static final long SEEN_AFTER_NANOS = 25_000_000L;

    private HeadsetView() {}

    // Render thread.
    static Headset headset;
    static Search search = new Search(HeadsetLink::isThere, HeadsetLink::find);
    private static int state = Headset.OFF;
    private static final Headset.Frame frame = new Headset.Frame();
    private static long begunAt;
    static boolean begun;
    private static boolean worldDrawn, worldShown;
    static final Headset.Pictures pictures = new Headset.Pictures();
    private static final HeadsetRoom.EyePicture[] eyes = {new HeadsetRoom.EyePicture(), new HeadsetRoom.EyePicture()};
    private static final int[] eyeTexture = new int[2], eyeTarget = new int[2];
    private static int eyeWide, eyeHigh, screenTexture, screenTarget, screenWide, screenHigh;
    private static boolean pacedByHeadset;
    static boolean refusedTold;

    // Told by the render thread, read by the logic thread.
    private static final Headset.Frame told = new Headset.Frame();
    private static volatile int toldState = Headset.OFF;
    static volatile String refused;

    /** Looks for HeadStart's DLL, which may come into the game after the mod has, until it is there. */
    static final class Search {
        static final long AGAIN_NANOS = 3_000_000_000L;
        private final BooleanSupplier isThere;
        private final Supplier<Headset> find;
        private boolean begun, over;
        private long lookedAt;

        Search(BooleanSupplier isThere, Supplier<Headset> find) {
            this.isThere = isThere;
            this.find = find;
        }

        /** The headset, or null while there is none. Once HeadStart is there it is asked once, whatever it then has. */
        Headset look(long now) {
            if (over || begun && now - lookedAt < AGAIN_NANOS) {
                return null;
            }
            begun = true;
            lookedAt = now;
            // Nor is it looked for again where looking threw.
            over = true;
            over = isThere.getAsBoolean();
            return over ? find.get() : null;
        }
    }

    private static boolean scriptedAsked;

    private static Headset look() {
        if (!scriptedAsked) {
            scriptedAsked = true;
            Headset scripted = DevHeadset.scripted();
            if (scripted != null) {
                return scripted;
            }
        }
        return search.look(System.nanoTime());
    }

    static boolean up(int state) {
        return state == Headset.FLAT || state == Headset.WORLD;
    }

    /** Whether the headset is to be given pictures. While it waits too: it is opened only once the game has shown it one. */
    static boolean takesPictures(int state) {
        return state == Headset.WAITING || up(state);
    }

    /** Whether a headset is up and has the pictures' pace. Render thread. */
    static boolean paces() {
        return up(state);
    }

    /** Whether the world can be drawn for both eyes. Any thread. */
    static boolean inWorld() {
        return toldState == Headset.WORLD;
    }

    /** Whether a headset is up. Any thread. */
    static boolean isUp() {
        return up(toldState);
    }

    /** What the last picture was drawn from, for the logic thread to go by. False unless the world can be drawn for both eyes. */
    static boolean latest(Headset.Frame out) {
        if (toldState != Headset.WORLD) {
            return false;
        }
        synchronized (told) {
            out.set(told);
        }
        return true;
    }

    /** There can be no VR for a reason the player is to read, once. Any thread: said to the headset as the next picture begins. */
    static void cannotBe(String why) {
        if (refused == null) {
            refused = why;
        }
    }

    /** How many frames are waited for to tell the headset's rate. */
    static final int TIMED = 24;
    /** How many pictures a second the headset shows, or 0 where it is not known. Render thread. */
    private static float shows;
    /** Whether the last frame can be drawn again between two of the game's, without which no picture comes at the headset's rate. Render thread. */
    static boolean repeats;

    /**
     * How many frames a second a headset has, which HeadStart does not say: that many are waited for with nothing drawn
     * between, a quarter of a second once as the headset comes up. 0 if it goes meanwhile.
     */
    static float timed(Headset headset, Headset.Frame out, LongSupplier clock) {
        long[] apart = new long[TIMED];
        // The first comes at once if it is there already.
        if (headset.begin(out) != Headset.WORLD) {
            return 0f;
        }
        long before = clock.getAsLong();
        for (int i = 0; i < TIMED; i++) {
            if (headset.begin(out) != Headset.WORLD) {
                return 0f;
            }
            long now = clock.getAsLong();
            apart[i] = now - before;
            before = now;
        }
        // The whole time over the frames, less any that came late: a frame is looked for in steps of half a millisecond
        // or more, and one gap alone is a whole number of them. The gap after a late one is short by as much, and goes with it.
        long[] sorted = apart.clone();
        Arrays.sort(sorted);
        long late = sorted[TIMED / 2] * 3 / 2, all = 0L;
        int frames = 0;
        for (int i = 0; i < TIMED; i++) {
            if (apart[i] <= late && (i == 0 || apart[i - 1] <= late)) {
                all += apart[i];
                frames++;
            }
        }
        return frames == 0 ? 0f : frames * 1e9f / Math.max(all, 1L);
    }

    /** The most frames begun a second over two seconds of play: a headset timed while it handed out every other frame is put right by it. */
    static final class Most {
        private static final long OVER_NANOS = 2_000_000_000L;
        private long since;
        private int frames;

        float begun(long now, float shows) {
            if (since == 0L) {
                since = now;
                frames = 0;
                return shows;
            }
            frames++;
            if (now - since < OVER_NANOS) {
                return shows;
            }
            float rate = frames * 1e9f / (now - since);
            since = now;
            frames = 0;
            // A little more is the same rate timed again.
            return rate > shows * 1.02f ? rate : shows;
        }
    }

    private static Most most = new Most();

    /**
     * Before a picture is drawn: with a headset up, waits for its next frame. A picture begun and not yet drawn is
     * kept, unless it was begun too long ago. Render thread.
     */
    static void begin() {
        if (begun && System.nanoTime() - begunAt < STALE_NANOS) {
            return;
        }
        try {
            beginNext();
        } catch (RuntimeException | LinkageError thrown) {
            broke(thrown);
        }
    }

    private static void beginNext() {
        if (headset == null) {
            headset = look();
            if (headset == null) {
                return;
            }
        }
        if (refused != null && !refusedTold) {
            refusedTold = true;
            Log.info("no VR: the player cannot be inside this game: " + refused);
            headset.cannotBe(refused);
        }
        int before = state;
        state = headset.begin(frame);
        if (!up(state)) {
            shows = 0f;
            most = new Most();
        } else if (state == Headset.WORLD && shows == 0f) {
            shows = timed(headset, frame, System::nanoTime);
            Log.info(String.format(Locale.ROOT, "VR headset: shows %.1f pictures a second", shows));
            state = headset.begin(frame);
        }
        begunAt = System.nanoTime();
        if (state == Headset.WORLD && shows > 0f) {
            shows = most.begun(begunAt, shows);
        }
        begun = takesPictures(state);
        worldDrawn = false;
        if (state == Headset.WORLD) {
            synchronized (told) {
                told.set(frame);
            }
        }
        toldState = state;
        if (state != before) {
            Log.info("VR headset: " + switch (state) {
                case Headset.OFF -> "off";
                case Headset.WAITING -> "on, with none to draw for yet";
                case Headset.FLAT -> "up, its head not found yet: shown the game's screen";
                case Headset.WORLD -> "up, its pictures " + frame.width + "x" + frame.height + " an eye";
                default -> "none until the game is started again";
            });
        }
        if (takesPictures(before) && !takesPictures(state)) {
            headset.end();
            letGo();
        }
        pace(up(state));
    }

    /** The link to the headset threw, and would at every picture: the game goes on without it. */
    private static void broke(Throwable thrown) {
        search.over = true;
        if (headset != null) {
            try {
                headset.end();
            } catch (RuntimeException | LinkageError again) {
                if (again != thrown) {
                    thrown.addSuppressed(again);
                }
            }
            headset = null;
        }
        Log.error("no VR until the game is started again: the headset's link failed", thrown);
        letGo();
        state = toldState = Headset.FAILED;
        begun = worldDrawn = worldShown = false;
        pace(false);
    }

    /** The game has drawn its last picture, and lets go of the OpenGL context next (RenderThread.renderLoop). */
    public static void closing() {
        search.over = true;
        if (headset != null && takesPictures(state)) {
            try {
                headset.end();
            } catch (RuntimeException | LinkageError thrown) {
                Log.error("the headset's link could not be closed", thrown);
            }
            letGo();
        }
        headset = null;
        state = toldState = Headset.OFF;
        begun = false;
    }

    private static boolean marking;

    /** The blending the mod's marks are drawn with: on the HUD alpha is left as the game's own panels leave it there. */
    static void blend() {
        if (marking && UIManager.useUiFbo) {
            GL14.glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        } else {
            GL11.glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        }
    }

    /** With a headset up the window does not wait for the monitor: it would hold the headset's pictures to the monitor's rate. */
    private static void pace(boolean byHeadset) {
        if (byHeadset) {
            // The game sets it anew as its options are saved.
            if (!pacedByHeadset || Core.getInstance().getOptionVSync()) {
                GLFW.glfwSwapInterval(0);
            }
        } else if (pacedByHeadset) {
            Display.setVSyncEnabled(Core.getInstance().getOptionVSync());
        }
        pacedByHeadset = byHeadset;
    }

    /** Whether the last picture had the world in it for both eyes. Render thread. */
    static boolean worldShown() {
        return worldShown;
    }

    /** When the picture being drawn is seen, for what goes on moving in it. Render thread. */
    static long seenAt() {
        return begunAt + SEEN_AFTER_NANOS;
    }

    /** What the picture being drawn is drawn from, or null where it has no world for both eyes. Render thread. */
    static Headset.Frame drawing() {
        return state == Headset.WORLD ? frame : null;
    }

    /** The eyes' pictures, with targets of the size the headset asks for. Null where the driver would not make them. Render thread. */
    static HeadsetRoom.EyePicture[] eyes() {
        if (eyeWide != frame.width || eyeHigh != frame.height) {
            letGoOfEyes();
            for (int i = 0; i < 2; i++) {
                eyeTexture[i] = texture(frame.width, frame.height);
                eyeTarget[i] = target(eyeTexture[i]);
                if (eyeTarget[i] == 0) {
                    letGoOfEyes();
                    cannotBe("the graphics driver would not make a picture of " + frame.width + " by " + frame.height + " for each eye");
                    return null;
                }
                eyes[i].target = eyeTarget[i];
            }
            eyeWide = frame.width;
            eyeHigh = frame.height;
        }
        return eyes;
    }

    /**
     * The world has been drawn for both eyes.
     *
     * @param view   whose world it is
     * @param placed where everything stood for them
     * @param along  how far along the aim what it hits is, in tiles, or below 0 for no mark
     * @param madeBy which of the headset's frames the HUD was laid out by
     */
    static void drew(View view, HeadsetRoom.Placed placed, float along, long madeBy) {
        pictures.hudFrame = madeBy;
        worldDrawn = true;
        drawnFor = view;
        drawnFrom.set(placed.middle);
        pictures.aimed = along >= 0f;
        if (pictures.aimed) {
            HeadsetRoom.mark(placed, frame, along, pictures.aim);
        }
    }

    /**
     * Called as the game has asked for the picture of its own view to be laid over the window (IngameState.renderInternal,
     * Core.RenderOffScreenBuffer), before any of its text and panels. That lay is opaque. Logic thread.
     */
    public static void gamesViewLaid() {
        if (isUp()) {
            SpriteRenderer.instance.drawGeneric(CLEAR);
        }
    }

    /** Clears the window to nothing, for what the game draws from here on to be the HUD alone. */
    private static final class Clear extends TextureDraw.GenericDrawer implements BetweenFrames.Repeatable {
        @Override
        public void render() {
            if (!worldDrawn) {
                return;
            }
            GL11.glPushAttrib(GL_ALL_ATTRIB_BITS);
            try {
                GL11.glDisable(GL_SCISSOR_TEST);
                GL11.glColorMask(true, true, true, true);
                GL11.glClearColor(0f, 0f, 0f, 0f);
                GL11.glClear(GL_COLOR_BUFFER_BIT);
                drawMarks();
            } finally {
                GL11.glPopAttrib();
            }
        }
    }

    private static final Clear CLEAR = new Clear();

    private static View drawnFor;
    private static final ViewCamera.Pose drawnFrom = new ViewCamera.Pose();

    /** What the mod marks on the screen itself, under the game's panels as it is without a headset. */
    private static void drawMarks() {
        int previous = GL11.glGetInteger(GL_CURRENT_PROGRAM), arrays = GL11.glGetInteger(GL_VERTEX_ARRAY_BINDING);
        int vertices = GL11.glGetInteger(GL_ARRAY_BUFFER_BINDING), unit = GL11.glGetInteger(GL_ACTIVE_TEXTURE);
        int wide = Display.getWidth(), high = Display.getHeight();
        try {
            GL30.glBindVertexArray(0);
            GL15.glBindBuffer(GL_ARRAY_BUFFER, 0);
            GL11.glViewport(0, 0, wide, high);
            GL11.glDisable(GL_STENCIL_TEST);
            GL11.glDisable(GL_ALPHA_TEST);
            marking = true;
            drawnFor.crosshair.drawFlat(wide, high);
            drawnFor.hitDirection.draw(drawnFrom, wide, high);
        } finally {
            marking = false;
            GL13.glActiveTexture(unit);
            GL15.glBindBuffer(GL_ARRAY_BUFFER, vertices);
            GL30.glBindVertexArray(arrays);
            Program.useOther(previous);
        }
    }

    /** In place of the game's showing its window (RenderThread.lockStepRenderStep, Display.update). */
    public static void update(boolean messages) {
        end();
        Display.update(messages);
    }

    /** A picture is whole in the window: the headset is given it, before the window shows it. Render thread. */
    static void end() {
        if (!begun) {
            return;
        }
        begun = false;
        worldShown = worldDrawn;
        int wide = Display.getWidth(), high = Display.getHeight();
        if (wide <= 0 || high <= 0) {
            return;
        }
        int drawTo = GL11.glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING), readFrom = GL11.glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        int remembered = Texture.lastTextureID;
        GL11.glPushAttrib(GL_ALL_ATTRIB_BITS);
        try {
            GL11.glDisable(GL_SCISSOR_TEST);
            GL11.glColorMask(true, true, true, true);
            if (screenWide != wide || screenHigh != high) {
                letGoOfScreen();
                screenTexture = texture(wide, high);
                screenTarget = target(screenTexture);
                if (screenTarget == 0) {
                    letGoOfScreen();
                    cannotBe("the graphics driver would not make a picture of " + wide + " by " + high + " for the game's screen");
                    return;
                }
                screenWide = wide;
                screenHigh = high;
            }
            GL30.glBindFramebuffer(GL_READ_FRAMEBUFFER, 0);
            GL30.glBindFramebuffer(GL_DRAW_FRAMEBUFFER, screenTarget);
            GL30.glBlitFramebuffer(0, 0, wide, high, 0, 0, wide, high, GL_COLOR_BUFFER_BIT, GL_NEAREST);
            pictures.screen = screenTexture;
            pictures.screenWidth = wide;
            pictures.screenHeight = high;
            pictures.frame = worldDrawn ? frame.frame : 0L;
            if (worldDrawn) {
                pictures.left = eyeTexture[0];
                pictures.right = eyeTexture[1];
                pictures.eyeWidth = eyeWide;
                pictures.eyeHeight = eyeHigh;
                pictures.alphaSquared = !UIManager.useUiFbo;
                showLeftEye(wide, high);
            }
            GL30.glBindFramebuffer(GL_DRAW_FRAMEBUFFER, drawTo);
            GL30.glBindFramebuffer(GL_READ_FRAMEBUFFER, readFrom);
            headset.show(pictures);
            Quality.headsetPicture(System.nanoTime(), shows, worldDrawn, repeats);
        } catch (RuntimeException | LinkageError thrown) {
            broke(thrown);
        } finally {
            GL30.glBindFramebuffer(GL_DRAW_FRAMEBUFFER, drawTo);
            GL30.glBindFramebuffer(GL_READ_FRAMEBUFFER, readFrom);
            GL11.glPopAttrib();
            Texture.lastTextureID = remembered;
        }
    }

    /** The left eye's picture over the whole window, cut to its shape round the middle of the eye's view, and the HUD over it. */
    private static void showLeftEye(int wide, int high) {
        float share = Math.min(1f, (float) eyeWide * high / wide / eyeHigh);
        int rows = Math.round(eyeHigh * share), columns = share < 1f ? eyeWide : Math.min(eyeWide, Math.round((float) eyeHigh * wide / high));
        int middleX = Math.round((0.5f - eyes[0].centreX / 2f) * eyeWide), middleY = Math.round((0.5f - eyes[0].centreY / 2f) * eyeHigh);
        int x = Math.clamp(middleX - columns / 2, 0, eyeWide - columns), y = Math.clamp(middleY - rows / 2, 0, eyeHigh - rows);
        GL30.glBindFramebuffer(GL_READ_FRAMEBUFFER, eyeTarget[0]);
        GL30.glBindFramebuffer(GL_DRAW_FRAMEBUFFER, 0);
        GL30.glBlitFramebuffer(x, y, x + columns, y + rows, 0, 0, wide, high, GL_COLOR_BUFFER_BIT, GL_LINEAR);
        int previous = GL11.glGetInteger(GL_CURRENT_PROGRAM), arrays = GL11.glGetInteger(GL_VERTEX_ARRAY_BINDING);
        int vertices = GL11.glGetInteger(GL_ARRAY_BUFFER_BINDING), unit = GL11.glGetInteger(GL_ACTIVE_TEXTURE);
        if (!over.use()) {
            return;
        }
        try {
            GL30.glBindVertexArray(0);
            GL15.glBindBuffer(GL_ARRAY_BUFFER, 0);
            GL11.glViewport(0, 0, wide, high);
            GL11.glDisable(GL_DEPTH_TEST);
            GL11.glDisable(GL_STENCIL_TEST);
            GL11.glDisable(GL_CULL_FACE);
            GL11.glDisable(GL_ALPHA_TEST);
            GL11.glEnable(GL_BLEND);
            GL11.glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            GL13.glActiveTexture(GL_TEXTURE0);
            GL11.glBindTexture(GL_TEXTURE_2D, screenTexture);
            GL20.glUniform1i(over.at("uHud"), 0);
            GL20.glUniform2f(over.at("uSize"), wide, high);
            GL20.glUniform1f(over.at("uSquared"), pictures.alphaSquared ? 1f : 0f);
            GL11.glBegin(GL_TRIANGLE_STRIP);
            GL11.glVertex2f(-1f, -1f);
            GL11.glVertex2f(1f, -1f);
            GL11.glVertex2f(-1f, 1f);
            GL11.glVertex2f(1f, 1f);
            GL11.glEnd();
        } finally {
            GL13.glActiveTexture(unit);
            GL15.glBindBuffer(GL_ARRAY_BUFFER, vertices);
            GL30.glBindVertexArray(arrays);
            Program.useOther(previous);
        }
    }

    private static int texture(int wide, int high) {
        int remembered = Texture.lastTextureID, texture = GL11.glGenTextures();
        GL11.glPushAttrib(GL_ALL_ATTRIB_BITS);
        GL11.glBindTexture(GL_TEXTURE_2D, texture);
        GL11.glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, wide, high, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        GL11.glPopAttrib();
        Texture.lastTextureID = remembered;
        return texture;
    }

    /** A framebuffer that draws into a texture, or 0 where the driver would not make it. */
    private static int target(int texture) {
        int drawTo = GL11.glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING), readFrom = GL11.glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        int target = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL_FRAMEBUFFER, target);
        GL30.glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture, 0);
        boolean whole = GL30.glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE;
        GL30.glBindFramebuffer(GL_DRAW_FRAMEBUFFER, drawTo);
        GL30.glBindFramebuffer(GL_READ_FRAMEBUFFER, readFrom);
        if (!whole) {
            GL30.glDeleteFramebuffers(target);
            return 0;
        }
        return target;
    }

    private static void letGo() {
        letGoOfEyes();
        letGoOfScreen();
    }

    private static void letGoOfEyes() {
        for (int i = 0; i < 2; i++) {
            if (eyeTexture[i] != 0) {
                GL30.glDeleteFramebuffers(eyeTarget[i]);
                GL11.glDeleteTextures(eyeTexture[i]);
            }
            eyeTarget[i] = eyeTexture[i] = 0;
        }
        eyeWide = eyeHigh = 0;
    }

    private static void letGoOfScreen() {
        if (screenTexture != 0) {
            GL30.glDeleteFramebuffers(screenTarget);
            GL11.glDeleteTextures(screenTexture);
        }
        screenTarget = screenTexture = screenWide = screenHigh = 0;
    }
}
