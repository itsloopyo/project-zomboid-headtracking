package com.cameraunlock.zomboid;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

/** Tests of where a VR headset's eyes are in the game's world, what each sees, and what HeadStart is told and tells. */
final class HeadsetTests {
    private static final float NEAR = 1e-4f;

    private HeadsetTests() {}

    static void run() {
        Checks.run("headMovesAndTurnsInTheRoomAsItDoesInTheHeadset", HeadsetTests::headMovesAndTurnsInTheRoomAsItDoesInTheHeadset);
        Checks.run("offCentreLensProjectsItsEdgesToThePicturesEdges", HeadsetTests::offCentreLensProjectsItsEdgesToThePicturesEdges);
        Checks.run("onePictureHoldsAllThatEitherEyeSees", HeadsetTests::onePictureHoldsAllThatEitherEyeSees);
        Checks.run("aimTurnsTheRoomOnlyFromTheEdgeOfItsReach", HeadsetTests::aimTurnsTheRoomOnlyFromTheEdgeOfItsReach);
        Checks.run("eyesAreAsFarApartInTheWorldAsInTheHeadset", HeadsetTests::eyesAreAsFarApartInTheWorldAsInTheHeadset);
        Checks.run("headNeverMovesTheAim", HeadsetTests::headNeverMovesTheAim);
        Checks.run("whatIsHeldTurnsWithTheAimAndStandsStillUnderTheHead", HeadsetTests::whatIsHeldTurnsWithTheAimAndStandsStillUnderTheHead);
        Checks.run("leanStopsShortOfAWallAndKeepsItsWay", HeadsetTests::leanStopsShortOfAWallAndKeepsItsWay);
        Checks.run("walkHasNoBobAndACrouchIsQuick", HeadsetTests::walkHasNoBobAndACrouchIsQuick);
        Checks.run("placeAheadIsInTheMiddleOfThePanel", HeadsetTests::placeAheadIsInTheMiddleOfThePanel);
        Checks.run("headStartsStructsAreReadAndWrittenWhereItHasThem", HeadsetTests::headStartsStructsAreReadAndWrittenWhereItHasThem);
        Checks.run("aWaitingHeadsetIsGivenPictures", HeadsetTests::aWaitingHeadsetIsGivenPictures);
        Checks.run("everyEyeHasThePeopleInIt", HeadsetTests::everyEyeHasThePeopleInIt);
        Checks.run("eachEyesAirIsItsOwn", HeadsetTests::eachEyesAirIsItsOwn);
        Checks.run("nothingIsShownThatWasNotDrawn", HeadsetTests::nothingIsShownThatWasNotDrawn);
        Checks.run("aTurningHeadHasRoomOnline", HeadsetTests::aTurningHeadHasRoomOnline);
        Checks.run("theMarkIsWhereTheCleanAimIs", HeadsetTests::theMarkIsWhereTheCleanAimIs);
        Checks.run("aFrameIsForTheWindowUntilSaidOtherwise", HeadsetTests::aFrameIsForTheWindowUntilSaidOtherwise);
        Checks.run("theMarkIsOnTheShotWithTheLeanHeldBack", HeadsetTests::theMarkIsOnTheShotWithTheLeanHeldBack);
        Checks.run("headStartIsLookedForUntilItIsThere", HeadsetTests::headStartIsLookedForUntilItIsThere);
        Checks.run("aLinkThatThrowsLeavesTheGameWithoutVr", HeadsetTests::aLinkThatThrowsLeavesTheGameWithoutVr);
        Checks.run("theMarkGoesByWhatThePictureHasThere", HeadsetTests::theMarkGoesByWhatThePictureHasThere);
        Checks.run("aSearchThatThrowsIsNotMadeAgain", HeadsetTests::aSearchThatThrowsIsNotMadeAgain);
        Checks.run("aLabelIsOnItsThingWithTheLeanHeldBack", HeadsetTests::aLabelIsOnItsThingWithTheLeanHeldBack);
        Checks.run("theHudsFrameIsHandedOver", HeadsetTests::theHudsFrameIsHandedOver);
        Checks.run("theEyesAreDrawnSmallerUntilTheyAreInTime", HeadsetTests::theEyesAreDrawnSmallerUntilTheyAreInTime);
        Checks.run("aProcessorThatIsLateDoesNotShrinkTheEyes", HeadsetTests::aProcessorThatIsLateDoesNotShrinkTheEyes);
        Checks.run("theArmsStartWhereTheBodyWasDrawnInAHeadsetAlone", HeadsetTests::theArmsStartWhereTheBodyWasDrawnInAHeadsetAlone);
        Checks.run("aModeThatDrawsMoreComesDownAsFarAsMedium", HeadsetTests::aModeThatDrawsMoreComesDownAsFarAsMedium);
        Checks.run("aCrowdThatComesAndGoesDoesNotKeepChangingTheEyes", HeadsetTests::aCrowdThatComesAndGoesDoesNotKeepChangingTheEyes);
        Checks.run("aProcessorThatIsLateNowMoreAndNowLessDoesNotShrinkTheEyes", HeadsetTests::aProcessorThatIsLateNowMoreAndNowLessDoesNotShrinkTheEyes);
        Checks.run("aDriverThatHoldsTheProcessorUpForTheCardDoesNotStopTheEyesGettingSmaller", HeadsetTests::aDriverThatHoldsTheProcessorUpForTheCardDoesNotStopTheEyesGettingSmaller);
        Checks.run("aCrowdStillGatheringDoesNotStopTheEyesGettingSmaller", HeadsetTests::aCrowdStillGatheringDoesNotStopTheEyesGettingSmaller);
        Checks.run("aPlaceOneEyeSeesIsFoundInTheOthersPicture", HeadsetTests::aPlaceOneEyeSeesIsFoundInTheOthersPicture);
        Checks.run("aHitchDoesNotShrinkTheEyes", HeadsetTests::aHitchDoesNotShrinkTheEyes);
    }

