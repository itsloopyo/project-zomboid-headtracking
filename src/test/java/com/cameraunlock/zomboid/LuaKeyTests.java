package com.cameraunlock.zomboid;

import static com.cameraunlock.zomboid.Checks.check;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.ConstantDesc;
import java.lang.constant.DirectMethodHandleDesc;
import java.lang.constant.MethodTypeDesc;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * A Lua table is numbered with Doubles, and one read by an Integer has nothing under it: no error,
 * only null. KahluaTable.rawget(int) makes the Double itself, but a boxed int goes to
 * rawget(Object), as a stream of Integers through KahluaTable::rawget does. The list of a door's
 * and a window's actions read the game's menu that way and was always empty in the game.
 *
 * The scan sees an int boxed right before the call, which is a read's key or a write's value, and
 * a method reference handed Integers. It does not see a key that was boxed earlier.
 */
final class LuaKeyTests {
    private static final String TABLE = "se/krka/kahlua/vm/KahluaTable", OBJECT = "Ljava/lang/Object;";

    private LuaKeyTests() {}

    static void run() {
        Checks.run("noBoxedWholeNumberGoesToALuaTable", LuaKeyTests::noBoxedWholeNumberGoesToALuaTable);
    }

    private static void noBoxedWholeNumberGoesToALuaTable() throws IOException {
        List<String> boxed = new ArrayList<>();
        int reads = 0;
        for (byte[] bytes : classes()) {
            ClassModel model = ClassFile.of().parse(bytes);
            for (MethodModel method : model.methods()) {
                if (method.code().isEmpty()) {
                    continue;
                }
                String where = model.thisClass().asInternalName() + "." + method.methodName();
                Instruction last = null;
                for (CodeElement element : method.code().get()) {
                    if (!(element instanceof Instruction instruction)) {
                        continue;
                    }
                    if (instruction instanceof InvokeInstruction call && call.owner().asInternalName().equals(TABLE) && call.name().stringValue().startsWith("raw")) {
                        reads++;
                        if (call.type().stringValue().startsWith("(" + OBJECT) && boxesAnInt(last)) {
                            boxed.add(where);
                        }
                    }
                    if (instruction instanceof InvokeDynamicInstruction made && passesABoxedInt(made.bootstrapArgs())) {
                        boxed.add(where + " through a method reference");
                    }
                    last = instruction;
                }
            }
        }
        check(reads > 0, "the mod uses Lua tables (none found, so the scan proved nothing)");
        check(boxed.isEmpty(), "no boxed int goes to a Lua table as a key or a value, got " + boxed);
    }

    private static List<byte[]> classes() throws IOException {
        List<byte[]> classes = new ArrayList<>();
        for (String folder : List.of("build/classes", "build/dev-classes")) {
            classes.addAll(Links.classesIn(Path.of(folder)));
        }
        return classes;
    }

    private static boolean boxesAnInt(Instruction instruction) {
        return instruction instanceof InvokeInstruction call && call.owner().asInternalName().equals("java/lang/Integer") && call.name().equalsString("valueOf");
    }

    /** Whether these are the bootstrap arguments of a KahluaTable::rawget(Object) or ::rawset(Object, Object) that is handed Integers. */
    private static boolean passesABoxedInt(List<ConstantDesc> arguments) {
        return arguments.size() >= 3 && arguments.get(1) instanceof DirectMethodHandleDesc of && of.owner().descriptorString().equals("L" + TABLE + ";")
                && of.lookupDescriptor().startsWith("(" + OBJECT) && arguments.get(2) instanceof MethodTypeDesc handed
                && handed.parameterList().stream().anyMatch(type -> type.descriptorString().equals("Ljava/lang/Integer;"));
    }
}
