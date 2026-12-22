package com.cameraunlock.zomboid;

import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

final class OutfitLayersTests {
    private OutfitLayersTests() {}

    static void run() {
        Checks.run("aRectangleIsSentToTheCardOnce", OutfitLayersTests::aRectangleIsSentToTheCardOnce);
        Checks.run("theGamesCallIsMadeWhileOursIsOff", OutfitLayersTests::theGamesCallIsMadeWhileOursIsOff);
    }

    private static void aRectangleIsSentToTheCardOnce() {
        float[] rectangle = new float[36];
        rectangle[0] = -1f;
        int at = OutfitLayers.slot(rectangle);
        Checks.check(at < 0, "a rectangle not met before is to be sent");
        rectangle[0] = -2f;
        int other = OutfitLayers.slot(rectangle);
        Checks.check(other < 0 && other != at, "another has a place of its own");
        rectangle[0] = -1f;
        Checks.check(OutfitLayers.slot(rectangle) == ~at, "the first is where it was put, whatever became of the array it was asked with");
        for (int i = 0; i < 1000; i++) {
            rectangle[0] = i;
            int put = OutfitLayers.slot(rectangle);
            Checks.check(put < 0 && ~put < 64 && OutfitLayers.slot(rectangle) == ~put, "with every place taken a new one takes an old one's");
        }
    }

    public static final class Drawer {
        public String said = "";

        public void draw(float across, float down) {
            said += "game " + across + " " + down + ";";
        }
    }

    public static boolean ours;
    public static String saidByUs = "";

    public static void quad(float across, float down) {
        saidByUs += "ours " + across + " " + down + ";";
    }

    private static void theGamesCallIsMadeWhileOursIsOff() throws Throwable {
        String name = "com/cameraunlock/zomboid/SubjectOutfit", drawer = "com/cameraunlock/zomboid/OutfitLayersTests$Drawer";
        ClassDesc tests = ClassDesc.of("com.cameraunlock.zomboid.OutfitLayersTests");
        MethodTypeDesc quad = MethodTypeDesc.ofDescriptor("(FF)V");
        byte[] subject = ClassFile.of().build(ClassDesc.ofInternalName(name), type -> type.withFlags(ClassFile.ACC_PUBLIC)
                .withMethodBody("layers", MethodTypeDesc.ofDescriptor("(L" + drawer + ";)V"), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code -> code
                        .aload(0).ldc(1f).ldc(2f).invokevirtual(ClassDesc.ofInternalName(drawer), "draw", quad).return_()));
        byte[] patched = Agent.instead(subject, new CallSite.Method(name, "layers", "(L" + drawer + ";)V"), new CallSite.Method(drawer, "draw", "(FF)V"), 1,
                code -> code.getstatic(tests, "ours", ConstantDescs.CD_boolean), code -> code.invokestatic(tests, "quad", quad).pop());
        Method layers = MethodHandles.lookup().defineClass(patched).getMethod("layers", Drawer.class);
        Drawer game = new Drawer();
        layers.invoke(null, game);
        Checks.check(game.said.equals("game 1.0 2.0;") && saidByUs.isEmpty(), "off, the game draws and we do not: " + game.said + saidByUs);
        ours = true;
        layers.invoke(null, game);
        Checks.check(game.said.equals("game 1.0 2.0;") && saidByUs.equals("ours 1.0 2.0;"), "on, we draw in its place, what it was given: " + game.said + saidByUs);
    }
}
