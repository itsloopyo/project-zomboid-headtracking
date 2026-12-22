package com.cameraunlock.zomboid;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import zombie.core.textures.Texture;

/**
 * A floor's sprite laid flat and a wall's stood square, each as a picture of its own.
 *
 * The game paints a square of floor as a diamond, and a floor of many squares is the same
 * diamond set down again and again, each meeting the next along its slanted edges. Those
 * edges are staircases of dots, half of them empty, so a face that took its texels from the
 * diamond itself had to keep clear of them, and showed the middle of the diamond drawn out
 * to the square's edges: the joints of a tiled floor stepped sideways at every square, and
 * the squares showed as patches. Here the diamond is turned into the square it is a picture
 * of, once, and a floor's face takes its texels by where on its square each corner lies, the
 * square's edge at the edge of the picture. The pattern then runs from square to square as
 * the game drew it, across a chunk's edge as across any other.
 *
 * A length of wall is painted on the slant, and stops a few dots short of its far end, where
 * the game's view has the end of the next wall. A face on it kept clear of that too, and of
 * the staircase along its top, so every length of a brick wall showed its bricks drawn out
 * sideways and a narrow brick at each join. Stood square, with the few dots its end and its
 * top lack filled in from the dots beside them, a length of wall is a picture a tile long
 * and a level high, and the courses and the bond run on from one length into the next.
 *
 * A roof tile is a square of floor tipped up: its sprite is laid flat the same way, on the
 * slope the tile reads as, and its courses meet the next tile's.
 *
 * A picture is read through the sampler every sprite is read through, which does not repeat
 * a picture. So it has a rim holding what lies past its edge, which is the far side of the
 * same picture since a floor or a wall is the one sprite set down again and again: a texel
 * blended across the edge is then blended with what is there on the map. Up a roof the next
 * tile is another sprite, and a roof's rim is its own last dots.
 *
 * It is the game's own sprite and nothing of the mod's, so it is drawn in every graphics
 * mode and has no row in [Content].
 */
final class Flats {
    private static final boolean TRACE = Boolean.getBoolean("cameraunlock.zomboid.trace");
    /** Dots to a side of a floor's flat picture: the diamond is 128 dots across at the game's doubled scale. */
    static final int SIDE = 128;
    /** How much of the square the sprite has to paint to be a square of floor. */
    private static final float PAINTED = 0.97f;
    /** A dot is painted when the sprite's dots round it cover this much of it: what the picture takes for solid. A stain laid thinly over a whole square is no floor. */
    private static final float COVERED = 0.5f;
    private static final float PLANE_STEPS = 1024f;
    /** A roof tile that paints this much of its plane and not the whole of it is a tile cut by a hip or a valley: its picture is empty where the sprite is. */
    private static final float CUT_TILE = 0.3f;
    /** How many dots in from a square's edge a sprite's staircase leaves empty at most. */
    private static final int EDGE_STAIR = 3;
    /** A floor's lines run along y when its dots change this many times as much from one to the next along x as along y. */
    private static final float LINED = 1.3f;
    /** A joint is darker than the mean of this many dots either side of it, and a count of boards fits nearly as well as the best from this share of the best's fit. */
    private static final int JOINT_ROUND = 6;
    private static final float NEARLY = 0.9f;
    /** How much of the joints' own strength the best count's fit is, at least, for a floor to be boards laid side by side: a quarter at most for grain, over three quarters for the game's boards. */
    private static final float JOINTED = 0.5f;
    /** Dots of rim round the square, and dots to a side of the picture with its rim. */
    static final int RIM = 4, WHOLE = SIDE + 2 * RIM;
    /** Where in the picture the square's (0, 0) corner is, and how much of the picture the square takes, both ways alike. */
    static final float FROM = (float) RIM / WHOLE, SPAN = (float) SIDE / WHOLE;