    private static void theMarkGoesByWhatThePictureHasThere() {
        near(MarkDepth.chosen(1.5f, 28f, 30f), 28, "over a stooping back, on the house behind and not the person");
        near(MarkDepth.chosen(12f, 3f, 30f), 3, "on a car the game does not stop the aim at");
        near(MarkDepth.chosen(1.5f, MarkDepth.NOTHING, 30f), 30, "past everything");
        near(MarkDepth.chosen(5f, MarkDepth.UNKNOWN, 30f), 5, "the game's where the picture cannot tell");
        check(MarkDepth.chosen(-1f, 3f, 30f) < 0f, "no mark stays none");
        ViewCamera.Pose eye = new ViewCamera.Pose();
        ViewCamera.clean(eye, 10600.25, 9400.5, 1.6, 0.7f, -0.3f);
        float[] out = new float[3];
        MarkDepth.seen(eye, eye.forwardX * 2.0, eye.forwardY * 2.0, eye.forwardUp * 2.0, out);
        near(out[0], 0, "ahead is not to the right");
        near(out[1], 0, "nor above");
        near(out[2], 2, "but as far ahead as it is");
        check(source("WorldScene.java").contains("HeadsetView.drew(view,standsAt,MarkDepth.chosen(stands.along,view.pipeline.markDepth.along,FirstPerson.FAR_MARK),stands.madeBy);"),
                "the mark is drawn at the depth chosen");
        check(source("Pipeline.java").contains("if(eyes!=null&&first){markDepth.ask(sceneDepth,camera,aimShown,"), "the picture is asked for it, once a picture and in a headset alone");
        String shaders = source("PipelineShaders.java");
        check(shaders.contains("if(uSunTaps.y<-0.5)") && source("Pipeline.java").contains("to.set(\"uSunTaps\",fewerTaps?1f:0f,eyes!=null?-1f:"), "both eyes sift by the place and not the pixel");
        check(source("Pipeline.java").contains("shadedAndLit&&!seated&&eyes==null){drawDust("), "no dust in a headset, where a clear sky was full of white points");
        check(source("Pipeline.java").contains("ownTone&&eyes==null?style.sharpen:0f"), "an eye's picture, which is not steadied, is not sharpened for it");
    }

    /** Gives a pace pictures at 90 a second for a while, each taking the card what the size drawn makes of `whole` milliseconds, `fixed` of them whatever the size. */
    private static long paced(EyePace pace, long now, double seconds, double whole, double fixed) {
        for (long until = now + (long) (seconds * 1e9); now < until; now += EyePace.PICTURE_NANOS) {
            pace.took(now, (long) ((fixed + (whole - fixed) * pace.share() * pace.share()) * 1e6), 3_000_000L);
        }
        return now;
    }

    private static void theEyesAreDrawnSmallerUntilTheyAreInTime() {
        double most = EyePace.PICTURE_NANOS * EyePace.EYES_MOST / 1e6;
        EyePace pace = new EyePace();
        long now = paced(pace, 1, 20, 6, 2);
        near(pace.share(), 1, "a picture in time is drawn whole");
        now = paced(pace, now, 20, 12.5, 4);
        double takes = 4 + 8.5 * pace.share() * pace.share();
        check(pace.share() < 1f && takes <= most, "one that is late is drawn smaller until it is in time: " + takes + " ms");
        float held = pace.share();
        now = paced(pace, now, 60, 12.5, 4);
        near(pace.share(), held, "and stays at that size, not going back and forth");
        now = paced(pace, now, 20, 60, 30);
        near(pace.share(), EyePace.LEAST, "never smaller than the least, however late");
        now = paced(pace, now, 3, 5, 2);
        near(pace.share(), EyePace.LEAST, "not larger again at once");
        paced(pace, now, 180, 5, 2);
        near(pace.share(), 1, "but in the end, with time to spare");
        check(source("Pipeline.java").contains("if(eyes!=null&&Quality.sizeIsOurs(view.index)){eyePace.mode(System.nanoTime(),Math.round((double)viewport[2]*scale*viewport[3]*scale));scale*=eyePace.share();}"), "a monitor's picture and Custom's size are left alone");
    }

    private static void aModeThatDrawsMoreComesDownAsFarAsMedium() {
        long high = 3_686_400L, medium = Math.round(high * 0.64);
        EyePace pace = new EyePace();
        pace.mode(1, medium);
        long now = paced(pace, 1, 30, 40, 4);
        near(pace.share(), EyePace.LEAST, "Medium at its smallest");
        double was = medium * pace.share() * pace.share();
        pace.mode(now, high);
        double is = high * pace.share() * pace.share();
        check(Math.abs(is - was) < was * 0.15, "a change of mode leaves the eyes about the size they were: " + is + " pixels after " + was);
        float at = pace.share();
        paced(pace, now, 1.9, 40, 4);
        near(pace.share(), at, "and is not judged while its textures are made");
        EyePace fresh = new EyePace();
        fresh.mode(1, high);
        paced(fresh, 1, 30, 40, 4);
        check(high * fresh.share() * fresh.share() < was * 1.05 && high * fresh.share() * fresh.share() > was * 0.85, "High may be as small as Medium: " + fresh.share());
        fresh.mode(now, 900_000L);
        check(fresh.share() >= EyePace.LEAST, "and a mode that draws little is not made smaller than its own least");
    }

