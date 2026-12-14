package com.cameraunlock.zomboid;

import java.lang.reflect.Field;
import zombie.core.PerformanceSettings;

/**
 * Whether the game draws its own view through a texture of each chunk, as it always does but for
 * a debug key that went back to its older renderer. 42.23.0 took that renderer out, and
 * PerformanceSettings.fboRenderChunk, the field the key switched, with it.
 */
final class OldRenderer {
    /** Apart, so that the rest can be run where the game's classes are not. */
    private static final class Found {
        static final Field CHUNK_TEXTURES = chunkTextures(PerformanceSettings.class);
    }

    private OldRenderer() {}

    static boolean off() {
        return off(Found.CHUNK_TEXTURES);
    }

    static boolean off(Field chunkTextures) {
        try {
            return chunkTextures == null || chunkTextures.getBoolean(null);
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException(failure);
        }
    }

    /** The field the debug key switches, or null in a build without the older renderer. */
    static Field chunkTextures(Class<?> settings) {
        for (Field field : settings.getFields()) {
            if (field.getName().equals("fboRenderChunk")) {
                return field;
            }
        }
        return null;
    }
}
