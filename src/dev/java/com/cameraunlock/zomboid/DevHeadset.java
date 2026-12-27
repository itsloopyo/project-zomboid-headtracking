package com.cameraunlock.zomboid;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.locks.LockSupport;
import javax.imageio.ImageIO;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

/**
 * Dev only: a VR headset with nobody in it. With -Dcameraunlock.zomboid.headset=FILE the game is drawn for one whose
 * head is where the file says, which is read again whenever it changes: a line for each thing said, of
 * `state off|waiting|flat|world`, `size W H`, `rate HZ`, `head YAW PITCH ROLL X Y Z` (degrees, right, up and to the left,
 * and metres right, up and back), `sway DEGREES SECONDS` (the head going round by that and back on top) and `save PREFIX`
 * (what is shown next is written to PREFIX-left.png, -right.png and -screen.png, once for each name).
 *
 * `link DLL` loads HeadStart's own DLL into the game from there, as HeadStart would have done, and from then on its headset
 * is the one the game is drawn for, and the file is read no more.
 */
final class DevHeadset implements Headset {
    private static final int GL_TEXTURE_2D = 0x0DE1, GL_RGBA = 0x1908, GL_UNSIGNED_BYTE = 0x1401, GL_PIXEL_PACK_BUFFER = 0x88EB,
            GL_PIXEL_PACK_BUFFER_BINDING = 0x88ED;
    /** Half of how far apart the eyes are, metres. */
    private static final float HALF_APART = 0.0315f;

    private final Path script;
    private long scriptAt = Long.MIN_VALUE, nextAt, frames;
    private int state = WORLD, width = 1600, height = 1760;
    private double rate = 90;
    private final double[] head = new double[6];
    private double sway, swaySeconds = 1;
    private String save, saved;
    private int shown;
    private long shownFrom = System.nanoTime();

    private DevHeadset(Path script) {
        this.script = script;
    }

    static Headset scripted() {
        String file = System.getProperty("cameraunlock.zomboid.headset");
        return file == null ? null : new DevHeadset(Path.of(file));
    }

    @SuppressWarnings("restricted")
    private static Headset linkedTo(String library) {
        System.load(library);
        Log.info("loaded HeadStart's " + library);
        if (!HeadsetLink.isThere()) {
            throw new IllegalStateException("HeadStart's DLL is loaded and not found: " + library);
        }
        Headset link = HeadsetLink.find();
        if (link == null) {
            throw new IllegalStateException("no VR in " + library);
        }
        return link;
    }

    /** HeadStart's own headset, once the script has gone over to it. */
    private Headset link;

    private void read() {
        try {
            long at = Files.exists(script) ? Files.getLastModifiedTime(script).toMillis() : 0L;
            if (at == scriptAt) {
                return;
            }
            for (String line : at == 0L ? new String[0] : Files.readString(script, StandardCharsets.UTF_8).split("\\R")) {
                String[] said = line.trim().split("\\s+");
                switch (said[0]) {
                    case "" -> {}
                    case "state" -> state = switch (said[1]) {
                        case "off" -> OFF;
                        case "waiting" -> WAITING;
                        case "flat" -> FLAT;
                        case "world" -> WORLD;
                        default -> throw new IllegalArgumentException(script + ": " + line);
                    };
                    case "size" -> {
                        width = Integer.parseInt(said[1]);
                        height = Integer.parseInt(said[2]);
                    }
                    case "rate" -> rate = Double.parseDouble(said[1]);
                    case "head" -> {
                        for (int i = 0; i < 6; i++) {
                            head[i] = Double.parseDouble(said[i + 1]);
                        }
                    }
                    case "sway" -> {
                        sway = Double.parseDouble(said[1]);
                        swaySeconds = Double.parseDouble(said[2]);
                    }
                    case "save" -> save = said[1];
                    case "link" -> link = linkedTo(said[1]);
                    default -> throw new IllegalArgumentException(script + ": " + line);
                }
            }
            scriptAt = at;
        } catch (IOException thrown) {
            throw new UncheckedIOException(thrown);
        }
    }

    @Override
    public int begin(Frame out) {
        if (link == null) {
            read();
        }
        if (link != null) {
            return link.begin(out);
        }
        if (state != WORLD && state != FLAT) {
            return state;
        }
        long now = System.nanoTime(), apart = (long) (1e9 / rate);
        if (nextAt < now - apart) {
            nextAt = now;
        }
        while (nextAt - System.nanoTime() > 0) {
            LockSupport.parkNanos(nextAt - System.nanoTime());
        }
        nextAt += apart;
        out.width = width;
        out.height = height;
        out.frame = state == WORLD ? ++frames : 0;
        double yaw = head[0] + sway * Math.sin(2 * Math.PI * (System.nanoTime() / 1e9 % swaySeconds) / swaySeconds);
        turn(yaw, head[1], head[2], out.headTurn);
        for (int i = 0; i < 3; i++) {
            out.headAt[i] = (float) head[i + 3];
        }
        for (int i = 0; i < 2; i++) {
            Eye eye = out.eyes[i];
            eye.at[0] = i == 0 ? -HALF_APART : HALF_APART;
            // Lenses set wide of their pictures' middles, and more to see below than above, as headsets have them.
            float outward = 1.25f, inward = 0.85f;
            eye.left = i == 0 ? -outward : -inward;
            eye.right = i == 0 ? inward : outward;
            eye.up = 1.05f;
            eye.down = -1.25f;
        }
        out.panelWidth = 2.8f;
        out.panelDistance = 2f;
        out.aimLeft = (float) Math.toRadians(-30);
        out.aimRight = (float) Math.toRadians(30);
        begun.set(out);
        return state;
    }