    /** The shade in a corner is read off one eye's picture, and has to be the same in both: see PipelineShaders.OCCLUSION. */
    private static void aPlaceOneEyeSeesIsFoundInTheOthersPicture() {
        HeadsetRoom.EyePicture left = eyeAt(-0.032, -0.21f), right = eyeAt(0.032, 0.21f);
        float[] rows = new float[12];
        for (float yaw : new float[] {0f, 0.1f}) {
            right = eyeAt(0.032, 0.21f);
            ViewCamera.turn(right.pose, yaw, 0f, 0f, true);
            right.seenFrom(left, rows);
            for (float[] place : new float[][] {{0f, 0f, 1f}, {0.9f, -0.4f, 1.5f}, {-2f, 1f, 4f}, {30f, 5f, 40f}}) {
                ViewCamera.Pose from = left.pose, to = right.pose;
                double x = from.exactX() + place[0] * from.rightX + place[1] * from.upX + place[2] * from.forwardX - to.exactX();
                double y = from.exactY() + place[0] * from.rightY + place[1] * from.upY + place[2] * from.forwardY - to.exactY();
                double up = from.exactUp() + place[0] * from.rightUp + place[1] * from.upUp + place[2] * from.forwardUp - to.exactUp();
                double ahead = x * to.forwardX + y * to.forwardY + up * to.forwardUp;
                near(said(rows, 0, place) / said(rows, 8, place), (x * to.rightX + y * to.rightY + up * to.rightUp) / ahead / (right.tanHalf * right.aspect) - right.centreX,
                        "across the other eye's picture");
                near(said(rows, 4, place) / said(rows, 8, place), (x * to.upX + y * to.upY + up * to.upUp) / ahead / right.tanHalf - right.centreY, "and up it");
            }
        }
        String shade = PipelineShaders.OCCLUSION.replaceAll("\\s", "");
        check(shade.split("counted\\(", -1).length == 6 && shade.split("shown\\(", -1).length == 3,
                "every place the shade is read from is asked of both pictures");
        check(source("Pipeline.java").contains("eyes[1-i].seenFrom(eye,inOtherEye);") && source("Pipeline.java").split("Arrays\\.fill\\(inOtherEye,0f\\);",-1).length==3,
                "for each eye, and not on a monitor, nor after an eye whose drawing threw");
    }

    private static HeadsetRoom.EyePicture eyeAt(double aside, float centre) {
        HeadsetRoom.EyePicture eye = new HeadsetRoom.EyePicture();
        ViewCamera.clean(eye.pose, 0, 0, 0, 0.7f, -0.35f);
        ViewCamera.turn(eye.pose, 0f, 0f, 0.1f, true);
        eye.pose.eyeAt(10778.5 + aside * eye.pose.rightX, 9765.5 + aside * eye.pose.rightY, 0.7 + aside * eye.pose.rightUp);
        eye.tanHalf = 1.1f;
        eye.aspect = 0.9f;
        eye.centreX = centre;
        eye.centreY = -0.05f;
        return eye;
    }

    private static double said(float[] rows, int at, float[] place) {
        return rows[at] * place[0] + rows[at + 1] * place[1] + rows[at + 2] * place[2] + rows[at + 3];
    }

    private static void aCrowdThatComesAndGoesDoesNotKeepChangingTheEyes() {
        EyePace pace = new EyePace();
        long now = 1;
        int changes = 0;
        for (int crowd = 0; crowd < 12; crowd++) {
            float before = pace.share();
            now = paced(pace, now, 5, 13, 4);
            changes += pace.share() != before ? 1 : 0;
            before = pace.share();
            now = paced(pace, now, 5, 5, 2);
            changes += pace.share() != before ? 1 : 0;
        }
        check(changes <= 5, "a crowd every ten seconds for two minutes changes the size a few times at most: " + changes);
    }

    private static void aProcessorThatIsLateDoesNotShrinkTheEyes() {
        EyePace pace = new EyePace();
        long now = 1;
        int small = 0, all = 0, tries = 0;
        for (; now < 120_000_000_000L; now += 14_000_000L) {
            float was = pace.share();
            pace.took(now, 14_000_000L, 3_000_000L);
            tries += pace.share() < was ? 1 : 0;
            small += pace.share() < 1f ? 1 : 0;
            all++;
        }
        check(small < all / 10, "a size that saves nothing is given up again: small in " + small + " of " + all);
        check(tries <= 5, "and tried less and less often: " + tries + " times in two minutes");
        paced(pace, now, 170, 12.5, 4);
        check(pace.share() < 1f, "and tried again later, once the card is what is late");
    }

    private static void theArmsStartWhereTheBodyWasDrawnInAHeadsetAlone() {
        String characters = source("Characters.java");
        check(characters.contains("ArmHolds.bodysShoulders=shouldersKnown&&view.pipeline.eyes!=null&&!view.pipeline.seated?shoulders:null;"), "on a monitor and in a seat the arms start where they always did");
        check(characters.contains("if(view.pipeline.eyes!=null&&holding!=null){noteShoulders(data);}"), "the body's shoulders are noted as it is drawn under something held up");
        check(source("WorldScene.java").contains("view.characters.bothEyesDrawn();"), "and used from the next picture on, the same for both eyes");
    }

    /** The card's time then is the processor's, and goes up and down with it: a smaller size once looked proven by that, and stayed. */
    private static void aProcessorThatIsLateNowMoreAndNowLessDoesNotShrinkTheEyes() {
        java.util.Random random = new java.util.Random(5);
        EyePace pace = new EyePace();
        long now = 1, takes = 14_000_000L;
        int small = 0, all = 0;
        for (int i = 0; now < 300_000_000_000L; i++, now += 14_000_000L) {
            if (i % 70 == 0) {
                takes = (long) (14_000_000L * (1 + 0.1 * random.nextGaussian()));
            }
            pace.took(now, takes, takes - 500_000L);
            small += pace.share() < 1f ? 1 : 0;
            all++;
        }
        check(small < all / 10 && pace.share() == 1f, "the eyes keep their size but for a try now and then: small in " + small + " of " + all);
        pace = new EyePace();
        for (long until = now + 5_000_000_000L; now < until; now += EyePace.PICTURE_NANOS) {
            pace.took(now, (long) (10_000_000L * pace.share() * pace.share()), 8_600_000L);
        }
        check(pace.share() < 1f, "a busy processor that is in time does not keep the card from being helped");
    }

