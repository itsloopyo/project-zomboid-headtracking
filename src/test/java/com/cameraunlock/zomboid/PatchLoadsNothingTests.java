package com.cameraunlock.zomboid;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassHierarchyResolver;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Patching GameWindow.frameStep once made Java load zombie.ui.UIElement to work out the method's types.
 * It loaded in the middle of the patching, went without its own patch, and first person stayed off.
 */
final class PatchLoadsNothingTests {
    private static final ClassDesc BASE = ClassDesc.of("made.Base"), ONE = ClassDesc.of("made.One"), OTHER = ClassDesc.of("made.Other"), LOOP = ClassDesc.of("made.Loop");
    private static final MethodTypeDesc NOTHING = MethodTypeDesc.of(ConstantDescs.CD_void);

    private PatchLoadsNothingTests() {
    }

    static void run() {
        Checks.run("patchingAMethodLoadsNoneOfTheClassesItNames", PatchLoadsNothingTests::patchingAMethodLoadsNoneOfTheClassesItNames);
    }

    /** The mod's own loader, with classes made here that no other loader has, telling which it was asked to load. */
    private static final class Watched extends ClassLoader {
        final Map<String, byte[]> made;
        final List<String> loaded = new ArrayList<>();

        Watched(Map<String, byte[]> made) {
            super(PatchLoadsNothingTests.class.getClassLoader());
            this.made = made;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> already = findLoadedClass(name);
                if (already != null) {
                    return already;
                }
                boolean ours = name.startsWith("com.cameraunlock.zomboid.CallSite");
                if (!ours && !name.startsWith("made.")) {
                    return super.loadClass(name, resolve);
                }
                if (!ours) {
                    loaded.add(name);
                }
                try (InputStream from = getResourceAsStream(name.replace('.', '/') + ".class")) {
                    byte[] bytes = from.readAllBytes();
                    return defineClass(name, bytes, 0, bytes.length);
                } catch (IOException unread) {
                    throw new ClassNotFoundException(name, unread);
                }
            }
        }

        @Override
        public InputStream getResourceAsStream(String name) {
            byte[] bytes = made.get(name);
            return bytes != null ? new ByteArrayInputStream(bytes) : super.getResourceAsStream(name);
        }
    }

    private static void patchingAMethodLoadsNoneOfTheClassesItNames() throws ReflectiveOperationException {
        ClassFile files = ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(ClassHierarchyResolver.of(List.of(), Map.of(
                BASE, ConstantDescs.CD_Object, ONE, BASE, OTHER, BASE)).orElse(ClassHierarchyResolver.defaultResolver())));
        Watched loader = new Watched(Map.of(
                "made/Base.class", files.build(BASE, made -> { }),
                "made/One.class", files.build(ONE, made -> made.withSuperclass(BASE)),
                "made/Other.class", files.build(OTHER, made -> made.withSuperclass(BASE)),
                // Two of its classes meet on the stack at one place, so its stack map needs what they share.
                "made/Loop.class", files.build(LOOP, made -> made.withMethodBody("turn", NOTHING, ClassFile.ACC_STATIC | ClassFile.ACC_PUBLIC, code -> code
                        .iconst_0()
                        .ifThenElse(yes -> yes.aconst_null().checkcast(ONE), no -> no.aconst_null().checkcast(OTHER))
                        .invokestatic(LOOP, "take", MethodTypeDesc.of(ConstantDescs.CD_void, BASE))
                        .return_()))));
        Class<?> callSite = Class.forName("com.cameraunlock.zomboid.CallSite", true, loader);
        Class<?> named = Class.forName("com.cameraunlock.zomboid.CallSite$Method", true, loader);
        var naming = named.getDeclaredConstructor(String.class, String.class, String.class);
        naming.setAccessible(true);
        Method insert = callSite.getDeclaredMethod("insertAtStartOfStaticMethod", byte[].class, named, java.util.function.Consumer.class);
        insert.setAccessible(true);
        java.util.function.Consumer<java.lang.classfile.CodeBuilder> begins = code -> code.invokestatic(LOOP, "begins", NOTHING);
        byte[] patched;
        try {
            patched = (byte[]) insert.invoke(null, loader.made.get("made/Loop.class"), naming.newInstance("made/Loop", "turn", "()V"), begins);
        } catch (InvocationTargetException failed) {
            throw new AssertionError("the patch needs its classes loaded", failed.getCause());
        }
        Checks.check(patched.length > loader.made.get("made/Loop.class").length, "the call is in");
        Checks.check(loader.loaded.isEmpty(), "and no class was loaded for it, was " + loader.loaded);
    }
}
