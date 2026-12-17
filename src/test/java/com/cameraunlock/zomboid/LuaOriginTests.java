package com.cameraunlock.zomboid;

import static com.cameraunlock.zomboid.Checks.check;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.NewObjectInstruction;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lua the mod compiles in the game's VM has a source file name. The game's Lua compiler gives a
 * chunk compiled without an origin ChunkOrigin.NONE, whose file name is null, and whenever the
 * game reloads one of its own Lua files (the minimap and world map read worldmap-annotations.lua,
 * co-op character creation reads each map's spawnpoints.lua) LuaEventManager.reroute and
 * MapObjects.reroute compare the file name of every function registered to an event. The held
 * map's key handlers had none: the compare threw, the reload stopped with the game's
 * LuaCompiler.rewriteEvents left on, and from then on every function the game's Lua made threw
 * the same NullPointerException, which broke context menus, looting and split screen (42.23.0,
 * players' reports of 2026-12-16).
 */
final class LuaOriginTests {
    private static final String COMPILER = "se/krka/kahlua/luaj/compiler/LuaCompiler";
    private static final String ORIGIN = "se/krka/kahlua/vm/ChunkOrigin";

    private LuaOriginTests() {}

    static void run() {
        Checks.run("everyLuaChunkTheModCompilesNamesItsSourceFile", LuaOriginTests::everyLuaChunkTheModCompilesNamesItsSourceFile);
        Checks.run("theOriginModLuaMakesTakesItsFileAndFileNameFromFileOf", LuaOriginTests::theOriginModLuaMakesTakesItsFileAndFileNameFromFileOf);
        Checks.run("eachChunkHasAFileNameOfItsOwnThatIsNoneOfTheGames", LuaOriginTests::eachChunkHasAFileNameOfItsOwnThatIsNoneOfTheGames);
    }

    private static void everyLuaChunkTheModCompilesNamesItsSourceFile() throws IOException {
        List<String> nameless = new ArrayList<>();
        List<String> named = new ArrayList<>();
        Set<String> originsMade = new HashSet<>();
        for (String folder : List.of("build/classes", "build/dev-classes")) {
            for (byte[] bytes : Links.classesIn(Path.of(folder))) {
                ClassModel model = ClassFile.of().parse(bytes);
                for (MethodModel method : model.methods()) {
                    String where = folder + ": " + model.thisClass().asInternalName() + "." + method.methodName();
                    method.code().ifPresent(code -> code.forEach(element -> {
                        if (element instanceof InvokeInstruction call && call.owner().asInternalName().equals("org/luaj/kahluafork/compiler/LexState")) {
                            nameless.add(where + " compiles through LexState itself");
                        }
                        if (element instanceof NewObjectInstruction made && made.className().asInternalName().matches("se/krka/kahlua/vm/(LuaClosure|Prototype)")) {
                            nameless.add(where + " makes a " + made.className().asInternalName() + " itself");
                        }
                        if (element instanceof InvokeInstruction call && call.owner().asInternalName().equals(COMPILER)
                                && call.name().stringValue().startsWith("load")) {
                            (call.typeSymbol().descriptorString().contains("L" + ORIGIN + ";") ? named : nameless)
                                    .add(where + " calls " + call.name().stringValue() + call.typeSymbol().descriptorString());
                        }
                        if (element instanceof FieldInstruction field && field.owner().asInternalName().equals(ORIGIN) && field.name().equalsString("NONE")) {
                            nameless.add(where + " reads ChunkOrigin.NONE");
                        }
                        if (element instanceof NewObjectInstruction made && made.className().asInternalName().equals(ORIGIN)) {
                            originsMade.add(where);
                        }
                    }));
                }
            }
        }
        check(nameless.isEmpty(), "no Lua the mod compiles is left without a source file name, got " + nameless);
        check(!named.isEmpty(), "the mod compiles its Lua with an origin of its own (none found, so the scan above proved nothing)");
        check(originsMade.stream().allMatch(where -> where.endsWith("com/cameraunlock/zomboid/ModLua.compile")),
                "only ModLua.compile makes a ChunkOrigin, got " + originsMade);
    }

    /** The null that broke the game was the file name: ModLua.compile passes fileOf for the file and the file name, and null only for the mod id. */
    private static void theOriginModLuaMakesTakesItsFileAndFileNameFromFileOf() throws IOException {
        ClassModel model = ClassFile.of().parse(java.nio.file.Files.readAllBytes(Path.of("build/classes/com/cameraunlock/zomboid/ModLua.class")));
        MethodModel compile = model.methods().stream().filter(method -> method.methodName().equalsString("compile")).findFirst().orElseThrow();
        List<String> sequence = new ArrayList<>();
        compile.code().orElseThrow().forEach(element -> {
            if (element instanceof InvokeInstruction call) {
                sequence.add(call.owner().asInternalName() + "." + call.name().stringValue());
            } else if (element instanceof ConstantInstruction constant && constant.opcode() == Opcode.ACONST_NULL) {
                sequence.add("null");
            }
        });
        int made = sequence.indexOf(ORIGIN + ".<init>");
        check(made >= 3, "ModLua.compile makes a ChunkOrigin: " + sequence);
        if (made >= 3) {
            check(sequence.subList(made - 3, made).equals(List.of("com/cameraunlock/zomboid/ModLua.fileOf", "com/cameraunlock/zomboid/ModLua.fileOf", "null")),
                    "its file and file name come from fileOf and only its mod id is null: " + sequence);
        }
    }

    private static void eachChunkHasAFileNameOfItsOwnThatIsNoneOfTheGames() {
        List<String> chunks = List.of("the mod's held map", "the mod's controller preset", "the stick click wheel on the crouch click",
                "choosing the mod's controller preset", "the quick loot list's controller prompt", "CameraUnlockRewind", "DevScenes helpers");
        Set<String> files = new HashSet<>();
        for (String chunk : chunks) {
            String file = ModLua.fileOf(chunk);
            check(file != null && !file.isBlank(), chunk + " has a file name");
            files.add(file);
            // The game's own files are named by their path under media (or a mod's media), and reroute
            // swaps a registered function for one compiled from the same file and of the same name.
            check(!file.contains("media/") && !file.contains("media\\") && !file.endsWith(".lua")
                    && !file.toLowerCase(java.util.Locale.ROOT).replace('\\', '/').contains("/mods/"),
                    chunk + " is named as no file of the game or of another mod could be: " + file);
        }
        check(files.size() == chunks.size(), "each chunk has a file name of its own: " + files);
    }
}