    /** Seen in a quiet place in Medium: 11.6 ms on the card and 10.8 on the processor, in time once the eyes were 0.85 of their size. */
    private static void aDriverThatHoldsTheProcessorUpForTheCardDoesNotStopTheEyesGettingSmaller() {
        EyePace pace = new EyePace();
        long now = 1;
        for (; now < 10_000_000_000L; now += EyePace.PICTURE_NANOS) {
            double card = 3 + 8.6 * pace.share() * pace.share();
            pace.took(now, (long) (card * 1e6), (long) ((card - 0.8) * 1e6));
        }
        double takes = 3 + 8.6 * pace.share() * pace.share();
        check(takes <= EyePace.PICTURE_NANOS * EyePace.EYES_MOST / 1e6, "in time: " + takes + " ms");
    }

    private static void aCrowdStillGatheringDoesNotStopTheEyesGettingSmaller() {
        EyePace pace = new EyePace();
        long now = 1;
        for (int i = 0; i < 90 * 8; i++, now += EyePace.PICTURE_NANOS) {
            double whole = Math.min(9.6 + i / 90.0, 14);
            pace.took(now, (long) ((3 + (whole - 3) * pace.share() * pace.share()) * 1e6), 3_000_000L);
        }
        double takes = 3 + 11 * pace.share() * pace.share();
        check(takes <= EyePace.PICTURE_NANOS * EyePace.EYES_MOST / 1e6, "in time seconds after a crowd gathered: " + takes + " ms");
    }

    private static void aHitchDoesNotShrinkTheEyes() {
        EyePace pace = new EyePace();
        long now = 1;
        for (int i = 0; i < 900; i++) {
            now += EyePace.PICTURE_NANOS;
            pace.took(now, i % 30 == 0 ? 80_000_000L : 6_000_000L, 3_000_000L);
        }
        near(pace.share(), 1, "a slow picture now and then is not the size's doing");
    }

    private static void headStartIsLookedForUntilItIsThere() {
        int[] looked = new int[1], asked = new int[1];
        boolean[] there = new boolean[1];
        HeadsetView.Search search = new HeadsetView.Search(() -> {
            looked[0]++;
            return there[0];
        }, () -> {
            asked[0]++;
            return null;
        });
        long again = HeadsetView.Search.AGAIN_NANOS;
        search.look(-5L);
        search.look(again - 10L);
        check(looked[0] == 1, "not looked for at every picture");
        search.look(again);
        check(looked[0] == 2 && asked[0] == 0, "looked for again while it is not there");
        there[0] = true;
        search.look(2 * again);
        search.look(4 * again);
        check(looked[0] == 3 && asked[0] == 1, "found, it is asked once, with no VR in it either");

    }

    /** Looking for it throws, and the frame goes on. */
    private static void aSearchThatThrowsIsNotMadeAgain() {
        HeadsetView.Search before = HeadsetView.search;
        int[] asked = new int[1];
        try {
            for (Throwable thrown : new Throwable[] {new IllegalStateException("no such function"), new UnsatisfiedLinkError("no such library")}) {
                asked[0] = 0;
                HeadsetView.headset = null;
                HeadsetView.search = new HeadsetView.Search(() -> true, () -> {
                    asked[0]++;
                    if (thrown instanceof Error error) {
                        throw error;
                    }
                    throw (RuntimeException) thrown;
                });
                HeadsetView.begin();
                check(asked[0] == 1 && HeadsetView.headset == null && !HeadsetView.isUp(), "finding it threw, and the game goes on");
                check(HeadsetView.search.look(Long.MAX_VALUE) == null && asked[0] == 1, "and it is not looked for again");
            }
        } finally {
            HeadsetView.closing();
            HeadsetView.search = before;
        }
    }

    /** A label over a thing 3 m off was put on the panel as if the headset's head were where the walls held the picture's. */
    private static void aLabelIsOnItsThingWithTheLeanHeldBack() {
        Headset.Frame headset = headset();
        headset.headAt[0] = 0.4f;
        float[] held = {0.1f, 0f, 0f}, out = new float[2];
        check(HeadsetRoom.onPanel(headset, held, new float[] {0.1f, 0f, -3f}, 16f / 9f, out), "a thing straight ahead of the picture's head");
        near(out[0], 0.4 / 1.4, "is on the panel straight ahead of the headset's");
    }

    private static void theHudsFrameIsHandedOver() {
        HeadsetView.drew(null, new HeadsetRoom.Placed(), -1f, 7L);
        check(HeadsetView.pictures.hudFrame == 7L, "the frame the HUD was laid out by");
        HeadsetView.closing();
    }

    /** A headset one of whose calls throws, by name. */
    private static final class Thrower implements Headset {
        private final String at;
        private int ended, state = WAITING;

        Thrower(String at) {
            this.at = at;
        }

        private void does(String what) {
            if (at.contains(what)) {
                throw new IllegalStateException(what);
            }
        }

        @Override
        public int begin(Frame out) {
            does("begin");
            return state;
        }

        @Override
        public void show(Pictures pictures) {}

        @Override
        public void end() {
            ended++;
            does("end");
        }

        @Override
        public void cannotBe(String why) {
            does("cannotBe");
        }
    }