    /** Dots along and up a wall's picture: a tile is 64 dots across the sprite and a level 192 up it, at the game's doubled scale. */
    static final int WALL_LONG = 64, WALL_HIGH = 192;
    /**
     * Dots of rim at each end of a wall's picture, and the picture's length with them. A skin
     * runs half a wall's thickness past its length round the outside of a corner, which is
     * under four dots, and a texel is blended with the dots a few either side of it.
     */
    static final int WALL_RIM = 8, WALL_WHOLE = WALL_LONG + 2 * WALL_RIM;
    /** Where along its picture a wall's length starts, and how much of the picture the length takes. */
    static final float WALL_FROM = (float) WALL_RIM / WALL_WHOLE, WALL_SPAN = (float) WALL_LONG / WALL_WHOLE;
    /** A run of empty dots no longer than this at an end of a row, or at the top of a column, is the sprite stopping short and is filled in. A longer one is an opening, or a wall that is low or short. */
    private static final int END_SHORT = 6, TOP_SHORT = 12;
    /**
     * A wall's top line is at most this many dots deep, each at least RIM_STEP darker in its
     * brightest colour than the wall RIM_BELOW dots under the top: a trailer's is three dots of
     * 0 to 13 over 235, walls_interior_house_04's three of 97 over 166.
     */
    private static final int TOP_RIM = 4, RIM_STEP = 20, RIM_BELOW = 6;
    /**
     * Frame pixels at tile scale 1 that a wall's picture is painted on past the slack a face cut
     * to its sprite runs on by. Where the face ended just where its picture's paint did, its edge
     * was half covered, and a corner post seen edge on was a row of dashes down its side.
     */
    private static final float PAST_SLACK_PIXELS = 2f;
    /** A dot of a wall is painted when the sprite's dots round it cover this much of it. */
    private static final float WALL_COVERED = 0.5f;
    /**
     * A dot of the sprite with a cover between these is glass, and a wall with more than GLAZED
     * of its dots wholly on glass is a glazed one, which the picture draws by its sprite's own
     * cover: it is left to its sprite. A dot at a wall's soft outline has empty dots beside it
     * and is not counted.
     */
    private static final int GLASS_FROM = 26, GLASS_TO = 230;
    private static final float GLAZED = 0.01f;

    /**
     * What a sprite is read as: the floor of its square, the wall along its square's north edge
     * or its west, a tile of roof over it, or what is laid over or hung on the wall along either edge,
     * an arch's band or a cornice, whose top line is its own and is kept.
     */
    static final int FLOOR = 0, NORTH = 1, WEST = 2, ROOF = 3, OVER_NORTH = 4, OVER_WEST = 5;

    private static final int GL_TEXTURE_2D = 0x0DE1, GL_TEXTURE_BINDING_2D = 0x8069, GL_RGBA = 0x1908, GL_RGBA8 = 0x8058, GL_UNSIGNED_BYTE = 0x1401;
    private static final int GL_TEXTURE_MIN_FILTER = 0x2801, GL_TEXTURE_MAG_FILTER = 0x2800, GL_TEXTURE_WRAP_S = 0x2802, GL_TEXTURE_WRAP_T = 0x2803;
    private static final int GL_LINEAR = 0x2601, GL_CLAMP_TO_EDGE = 0x812F;
    private static final int GL_UNPACK_ALIGNMENT = 0x0CF5;
    private static final int GL_PIXEL_UNPACK_BUFFER = 0x88EC, GL_PIXEL_UNPACK_BUFFER_BINDING = 0x88EF;

    /**
     * One picture: the sprite, what it is read as, where it sits in its frame, and for a roof
     * the plane it lies on, which is its height in levels over the square's (0, 0) corner and
     * how much it climbs along the square each way. A sprite shown at two places in its frame,
     * or a roof's on two planes, has a picture for each.
     */
    private record Want(Texture texture, int as, float originU, float originV, float scale, float left, float top, float width, float height, float high, float climbA, float climbB) {}

    /** What has been asked for of each sprite, and each picture made: its OpenGL name, or 0 for a sprite that paints no whole square of floor or nothing along that edge. */
    private static final ConcurrentHashMap<Texture, Set<Want>> asked = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Want, Integer> known = new ConcurrentHashMap<>();
    /**
     * A floor of boards laid side by side, as its sprite shows it: how many to a tile, from
     * FEWEST_BOARDS to MOST_BOARDS, whether they run along y or along x, and the mean colour
     * of the square.
     */
    record Boards(int count, boolean alongY, float red, float green, float blue) {}

    static final int FEWEST_BOARDS = 3, MOST_BOARDS = 10;
    /** The pictures of floors of boards, by name. */
    private static final ConcurrentHashMap<Integer, Boards> boards = new ConcurrentHashMap<>();

