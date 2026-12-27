package com.cameraunlock.zomboid;

import java.lang.foreign.AddressLayout;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * HeadStart's VR headset, by the C functions its DLL has for a game's mod. The DLL is in the game before the mod is when
 * HeadStart started the mod; with no such DLL, or one from before there was VR in it, there is no headset. The offsets here
 * are version 1's of its two structs, which later versions keep.
 */
@SuppressWarnings("restricted")
final class HeadsetLink implements Headset {
    private static final String LIBRARY = "UniversalHeadTracking.Java.dll";
    /** The version of the interface this is written for: any later one still has it. */
    static final int VERSION = 1;

    static final int FRAME_BYTES = 168, EYE_BYTES = 44, PICTURES_BYTES = 64;
    private static final int FRAME_WIDTH = 8, FRAME_HEIGHT = 12, FRAME_HEAD_AT = 16, FRAME_HEAD_TURN = 28, FRAME_EYES = 44, FRAME_PANEL_TURN = 132,
            FRAME_PANEL_WIDTH = 148, FRAME_PANEL_DISTANCE = 152, FRAME_AIM_LEFT = 156, FRAME_AIM_RIGHT = 160;
    private static final int EYE_AT = 0, EYE_TURN = 12, EYE_LEFT = 28, EYE_RIGHT = 32, EYE_UP = 36, EYE_DOWN = 40;
    private static final int PICTURES_HUD_FRAME = 8, PICTURES_LEFT = 16, PICTURES_RIGHT = 20, PICTURES_EYE_WIDTH = 24, PICTURES_EYE_HEIGHT = 28, PICTURES_SCREEN = 32,
            PICTURES_SCREEN_WIDTH = 36, PICTURES_SCREEN_HEIGHT = 40, PICTURES_FLAGS = 44, PICTURES_AIM = 48, PICTURES_RING = 60;
    static final int AIM = 1, HUD_ALPHA_SQUARED = 2;
    private static final int BUSY = 0, TAKEN = 1;

    private static final ValueLayout.OfInt INT = ValueLayout.JAVA_INT;
    private static final AddressLayout POINTER = ValueLayout.ADDRESS;

    private final MethodHandle begin, show, end, cannotBe;
    /** Kept for as long as the game runs: a picture's worth of each struct. */
    private final MemorySegment frame = Arena.global().allocate(FRAME_BYTES, 8), pictures = Arena.global().allocate(PICTURES_BYTES, 8);
    private int saidShow = TAKEN;

    private HeadsetLink(Linker linker, SymbolLookup library) {
        begin = function(linker, library, "HeadStartVr_Begin", FunctionDescriptor.of(INT, POINTER));
        show = function(linker, library, "HeadStartVr_Show", FunctionDescriptor.of(INT, POINTER));
        end = function(linker, library, "HeadStartVr_End", FunctionDescriptor.ofVoid());
        cannotBe = function(linker, library, "HeadStartVr_CannotBe", FunctionDescriptor.ofVoid(POINTER));
    }

    private static MethodHandle function(Linker linker, SymbolLookup library, String name, FunctionDescriptor says) {
        return linker.downcallHandle(library.find(name).orElseThrow(() -> new IllegalStateException(LIBRARY + " has no " + name)), says);
    }

    /** Kernel32's GetModuleHandleW and what it is asked for, made at the first asking and kept. */
    private static MethodHandle loaded;
    private static MemorySegment libraryName;

    private static MemorySegment module() {
        if (!System.getProperty("os.name").startsWith("Windows")) {
            return MemorySegment.NULL;
        }
        if (loaded == null) {
            libraryName = Arena.global().allocateFrom(LIBRARY, StandardCharsets.UTF_16LE);
            loaded = function(Linker.nativeLinker(), SymbolLookup.libraryLookup("kernel32", Arena.global()), "GetModuleHandleW", FunctionDescriptor.of(POINTER, POINTER));
        }
        try {
            return (MemorySegment) loaded.invokeExact(libraryName);
        } catch (Throwable thrown) {
            throw new IllegalStateException("GetModuleHandleW could not be called", thrown);
        }
    }

    /** Whether HeadStart's DLL is in the game, whatever its version. */
    static boolean isThere() {
        return module().address() != 0L;
    }

    /** The headset of the HeadStart that isThere, or null where it has none for this mod. */
    static Headset find() {
        Linker linker = Linker.nativeLinker();
        try (Arena arena = Arena.ofConfined()) {
            SymbolLookup windows = SymbolLookup.libraryLookup("kernel32", arena);
            MethodHandle procedure = function(linker, windows, "GetProcAddress", FunctionDescriptor.of(POINTER, POINTER, POINTER));
            MemorySegment module = module();
            SymbolLookup library = name -> {
                try (Arena named = Arena.ofConfined()) {
                    MemorySegment at = (MemorySegment) procedure.invokeExact(module, named.allocateFrom(name));
                    return at.address() == 0L ? Optional.empty() : Optional.of(at);
                } catch (Throwable thrown) {
                    throw new IllegalStateException("GetProcAddress could not be called", thrown);
                }
            };
            if (library.find("HeadStartVr_Version").isEmpty()) {
                Log.info("no VR: the HeadStart that runs has none for this game");
                return null;
            }
            int version = (int) function(linker, library, "HeadStartVr_Version", FunctionDescriptor.of(INT)).invokeExact();
            if (version < VERSION) {
                Log.info("no VR: HeadStart's is version " + version + ", and this mod needs " + VERSION);
                return null;
            }
            Log.info("VR by HeadStart, version " + version + " of its interface");
            return new HeadsetLink(linker, library);
        } catch (RuntimeException | Error thrown) {
            throw thrown;
        } catch (Throwable thrown) {
            throw new IllegalStateException("HeadStart's VR could not be asked for", thrown);
        }
    }

