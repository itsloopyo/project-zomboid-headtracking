package com.cameraunlock.zomboid;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;

/**
 * How far along the aim the picture has something, for the mark a headset shows on it: both eyes see the mark double
 * where it stands at another depth than what is behind it. The game's own answer takes a person for an upright
 * cylinder and knows nothing of cars, bushes and furniture. So the aim is walked through the left eye's depth, and
 * the answer read back as the card has it, a picture or two later.
 *
 * Render thread only.
 */
final class MarkDepth {
    private static final int GL_PIXEL_PACK_BUFFER = 0x88EB, GL_STREAM_READ = 0x88E1, GL_RGBA32F = 0x8814, GL_FRAMEBUFFER = 0x8D40,
            GL_COLOR_ATTACHMENT0 = 0x8CE0, GL_FRAMEBUFFER_COMPLETE = 0x8CD5, GL_SYNC_GPU_COMMANDS_COMPLETE = 0x9117,
            GL_TEXTURE_2D = 0x0DE1, GL_TEXTURE_MIN_FILTER = 0x2801, GL_TEXTURE_MAG_FILTER = 0x2800, GL_NEAREST = 0x2600, GL_RGBA = 0x1908, GL_FLOAT = 0x1406;
    private static final int READS = 3;

    /** Nothing can be told of it: the aim ends out of the eye's view, behind something, or behind the gun. */
    static final float UNKNOWN = 0f;
    /** The aim goes past everything drawn. */
    static final float NOTHING = -1f;

    private static final String WALK = """
            #version 120
            uniform sampler2D uDepth;
            // The aim, from where it starts, seen from the eye: right, up and ahead.
            uniform vec3 uFrom;
            uniform vec3 uWay;
            uniform vec2 uTan;
            uniform vec2 uCentre;
            uniform float uNear;
            uniform float uFar;
            uniform vec2 uSize;

            // Nearer than this to where the aim starts are the viewer's own hands and gun, which it goes through down the sights.
            const float OWN = 0.9;
            const float STEP = 1.02;

            // The farthest of a few dots, so that through wire or leaves it is what is behind them, and holds still.
            float drawnAhead(vec2 uv) {
                vec2 dot2 = 2.0 / uSize;
                float z = texture2D(uDepth, uv).r;
                z = max(z, max(texture2D(uDepth, uv + vec2(dot2.x, 0.0)).r, texture2D(uDepth, uv - vec2(dot2.x, 0.0)).r));
                z = max(z, max(texture2D(uDepth, uv + vec2(0.0, dot2.y)).r, texture2D(uDepth, uv - vec2(0.0, dot2.y)).r));
                return 2.0 * uNear * uFar / (uFar + uNear - (z * 2.0 - 1.0) * (uFar - uNear));
            }

            void main() {
                float along = OWN;
                float found = 0.0;
                // Whether the last place looked at was in front of all that is drawn there. It is not known where that
                // is out of the eye's view, behind something or behind the gun, and then no more is it at the end.
                bool clear = false;
                for (int i = 0; i < 210 && found <= 0.0; i++) {
                    vec3 at = uFrom + uWay * along;
                    vec2 uv = (at.xy / (max(at.z, 1e-3) * uTan) - uCentre) * 0.5 + 0.5;
                    clear = false;
                    if (uWay.z > 0.2 && at.z > 0.1 && uv.x > 0.0 && uv.x < 1.0 && uv.y > 0.0 && uv.y < 1.0) {
                        float ahead = drawnAhead(uv);
                        float meets = (ahead - uFrom.z) / uWay.z;
                        if (meets > OWN) {
                            float behind = at.z - ahead;
                            clear = behind < 0.0;
                            // Much further behind it than a step goes, the aim is passing behind something.
                            found = !clear && behind < 0.1 + 0.05 * at.z ? meets : 0.0;
                        }
                    }
                    along *= STEP;
                }
                gl_FragColor = vec4(found > 0.0 ? found : clear ? -1.0 : 0.0, 0.0, 0.0, 1.0);
            }
            """;

    static final SmallProgram walk = new SmallProgram("headset's mark's depth", "the headset's mark goes by the game's own distance", PipelineShaders.SCREEN_VERTEX, WALK);