    /** What of says of a sprite no frame has been drawn since it was first asked for. */
    static final int PENDING = -1;

    /** Dev only, for the rig: no sprite has a picture while set, so every floor, wall and roof is drawn from its sprite as it was, for a comparison within one run. */
    static volatile boolean without;

    private Flats() {}

    /**
     * The OpenGL name of the sprite's picture as a floor, a wall, or a tile of roof on the
     * plane given as Want holds one. PENDING until a frame has been drawn since it was first
     * asked for, and 0 for a sprite that does not paint its whole square or anything along
     * that edge.
     */
    static int of(Texture texture, SpriteGeometry.Frame frame, int as, float high, float climbA, float climbB) {
        if (without) {
            return 0;
        }
        Want want = new Want(texture, as, frame.originU, frame.originV, frame.scale, frame.left, frame.top, frame.width, frame.height, plane(high), plane(climbA), plane(climbB));
        Integer name = known.get(want);
        if (name != null) {
            return name;
        }
        if (asked.computeIfAbsent(texture, sprite -> ConcurrentHashMap.newKeySet()).add(want)) {
            SpriteColours.readAgain(texture);
        }
        return PENDING;
    }

    /** A height of a roof's plane to the nearest of PLANE_STEPS to a level: a tile's height is its own less its level's, which comes out a hair different on each level. */
    private static float plane(float levels) {
        return Math.round(levels * PLANE_STEPS) / PLANE_STEPS;
    }

    /** Reads the sprite as whatever it was asked for as, and makes its pictures: see Windows.read. */
    static void read(Texture texture, ByteBuffer sheet, int width, int left, int top, int right, int bottom) {
        Set<Want> wants = asked.get(texture);
        if (wants == null) {
            return;
        }
        for (Want want : wants) {
            if (known.containsKey(want)) {
                continue;
            }
            int as = want.as;
            boolean lies = as == FLOOR || as == ROOF;
            byte[] dots = lies ? laid(sheet, width, left, top, right, bottom, want.originU, want.originV, want.scale, want.left, want.top, want.width, want.height,
                    want.high, want.climbA, want.climbB, as == ROOF)
                    : stood(sheet, width, left, top, right, bottom, as == NORTH || as == OVER_NORTH, as == NORTH || as == WEST,
                            want.originU, want.originV, want.scale, want.left, want.top, want.width, want.height);
            if (TRACE) {
                Log.info((as == FLOOR ? "floor " : as == ROOF ? "roof " : as == NORTH ? "north wall " : as == WEST ? "west wall " : as == OVER_NORTH ? "over a north wall " : "over a west wall ") + texture.getName()
                        + (dots == null ? " has no picture as one and is drawn from its sprite" : lies ? " is laid flat" : " is stood square"));
            }
            byte[] whole = dots == null ? null : lies ? rimmed(dots, as == FLOOR) : wallRimmed(dots);
            Boards laid = as == FLOOR && dots != null ? boarded(dots) : null;
            SpriteColours.onDrawing(() -> {
                int name = whole == null ? 0 : lies ? picture(whole, WHOLE, WHOLE) : picture(whole, WALL_WHOLE, WALL_HIGH);
                if (laid != null) {
                    boards.put(name, laid);
                }
                known.put(want, name);
            });
        }
    }

    /**
     * Render thread, once first person has been off a while and every build has been let go:
     * gives every picture back to the graphics card. A build made after this asks for its
     * pictures again.
     */
    static void letGo() {
        int count = 0;
        for (Iterator<Integer> names = known.values().iterator(); names.hasNext();) {
            int name = names.next();
            names.remove();
            if (name != 0) {
                GL11.glDeleteTextures(name);
                count++;
            }
        }
        asked.clear();
        boards.clear();
        Log.info(count + " pictures of floors, walls and roofs are given back to the graphics card");
    }

