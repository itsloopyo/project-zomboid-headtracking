package com.cameraunlock.zomboid;

import java.util.Arrays;
import java.util.Locale;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

/**
 * Keeps both eyes' pictures within the time a headset gives them. A picture that comes late is shown in the headset as the
 * last one turned with the head, and what is near then judders, which is worse to look at than a softer picture. So the
 * eyes are drawn smaller while the graphics card takes too long over them, and larger again once it has time to spare.
 * They are enlarged to the headset's size either way.
 *
 * What the card is timed over has in it any time it waited for the processor, which no size makes shorter, so a smaller
 * size that did not shorten it is given up again and not tried for a while. Where the processor takes about as long over
 * the same draws, either it is late or the driver holds it up for the card, and only a smaller size tells the two apart:
 * it is kept if it saves more, and does twice running. Render thread.
 */
final class EyePace {
    /** The rate held, that of most headsets, and the share of a picture's time both eyes may take: the HUD, HeadStart and the headset's own software have the rest. */
    static final long PICTURE_NANOS = 1_000_000_000L / 90;
    static final float EYES_MOST = 0.84f;
    /** Drawn larger again only where the eyes would then still take less than this share, so that they do not go back and forth. */
    static final float EYES_EASY = 0.72f;
    /**
     * The least of the mode's own size each way the eyes are drawn at, except that a mode that draws more may always come
     * down to this many pixels an eye, about what Medium's smallest has in a headset of 2064 by 2208 an eye. Smaller, a
     * zombie at the end of a street is a smudge.
     */
    static final float LEAST = 0.7f;
    static final long LEAST_PIXELS = 1_150_000L;
    /** The sizes are this far apart: each one is a new set of textures. */
    static final float STEP = 0.05f;
    /** How long a size is measured for before it is judged, how long after a change nothing is, and how long there has to be time to spare. */
    static final long JUDGED_OVER = 700_000_000L, SETTLES = 400_000_000L, MODE_SETTLES = 2_000_000_000L, EASY_FOR = 10_000_000_000L;
    /** How long no smaller size is tried after one that saved nothing. It doubles each time running that happens, up to the most. */
    static final long GIVEN_UP_FOR = 5_000_000_000L, GIVEN_UP_MOST = 160_000_000_000L;
    /** How long after they were made smaller they are not made larger, however much time there is to spare: a change of size shows. */
    static final long STAYS_SMALLER = 30_000_000_000L;
    /** Of the time a smaller size would save if all of it went by the pixels, the least it has to save to be kept. */
    static final float SAVES = 0.2f, SAVES_WAITED = 0.5f;
    /** Taking this many times what it did before, what is drawn has changed, and the smaller size cannot be judged by it. */
    static final float HEAVIER = 1.03f;
    /** The processor taking this much of the card's time or more over the same draws may be what the card waited for. */
    static final float WAITED = 0.85f;
    private static final int FEWEST = 15;
    private boolean waitSaid;

    private int step;
    private long[] took = new long[64], drew = new long[64];
    private int count;
    private long since, settled, easySince, smallerUntil;
    /** The step before the last one down and what the eyes took at it, or -1 once that is judged; and until when none is tried. */
    private int stepBefore = -1;
    private boolean doubted;
    /** Whether the step was tried with the processor late, and has saved enough at a first look. */
    private boolean waited, provenOnce;
    private long tookBefore, givenUpUntil, givesUpFor = GIVEN_UP_FOR;
    /** How many pixels the mode in effect has in an eye at its own size, and the most steps down from there. */
    private long pixels;
    private int last = Math.round((1f - LEAST) / STEP);

    /** The size the eyes are drawn at, each way, against the mode's own. */
    float share() {
        return 1f - step * STEP;
    }

    /**
     * Says how many pixels an eye has at the mode's own size. In another mode the eyes stay as near the size they were as
     * its steps allow, and nothing is judged until its textures and shadows are made.
     */
    void mode(long now, long atItsOwnSize) {
        if (atItsOwnSize == pixels) {
            return;
        }
        last = Math.round((1f - Math.min(LEAST, (float) Math.sqrt((double) LEAST_PIXELS / atItsOwnSize))) / STEP);
        if (pixels != 0) {
            float same = share() * (float) Math.sqrt((double) pixels / atItsOwnSize);
            step = Math.clamp(Math.round((1f - same) / STEP), 0, last);
        }
        pixels = atItsOwnSize;
        count = 0;
        stepBefore = -1;
        doubted = false;
        provenOnce = false;
        givenUpUntil = 0;
        givesUpFor = GIVEN_UP_FOR;
        easySince = 0;
        settled = now + MODE_SETTLES;
    }

