package com.cameraunlock.zomboid;

import static com.cameraunlock.zomboid.Checks.check;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.locks.LockSupport;
import zombie.core.textures.Texture;

/** Tests of the order in which the sprites asked for are read: see SpriteColours.next. */
final class SpriteColourTests {
    private SpriteColourTests() {}

    static void run() {
        Checks.run("aSpriteAskedNearTheEyeIsReadBeforeOnesAskedEarlierFarOff", SpriteColourTests::aSpriteAskedNearTheEyeIsReadBeforeOnesAskedEarlierFarOff);
        Checks.run("spritesAskedAsNearAreReadAsTheyWereAsked", SpriteColourTests::spritesAskedAsNearAreReadAsTheyWereAsked);
        Checks.run("aSpriteAskedFromNoPlaceIsReadFirst", SpriteColourTests::aSpriteAskedFromNoPlaceIsReadFirst);
        Checks.run("aSheetNotOnTheCardYetWaitsBehindEveryOther", SpriteColourTests::aSheetNotOnTheCardYetWaitsBehindEveryOther);
        Checks.run("aSlowPictureReadsForLonger", SpriteColourTests::aSlowPictureReadsForLonger);
        Checks.run("eachViewsSpritesGoByItsOwnEye", SpriteColourTests::eachViewsSpritesGoByItsOwnEye);
        Checks.run("aSpriteIsReadBesideTheDrawing", SpriteColourTests::aSpriteIsReadBesideTheDrawing);
        Checks.run("aSheetLetGoOfWhileItIsReadIsReadAgain", SpriteColourTests::aSheetLetGoOfWhileItIsReadIsReadAgain);
    }

    private static float[] eyes(float... xy) {
        float[] eyes = new float[View.COUNT * 2];
        Arrays.fill(eyes, Float.NaN);
        System.arraycopy(xy, 0, eyes, 0, xy.length);
        return eyes;
    }

    private static SpriteColours.Ask ask(int sheet, int view, float x, float y) {
        return new SpriteColours.Ask(new Texture(sheet, 64, 128), view, x, y);
    }

    private static void aSlowPictureReadsForLonger() {
        check(SpriteColours.readsFor(8_000_000L) == 2_000_000L, "a picture 8 ms after the last reads for 2 ms");
        check(SpriteColours.readsFor(120_000_000L) == 15_000_000L, "one 120 ms after it for 15, or the sheets behind wait seconds");
    }

    /** The clinic's wainscot, asked for as the eye came into the clinic, behind the sheets of the street the eye had left. */
    private static void aSpriteAskedNearTheEyeIsReadBeforeOnesAskedEarlierFarOff() {
        ArrayList<SpriteColours.Ask> waiting = new ArrayList<>();
        for (int sheet = 1; sheet <= 60; sheet++) {
            waiting.add(ask(sheet, 0, 6185f, 5343f));
        }
        waiting.add(ask(1035, 0, 6124f, 5244f));
        int next = SpriteColours.next(waiting, eyes(6124.5f, 5248.5f));
        check(waiting.get(next).texture().getID() == 1035, "the sheet read next is the wainscot's: " + waiting.get(next).texture().getID());
    }

    private static void spritesAskedAsNearAreReadAsTheyWereAsked() {
        ArrayList<SpriteColours.Ask> waiting = new ArrayList<>();
        waiting.add(ask(7, 0, 100f, 100f));
        waiting.add(ask(8, 0, 100f, 100f));
        check(SpriteColours.next(waiting, eyes(0f, 0f)) == 0, "the first asked of two as near");
    }

    private static void aSpriteAskedFromNoPlaceIsReadFirst() {
        ArrayList<SpriteColours.Ask> waiting = new ArrayList<>();
        waiting.add(ask(7, 0, 1f, 1f));
        waiting.add(ask(8, 0, Float.NaN, Float.NaN));
        check(SpriteColours.next(waiting, eyes(0f, 0f)) == 1, "a sprite asked for outside a chunk's build is read first");
        check(SpriteColours.next(waiting, eyes()) == 0, "and so is every sprite while the eye is not known, in the order they were asked");
    }