    /**
     * The length of wall a sprite paints along one edge of its square, stood square: WALL_LONG
     * dots a row from the wall's start, the (0, 0) corner of the square, to its end, and
     * WALL_HIGH rows from a level above the floor down to it, each dot a red, green, blue and
     * a cover of 255 or of 0. Where most rows are empty for the same few dots at an end, or
     * most columns at the top, those dots are filled with the first dot painted: the sprite
     * stops short there and the wall does not. Null for a sprite with nothing painted along
     * the edge, and for a glazed wall. With topLine, the darker line the game paints along a
     * wall's top is taken off; what is laid over a wall keeps it, a cornice's edge being its own.
     */
    static byte[] stood(ByteBuffer sheet, int width, int left, int top, int right, int bottom, boolean north, boolean topLine, float originU, float originV, float scale,
            float frameLeft, float frameTop, float frameWidth, float frameHeight) {
        int wide = right - left, high = bottom - top;
        if (wide <= 0 || high <= 0) {
            return null;
        }
        byte[] dots = new byte[WALL_LONG * WALL_HIGH * 4];
        float perU = wide / frameWidth, perV = high / frameHeight;
        float perAlong = (north ? 1f : -1f) * SpriteGeometry.PIXELS_ACROSS_PER_TILE * scale, reach = (SpriteGeometry.EDGE_SLACK_PIXELS + PAST_SLACK_PIXELS) * scale;
        int count = 0, glass = 0;
        for (int j = 0; j < WALL_HIGH; j++) {
            for (int i = 0; i < WALL_LONG; i++) {
                float along = (i + 0.5f) / WALL_LONG, up = 1f - (j + 0.5f) / WALL_HIGH;
                // A face cut to its sprite runs on past the sprite's side by the slack and takes the
                // sprite's last column there (SpriteGeometry.clipToFrame), and so does its picture.
                float across = along * perAlong + originU - frameLeft;
                if (across < 0f && across >= -reach || across > frameWidth && across <= frameWidth + reach) {
                    float kept = Math.clamp(across, SpriteGeometry.HALF_PIXEL, frameWidth - SpriteGeometry.HALF_PIXEL);
                    along += (kept - across) / perAlong;
                    across = kept;
                }
                float u = across * perU - 0.5f;
                float v = ((along * SpriteGeometry.PIXELS_DOWN_PER_TILE - up * SpriteGeometry.PIXELS_PER_LEVEL) * scale + originV - frameTop) * perV - 0.5f;
                int u0 = (int) Math.floor(u), v0 = (int) Math.floor(v);
                float partU = u - u0, partV = v - v0, red = 0f, green = 0f, blue = 0f, cover = 0f;
                boolean onGlass = true;
                for (int corner = 0; corner < 4; corner++) {
                    int x = u0 + (corner & 1), y = v0 + (corner >> 1);
                    if (x < 0 || y < 0 || x >= wide || y >= high) {
                        onGlass = false;
                        continue;
                    }
                    int place = ((top + y) * width + left + x) * 4, covered = sheet.get(place + 3) & 0xff;
                    float weight = ((corner & 1) == 0 ? 1f - partU : partU) * ((corner >> 1) == 0 ? 1f - partV : partV) * covered / 255f;
                    red += weight * (sheet.get(place) & 0xff);
                    green += weight * (sheet.get(place + 1) & 0xff);
                    blue += weight * (sheet.get(place + 2) & 0xff);
                    cover += weight;
                    onGlass &= covered >= GLASS_FROM && covered <= GLASS_TO;
                }
                glass += onGlass ? 1 : 0;
                if (cover < WALL_COVERED) {
                    continue;
                }
                int at = (j * WALL_LONG + i) * 4;
                dots[at] = (byte) Math.round(red / cover);
                dots[at + 1] = (byte) Math.round(green / cover);
                dots[at + 2] = (byte) Math.round(blue / cover);
                dots[at + 3] = (byte) 255;
                count++;
            }
        }
        if (count == 0 || glass > GLAZED * WALL_LONG * WALL_HIGH) {
            return null;
        }
        int[] runs = new int[Math.max(WALL_HIGH, WALL_LONG)];
        for (int way = 1; way >= -1; way -= 2) {
            int first = way == 1 ? 0 : WALL_LONG - 1;
            for (int j = 0; j < WALL_HIGH; j++) {
                runs[j] = empty(dots, j * WALL_LONG + first, way, WALL_LONG, END_SHORT);
            }
            int shorts = usual(runs, WALL_HIGH, END_SHORT);
            for (int j = 0; j < WALL_HIGH; j++) {
                int from = (j * WALL_LONG + first + way * runs[j]) * 4;
                for (int k = 1; k <= runs[j] && runs[j] <= Math.min(shorts + 1, END_SHORT); k++) {
                    System.arraycopy(dots, from, dots, from - way * k * 4, 4);
                }
            }
        }
        for (int i = 0; i < WALL_LONG; i++) {
            runs[i] = empty(dots, i, WALL_LONG, WALL_HIGH, TOP_SHORT);
        }
        int shorts = usual(runs, WALL_LONG, TOP_SHORT);
        for (int i = 0; i < WALL_LONG; i++) {
            for (int k = 0; k < runs[i] && runs[i] <= Math.min(shorts + 1, TOP_SHORT); k++) {
                System.arraycopy(dots, (runs[i] * WALL_LONG + i) * 4, dots, (k * WALL_LONG + i) * 4, 4);
            }
        }
        // The game paints the top edge of a wall as a darker line, the edge of its top seen from
        // above: three dots of olive over walls_interior_house_04's paper, of black over a
        // trailer's panels. Stood square it was a dark band along the ceiling of every room the
        // wall stands in. Its dots, and the one blended with the wall under them, take the
        // wall's first dot below.
        for (int i = 0; i < WALL_LONG && topLine; i++) {
            int from = 0;
            while (from < WALL_HIGH && dots[(from * WALL_LONG + i) * 4 + 3] == 0) {
                from++;
            }
            int below = (from + RIM_BELOW) * WALL_LONG + i;
            if (from + RIM_BELOW >= WALL_HIGH || dots[below * 4 + 3] == 0) {
                continue;
            }
            int rim = from, darkest = brightest(dots, below) - RIM_STEP;
            while (rim < from + TOP_RIM && dots[(rim * WALL_LONG + i) * 4 + 3] != 0 && brightest(dots, rim * WALL_LONG + i) <= darkest) {
                rim++;
            }
            int wall = (rim + 1) * WALL_LONG + i;
            if (rim == from || dots[wall * 4 + 3] == 0) {
                continue;
            }
            for (int j = from; j <= rim; j++) {
                System.arraycopy(dots, wall * 4, dots, (j * WALL_LONG + i) * 4, 4);
            }
        }
        return dots;
    }

