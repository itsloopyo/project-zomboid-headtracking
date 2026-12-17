package com.cameraunlock.zomboid;

import java.io.IOException;
import se.krka.kahlua.luaj.compiler.LuaCompiler;
import se.krka.kahlua.vm.ChunkOrigin;
import se.krka.kahlua.vm.LuaClosure;
import zombie.Lua.LuaManager;

/**
 * Compiles the mod's own Lua in the game's VM, every chunk under a source file name of its own.
 *
 * A chunk compiled without one gets ChunkOrigin.NONE, whose file name is null. Whenever the game
 * reloads one of its Lua files (worldmap-annotations.lua for the minimap and the world map,
 * spawnpoints.lua for a new co-op player), LuaEventManager.reroute and MapObjects.reroute call
 * equals on the file name of every function registered to an event, so a nameless one throws.
 * The throw leaves the game's LuaCompiler.rewriteEvents on, and every function the game's Lua
 * makes after that throws the same way.
 *
 * The game's error traces show the file, so it carries the mod's name. It is no path under a mods
 * folder: the game reads a mod's name out of such a path and throws when no mod has it.
 */
final class ModLua {
    private ModLua() {}

    /** The file name the game's Lua reports for a chunk: like no path of the game's or of another mod's. */
    static String fileOf(String chunk) {
        return "ProjectZomboidHeadTracking: " + chunk;
    }

    static LuaClosure compile(String source, String chunk) throws IOException {
        return LuaCompiler.loadstring(source, chunk, LuaManager.env, new ChunkOrigin(fileOf(chunk), fileOf(chunk), null));
    }
}
