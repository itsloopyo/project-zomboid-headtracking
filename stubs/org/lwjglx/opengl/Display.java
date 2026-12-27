package org.lwjglx.opengl;

public final class Display {
    public static org.lwjgl.opengl.GLCapabilities capabilities;

    private static RuntimeException stub() {
        return new UnsupportedOperationException("reference stub");
    }

    public static long getWindow() { throw stub(); }
    public static int getHeight() { throw stub(); }
    public static int getWidth() { throw stub(); }
    public static void setVSyncEnabled(boolean enabled) { throw stub(); }
    public static void update(boolean processMessages) { throw stub(); }
}