    /** The brightest of a dot's red, green and blue, 0 to 255. */
    private static int brightest(byte[] dots, int dot) {
        return Math.max(dots[dot * 4] & 0xff, Math.max(dots[dot * 4 + 1] & 0xff, dots[dot * 4 + 2] & 0xff));
    }

    /**
     * How many dots of a line are empty before its first painted one, going from the dot at
     * from by step dots at a time: -1 for a line of count dots with none painted, and one more
     * than most for a line empty further than most.
     */
    private static int empty(byte[] dots, int from, int step, int count, int most) {
        int run = 0;
        while (run < count && dots[(from + run * step) * 4 + 3] == 0) {
            run++;
        }
        return run == count ? -1 : Math.min(run, most + 1);
    }

    /**
     * How many dots short the sprite stops along one edge, from how many each of its lines is
     * short by there: the length, of 1 to most, that at least six in ten of the lines with
     * anything painted are short by, give or take a dot. -1 where there is none: a fence of
     * pickets or of wire is empty between them by all sorts of lengths, and is left as painted.
     */
    private static int usual(int[] runs, int lines, int most) {
        int painted = 0, best = -1, share = 0;
        for (int line = 0; line < lines; line++) {
            painted += runs[line] >= 0 ? 1 : 0;
        }
        for (int length = 1; length <= most; length++) {
            int near = 0;
            for (int line = 0; line < lines; line++) {
                near += runs[line] > 0 && Math.abs(runs[line] - length) <= 1 ? 1 : 0;
            }
            if (near > share) {
                share = near;
                best = length;
            }
        }
        return share * 10 >= painted * 6 && share > 0 ? best : -1;
    }

