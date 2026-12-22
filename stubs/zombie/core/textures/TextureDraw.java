package zombie.core.textures;

public final class TextureDraw {
    public Type type;
    public GenericDrawer drawer;

    public enum Type { DrawImGui, FBORenderChunkStart, FBORenderChunkEnd }

    public abstract static class GenericDrawer {
        public abstract void render();
    }
}
