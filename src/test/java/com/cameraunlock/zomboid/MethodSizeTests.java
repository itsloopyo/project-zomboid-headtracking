package com.cameraunlock.zomboid;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** The JVM never compiles a method of over 8,000 bytes of code (HotSpot's HugeMethodLimit, with DontCompileHugeMethods on as it comes): it is interpreted for the whole session. */
final class MethodSizeTests {
    private static final int COMPILED_UP_TO = 8000;

    private MethodSizeTests() {}

    static void run() {
        Checks.run("noMethodOfTheModIsTooLongForTheJvmToCompile", MethodSizeTests::noMethodOfTheModIsTooLongForTheJvmToCompile);
    }

    private static void noMethodOfTheModIsTooLongForTheJvmToCompile() {
        for (String folder : List.of("build/classes", "build/dev-classes")) {
            int[] read = {0};
            try (Stream<Path> files = Files.walk(Path.of(folder, "com/cameraunlock/zomboid"))) {
                for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                    ClassModel model = ClassFile.of().parse(Files.readAllBytes(file));
                    // A class's own start runs once, compiled or not.
                    model.methods().stream().filter(method -> !method.methodName().equalsString("<clinit>")).forEach(method -> method.findAttribute(Attributes.code()).ifPresent(code -> {
                        read[0]++;
                        Checks.check(code.codeLength() <= COMPILED_UP_TO, folder + ": " + model.thisClass().asInternalName() + "." + method.methodName().stringValue() + " is " + code.codeLength()
                                + " bytes of code, and the JVM only ever interprets one of over " + COMPILED_UP_TO + ": split it");
                    }));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            Checks.check(read[0] > 1000, folder + " holds the mod's methods, " + read[0] + " read");
        }
    }
}