    /**
     * A wall's dots with the rim at each end: each dot of the rim is the dot of the wall a whole
     * length away from it, the next length's. Not where that would change whether the end of
     * its row is painted: past an end painted to the edge the rim is the end dot, and past an
     * opening that runs to the end, more than END_SHORT dots of it, the rim is empty. A doorway
     * blended with the next length's wall had a strip of wall stood across it at the square's
     * edge, and a jamb blended with the next length's doorway stopped half a dot short of it.
     */
    static byte[] wallRimmed(byte[] dots) {
        byte[] whole = new byte[WALL_WHOLE * WALL_HIGH * 4];
        for (int y = 0; y < WALL_HIGH; y++) {
            boolean openAtStart = empty(dots, y * WALL_LONG, 1, WALL_LONG, END_SHORT) > END_SHORT;
            boolean openAtEnd = empty(dots, y * WALL_LONG + WALL_LONG - 1, -1, WALL_LONG, END_SHORT) > END_SHORT;
            for (int x = 0; x < WALL_WHOLE; x++) {
                int along = x - WALL_RIM, from = y * WALL_LONG + Math.floorMod(along, WALL_LONG);
                int end = y * WALL_LONG + Math.clamp(along, 0, WALL_LONG - 1);
                boolean endPainted = dots[end * 4 + 3] != 0, nextPainted = dots[from * 4 + 3] != 0;
                boolean keepEnd = endPainted ? !nextPainted : nextPainted && (along < 0 ? openAtStart : openAtEnd);
                System.arraycopy(dots, (keepEnd ? end : from) * 4, whole, (y * WALL_WHOLE + x) * 4, 4);
            }
        }
        return whole;
    }

    /** The boards of the floor in the picture of that name, or null for a floor that is not of boards laid side by side. */
    static Boards boards(int name) {
        return boards.get(name);
    }

    /**
     * What a square's dots, as laid gives them, show of boards laid side by side: null for a
     * floor whose dots change about as much from one to the next along x as along y, tiles or
     * parquet. The joints between boards are the dark lines across the mean of the square
     * taken along its lines, and the boards to a tile the count whose spacing those lines
     * come round at best, the largest of the counts that do nearly as well: twice the spacing
     * fits as well as the spacing.
     */
    static Boards boarded(byte[] dots) {
        long acrossX = 0, acrossY = 0, red = 0, green = 0, blue = 0;
        int[] lit = new int[SIDE * SIDE];
        for (int at = 0; at < SIDE * SIDE; at++) {
            red += dots[at * 4] & 0xff;
            green += dots[at * 4 + 1] & 0xff;
            blue += dots[at * 4 + 2] & 0xff;
            lit[at] = (dots[at * 4] & 0xff) + (dots[at * 4 + 1] & 0xff) + (dots[at * 4 + 2] & 0xff);
        }
        for (int j = 0; j < SIDE - 1; j++) {
            for (int i = 0; i < SIDE - 1; i++) {
                acrossX += Math.abs(lit[j * SIDE + i] - lit[j * SIDE + i + 1]);
                acrossY += Math.abs(lit[j * SIDE + i] - lit[(j + 1) * SIDE + i]);
            }
        }
        boolean alongY = acrossX > LINED * acrossY;
        if (!alongY && acrossY <= LINED * acrossX) {
            return null;
        }
        float[] mean = new float[SIDE], joints = new float[SIDE];
        for (int across = 0; across < SIDE; across++) {
            for (int along = 0; along < SIDE; along++) {
                mean[across] += lit[alongY ? along * SIDE + across : across * SIDE + along];
            }
        }
        for (int across = 0; across < SIDE; across++) {
            float round = 0f;
            for (int beside = -JOINT_ROUND; beside <= JOINT_ROUND; beside++) {
                round += mean[Math.floorMod(across + beside, SIDE)];
            }
            joints[across] = mean[across] - round / (2 * JOINT_ROUND + 1);
        }
        float[] fits = new float[MOST_BOARDS + 1];
        float best = 0f;
        for (int count = FEWEST_BOARDS; count <= MOST_BOARDS; count++) {
            int apart = Math.round((float) SIDE / count);
            for (int across = 0; across < SIDE; across++) {
                fits[count] += joints[across] * joints[(across + apart) % SIDE];
            }
            best = Math.max(best, fits[count]);
        }
        float joined = 0f;
        for (int across = 0; across < SIDE; across++) {
            joined += joints[across] * joints[across];
        }
        // Boards come round at their count with their joints lined up: grain, a few odd joints or boards told apart by tone alone do not.
        if (best < JOINTED * joined) {
            return null;
        }
        int count = MOST_BOARDS;
        while (fits[count] < NEARLY * best) {
            count--;
        }
        float dots255 = SIDE * SIDE * 255f;
        return new Boards(count, alongY, red / dots255, green / dots255, blue / dots255);
    }

