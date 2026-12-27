package com.cameraunlock.zomboid;

/**
 * A VR headset the game is drawn for: what says where the head is and takes the pictures. HeadsetLink is the one
 * that HeadStart shows; a development build has a scripted one besides.
 *
 * Metres, radians and OpenGL's axes: x to the right, y up and z back, so ahead is along -z. A turn is a unit
 * quaternion, x y z w. The room's origin is where the player's eyes are at rest, as last centred in the headset, and
 * its -z is straight ahead: it stands at the character's eyes and turns with their body (HeadsetRoom).
 */
interface Headset {
    /** What begin answers. FLAT and WORLD have a headset up: in FLAT it is not known where the head is. In WAITING and FLAT only a flat picture can go to it. */
    int FAILED = -1, OFF = 0, WAITING = 1, FLAT = 2, WORLD = 3;

    /** One eye: its pose in the head's space, and the edges of its picture as distances one metre ahead of it, left and down below 0. */
    final class Eye {
        final float[] at = new float[3], turn = {0f, 0f, 0f, 1f};
        float left, right, up, down;

        void set(Eye other) {
            System.arraycopy(other.at, 0, at, 0, 3);
            System.arraycopy(other.turn, 0, turn, 0, 4);
            left = other.left;
            right = other.right;
            up = other.up;
            down = other.down;
        }
    }

    /** What one picture is drawn from. */
    final class Frame {
        /** What show is told; 0 for a flat picture. */
        long frame;
        /** The size of each eye's picture, in pixels. */
        int width, height;
        /** The head's pose in the room. */
        final float[] headAt = new float[3], headTurn = {0f, 0f, 0f, 1f};
        final Eye[] eyes = {new Eye(), new Eye()};
        /** The panel the HUD is shown on: turned so about the origin, that far off it, and that wide. */
        final float[] panelTurn = {0f, 0f, 0f, 1f};
        float panelWidth, panelDistance;
        /** How far the aim may turn from the body to the left, 0 or below, and to the right, 0 or above, before the body turns with it. */
        float aimLeft, aimRight;

        void set(Frame other) {
            frame = other.frame;
            width = other.width;
            height = other.height;
            System.arraycopy(other.headAt, 0, headAt, 0, 3);
            System.arraycopy(other.headTurn, 0, headTurn, 0, 4);
            eyes[0].set(other.eyes[0]);
            eyes[1].set(other.eyes[1]);
            System.arraycopy(other.panelTurn, 0, panelTurn, 0, 4);
            panelWidth = other.panelWidth;
            panelDistance = other.panelDistance;
            aimLeft = other.aimLeft;
            aimRight = other.aimRight;
        }
    }

    /** What was drawn: the names of its textures. */
    final class Pictures {
        /** Headset.Frame.frame of what the eyes were drawn from, or 0 for a flat picture, which is screen alone. */
        long frame;
        /** Headset.Frame.frame of the one whose panel what the HUD marks in the world was laid out by. Not read in a flat picture. */
        long hudFrame;
        int left, right, eyeWidth, eyeHeight;
        /** The HUD over nothing, or the whole screen of a flat picture. */
        int screen, screenWidth, screenHeight;
        /** Whether the HUD's alpha is the square of its cover, as the game's own blending leaves it. */
        boolean alphaSquared;
        /** Whether a mark is drawn on what the aim hits, which is there in the room. */
        boolean aimed;
        final float[] aim = new float[3];
        /** A ring round the mark, this many radians out from it, or 0 for none. */
        float ring;
    }

    /** Waits for the headset's next frame and fills in what it is drawn from. Always called on the render thread. */
    int begin(Frame out);

    /** After the last draw into the textures, before the window shows its picture. */
    void show(Pictures pictures);

    /** No more pictures: called once as the headset goes to OFF or FAILED. */
    void end();

    /** There is no VR in this game for a reason that goes on from "the player cannot be inside this game: ". */
    void cannotBe(String why);
}