    private int target, texture, at;
    private boolean refused;
    private final int[] buffers = new int[READS];
    private final long[] fences = new long[READS];
    private final ByteBuffer read = ByteBuffer.allocateDirect(4 * Float.BYTES).order(ByteOrder.nativeOrder());
    /** What the last answer was: tiles along the aim, NOTHING or UNKNOWN. */
    float along = UNKNOWN;

    /** Where a way or a place off the eye is seen from it: right, up and ahead. */
    static void seen(ViewCamera.Pose eye, double x, double y, double up, float[] out) {
        out[0] = (float) (x * eye.rightX + y * eye.rightY + up * eye.rightUp);
        out[1] = (float) (x * eye.upX + y * eye.upY + up * eye.upUp);
        out[2] = (float) (x * eye.forwardX + y * eye.forwardY + up * eye.forwardUp);
    }

    /** How far off the mark goes: what the game says (below 0 for no mark) but where the picture knows better. */
    static float chosen(float games, float pictures, float past) {
        return games < 0f || pictures == UNKNOWN ? games : pictures == NOTHING ? past : Math.min(pictures, past);
    }

    private final float[] from = new float[3], way = new float[3];

    /** Asks of the depth just drawn. Leaves the framebuffer and the viewport to be set again. */
    void ask(int depth, ViewCamera.Pose eye, ViewCamera.Pose aim, float tanHalf, float aspect, float centreX, float centreY, float near, float far, int width, int height) {
        if (target == 0 && !refused) {
            make();
        }
        if (target == 0) {
            return;
        }
        if (fences[at] == 0L && walk.use()) {
            seen(eye, aim.exactX() - eye.exactX(), aim.exactY() - eye.exactY(), aim.exactUp() - eye.exactUp(), from);
            seen(eye, aim.forwardX, aim.forwardY, aim.forwardUp, way);
            GL30.glBindFramebuffer(GL_FRAMEBUFFER, target);
            GL11.glViewport(0, 0, 1, 1);
            GL11.glBindTexture(GL_TEXTURE_2D, depth);
            GL20.glUniform1i(walk.at("uDepth"), 0);
            GL20.glUniform3f(walk.at("uFrom"), from[0], from[1], from[2]);
            GL20.glUniform3f(walk.at("uWay"), way[0], way[1], way[2]);
            GL20.glUniform2f(walk.at("uTan"), tanHalf * aspect, tanHalf);
            GL20.glUniform2f(walk.at("uCentre"), centreX, centreY);
            GL20.glUniform1f(walk.at("uNear"), near);
            GL20.glUniform1f(walk.at("uFar"), far);
            GL20.glUniform2f(walk.at("uSize"), width, height);
            Pipeline.quad();
            GL15.glBindBuffer(GL_PIXEL_PACK_BUFFER, buffers[at]);
            GL11.glReadPixels(0, 0, 1, 1, GL_RGBA, GL_FLOAT, 0L);
            fences[at] = GL32.glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            at = (at + 1) % READS;
        }
        if (fences[at] != 0L && Uploads.signalled(fences[at], () -> "waiting for the graphics card to say how far off the mark is")) {
            GL15.glBindBuffer(GL_PIXEL_PACK_BUFFER, buffers[at]);
            read.clear();
            GL15.glGetBufferSubData(GL_PIXEL_PACK_BUFFER, 0L, read);
            along = read.getFloat(0);
            GL32.glDeleteSync(fences[at]);
            fences[at] = 0L;
        }
        GL15.glBindBuffer(GL_PIXEL_PACK_BUFFER, 0);
    }

    private void make() {
        texture = GL11.glGenTextures();
        GL11.glBindTexture(GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        GL11.glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        GL11.glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32F, 1, 1, 0, GL_RGBA, GL_FLOAT, (ByteBuffer) null);
        int made = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL_FRAMEBUFFER, made);
        GL30.glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture, 0);
        if (GL30.glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) {
            refused = true;
            GL30.glDeleteFramebuffers(made);
            GL11.glDeleteTextures(texture);
            Log.info("the headset's mark goes by the game's own distance: the graphics driver would not make a picture of one dot for it");
            return;
        }
        target = made;
        for (int i = 0; i < READS; i++) {
            buffers[i] = GL15.glGenBuffers();
            GL15.glBindBuffer(GL_PIXEL_PACK_BUFFER, buffers[i]);
            GL15.glBufferData(GL_PIXEL_PACK_BUFFER, 4L * Float.BYTES, GL_STREAM_READ);
        }
    }
}