    /**
     * The square a sprite paints, laid flat: SIDE dots a row, the row at y after the row
     * before it, each dot a red, green, blue and a cover of 255. A dot is the blend of the
     * four dots of the sprite round the place the game draws that point of the square at, each
     * counted by how solid it is. The few dots along the square's edges that the sprite's
     * staircase leaves empty take the colour of the dots beside them, the far edge counting as
     * beside the near one, since that is what lies there on the map. Null for a sprite that
     * leaves more than that empty: it is not a square of floor. A roof tile cut by a hip or a
     * valley paints part of its plane, and its dots are left empty, a cover of 0, where it
     * paints nothing.
     *
     * @param sheet the sheet the sprite is on, four bytes a dot, width dots a row
     * @param left the sprite's trimmed rectangle on the sheet, with top, right and bottom
     * @param originU the frame dot of the square's (0, 0) corner, with originV
     * @param frameLeft the trimmed rectangle in frame dots, with frameTop, frameWidth and frameHeight
     * @param lifted how many levels over its floor the square lies at its (0, 0) corner, with how much it climbs along the square each way: 0 for a floor
     * @param cut whether a sprite that paints CUT_TILE of the square and not all of it has a picture
     */
    static byte[] laid(ByteBuffer sheet, int width, int left, int top, int right, int bottom, float originU, float originV, float scale,
            float frameLeft, float frameTop, float frameWidth, float frameHeight, float lifted, float climbA, float climbB, boolean cut) {
        int wide = right - left, high = bottom - top;
        if (wide <= 0 || high <= 0) {
            return null;
        }
        byte[] dots = new byte[SIDE * SIDE * 4];
        boolean[] painted = new boolean[SIDE * SIDE];
        float[] blended = new float[4];
        int count = 0;
        float perU = wide / frameWidth, perV = high / frameHeight;
        for (int j = 0; j < SIDE; j++) {
            for (int i = 0; i < SIDE; i++) {
                float a = (i + 0.5f) / SIDE, b = (j + 0.5f) / SIDE;
                float u = ((a - b) * SpriteGeometry.PIXELS_ACROSS_PER_TILE * scale + originU - frameLeft) * perU - 0.5f;
                float up = lifted + a * climbA + b * climbB;
                float v = (((a + b) * SpriteGeometry.PIXELS_DOWN_PER_TILE - up * SpriteGeometry.PIXELS_PER_LEVEL) * scale + originV - frameTop) * perV - 0.5f;
                blend(sheet, width, left, top, wide, high, u, v, blended);
                float cover = blended[3];
                if (cover < COVERED) {
                    continue;
                }
                int at = j * SIDE + i;
                dots[at * 4] = (byte) Math.round(blended[0] / cover);
                dots[at * 4 + 1] = (byte) Math.round(blended[1] / cover);
                dots[at * 4 + 2] = (byte) Math.round(blended[2] / cover);
                dots[at * 4 + 3] = (byte) 255;
                painted[at] = true;
                count++;
            }
        }
        boolean whole = count >= PAINTED * SIDE * SIDE;
        if (!whole && !(cut && count >= CUT_TILE * SIDE * SIDE)) {
            return null;
        }
        // A cut tile is empty past its cut. Its empty dots still take the colour beside them, so that a
        // texel blended across the cut is the roof's colour thinned and not darkened, and the few the
        // staircase leaves empty along the square's own edges are painted as a whole tile's are.
        boolean[] next = new boolean[SIDE * SIDE];
        for (int pass = 0; count < SIDE * SIDE; pass++) {
            System.arraycopy(painted, 0, next, 0, painted.length);
            for (int at = 0; at < SIDE * SIDE; at++) {
                if (painted[at]) {
                    continue;
                }
                int i = at % SIDE, j = at / SIDE, red = 0, green = 0, blue = 0, beside = 0;
                for (int side = 0; side < 4; side++) {
                    int ni = i + (side == 0 ? -1 : side == 1 ? 1 : 0), nj = j + (side == 2 ? -1 : side == 3 ? 1 : 0);
                    if (whole) {
                        ni = Math.floorMod(ni, SIDE);
                        nj = Math.floorMod(nj, SIDE);
                    } else if (ni < 0 || nj < 0 || ni >= SIDE || nj >= SIDE) {
                        continue;
                    }
                    int from = nj * SIDE + ni;
                    if (painted[from]) {
                        red += dots[from * 4] & 0xff;
                        green += dots[from * 4 + 1] & 0xff;
                        blue += dots[from * 4 + 2] & 0xff;
                        beside++;
                    }
                }
                if (beside == 0) {
                    continue;
                }
                dots[at * 4] = (byte) (red / beside);
                dots[at * 4 + 1] = (byte) (green / beside);
                dots[at * 4 + 2] = (byte) (blue / beside);
                boolean atEdge = Math.min(Math.min(i, j), Math.min(SIDE - 1 - i, SIDE - 1 - j)) < EDGE_STAIR && pass < EDGE_STAIR;
                dots[at * 4 + 3] = (byte) (whole || atEdge ? 255 : 0);
                next[at] = true;
                count++;
            }
            boolean[] swap = painted;
            painted = next;
            next = swap;
        }
        return dots;
    }

