package com.cameraunlock.zomboid;

/**
 * The time each picture is of: when it comes up on the screen, and not when its drawing began.
 *
 * With vertical sync a picture comes up on one of the screen's own beats, however unevenly the
 * drawing begins. Drawn from where the eye was as each began, a car goes 5 ms of its way in one
 * beat and 12 in the next, which looks like frames being skipped.
 */
final class PicturePace {
    /** The beat is moved towards what the clock says by this share of what is between them. */
    private static final double DRIFT = 0.05;
    /** Further from the beat than this many of them, it is begun afresh. */
    private static final int LOST = 12;

    /** Pictures coming this much quicker than the screen has beats are not waiting for them, whatever the game's setting says. */
    private static final double QUICKER = 0.85;

    private long last, askedAt;
    /** How far apart pictures have been begun lately, nanoseconds: over the last sixty or so, a few of which can come close together. */
    private double apart;
    private long draws, card;

    /**
     * When the picture begun now comes up: never before the one last asked of.
     *
     * @param beat   how long the screen has each picture up
     * @param synced whether pictures come up on the screen's beat
     */
    long comesUp(long now, long beat, boolean synced) {
        double gap = Math.min(now - askedAt, 2 * beat);
        apart = askedAt == 0 ? gap : apart + (gap - apart) / 64;
        askedAt = now;
        long expected = now + takes(beat);
        if (!synced || apart < QUICKER * beat || last == 0 || Math.abs(expected - last) > LOST * beat) {
            return last = Math.max(last, expected);
        }
        long on = last + Math.max(1, Math.round((expected - last) / (double) beat)) * beat;
        return last = on + Math.round((expected - on) * DRIFT);
    }

    /** From a picture's beginning to the screen: the drawing thread's part, and half a beat for the graphics card's. */
    private long takes(long beat) {
        return draws + beat / 2;
    }

    /** A picture of our own took the drawing thread so long. */
    void drew(long nanos) {
        draws += (Math.min(nanos, 30_000_000L) - draws) / 8;
    }

    /**
     * One of the game's took it so long, the wait to hand it over counted in, so it says only that a
     * picture is no slower than that. Told of our own alone, a stretch slow enough to have none drawn
     * would have none drawn ever after.
     */
    void gameDrew(long nanos) {
        if (nanos < draws) {
            drew(nanos);
        }
    }

    /** The graphics card took so long over one of our own. */
    void cardTook(long nanos) {
        card += (Math.min(nanos, 60_000_000L) - card) / 8;
    }

    /**
     * Whether the graphics card can be given a picture while it has the last still to draw, and not
     * fall behind. A quick card waits for the screen to take one before it goes on with the next, and
     * that wait is in what it is told to have taken: a card that has 5 ms of work reads as a beat, and a little over.
     */
    boolean cardKeepsUp(long beat) {
        return card < beat * 5 / 4;
    }

    /**
     * When a picture of our own is to be begun for the first beat none is drawn for. Where the thread
     * is longer than a beat over one, only every second beat or so can have one, and the game's own
     * next frame is given longer to come.
     */
    long due(long beat) {
        long beats = Math.max(1, Math.ceilDiv(draws, beat));
        return last + beats * beat - takes(beat) + (beats > 1 ? beat / 2 : 0);
    }
}
