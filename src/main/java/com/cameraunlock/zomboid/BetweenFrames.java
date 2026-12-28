package com.cameraunlock.zomboid;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL33;
import org.lwjglx.opengl.Display;
import zombie.core.Core;
import zombie.core.SpriteRenderer;
import zombie.core.opengl.RenderContextQueueItem;
import zombie.core.sprite.GenericSpriteRenderState;
import zombie.core.sprite.SpriteRenderState;
import zombie.core.sprite.SpriteRendererStates;
import zombie.core.textures.Texture;
import zombie.core.textures.TextureDraw;

/**
 * Pictures between the game's frames.
 *
 * The game's logic thread hands the render thread a frame and works on the next, and the render
 * thread, done drawing, waits for it with nothing new on the screen: most of a frame at best, and
 * a tenth of a second where the game loads a row of chunks. The frame drawn last stays whole until
 * the render thread takes the next one, so in that wait it is drawn again, the game's panels and
 * all, by the game's own code, with the first person picture from where the eye is by then
 * (SmoothMotion). To the game it is a frame that took longer to draw: its logic runs no more and
 * no fewer times, and no input is read for it.
 *
 * One is begun only when the next would be late for the screen, and only once the graphics card is
 * done with all but the last picture given it, or with that too where it is longer over one than the
 * screen shows it, so that a card that is the slow part is not given more to fall behind with. It is the
 * screen's own rate they keep to, whatever limit the game's frames have: kept to a limit of 60, one
 * was due just as the game's next frame was, and got in before some and not others, so pictures
 * came 8 and 17 ms apart by turns.
 */
public final class BetweenFrames {
    private BetweenFrames() {}

    private static final int GL_SYNC_GPU_COMMANDS_COMPLETE = 0x9117, GL_SYNC_FLUSH_COMMANDS_BIT = 1, GL_TIMEOUT_EXPIRED = 0x911B;
    /** The longest one wait is, so that a wake that was missed is not waited on. */
    private static final long WAIT_MOST = 20_000_000L;
    /** How long to wait before asking again whether the card is done and the mouse has moved. */
    private static final long ASKED_AGAIN = 500_000L;

    /** Work handed to the render thread comes in runs, each piece waited for: this long after one, no picture is begun that would hold up the next. */
    private static final long MORE_COMES = 3_000_000L;

    /** Whether the frame being drawn is one drawn before. Render thread. */
    static boolean again;
    /** What the first person pictures of the frame last drawn said of themselves: see picture. Render thread. */
    private static boolean moves, turnsWithMouse;
    /** Where the mouse was for the picture on the screen. */
    private static int drawnAtX, drawnAtY;
    private static long fence, fenceBefore;
    static final PicturePace pace = new PicturePace();
    /** When the picture being drawn comes up on the screen, or 0 until it is asked. */
    private static long comesUp;

    /** When the picture being drawn comes up on the screen, the same for every view in it. Render thread. */
    static long comesUp() {
        if (HeadsetView.paces()) {
            return HeadsetView.seenAt();
        }
        if (comesUp == 0) {
            comesUp = pace.comesUp(System.nanoTime(), screen(), Core.getInstance().getOptionVSync());
        }
        return comesUp;
    }
    private static long screenNanos, screenAskedAt;

    /** A drawer of the mod's own that draws the same however often it is run for one frame. */
    interface Repeatable {}

    /**
     * The game's drawers that may be run again for the frame they are in: each draws what it was
     * given and lets go of nothing until the frame is cleared. The rest are pieces of work done once,
     * such as a save's thumbnail, and a frame with one is not repeated.
     */
    private static final Set<String> REPEATABLE = Set.of("zombie.core.skinnedmodel.model.ModelSlotRenderData", "zombie.core.skinnedmodel.ModelCameraRenderData",
            "zombie.core.skinnedmodel.model.ModelOutlines$Drawer",
            // The two that make a picture for an atlas, which do nothing once it is made.
            "zombie.core.skinnedmodel.DeadBodyAtlas$RenderJob", "zombie.core.skinnedmodel.model.WorldItemAtlas$RenderJob",
            "zombie.core.skinnedmodel.model.WorldItemAtlas$ItemTextureDepthDrawer",
            "zombie.core.skinnedmodel.DeadBodyAtlas$BodyTextureDrawer", "zombie.core.skinnedmodel.DeadBodyAtlas$BodyTextureDepthDrawer", "zombie.core.opengl.ShaderUniformSetter", "zombie.ui.UI3DModel$Drawer", "zombie.iso.sprite.ClockHands", "zombie.worldMap.WorldMapRenderer$Drawer",
            "zombie.iso.fboRenderChunk.FBORenderShadows$Drawer", "zombie.iso.fboRenderChunk.FBORenderWorldMarkers$Drawer",
            "zombie.iso.fboRenderChunk.FBORenderAreaHighlights$Drawer", "zombie.iso.fboRenderChunk.FBORenderTracerEffects$Drawer");