    /** A square's dots with the rim round them: each dot of the rim is the dot of the square a whole square away from it, or where the picture does not go round, the square's last dot that way. */
    static byte[] rimmed(byte[] dots, boolean goesRound) {
        byte[] whole = new byte[WHOLE * WHOLE * 4];
        for (int y = 0; y < WHOLE; y++) {
            for (int x = 0; x < WHOLE; x++) {
                int fromX = goesRound ? Math.floorMod(x - RIM, SIDE) : Math.clamp(x - RIM, 0, SIDE - 1), fromY = goesRound ? Math.floorMod(y - RIM, SIDE) : Math.clamp(y - RIM, 0, SIDE - 1);
                System.arraycopy(dots, (fromY * SIDE + fromX) * 4, whole, (y * WHOLE + x) * 4, 4);
            }
        }
        return whole;
    }

    /**
     * The four dots of the sprite's rectangle on the sheet round (u, v), wide by high from (left, top), each weighed by how
     * near it is and how solid: into rgbCover their red, green and blue summed by weight, and the weights summed. A dot
     * outside the rectangle counts for nothing.
     */
    static void blend(ByteBuffer sheet, int width, int left, int top, int wide, int high, float u, float v, float[] rgbCover) {
        int u0 = (int) Math.floor(u), v0 = (int) Math.floor(v);
        float partU = u - u0, partV = v - v0, red = 0f, green = 0f, blue = 0f, cover = 0f;
        for (int corner = 0; corner < 4; corner++) {
            int x = u0 + (corner & 1), y = v0 + (corner >> 1);
            if (x < 0 || y < 0 || x >= wide || y >= high) {
                continue;
            }
            int place = ((top + y) * width + left + x) * 4;
            float weight = ((corner & 1) == 0 ? 1f - partU : partU) * ((corner >> 1) == 0 ? 1f - partV : partV) * (sheet.get(place + 3) & 0xff) / 255f;
            red += weight * (sheet.get(place) & 0xff);
            green += weight * (sheet.get(place + 1) & 0xff);
            blue += weight * (sheet.get(place + 2) & 0xff);
            cover += weight;
        }
        rgbCover[0] = red;
        rgbCover[1] = green;
        rgbCover[2] = blue;
        rgbCover[3] = cover;
    }

    /** Puts a picture with its rim on the graphics card, and gives its name. On the thread that draws. */
    static int picture(byte[] whole, int wide, int high) {
        ByteBuffer bytes = ByteBuffer.allocateDirect(whole.length).order(ByteOrder.nativeOrder());
        bytes.put(whole).flip();
        int was = GL11.glGetInteger(GL_TEXTURE_BINDING_2D);
        // With a buffer bound to unpack from, OpenGL would read the picture out of that buffer.
        int unpackBuffer = GL11.glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        GL15.glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
        Pictures.unpackTight();
        int name = GL11.glGenTextures();
        GL11.glBindTexture(GL_TEXTURE_2D, name);
        GL11.glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, wide, high, 0, GL_RGBA, GL_UNSIGNED_BYTE, bytes);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        GL11.glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
        GL11.glBindTexture(GL_TEXTURE_2D, was);
        GL15.glBindBuffer(GL_PIXEL_UNPACK_BUFFER, unpackBuffer);
        return name;
    }
}
