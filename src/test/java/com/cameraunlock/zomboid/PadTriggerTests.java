package com.cameraunlock.zomboid;

import static com.cameraunlock.zomboid.Checks.check;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.instruction.InvokeInstruction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * In first person on a controller, pulling a trigger with the context menu up swung what was in
 * hand (seen in the game, 42.23.0), and the maps zoom with the triggers.
 */
final class PadTriggerTests {
    private PadTriggerTests() {}

    static void run() {
        Checks.run("aTriggerPulledInAMenuIsNotTheCharacters", PadTriggerTests::aTriggerPulledInAMenuIsNotTheCharacters);
        Checks.run("aTriggerStillHeldAsTheMenuClosesIsNoPull", PadTriggerTests::aTriggerStillHeldAsTheMenuClosesIsNoPull);
        Checks.run("onlySightsComeBackAfterTheMenu", PadTriggerTests::onlySightsComeBackAfterTheMenu);
        Checks.run("withNoMenuATriggerIsAsItIs", PadTriggerTests::withNoMenuATriggerIsAsItIs);
        Checks.run("aPlayerCanFightWithTheLootPaneUp", PadTriggerTests::aPlayerCanFightWithTheLootPaneUp);
        Checks.run("everyReadOfATriggerGoesThroughIt", PadTriggerTests::everyReadOfATriggerGoesThroughIt);
    }

    private static void aTriggerPulledInAMenuIsNotTheCharacters() {
        for (boolean sights : new boolean[] {false, true}) {
            PadTrigger trigger = new PadTrigger();
            check(!trigger.read(false, true, sights), "a menu comes up with the trigger at rest");
            check(!trigger.read(true, true, sights) && !trigger.read(true, true, sights), "pulled in the menu, however often it is asked");
            check(!trigger.read(false, true, sights) && !trigger.read(false, false, sights), "and let go in it");
            check(trigger.read(true, false, sights), "the next pull, with the menu gone, is the character's");
        }
    }

    private static void aTriggerStillHeldAsTheMenuClosesIsNoPull() {
        for (boolean sights : new boolean[] {false, true}) {
            PadTrigger trigger = new PadTrigger();
            trigger.read(false, true, sights);
            trigger.read(true, true, sights);
            check(!trigger.read(true, false, sights) && !trigger.read(true, false, sights), "held as the menu closes and after");
            check(!trigger.read(false, false, sights), "let go");
            check(trigger.read(true, false, sights), "and pulled again");
        }
    }

    private static void onlySightsComeBackAfterTheMenu() {
        PadTrigger sights = new PadTrigger();
        check(sights.read(true, false, true), "sights held up");
        check(!sights.read(true, true, true) && !sights.read(true, true, true), "are down in the menu");
        check(sights.read(true, false, true), "and up again after it");
        sights.read(true, true, true);
        sights.read(false, true, true);
        sights.read(true, true, true);
        check(!sights.read(true, false, true), "but not where the trigger was let go and pulled again in the menu");

        PadTrigger attack = new PadTrigger();
        check(attack.read(true, false, false), "an attack held");
        check(!attack.read(true, true, false), "is not made in the menu");
        check(!attack.read(true, false, false), "nor again as it closes");

        PadTrigger putAway = new PadTrigger();
        putAway.read(true, false, true);
        putAway.read(true, true, true);
        putAway.read(true, true, false);
        check(!putAway.read(true, false, false), "nor is it a shove where the firearm was put away in the menu");
    }

    private static void withNoMenuATriggerIsAsItIs() {
        PadTrigger trigger = new PadTrigger();
        for (boolean down : new boolean[] {false, true, true, false, true, false}) {
            check(trigger.read(down, false, false) == down, "down " + down);
        }
    }

    private static void aPlayerCanFightWithTheLootPaneUp() {
        check(PadTrigger.TAKEN_BY.equals(Set.of("ISContextMenu", "ISWorldMap", "ISMap", "ISTextBoxMap", "ISMapSymbolDialog")),
                "only the context menu, the maps and the maps' own boxes take the triggers: " + PadTrigger.TAKEN_BY);
    }

    private static void everyReadOfATriggerGoesThroughIt() throws IOException {
        check(calls("Controls", "attackPulled").contains("PadTrigger.read") && calls("Controls", "shovePulled").contains("PadTrigger.read"), "both triggers are read through it");
        for (String read : List.of("aimKey", "attackKey", "readTriggers")) {
            check(calls("Controls", read).contains("Controls.attackPulled"), "Controls." + read + " asks for the attack: " + calls("Controls", read));
        }
        for (String read : List.of("sightsOnTheShove", "meleeKey", "readTriggers")) {
            check(calls("Controls", read).contains("Controls.shovePulled"), "Controls." + read + " asks for the shove: " + calls("Controls", read));
        }
        List<String> attack = calls("Controls", "attackKey");
        check(attack.indexOf("Controls.attackPulled") < attack.indexOf("IsoPlayer.getVehicle"), "a pull is asked for in a seat too, where a gun was fired by one made in the menu: " + attack);
        check(calls("FirstPerson", "frame").contains("Controls.readTriggers"), "and each frame reads them, for a map that pauses the game");
    }

    /** What the methods of a class with this name call, in order. */
    private static List<String> calls(String of, String method) throws IOException {
        List<String> calls = new ArrayList<>();
        ClassFile.of().parse(Files.readAllBytes(Path.of("build/classes/com/cameraunlock/zomboid/" + of + ".class"))).methods().stream()
                .filter(each -> each.methodName().equalsString(method) && each.code().isPresent())
                .forEach(each -> each.code().get().forEach(element -> {
                    if (element instanceof InvokeInstruction call) {
                        String owner = call.owner().asInternalName();
                        calls.add(owner.substring(owner.lastIndexOf('/') + 1) + "." + call.name().stringValue());
                    }
                }));
        return calls;
    }
}