    @Override
    public int begin(Frame out) {
        int state;
        try {
            state = (int) begin.invokeExact(frame);
        } catch (Throwable thrown) {
            throw new IllegalStateException("HeadStartVr_Begin could not be called", thrown);
        }
        if (state == WORLD || state == FLAT) {
            read(frame, out);
        }
        return state;
    }

    static void read(MemorySegment from, Frame out) {
        out.frame = from.get(ValueLayout.JAVA_LONG, 0);
        out.width = from.get(INT, FRAME_WIDTH);
        out.height = from.get(INT, FRAME_HEIGHT);
        floats(from, FRAME_HEAD_AT, out.headAt);
        floats(from, FRAME_HEAD_TURN, out.headTurn);
        for (int i = 0; i < 2; i++) {
            int at = FRAME_EYES + i * EYE_BYTES;
            Eye eye = out.eyes[i];
            floats(from, at + EYE_AT, eye.at);
            floats(from, at + EYE_TURN, eye.turn);
            eye.left = from.get(ValueLayout.JAVA_FLOAT, at + EYE_LEFT);
            eye.right = from.get(ValueLayout.JAVA_FLOAT, at + EYE_RIGHT);
            eye.up = from.get(ValueLayout.JAVA_FLOAT, at + EYE_UP);
            eye.down = from.get(ValueLayout.JAVA_FLOAT, at + EYE_DOWN);
        }
        floats(from, FRAME_PANEL_TURN, out.panelTurn);
        out.panelWidth = from.get(ValueLayout.JAVA_FLOAT, FRAME_PANEL_WIDTH);
        out.panelDistance = from.get(ValueLayout.JAVA_FLOAT, FRAME_PANEL_DISTANCE);
        out.aimLeft = from.get(ValueLayout.JAVA_FLOAT, FRAME_AIM_LEFT);
        out.aimRight = from.get(ValueLayout.JAVA_FLOAT, FRAME_AIM_RIGHT);
    }

    private static void floats(MemorySegment from, int at, float[] out) {
        for (int i = 0; i < out.length; i++) {
            out[i] = from.get(ValueLayout.JAVA_FLOAT, at + 4L * i);
        }
    }

    @Override
    public void show(Pictures shown) {
        write(shown, pictures);
        int answer;
        try {
            answer = (int) show.invokeExact(pictures);
        } catch (Throwable thrown) {
            throw new IllegalStateException("HeadStartVr_Show could not be called", thrown);
        }
        // A picture left out while the last is still on its way is as it should be.
        if (answer != saidShow && answer != TAKEN && answer != BUSY) {
            saidShow = answer;
            Log.info("HeadStart did not take the headset's picture: it answered " + answer);
        }
    }

    static void write(Pictures shown, MemorySegment to) {
        to.set(ValueLayout.JAVA_LONG, 0, shown.frame);
        to.set(ValueLayout.JAVA_LONG, PICTURES_HUD_FRAME, shown.hudFrame);
        to.set(INT, PICTURES_LEFT, shown.left);
        to.set(INT, PICTURES_RIGHT, shown.right);
        to.set(INT, PICTURES_EYE_WIDTH, shown.eyeWidth);
        to.set(INT, PICTURES_EYE_HEIGHT, shown.eyeHeight);
        to.set(INT, PICTURES_SCREEN, shown.screen);
        to.set(INT, PICTURES_SCREEN_WIDTH, shown.screenWidth);
        to.set(INT, PICTURES_SCREEN_HEIGHT, shown.screenHeight);
        to.set(INT, PICTURES_FLAGS, (shown.aimed ? AIM : 0) | (shown.alphaSquared ? HUD_ALPHA_SQUARED : 0));
        for (int i = 0; i < 3; i++) {
            to.set(ValueLayout.JAVA_FLOAT, PICTURES_AIM + 4L * i, shown.aim[i]);
        }
        to.set(ValueLayout.JAVA_FLOAT, PICTURES_RING, shown.ring);
    }

    @Override
    public void end() {
        try {
            end.invokeExact();
        } catch (Throwable thrown) {
            throw new IllegalStateException("HeadStartVr_End could not be called", thrown);
        }
    }

    @Override
    public void cannotBe(String why) {
        try (Arena arena = Arena.ofConfined()) {
            cannotBe.invokeExact(arena.allocateFrom(why));
        } catch (Throwable thrown) {
            throw new IllegalStateException("HeadStartVr_CannotBe could not be called", thrown);
        }
    }
}
