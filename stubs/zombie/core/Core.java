package zombie.core;

public final class Core {
    public static int tileScale;
    public static int width, height;
    public static boolean exiting;
    public static boolean tutorial;
    public final zombie.core.opengl.MatrixStack projectionMatrixStack = null;
    public final zombie.core.opengl.MatrixStack modelViewMatrixStack = null;

    public boolean getOptionVSync() { throw new UnsupportedOperationException("reference stub"); }
    public static Core getInstance() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isOption3DGroundItem() { throw new UnsupportedOperationException("reference stub"); }
    public int getScreenWidth() { throw new UnsupportedOperationException("reference stub"); }
    public int getScreenHeight() { throw new UnsupportedOperationException("reference stub"); }
    public float getZoom(int playerIndex) { throw new UnsupportedOperationException("reference stub"); }
    public KeyBinding getKeyBinding(String name) { throw new UnsupportedOperationException("reference stub"); }
    public KeyBinding getKeyBinding(int key) { throw new UnsupportedOperationException("reference stub"); }
    public static final KeyBinding KEYBINDING_EMPTY = null;
    public boolean isToggleToAim() { throw new UnsupportedOperationException("reference stub"); }
    public String getOptionGamepadBindingPreset() { throw new UnsupportedOperationException("reference stub"); }
    public boolean isDoingTextEntry() { throw new UnsupportedOperationException("reference stub"); }
    public void setForceSnow(boolean forced) { throw new UnsupportedOperationException("reference stub"); }
    public int getOptionBloodDecals() { throw new UnsupportedOperationException("reference stub"); }
    public boolean getOptionDisableLightningDuringStorms() { throw new UnsupportedOperationException("reference stub"); }
    public boolean getOptionClock24Hour() { throw new UnsupportedOperationException("reference stub"); }

    public record KeyBinding(String name, int keyValue, int altKey, boolean shift, boolean ctrl, boolean alt) {}
    public boolean getOptionAutoWalkContainer() { throw new UnsupportedOperationException("reference stub"); }
    public int getMaxTextureSize() { throw new UnsupportedOperationException("reference stub"); }
    public int getMaxVehicleTextureSize() { throw new UnsupportedOperationException("reference stub"); }
    public boolean getOptionModelTextureMipmaps() { throw new UnsupportedOperationException("reference stub"); }
    public void doZoomScroll(int playerIndex, int direction) { throw new UnsupportedOperationException("reference stub"); }
}