    private static void aSheetNotOnTheCardYetWaitsBehindEveryOther() {
        ArrayList<SpriteColours.Ask> waiting = new ArrayList<>();
        waiting.add(ask(7, 0, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY));
        waiting.add(ask(8, 0, 900f, 900f));
        check(SpriteColours.next(waiting, eyes(0f, 0f)) == 1, "a sheet put behind is read after one far off");
        waiting.remove(1);
        waiting.add(ask(9, 0, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY));
        check(SpriteColours.next(waiting, eyes(0f, 0f)) == 0, "and of those put behind, the first");
    }

    private static void eachViewsSpritesGoByItsOwnEye() {
        ArrayList<SpriteColours.Ask> waiting = new ArrayList<>();
        waiting.add(ask(7, 0, 50f, 50f));
        waiting.add(ask(8, 1, 500f, 500f));
        check(SpriteColours.next(waiting, eyes(0f, 0f, 501f, 501f)) == 1, "the second player's sprite, by the second player's eye");
    }

    private static SpriteGeometry.Frame frame() {
        SpriteGeometry.Frame frame = new SpriteGeometry.Frame();
        frame.scale = 1f;
        frame.width = 64f;
        frame.height = 128f;
        return frame;
    }

    /** Lets the reader finish: true once a picture finds nothing left of the sheet, false after ten seconds. */
    private static boolean readOut(long forNanos) {
        for (int i = 0; i < 2000; i++) {
            if (!SpriteColours.pictureForTests(forNanos)) {
                return true;
            }
            try {
                Thread.sleep(5L);
            } catch (InterruptedException stopped) {
                throw new IllegalStateException(stopped);
            }
        }
        return false;
    }

    /** The first of a kind of tree held a picture for 42 ms as it was read by the thread that draws. */
    private static void aSpriteIsReadBesideTheDrawing() {
        Texture blank = new Texture(4001, 64, 128);
        check(Flats.of(blank, frame(), Flats.FLOOR, 0f, 0f, 0f) == Flats.PENDING, "a floor is pending when first asked for");
        int before = SpriteColours.readings();
        SpriteColours.readForTests(blank, 3, ByteBuffer.allocateDirect(64 * 128 * 4), 64, 128);
        for (int i = 0; i < 2000 && Masonry.unread(blank); i++) {
            LockSupport.parkNanos(5_000_000L);
        }
        check(!Masonry.unread(blank), "it is read with no picture drawn");
        for (int i = 0; i < 2000 && SpriteColours.leftForTests() < 0; i++) {
            LockSupport.parkNanos(5_000_000L);
        }
        check(SpriteColours.leftForTests() == 1, "asked for three times it is made once, or the graphics card holds pictures nothing gives back: " + SpriteColours.leftForTests());
        check(Flats.of(blank, frame(), Flats.FLOOR, 0f, 0f, 0f) == Flats.PENDING, "what the thread that draws has to do is left to it");
        check(SpriteColours.readings() == before, "and the sprite is not told as read until that is done");
        check(readOut(0L), "pictures then see it done");
        check(Flats.of(blank, frame(), Flats.FLOOR, 0f, 0f, 0f) == 0, "and the blank floor has no picture");
        check(SpriteColours.readings() == before + 1 && SpriteColours.answeredSince(blank, before), "told once");
        boolean[] ran = new boolean[1];
        SpriteColours.onDrawing(() -> ran[0] = true);
        check(ran[0], "on any other thread it is done at once");
    }

    private static void aSheetLetGoOfWhileItIsReadIsReadAgain() {
        Texture blank = new Texture(4002, 64, 128);
        int before = SpriteColours.readings();
        SpriteColours.readForTests(blank, 1, ByteBuffer.allocateDirect(64 * 128 * 4), 64, 128);
        SpriteColours.letGoOfThePage();
        check(readOut(0L), "the reader gives it up");
        check(SpriteColours.readings() == before && !SpriteColours.answeredSince(blank, before), "and its sprites are not told as read");
        SpriteColours.readForTests(blank, 1, ByteBuffer.allocateDirect(64 * 128 * 4), 64, 128);
        check(readOut(0L) && SpriteColours.answeredSince(blank, before), "copied again they are");
    }
}