    /** What the game draws once and lets go of: its debug windows, and the pieces of its own map drawn into their pictures. */
    private static final Set<TextureDraw.Type> ONCE = EnumSet.of(TextureDraw.Type.DrawImGui, TextureDraw.Type.FBORenderChunkStart,
            TextureDraw.Type.FBORenderChunkEnd);
    /** Those of them a frame has been refused for, each said once. */
    private static final Set<TextureDraw.Type> refused = EnumSet.noneOf(TextureDraw.Type.class);

    /** Whether each class of drawer seen may be run again. Render thread. */
    private static final Map<Class<?>, Boolean> repeats = new HashMap<>();

    private static boolean repeats(Object drawer) {
        return repeats.computeIfAbsent(drawer.getClass(), type -> {
            boolean may = Repeatable.class.isAssignableFrom(type) || REPEATABLE.contains(type.getName());
            if (!may) {
                Log.info("no picture is drawn between the game's frames after one that has " + type.getName() + " in it");
            }
            return may;
        });
    }

    private static boolean repeats(GenericSpriteRenderState frame) {
        for (int i = 0; i < frame.numSprites; i++) {
            TextureDraw.Type type = frame.sprite[i].type;
            if (ONCE.contains(type)) {
                if (refused.add(type)) {
                    Log.info("no picture is drawn between the game's frames after one that has " + type + " in it");
                }
                return false;
            }
            Object drawer = frame.sprite[i].drawer;
            if (drawer != null && !repeats(drawer)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Told by each view's picture as it is drawn.
     *
     * @param goesOn whether a later moment has it from another place or turned another way
     * @param mouse  whether it turns with the mouse, and so is another picture once that has moved
     */
    static void picture(boolean goesOn, boolean mouse) {
        moves |= goesOn;
        turnsWithMouse |= mouse;
        if (mouse) {
            drawnAtX = cursorX;
            drawnAtY = cursorY;
        }
    }

    /** Whether a picture drawn now differs from the one on the screen. */
    private static boolean differs() {
        if (moves) {
            return true;
        }
        return readCursor() && (cursorX != drawnAtX || cursorY != drawnAtY);
    }

    /** The thread the frames are drawn on, once it has waited for one. */
    private static volatile Thread drawsOn;
    /** When the render thread was last handed a piece of work that another waits for. */
    private static volatile long handedAt;

    /**
     * Called as anything is handed to the render thread to do between frames
     * (RenderThread.queueInvokeOnRenderContext). Most of it nobody waits for, and what the render
     * thread hands itself, as it does for each layer of a skin it makes while it waits, is done on
     * the spot: counted here, either would keep the picture from being drawn. Any thread.
     */
    public static void handed(RenderContextQueueItem item) {
        if (Handed.holdsUp(item.isWaiting(), Thread.currentThread(), drawsOn)) {
            handedAt = System.nanoTime();
        }
    }

    /** Apart from the rest, whose fields are the game's, so that it is tested without the game. */
    static final class Handed {
        private Handed() {}

        /** Whether a piece of work handed over by a thread has another thread stand still until the one that draws has done it. */
        static boolean holdsUp(boolean waitedFor, Thread by, Thread draws) {
            return waitedFor && by != draws;
        }
    }

    /** Whether the game has let go of a picture since the frame was taken, which the frame may have in it. Render thread. */
    private static boolean pictureLetGo;
    /** Whether the texture now let go of is one no frame has in it. Render thread. */
    private static boolean spare;

    /** Called as the game lets go of a texture (TextureID.destroy). Render thread. */
    public static void letGo() {
        if (!spare) {
            pictureLetGo = true;
        }
    }

    /**
     * Lets go of a texture that a frame drawn again has no need of. The skin combiner's come here
     * as its pool has no room for them (TextureCombiner.releaseTexture): each is a skin's half
     * made layer, or the skin of a figure that every frame it was in is done with
     * (ModelInstance.renderRefCount). So do the finer skins' own, which are looked up as each
     * picture is drawn (FineSkins).
     */
    public static void spare(Texture texture) {
        spare = true;
        try {
            texture.destroy();
        } finally {
            spare = false;
        }
    }

    /** In place of the render thread's own wait for the next frame (RenderThread.lockStepRenderStep). */
    public static SpriteRenderState acquire(SpriteRenderer renderer, BooleanSupplier goOn) {
        noteDrawn();
        drawsOn = Thread.currentThread();
        boolean repeatable = false;
        HeadsetView.begin();
        if (HeadsetView.paces()) {
            return acquireForHeadset(renderer, goOn);
        }
        if (moves || turnsWithMouse) {
            SpriteRenderState shown = renderer.getRenderingState();
            repeatable = repeats(shown) && repeats(shown.stateUi);
        }
        while (repeatable && !pictureLetGo && Part.PICTURES_BETWEEN_FRAMES.on()) {
            long due = pace.due(System.nanoTime(), screen());
            WaitingComposites.pictureDue(due);
            if (!lateBy(renderer, goOn, due)) {
                break;
            }
            if (pictureLetGo || System.nanoTime() - handedAt < MORE_COMES || !cardDone() || !differs()) {
                if (!lateBy(renderer, goOn, System.nanoTime() + ASKED_AGAIN)) {
                    break;
                }
                continue;
            }
            draw(renderer);
        }
        return taken(renderer, goOn);
    }

    /**
     * The same with a VR headset up. It wants a picture for every frame of its own, from where the head then is, so the
     * last one is drawn again for each until the game's next is there. A flat picture is the same from anywhere, and waits.
     */
    private static SpriteRenderState acquireForHeadset(SpriteRenderer renderer, BooleanSupplier goOn) {
        SpriteRenderState shown = renderer.getRenderingState();
        boolean repeatable = HeadsetView.worldShown() && repeats(shown) && repeats(shown.stateUi);
        HeadsetView.repeats = repeatable;
        while (repeatable && !pictureLetGo && HeadsetView.drawing() != null && lateBy(renderer, goOn, System.nanoTime())) {
            if (System.nanoTime() - handedAt < MORE_COMES || !cardDone()) {
                if (!lateBy(renderer, goOn, System.nanoTime() + ASKED_AGAIN)) {
                    break;
                }
                continue;
            }
            // The wait for the card may have been long, and the head has moved on.
            HeadsetView.begin();
            if (HeadsetView.drawing() == null) {
                break;
            }
            draw(renderer);
            HeadsetView.begin();
        }
        SpriteRenderState state = taken(renderer, goOn);
        if (state != null) {
            HeadsetView.begin();
        }
        return state;
    }

    private static SpriteRenderState taken(SpriteRenderer renderer, BooleanSupplier goOn) {
        WaitingComposites.noPictureDue();
        SpriteRenderState state = renderer.acquireStateForRendering(goOn);
        if (state != null) {
            moves = false;
            turnsWithMouse = false;
            pictureLetGo = false;
            begunAt = System.nanoTime();
            pace.gameCame(begunAt);
            comesUp = 0;
        }
        return state;
    }

    /** When the frame now being drawn was taken, or 0 once it has been shown. */
    private static long begunAt;

    private static final double[] acrossRead = new double[1], downRead = new double[1];
    /** Where the mouse was when last read, as FirstPerson.cursorX and cursorY are told it. */
    static int cursorX, cursorY;

    /**
     * Reads where the mouse is now. The window's events are taken in for it, as the game does after
     * each frame it shows: what they are is still handed to the game when it next asks.
     *
     * @return whether it is the player's hand that has it there
     */
    static boolean readCursor() {
        // The window has just taken the mouse or let it go: where its cursor then is, no hand put it.
        if (!MouseGrab.applied || MouseGrab.moved.get() > 0) {
            return false;
        }
        GLFW.glfwPollEvents();
        GLFW.glfwGetCursorPos(Display.getWindow(), acrossRead, downRead);
        cursorX = (int) acrossRead[0];
        cursorY = (int) downRead[0] + Core.getInstance().getScreenHeight() - Display.getHeight() - 1;
        return true;
    }

    /** The frame the game drew since the last call has been shown: when, and how long it took. */
    private static void noteDrawn() {
        if (begunAt == 0) {
            return;
        }
        pace.gameDrew(System.nanoTime() - begunAt);
        begunAt = 0;
        if (moves || turnsWithMouse) {
            fence();
        }
    }

    /** Waits as the game does for the next frame, until due. False if the frame is there or the game has the wait end. */
    private static boolean lateBy(SpriteRenderer renderer, BooleanSupplier goOn, long due) {
        SpriteRendererStates frames = renderer.states;
        synchronized (frames) {
            while (frames.getReady() == null) {
                if (!goOn.getAsBoolean() || frames.getReady() != null) {
                    return false;
                }
                long left = Math.min(due - System.nanoTime(), WAIT_MOST);
                if (left <= 0) {
                    return true;
                }
                try {
                    frames.wait(left / 1_000_000L, (int) (left % 1_000_000L));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }

    private static void draw(SpriteRenderer renderer) {
        long began = System.nanoTime();
        boolean timed = timeCard();
        again = true;
        comesUp = 0;
        View.drawnAgain();
        boolean whole = false;
        try {
            renderer.postRender();
            whole = true;
        } finally {
            again = false;
            if (!whole) {
                moves = false;
                turnsWithMouse = false;
            }
        }
        // The beat it was for is gone, whether or not anything in it asked when that was.
        comesUp();
        fence();
        if (timed) {
            GL33.glQueryCounter(cardEnded, GL_TIMESTAMP);
            cardTimed = true;
        }
        pace.drew(System.nanoTime() - began);
        HeadsetView.end();
        GLFW.glfwSwapBuffers(Display.getWindow());
    }

    /** Marks the end of a picture in what the graphics card is given. The one before it is what the next waits for. */
    private static void fence() {
        if (fenceBefore != 0) {
            GL32.glDeleteSync(fenceBefore);
        }
        fenceBefore = fence;
        fence = GL32.glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
    }

    /** Whether the graphics card can be given another picture: done with every one but the last, and with that too where it is slow. */
    private static boolean cardDone() {
        if (!pace.cardKeepsUp(screen()) && fence != 0) {
            if (GL32.glClientWaitSync(fence, GL_SYNC_FLUSH_COMMANDS_BIT, 0L) == GL_TIMEOUT_EXPIRED) {
                return false;
            }
        }
        if (fenceBefore == 0) {
            return true;
        }
        int told = GL32.glClientWaitSync(fenceBefore, GL_SYNC_FLUSH_COMMANDS_BIT, 0L);
        if (told == GL_TIMEOUT_EXPIRED) {
            return false;
        }
        GL32.glDeleteSync(fenceBefore);
        fenceBefore = 0;
        return true;
    }

    private static final int GL_TIMESTAMP = 0x8E28, GL_QUERY_RESULT = 0x8866, GL_QUERY_RESULT_AVAILABLE = 0x8867;
    /** The graphics card's own clock as it began one picture of ours and as it was done, asked of one at a time. */
    private static int cardBegan, cardEnded;
    private static boolean cardTimed;

    /** @return whether this picture is the one to be timed: the last one asked of has been told */
    private static boolean timeCard() {
        if (cardBegan == 0) {
            cardBegan = GL15.glGenQueries();
            cardEnded = GL15.glGenQueries();
        }
        if (cardTimed) {
            if (GL15.glGetQueryObjecti(cardEnded, GL_QUERY_RESULT_AVAILABLE) == 0) {
                return false;
            }
            pace.cardTook(GL33.glGetQueryObjecti64(cardEnded, GL_QUERY_RESULT) - GL33.glGetQueryObjecti64(cardBegan, GL_QUERY_RESULT));
        }
        GL33.glQueryCounter(cardBegan, GL_TIMESTAMP);
        cardTimed = false;
        return true;
    }

    /** How long one picture is on the screen, nanoseconds. */
    private static long screen() {
        long now = System.nanoTime();
        if (screenNanos == 0 || now - screenAskedAt > 2_000_000_000L) {
            screenAskedAt = now;
            GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor(Display.getWindow()));
            int rate = mode == null || mode.refreshRate() <= 0 ? 60 : mode.refreshRate();
            screenNanos = 1_000_000_000L / rate;
        }
        return screenNanos;
    }

    /** The monitor a window is full screen on, or that the middle of it is on, or the first. */
    private static long monitor(long window) {
        long full = GLFW.glfwGetWindowMonitor(window);
        if (full != 0) {
            return full;
        }
        int[] x = new int[1], y = new int[1], width = new int[1], height = new int[1];
        GLFW.glfwGetWindowPos(window, x, y);
        GLFW.glfwGetWindowSize(window, width, height);
        int middleX = x[0] + width[0] / 2, middleY = y[0] + height[0] / 2;
        PointerBuffer all = GLFW.glfwGetMonitors();
        for (int i = 0; all != null && i < all.limit(); i++) {
            GLFWVidMode mode = GLFW.glfwGetVideoMode(all.get(i));
            GLFW.glfwGetMonitorPos(all.get(i), x, y);
            if (mode != null && middleX >= x[0] && middleX < x[0] + mode.width() && middleY >= y[0] && middleY < y[0] + mode.height()) {
                return all.get(i);
            }
        }
        return GLFW.glfwGetPrimaryMonitor();
    }
}
