package com.cameraunlock.zomboid;

import java.util.concurrent.atomic.AtomicLong;

import zombie.characters.IsoPlayer;
import zombie.characters.IsoZombie;
import zombie.core.SpriteRenderer;
import zombie.core.skinnedmodel.model.ModelInstanceTextureCreator;
import zombie.core.skinnedmodel.model.ModelSlotRenderData;
import zombie.core.sprite.SpriteRenderState;
import zombie.core.textures.TextureDraw;

/**
 * What a figure wears, composed into its skin while the render thread waits for the frame, and
 * not in the middle of drawing it.
 *
 * The game composes the skin, the dirt, the blood and the clothes of each character it draws
 * into one texture (ModelInstanceTextureCreator), about a millisecond of the render thread's
 * each. It sets one up on its logic thread (IsoGameCharacter.checkUpdateModelTextures), hands it
 * to the character's model as the model goes into the frame being drawn up
 * (ModelSlotRenderData.initModel), and makes it on the render thread as the frame's draw comes
 * to that model (ModelSlotRenderData.checkReady). The picture gives models to the
 * zombies down the road as they come within its sight (FarModels), a crowd at a time, and a
 * frame that asked for forty composites spent some forty milliseconds of its draw on them.
 *
 * Meanwhile the render thread, done with the frame before, waits for the logic thread to hand
 * the frame over, most of each frame on the drive, and the composites asked for so far are
 * made in that wait. What is left when the frame is handed over is made in its draw, where the
 * game makes it. The
 * composites are the game's own, made by its own code from the same steps: only where in the
 * frame the render thread runs them moves, and for a zombie well off, in which frame (see inTheDraw). That needs every one of the patches, so with one
 * missing none of it is done. In the game's own view, with no first person picture over it,
 * the game makes them as it always has.
 */
public final class WaitingComposites {
    private WaitingComposites() {}

    private static final CompositeQueue<ModelInstanceTextureCreator> QUEUE = new CompositeQueue<>(ModelInstanceTextureCreator::isRendered,
            ModelInstanceTextureCreator::render, () -> SpriteRenderer.instance.notifyRenderStateQueue());

    /** Whether the patches are in: told once, on the logic thread, as the first composite is asked for. */
    private static volatile boolean started;
    private static boolean patched;

    /** Has on ask again whether the patches are in: Agent.takeIn has put sets in. */
    static void askAgain() {
        started = false;
    }

    /**
     * Called as TextureDraw.drawModel returns, on the logic thread, once a model has gone into the
     * frame being drawn up and its data (the draw's drawer) has taken its character's composite
     * (ModelSlotRenderData.initModel). The rest of the data is filled there or, as the game has it
     * unless a debug option says otherwise (Threading.ModelSlotInit), on a pool of threads of its
     * own, which may still be at it while the render thread makes the composite. What they fill
     * reads nothing a composite writes, and in the game the same threads fill the next frame's
     * models while the draw makes this frame's composites.
     */
    public static void readied(TextureDraw draw) {
        // Set only for a composite the model's character wants and that is not made.
        ModelInstanceTextureCreator creator = ((ModelSlotRenderData) draw.drawer).textureCreator;
        if (creator != null && on()) {
            QUEUE.ask(creator);
        }
    }

    private static boolean on() {
        if (!started) {
            started = true;
            String gap = Agent.waitingCompositesGap();
            patched = gap == null;
            Log.info(patched ? "what characters wear is composed into their skins while the render thread waits for the frame, and what is left as the game does, in the draw"
                    : "what characters wear is composed into their skins as the game does, in the draw: " + gap);
        }
        if (!patched || !Part.SKINS_COMPOSED_WHILE_WAITING.on()) {
            return false;
        }
        for (int i = 0; i < View.COUNT; i++) {
            View view = View.of(i);
            if (view != null && view.firstPerson.coversTheGamesView()) {
                return true;
            }
        }
        return false;
    }

    /** Called as SpriteRenderer.pushFrameDown begins, on the logic thread, to hand the frame over. */
    public static void handing() {
        underThePicture = started && on();
        QUEUE.handing();
    }

    /** Called in SpriteRenderer.pushFrameDown once the frame is handed over (SpriteRendererStates.movePopulatingToReady), under the lock on the frames. */
    public static void handed() {
        QUEUE.handed();
    }

    /** Called as SpriteRenderer.notifyRenderStateQueue begins, on whichever thread wakes the render thread, before it takes the lock. */
    public static void notifying() {
        QUEUE.notifying();
    }