    private static void aLinkThatThrowsLeavesTheGameWithoutVr() {
        HeadsetView.Search before = HeadsetView.search;
        try {
            for (String at : new String[] {"begin", "end", "cannotBe", "begin end"}) {
                Thrower thrower = new Thrower(at);
                HeadsetView.search = new HeadsetView.Search(() -> false, () -> null);
                HeadsetView.headset = thrower;
                HeadsetView.begun = false;
                if (at.equals("cannotBe")) {
                    HeadsetView.refused = "a test";
                } else if (at.equals("end")) {
                    HeadsetView.begin();
                    check(HeadsetView.headset == thrower, "it is taken up while it waits");
                    // VR is switched off.
                    thrower.state = Headset.OFF;
                    HeadsetView.begun = false;
                }
                HeadsetView.begin();
                check(HeadsetView.headset == null && !HeadsetView.isUp() && !HeadsetView.inWorld(), at + " threw, and the game goes on without the headset");
                int ended = thrower.ended;
                HeadsetView.begin();
                check(HeadsetView.headset == null && thrower.ended == ended, at + ": and it is not taken up again");
                HeadsetView.refused = null;
                HeadsetView.refusedTold = false;
            }
        } finally {
            HeadsetView.closing();
            HeadsetView.search = before;
            HeadsetView.refused = null;
            HeadsetView.refusedTold = false;
        }
    }

    /** The mark was 5.7 degrees off what the aim met: the picture's head was held off a wall and the headset's was not. */
    private static void theMarkIsOnTheShotWithTheLeanHeldBack() {
        HeadsetRoom.Stands stands = stands(0.4f, 0.6f, -0.2f);
        stands.leanMost = 0.1f;
        Headset.Frame headset = headset();
        headset.headAt[0] = 0.4f;
        System.arraycopy(about('y', 20), 0, headset.headTurn, 0, 4);
        HeadsetRoom.Placed placed = new HeadsetRoom.Placed();
        HeadsetRoom.place(stands, headset, 0f, 0f, new SmoothMotion.Place(), 0, 0f, placed, pictures());
        float[] mark = new float[3], met = new float[3], from = new float[3];
        HeadsetRoom.mark(placed, headset, 3f, mark);
        ViewCamera.Pose aim = placed.aim, head = placed.middle;
        HeadsetRoom.inRoom(placed.room, aim.exactX() + aim.forwardX * 3.0, aim.exactY() + aim.forwardY * 3.0, aim.exactUp() + aim.forwardUp * 3.0, met);
        HeadsetRoom.inRoom(placed.room, head.exactX(), head.exactY(), head.exactUp(), from);
        near(from[0], 0.1, "the picture's head is held to 0.1 m");
        for (int i = 0; i < 3; i++) {
            near(mark[i] - headset.headAt[i], met[i] - from[i], "the mark from the headset's head is what the aim met from the picture's, axis " + i);
        }
    }

    private static void aWaitingHeadsetIsGivenPictures() {
        check(HeadsetView.takesPictures(Headset.WAITING) && HeadsetView.takesPictures(Headset.FLAT) && HeadsetView.takesPictures(Headset.WORLD),
                "HeadStart opens the headset only once the game has shown it a picture");
        check(!HeadsetView.takesPictures(Headset.OFF) && !HeadsetView.takesPictures(Headset.FAILED), "and gets none with VR off");
        check(!HeadsetView.up(Headset.WAITING), "waiting, the game keeps its own pace");
    }

