package com.cameraunlock.zomboid;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

/** Draws the items of an ItemGhost, a vertex being its place, the way its face looks, its colour and its place in its picture. Render thread. */
final class ItemGhostDraw {
    private static final int GL_ARRAY_BUFFER = 0x8892, GL_STREAM_DRAW = 0x88E0, GL_FLOAT = 0x1406, GL_TRIANGLES = 0x0004, GL_TEXTURE_2D = 0x0DE1;
    private static final int GL_VERTEX_ARRAY = 0x8074, GL_NORMAL_ARRAY = 0x8075, GL_COLOR_ARRAY = 0x8076, GL_TEXTURE_COORD_ARRAY = 0x8078;
    static final int FLOATS = 11;
    private static final int STRIDE = FLOATS * Float.BYTES;

    private FloatBuffer corners = ByteBuffer.allocateDirect(0).asFloatBuffer();
    private int buffer;
    /** The frame the buffer holds. */
    private ItemGhost.Frame held;

    /** Draws a frame's items with the program in use and the first texture unit active, and leaves the four arrays on. */
    void draw(ItemGhost.Frame frame) {
        if (held != frame) {
            send(frame);
        }
        GL15.glBindBuffer(GL_ARRAY_BUFFER, buffer);
        GL11.glEnableClientState(GL_VERTEX_ARRAY);
        GL11.glVertexPointer(3, GL_FLOAT, STRIDE, 0L);
        GL11.glEnableClientState(GL_NORMAL_ARRAY);
        GL11.glNormalPointer(GL_FLOAT, STRIDE, 3L * Float.BYTES);
        GL11.glEnableClientState(GL_COLOR_ARRAY);
        GL11.glColorPointer(3, GL_FLOAT, STRIDE, 6L * Float.BYTES);
        GL11.glEnableClientState(GL_TEXTURE_COORD_ARRAY);
        GL11.glTexCoordPointer(2, GL_FLOAT, STRIDE, 9L * Float.BYTES);
        GL15.glBindBuffer(GL_ARRAY_BUFFER, 0);
        int from = 0;
        for (ItemGhost.Item item : frame.items()) {
            GL11.glBindTexture(GL_TEXTURE_2D, item.texture());
            int count = item.shape().corners().length;
            GL11.glDrawArrays(GL_TRIANGLES, from, count);
            from += count;
        }
    }

    private void send(ItemGhost.Frame frame) {
        int floats = 0;
        for (ItemGhost.Item item : frame.items()) {
            floats += item.shape().corners().length * FLOATS;
        }
        if (corners.capacity() < floats) {
            corners = ByteBuffer.allocateDirect(floats * Float.BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer();
        }
        corners.clear();
        for (ItemGhost.Item item : frame.items()) {
            fill(item, corners);
        }
        corners.flip();
        if (buffer == 0) {
            buffer = GL15.glGenBuffers();
        }
        GL15.glBindBuffer(GL_ARRAY_BUFFER, buffer);
        GL15.glBufferData(GL_ARRAY_BUFFER, corners, GL_STREAM_DRAW);
        GL15.glBindBuffer(GL_ARRAY_BUFFER, 0);
        held = frame;
    }

    /** Puts an item's corners into a buffer, FLOATS each, placed in the world as WorldScene builds an item that lies there. */
    static void fill(ItemGhost.Item item, FloatBuffer into) {
        float[] m = item.placing(), places = item.shape().places(), normals = item.shape().normals(), uvs = item.shape().uvs();
        for (int corner : item.shape().corners()) {
            int p = corner * 3;
            float px = places[p], py = places[p + 1], pz = places[p + 2];
            float nx = normals[p], ny = normals[p + 1], nz = normals[p + 2];
            into.put(item.x() + m[0] * px + m[1] * py + m[2] * pz + m[3]).put(item.y() + m[4] * px + m[5] * py + m[6] * pz + m[7])
                    .put(item.up() + m[8] * px + m[9] * py + m[10] * pz + m[11]);
            into.put(m[0] * nx + m[1] * ny + m[2] * nz).put(m[4] * nx + m[5] * ny + m[6] * nz).put(m[8] * nx + m[9] * ny + m[10] * nz);
            into.put(item.red()).put(item.green()).put(item.blue());
            into.put(item.uStart() + uvs[corner * 2] * item.uSpan()).put(item.vStart() + uvs[corner * 2 + 1] * item.vSpan());
        }
    }

    /** Lets go of the buffer, with the rest of the pictures. */
    void letGo() {
        if (buffer != 0) {
            GL15.glDeleteBuffers(buffer);
            buffer = 0;
        }
        held = null;
    }
}