    /** Called in SpriteRenderer.notifyRenderStateQueue once it has woken the render thread, under the lock. */
    public static void woken() {
        QUEUE.woken();
    }

    /**
     * Called as SpriteRenderState.clear begins, on the logic thread, which lets go of a frame's
     * draws: each model's data in it, and the composites only those held go back to the game's pool.
     */
    public static void clearing() {
        QUEUE.lettingGo();
    }

    /** Called as RenderThread.waitForRenderStateCallback begins, which the render thread runs waiting for the frame, under the lock. */
    public static void calling() {
        QUEUE.calling();
    }

    /** Called as RenderThread.waitForRenderStateCallback returns whether the render thread goes on waiting. */
    public static boolean waiting(boolean keepWaiting) throws Exception {
        while (QUEUE.toMake(keepWaiting)) {
            // So the next frame's draw starts from the GL state the last one left, as it does with nothing made between them.
            FineSkins.withCombinerStateKept(() -> {
                QUEUE.make(pictureComing ? pictureDue : System.nanoTime() + LONG_WAIT);
                return null;
            });
            if (pictureComing && System.nanoTime() - pictureDue >= 0) {
                QUEUE.leavingOff();
                break;
            }
        }
        return keepWaiting;
    }

    /** Longer than any wait for a frame, nanoseconds. */
    private static final long LONG_WAIT = 1L << 50;
    /** When the render thread leaves off making them to draw a picture between the game's frames (BetweenFrames), as System.nanoTime. Render thread. */
    private static long pictureDue;
    private static boolean pictureComing;

    static void pictureDue(long when) {
        pictureDue = when;
        pictureComing = true;
    }

    static void noPictureDue() {
        pictureComing = false;
    }

    /** How long a frame's draw goes on making the composites of zombies well off, before the rest of them are left to the frames after it. */
    private static final long DRAW_MAKES_FOR = 3_000_000L;
    /** How near a zombie is, in tiles, that is never put off. */
    private static final float NEAR = 14f;
    /** False under the dev check of the composites, which has each made again in the draw. */
    private static final boolean PUTS_OFF = !Boolean.getBoolean("cameraunlock.zomboid.checkComposites");
    /** Whether the first person picture covers the game's view, as of the last frame handed over. */
    private static volatile boolean underThePicture;
    /** The frame being drawn, and how long its draw has spent on them. Render thread. */
    private static SpriteRenderState drawing;
    private static long drawingTime, spentOnIt;
    private static final AtomicLong putOff = new AtomicLong();

    /**
     * In place of the game's making of a figure's composite as its draw comes to it
     * (ModelSlotRenderData.checkReady). A crowd come into sight at once asks for dozens, and
     * made in one draw they stopped the picture for as many milliseconds. Once a draw has made
     * them for DRAW_MAKES_FOR, one of a zombie well off is left unmade, as the game leaves one
     * whose pictures are still being read: the zombie shows as it was dressed before, or not yet
     * where it was not there before, and the next frame asks for it again. One near by, a player
     * and an animal are made there and then.
     */
    public static void inTheDraw(ModelInstanceTextureCreator creator, ModelSlotRenderData figure) {
        SpriteRenderState frame = SpriteRenderer.instance.getRenderingState();
        if (frame != drawing || frame.time != drawingTime) {
            // The game goes round a few of these, so one met again may be another frame.
            drawing = frame;
            drawingTime = frame.time;
            spentOnIt = 0;
        }
        if (PUTS_OFF && (spentOnIt >= DRAW_MAKES_FOR || BetweenFrames.again) && underThePicture && wellOff(figure)) {
            putOff.incrementAndGet();
            return;
        }
        long began = System.nanoTime();
        creator.render();
        spentOnIt += System.nanoTime() - began;
    }

    private static boolean wellOff(ModelSlotRenderData figure) {
        View view = View.of(SpriteRenderer.instance.getRenderingPlayerIndex());
        // The game empties a player's place as they die, with frames built before that still to be drawn.
        IsoPlayer viewer = view == null ? null : view.player();
        if (viewer == null || !(figure.character instanceof IsoZombie) || !view.firstPerson.coversTheGamesView()) {
            return false;
        }
        float toX = figure.x - viewer.getX(), toY = figure.y - viewer.getY();
        return toX * toX + toY * toY > NEAR * NEAR;
    }

    /** Dev only, for the rig: what the waits have come to since this was last asked. Logic thread. */
    static String tolls() {
        return QUEUE.tolls() + ", put off to a later frame " + putOff.getAndSet(0);
    }
}