    private static String source(String file) {
        try {
            return java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/cameraunlock/zomboid", file)).replaceAll("\\s+", "");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void eachEyesAirIsItsOwn() {
        check(source("Pipeline.java").contains("}meter();if(first){readMeter();}"), "each eye is developed by the light round each place in its own picture: by the other eye's, one leg in a seat was twice as bright in one eye");
        check(source("Pipeline.java").contains("granTurismo,frameNanos);"), "and by the same levels, which move on once a picture");
        check(source("Pipeline.java").contains("\"uAirKept\",eyes==null&&airKeptFrame==frameNumber-1?"), "no eye's lit air is mixed with the other's");
    }

    private static void nothingIsShownThatWasNotDrawn() {
        check(source("WorldScene.java").contains("if(view.pipeline.eyesDrawn){HeadsetView.drew("), "eyes the pipeline returned without drawing are not handed over");
    }

    /** Online nothing is known of the turn between frames, and the head turns all the same. */
    private static void aTurningHeadHasRoomOnline() {
        for (boolean worn : new boolean[] {false, true}) {
            SmoothMotion smooth = new SmoothMotion();
            SmoothMotion.Look look = new SmoothMotion.Look();
            look.inHeadset = worn;
            long at = 1_000_000_000L;
            smooth.rates(look, 0f, at);
            look.headYaw = 0.2f;
            smooth.room(look, 0f, at + 33_000_000L);
            check(worn ? look.headRoomYaw > 0.5f : look.headRoomYaw == 0f, "room for the head's turn, headset " + worn + ": " + look.headRoomYaw);
        }
    }

    /** The game's own view was drawn in the headset's shape after first person: the frames are used again. */
    private static void aFrameIsForTheWindowUntilSaidOtherwise() {
        check(source("WorldScene.java").contains("scenes[nextScene].stands.drawn=false;headsetAspect=0f;returnscenes[nextScene];"), "no frame is handed out as the headset's");
    }

    private static void theMarkIsWhereTheCleanAimIs() {
        check(source("FirstPerson.java").contains("if(scene.stands.drawn){//Themarkisonwhattheaimmeets,foreithereye,andtheheadhasnopartinit.reticleLine.set(aimView);}"),
                "what is used and picked up in a headset goes by the clean aim");
    }

    /** The right eye had nobody in it, no body and no weapon: the first eye's picture let go of the frame's models. */
    private static void everyEyeHasThePeopleInIt() {
        String pipeline;
        try {
            pipeline = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/cameraunlock/zomboid/Pipeline.java")).replaceAll("\\s+", "");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        String done = "view.characters.done();";
        check(pipeline.contains("if(last){" + done + "}") && pipeline.indexOf(done) == pipeline.lastIndexOf(done), "only the last eye's picture lets go of the frame's models");
    }

    private static void check(boolean holds, String what) {
        Checks.check(holds, what);
    }

    private static void near(double is, double wanted, String what) {
        check(Math.abs(is - wanted) < NEAR, what + ": " + is + " and not " + wanted);
    }

    private static float[] about(char axis, double degrees) {
        float s = (float) Math.sin(Math.toRadians(degrees) / 2), c = (float) Math.cos(Math.toRadians(degrees) / 2);
        return new float[] {axis == 'x' ? s : 0f, axis == 'y' ? s : 0f, axis == 'z' ? s : 0f, c};
    }

    private static Headset.Frame headset() {
        Headset.Frame out = new Headset.Frame();
        for (int i = 0; i < 2; i++) {
            Headset.Eye eye = out.eyes[i];
            eye.at[0] = i == 0 ? -0.0315f : 0.0315f;
            eye.left = i == 0 ? -1.25f : -0.85f;
            eye.right = i == 0 ? 0.85f : 1.25f;
            eye.up = 1.05f;
            eye.down = -1.25f;
        }
        out.panelDistance = 2f;
        out.panelWidth = 2.8f;
        out.aimLeft = -0.5f;
        out.aimRight = 0.5f;
        return out;
    }

    private static HeadsetRoom.Stands stands(float body, float aim, float pitch) {
        HeadsetRoom.Stands out = new HeadsetRoom.Stands();
        ViewCamera.clean(out.room, 10600.25, 9400.5, 1.6, body, 0f);
        out.bodyYaw = body;
        out.aimYaw = aim;
        out.aimPitch = pitch;
        out.leanMost = Float.MAX_VALUE;
        return out;
    }

    private static HeadsetRoom.EyePicture[] pictures() {
        return new HeadsetRoom.EyePicture[] {new HeadsetRoom.EyePicture(), new HeadsetRoom.EyePicture()};
    }

    private static void headMovesAndTurnsInTheRoomAsItDoesInTheHeadset() {
        ViewCamera.Pose room = new ViewCamera.Pose(), out = new ViewCamera.Pose();
        // Facing +y, the right is -x.
        ViewCamera.clean(room, 100, 200, 1.6, (float) (Math.PI / 2), 0f);
        HeadsetRoom.within(room, new float[] {0.1f, 0.2f, -0.3f}, about('y', 0), out);
        near(out.exactX(), 99.9, "0.1 m to the right");
        near(out.exactY(), 200.3, "0.3 m ahead");
        near(out.exactUp(), 1.8, "0.2 m up");
        near(out.forwardY, 1, "a head not turned faces as the room does");
        // Against the view the mod's own head tracking turns the same way.
        ViewCamera.Pose turned = new ViewCamera.Pose();
        for (Object[] each : new Object[][] {{'y', -30.0, 30.0, 0.0, 0.0}, {'x', 20.0, 0.0, 20.0, 0.0}, {'z', 15.0, 0.0, 0.0, 15.0}}) {
            float[] turn = about((char) each[0], (double) each[1]), angles = new float[3];
            HeadsetRoom.within(room, new float[3], turn, out);
            turned.set(room);
            ViewCamera.turn(turned, (float) Math.toRadians((double) each[2]), (float) Math.toRadians((double) each[3]), (float) Math.toRadians((double) each[4]), true);
            same(out, turned, "turned about " + each[0]);
            HeadsetRoom.angles(turn, angles);
            for (int i = 0; i < 3; i++) {
                near(angles[i], Math.toRadians((double) each[2 + i]), "angle " + i + " about " + each[0]);
            }
        }
        near(HeadsetRoom.yaw(room), Math.PI / 2, "the way the room faces");
    }

    private static void same(ViewCamera.Pose a, ViewCamera.Pose b, String what) {
        near(a.rightX, b.rightX, what + ", right x");
        near(a.rightY, b.rightY, what + ", right y");
        near(a.rightUp, b.rightUp, what + ", right up");
        near(a.upX, b.upX, what + ", up x");
        near(a.upY, b.upY, what + ", up y");
        near(a.upUp, b.upUp, what + ", up up");
        near(a.forwardX, b.forwardX, what + ", ahead x");
        near(a.forwardY, b.forwardY, what + ", ahead y");
        near(a.forwardUp, b.forwardUp, what + ", ahead up");
    }

    private static void offCentreLensProjectsItsEdgesToThePicturesEdges() {
        for (Headset.Eye eye : headset().eyes) {
            HeadsetRoom.EyePicture picture = new HeadsetRoom.EyePicture();
            HeadsetRoom.lens(eye, picture);
            float[] m = new float[16];
            ViewCamera.projection(picture.tanHalf, picture.aspect, 0.05f, 100f, m);
            m[8] += picture.centreX;
            m[9] += picture.centreY;
            // At depth 1, w is 1 and what is 1 ahead has z of -1.
            near(m[0] * eye.left - m[8], -1, "the left edge");
            near(m[0] * eye.right - m[8], 1, "the right edge");
            near(m[5] * eye.down - m[9], -1, "the lower edge");
            near(m[5] * eye.up - m[9], 1, "the upper edge");
        }
    }

    private static void onePictureHoldsAllThatEitherEyeSees() {
        for (double canted : new double[] {0, 5, 10}) {
            Headset.Frame headset = headset();
            System.arraycopy(about('y', canted), 0, headset.eyes[0].turn, 0, 4);
            System.arraycopy(about('y', -canted), 0, headset.eyes[1].turn, 0, 4);
            HeadsetRoom.Cone cone = new HeadsetRoom.Cone();
            HeadsetRoom.holdBoth(headset, cone);
            ViewCamera.Pose head = new ViewCamera.Pose(), pose = new ViewCamera.Pose();
            ViewCamera.clean(head, 0, 0, 0, 0.7f, 0f);
            for (Headset.Eye eye : headset.eyes) {
                HeadsetRoom.within(head, eye.at, eye.turn, pose);
                for (int i = 0; i < 25; i++) {
                    float x = eye.left + (eye.right - eye.left) * (i % 5) / 4f, y = eye.down + (eye.up - eye.down) * (i / 5) / 4f;
                    for (float far : new float[] {1f, 5f, 100f}) {
                        double px = pose.exactX() + (pose.forwardX + pose.rightX * x + pose.upX * y) * far, py = pose.exactY() + (pose.forwardY + pose.rightY * x + pose.upY * y) * far,
                                pu = pose.exactUp() + (pose.forwardUp + pose.rightUp * x + pose.upUp * y) * far;
                        double ahead = px * head.forwardX + py * head.forwardY + pu * head.forwardUp;
                        double across = Math.abs(px * head.rightX + py * head.rightY + pu * head.rightUp) / ahead, up = Math.abs(px * head.upX + py * head.upY + pu * head.upUp) / ahead;
                        check(ahead > 0 && across <= cone.tanHalf * cone.aspect && up <= cone.tanHalf,
                                "a corner at (" + x + ", " + y + ") " + far + " m off, eyes canted " + canted + ", is in the one picture");
                    }
                }
            }
        }
    }

    private static void aimTurnsTheRoomOnlyFromTheEdgeOfItsReach() {
        near(HeadsetRoom.follow(1f, 1.3f, -0.5f, 0.5f), 1, "within its reach the aim leaves the room");
        near(HeadsetRoom.follow(1f, 1.7f, -0.5f, 0.5f), 1.2, "past it to the right the room comes along");
        near(HeadsetRoom.follow(1f, 0.2f, -0.5f, 0.5f), 0.7, "and to the left");
        near(Math.IEEEremainder(HeadsetRoom.follow(3.1f, -3.1f, -0.5f, 0.5f), 2 * Math.PI), 3.1, "over the seam of the circle");
    }

    private static void eyesAreAsFarApartInTheWorldAsInTheHeadset() {
        Headset.Frame headset = headset();
        System.arraycopy(about('y', 40), 0, headset.headTurn, 0, 4);
        HeadsetRoom.EyePicture[] eyes = pictures();
        HeadsetRoom.place(stands(0.4f, 0.4f, 0f), headset, 0f, 0f, new SmoothMotion.Place(), 0, 0f, new HeadsetRoom.Placed(), eyes);
        double x = eyes[1].pose.exactX() - eyes[0].pose.exactX(), y = eyes[1].pose.exactY() - eyes[0].pose.exactY(), up = eyes[1].pose.exactUp() - eyes[0].pose.exactUp();
        near(Math.sqrt(x * x + y * y + up * up), 0.063, "63 mm");
        check(x * eyes[0].pose.rightX + y * eyes[0].pose.rightY > 0, "the right eye is to the right");
    }

    private static void headNeverMovesTheAim() {
        HeadsetRoom.Placed still = new HeadsetRoom.Placed(), moved = new HeadsetRoom.Placed();
        Headset.Frame headset = headset();
        HeadsetRoom.place(stands(0.4f, 0.6f, -0.2f), headset, 0.05f, 0.02f, new SmoothMotion.Place(), 0, 0f, still, pictures());
        System.arraycopy(about('y', 40), 0, headset.headTurn, 0, 4);
        headset.headAt[0] = 0.2f;
        HeadsetRoom.place(stands(0.4f, 0.6f, -0.2f), headset, 0.05f, 0.02f, new SmoothMotion.Place(), 0, 0f, moved, pictures());
        same(still.aim, moved.aim, "the aim");
        near(still.aim.exactX(), moved.aim.exactX(), "where the aim is from");
        near(Math.asin(still.aim.forwardUp), -0.18, "the aim is raised by the mouse");
        near(still.room.forwardUp, 0, "and the room is level all the same");
    }

    /** A point held out along the aim as the frame had it is drawn where that point lies along the aim as it now is. */
    private static void whatIsHeldTurnsWithTheAimAndStandsStillUnderTheHead() {
        Headset.Frame headset = headset();
        System.arraycopy(about('y', -25), 0, headset.headTurn, 0, 4);
        headset.headAt[0] = 0.1f;
        HeadsetRoom.Stands stands = stands(0.4f, 0.5f, -0.1f);
        HeadsetRoom.EyePicture[] eyes = pictures();
        HeadsetRoom.Placed placed = new HeadsetRoom.Placed();
        HeadsetRoom.place(stands, headset, 0.08f, 0.03f, new SmoothMotion.Place(), 0, 0f, placed, eyes);
        ViewCamera.Pose before = new ViewCamera.Pose();
        ViewCamera.clean(before, stands.room.exactX(), stands.room.exactY(), stands.room.exactUp(), 0.5f, -0.1f);
        for (HeadsetRoom.EyePicture eye : eyes) {
            double[] own = seen(eye.own, before), world = seen(eye.pose, placed.aim);
            for (int i = 0; i < 3; i++) {
                near(own[i], world[i], "the muzzle in the eye's picture, axis " + i);
            }
            near(eye.eyeFromAim[0], eye.own.exactX() - before.exactX(), "the eye from the aim");
        }
    }

    /** Where a place half a metre along the aim is from an eye. */
    private static double[] seen(ViewCamera.Pose eye, ViewCamera.Pose aim) {
        double x = aim.exactX() + aim.forwardX * 0.5 - eye.exactX(), y = aim.exactY() + aim.forwardY * 0.5 - eye.exactY(), up = aim.exactUp() + aim.forwardUp * 0.5 - eye.exactUp();
        return new double[] {x * eye.rightX + y * eye.rightY + up * eye.rightUp, x * eye.upX + y * eye.upY + up * eye.upUp, x * eye.forwardX + y * eye.forwardY + up * eye.forwardUp};
    }

    private static void leanStopsShortOfAWallAndKeepsItsWay() {
        float[] out = new float[3];
        HeadsetRoom.held(new float[] {0.3f, 0.1f, -0.4f}, 0.25f, out);
        near(out[0], 0.15, "to the side");
        near(out[1], 0.1, "up is left alone");
        near(out[2], -0.2, "ahead");
        HeadsetRoom.held(new float[] {0.3f, 0.1f, -0.4f}, 1f, out);
        near(out[0], 0.3, "with room it goes all the way");
        HeadsetRoom.held(new float[3], 0f, out);
        near(out[2], 0, "a head at rest beside a wall");
    }

    private static void walkHasNoBobAndACrouchIsQuick() {
        HeadsetRoom.Steady steady = new HeadsetRoom.Steady();
        float least = 9f, most = 0f, frame = 1f / 60f;
        for (int i = 0; i < 600; i++) {
            float[] at = {0f, 0.1f, 1.6f + 0.04f * (float) Math.sin(i * frame * 2 * Math.PI * 2)};
            steady.hold(at, frame);
            if (i > 300) {
                least = Math.min(least, at[2]);
                most = Math.max(most, at[2]);
            }
        }
        check(most - least < 0.012f, "8 cm of bob twice a second leaves " + (most - least));
        float[] at = null;
        for (int i = 0; i < 18; i++) {
            at = new float[] {0f, 0.1f, 1.1f};
            steady.hold(at, frame);
        }
        check(at[2] < 1.25f, "0.3 s into a crouch the eye is down at " + at[2]);
    }

    private static void placeAheadIsInTheMiddleOfThePanel() {
        Headset.Frame headset = headset();
        float[] out = new float[2];
        check(HeadsetRoom.onPanel(headset, headset.headAt, new float[] {0f, 0f, -10f}, 16f / 9f, out), "a place ahead is on the panel");
        near(out[0], 0, "across");
        near(out[1], 0, "up");
        check(HeadsetRoom.onPanel(headset, headset.headAt, new float[] {1.4f, 0f, -2f}, 16f / 9f, out), "its edge is on it");
        near(out[0], 1, "the right edge");
        headset.headAt[0] = 0.5f;
        check(HeadsetRoom.onPanel(headset, headset.headAt, new float[] {0f, 0f, -4f}, 16f / 9f, out), "seen from the side");
        near(out[0], 0.25 / 1.4, "a place behind the panel is on it where the line to it goes through");
        check(!HeadsetRoom.onPanel(headset, headset.headAt, new float[] {0f, 0f, 3f}, 16f / 9f, out), "a place behind the head is not");
    }

    private static void headStartsStructsAreReadAndWrittenWhereItHasThem() {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment frame = arena.allocate(HeadsetLink.FRAME_BYTES, 8);
            frame.set(ValueLayout.JAVA_LONG, 0, 77L);
            for (int at = 8; at < HeadsetLink.FRAME_BYTES; at += 4) {
                if (at < 16) {
                    frame.set(ValueLayout.JAVA_INT, at, at);
                } else {
                    frame.set(ValueLayout.JAVA_FLOAT, at, at);
                }
            }
            Headset.Frame out = new Headset.Frame();
            HeadsetLink.read(frame, out);
            check(out.frame == 77 && out.width == 8 && out.height == 12, "the frame and its size");
            check(out.headAt[0] == 16 && out.headTurn[3] == 40, "the head");
            check(out.eyes[0].at[0] == 44 && out.eyes[0].turn[0] == 56 && out.eyes[0].left == 72 && out.eyes[0].down == 84, "the left eye");
            check(out.eyes[1].at[0] == 88 && out.eyes[1].right == 120 && out.eyes[1].up == 124, "the right eye");
            check(out.panelTurn[0] == 132 && out.panelWidth == 148 && out.panelDistance == 152 && out.aimLeft == 156 && out.aimRight == 160, "the panel and the aim's reach");
            Headset.Pictures shown = new Headset.Pictures();
            shown.frame = 5;
            shown.hudFrame = 4;
            shown.left = 1;
            shown.right = 2;
            shown.eyeWidth = 3;
            shown.eyeHeight = 4;
            shown.screen = 6;
            shown.screenWidth = 7;
            shown.screenHeight = 8;
            shown.aimed = shown.alphaSquared = true;
            shown.aim[2] = -9f;
            shown.ring = 0.5f;
            MemorySegment to = arena.allocate(HeadsetLink.PICTURES_BYTES, 8);
            HeadsetLink.write(shown, to);
            int[] wanted = {1, 2, 3, 4, 6, 7, 8, HeadsetLink.AIM | HeadsetLink.HUD_ALPHA_SQUARED};
            check(HeadsetLink.PICTURES_BYTES == 64, "the size of the pictures");
            check(to.get(ValueLayout.JAVA_LONG, 0) == 5 && to.get(ValueLayout.JAVA_LONG, 8) == 4, "the frame shown and the HUD's");
            for (int i = 0; i < wanted.length; i++) {
                check(to.get(ValueLayout.JAVA_INT, 16 + 4L * i) == wanted[i], "number " + i + " of the pictures");
            }
            check(to.get(ValueLayout.JAVA_FLOAT, 56) == -9f && to.get(ValueLayout.JAVA_FLOAT, 60) == 0.5f, "the aim and its ring");
        }
    }
}