    private final Frame begun = new Frame();

    /** Where a place in the room is in an eye's picture, across and up it from 0 to 1, or null behind the eye. */
    private float[] seen(float[] place, Eye eye) {
        float[] at = {place[0] - begun.headAt[0], place[1] - begun.headAt[1], place[2] - begun.headAt[2]};
        back(begun.headTurn, at);
        for (int i = 0; i < 3; i++) {
            at[i] -= eye.at[i];
        }
        back(eye.turn, at);
        return at[2] >= 0f ? null : new float[] {(at[0] / -at[2] - eye.left) / (eye.right - eye.left), (at[1] / -at[2] - eye.down) / (eye.up - eye.down)};
    }

    /** Turns a place back by a quaternion. */
    private static void back(float[] q, float[] v) {
        float x = -q[0], y = -q[1], z = -q[2], w = q[3];
        float tx = 2f * (y * v[2] - z * v[1]), ty = 2f * (z * v[0] - x * v[2]), tz = 2f * (x * v[1] - y * v[0]);
        float a = v[0] + w * tx + y * tz - z * ty, b = v[1] + w * ty + z * tx - x * tz, c = v[2] + w * tz + x * ty - y * tx;
        v[0] = a;
        v[1] = b;
        v[2] = c;
    }

    private static void turn(double yaw, double pitch, double roll, float[] out) {
        double y = Math.toRadians(-yaw) / 2, x = Math.toRadians(pitch) / 2, z = Math.toRadians(roll) / 2;
        double cy = Math.cos(y), sy = Math.sin(y), cx = Math.cos(x), sx = Math.sin(x), cz = Math.cos(z), sz = Math.sin(z);
        // About y, then the turned x, then the turned z.
        out[0] = (float) (cy * sx * cz + sy * cx * sz);
        out[1] = (float) (sy * cx * cz - cy * sx * sz);
        out[2] = (float) (cy * cx * sz - sy * sx * cz);
        out[3] = (float) (cy * cx * cz + sy * sx * sz);
    }

    @Override
    public void show(Pictures pictures) {
        if (link != null) {
            link.show(pictures);
            return;
        }
        shown++;
        long now = System.nanoTime();
        if (now - shownFrom > 5_000_000_000L) {
            Log.info(String.format(Locale.ROOT, "scripted headset: %.1f pictures a second%s, the mark %s", shown / ((now - shownFrom) / 1e9),
                    pictures.frame == 0 ? ", flat" : "", pictures.aimed ? String.format(Locale.ROOT, "at (%.2f, %.2f, %.2f)", pictures.aim[0], pictures.aim[1], pictures.aim[2]) : "off"));
            shown = 0;
            shownFrom = now;
        }
        if (save == null || save.equals(saved)) {
            return;
        }
        saved = save;
        if (pictures.frame != 0) {
            write(pictures.left, pictures.eyeWidth, pictures.eyeHeight, save + "-left.png", pictures.aimed ? seen(pictures.aim, begun.eyes[0]) : null);
            write(pictures.right, pictures.eyeWidth, pictures.eyeHeight, save + "-right.png", pictures.aimed ? seen(pictures.aim, begun.eyes[1]) : null);
        }
        write(pictures.screen, pictures.screenWidth, pictures.screenHeight, save + "-screen.png", null);
        Log.info("scripted headset: saved " + save + (pictures.frame == 0 ? ", flat" : ""));
    }

    private static void write(int texture, int wide, int high, String file, float[] mark) {
        ByteBuffer pixels = ByteBuffer.allocateDirect(wide * high * 4).order(ByteOrder.nativeOrder());
        int bound = GL11.glGetInteger(0x8069), packed = GL11.glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING);
        GL15.glBindBuffer(GL_PIXEL_PACK_BUFFER, 0);
        GL11.glBindTexture(GL_TEXTURE_2D, texture);
        GL11.glGetTexImage(GL_TEXTURE_2D, 0, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
        GL11.glBindTexture(GL_TEXTURE_2D, bound);
        GL15.glBindBuffer(GL_PIXEL_PACK_BUFFER, packed);
        BufferedImage image = new BufferedImage(wide, high, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < high; y++) {
            for (int x = 0; x < wide; x++) {
                int at = (y * wide + x) * 4;
                image.setRGB(x, high - 1 - y, (pixels.get(at + 3) & 255) << 24 | (pixels.get(at) & 255) << 16 | (pixels.get(at + 1) & 255) << 8 | pixels.get(at + 2) & 255);
            }
        }
        if (mark != null) {
            // A cross with a gap in its middle, so what it is on is seen.
            int across = Math.round(mark[0] * wide), down = high - 1 - Math.round(mark[1] * high);
            for (int i = -14; i <= 14; i++) {
                for (int j = 0; j < 4 && Math.abs(i) > 5; j++) {
                    int x = across + (j < 2 ? i : j - 2), y = down + (j < 2 ? j : i);
                    if (x >= 0 && y >= 0 && x < wide && y < high) {
                        image.setRGB(x, y, 0xffff00ff);
                    }
                }
            }
        }
        try {
            ImageIO.write(image, "png", new File(file));
        } catch (IOException thrown) {
            throw new UncheckedIOException(thrown);
        }
    }

    @Override
    public void end() {
        if (link != null) {
            link.end();
            return;
        }
        Log.info("scripted headset: no more pictures");
    }

    @Override
    public void cannotBe(String why) {
        if (link != null) {
            link.cannotBe(why);
            return;
        }
        state = FAILED;
    }
}