    /**
     * Counts one picture.
     *
     * @param nanos     what the graphics card took over both eyes
     * @param processor what the processor took to ask for them
     * @return whether the size changed
     */
    boolean took(long now, long nanos, long processor) {
        if (now < settled) {
            return false;
        }
        if (count == 0) {
            since = now;
        }
        if (count == took.length) {
            took = Arrays.copyOf(took, count * 2);
            drew = Arrays.copyOf(drew, count * 2);
        }
        drew[count] = processor;
        took[count++] = nanos;
        if (count < FEWEST || now - since < JUDGED_OVER) {
            return false;
        }
        Arrays.sort(took, 0, count);
        Arrays.sort(drew, 0, count);
        long middle = took[count / 2];
        long asking = drew[count / 2];
        count = 0;
        int next = step;
        if (stepBefore >= 0) {
            float before = 1f - stepBefore * STEP, ofPixels = share() * share() / (before * before);
            if (middle <= tookBefore * (1f - (waited ? SAVES_WAITED : SAVES) * (1f - ofPixels))) {
                if (waited && !provenOnce) {
                    provenOnce = true;
                    return false;
                }
                givesUpFor = GIVEN_UP_FOR;
            } else if (waited || middle <= tookBefore * HEAVIER) {
                // Nothing saved, or a crowd still gathering that took it up again: a second look, against this one, says which.
                if (!doubted && !waited) {
                    doubted = true;
                    tookBefore = middle;
                    return false;
                }
                if (waited && !waitSaid) {
                    waitSaid = true;
                    Log.info(String.format(Locale.ROOT, "the headset's eyes keep their size: the processor took %.1f ms to ask for them and the graphics card %.1f ms, and a smaller size saved too little",
                            asking / 1e6, middle / 1e6));
                }
                next = stepBefore;
                givenUpUntil = now + givesUpFor;
                givesUpFor = Math.min(givesUpFor * 2, GIVEN_UP_MOST);
            }
            stepBefore = -1;
            doubted = false;
            provenOnce = false;
        }
        if (next != step || now < givenUpUntil) {
            easySince = 0;
        } else if (middle > PICTURE_NANOS * EYES_MOST) {
            easySince = 0;
            // As if all of the time went by the pixels: some does not, and the next time round sees to that.
            float fits = share() * (float) Math.sqrt(PICTURE_NANOS * EYES_MOST / middle);
            next = Math.min(Math.max((int) Math.ceil((1f - fits) / STEP - 1e-3f), step + 1), last);
            if (next != step) {
                stepBefore = step;
                tookBefore = middle;
                waited = asking > PICTURE_NANOS * EYES_MOST && asking >= middle * WAITED;
                smallerUntil = now + STAYS_SMALLER;
            }
        } else if (step > 0) {
            float larger = (share() + STEP) / share();
            if (middle * larger * larger > PICTURE_NANOS * EYES_EASY) {
                easySince = 0;
            } else if (easySince == 0) {
                easySince = now;
            } else if (now - easySince >= EASY_FOR && now >= smallerUntil) {
                easySince = 0;
                next = step - 1;
            }
        }
        if (next == step) {
            return false;
        }
        Log.info(String.format(Locale.ROOT, "the headset's eyes are drawn at %.2f of the graphics mode's size: they took the graphics card %.1f ms at %.2f, and the processor %.1f ms",
                1f - next * STEP, middle / 1e6, share(), asking / 1e6));
        step = next;
        settled = now + SETTLES;
        return true;
    }

    private static final int GL_TIMESTAMP = 0x8E28, GL_QUERY_RESULT = 0x8866, GL_QUERY_RESULT_AVAILABLE = 0x8867;
    private int began, ended;
    /** Whether the two are asked of a picture whose answer has not been read, and whether of the one being drawn. */
    private boolean asked, asking;
    private long beganAt, asksTook;

    /** Instead of begin where the size is the player's own: nothing is timed, and an answer on its way is not counted. */
    void leave() {
        asked = false;
        asking = false;
        count = 0;
        stepBefore = -1;
        doubted = false;
        provenOnce = false;
    }

    /** Before the eyes are drawn. One picture is timed at a time. */
    void begin(long now) {
        if (began == 0) {
            began = GL15.glGenQueries();
            ended = GL15.glGenQueries();
        }
        if (asked) {
            if (GL15.glGetQueryObjecti(ended, GL_QUERY_RESULT_AVAILABLE) == 0) {
                return;
            }
            took(now, GL33.glGetQueryObjecti64(ended, GL_QUERY_RESULT) - GL33.glGetQueryObjecti64(began, GL_QUERY_RESULT), asksTook);
            asked = false;
        }
        GL33.glQueryCounter(began, GL_TIMESTAMP);
        beganAt = now;
        asking = true;
    }

    /** After both, whether or not they were drawn. */
    void end(boolean drawn) {
        if (asking && drawn) {
            GL33.glQueryCounter(ended, GL_TIMESTAMP);
            asksTook = System.nanoTime() - beganAt;
            asked = true;
        }
        asking = false;
    }
}
