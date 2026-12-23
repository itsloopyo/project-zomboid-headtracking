package com.cameraunlock.zomboid;

import static com.cameraunlock.zomboid.Checks.check;

/** FirstPersonMelee and FirstPersonGuns: a weapon the mod holds up, or leaves to the character. */
final class WeaponSwitchTests {
    private WeaponSwitchTests() {}

    static void run() {
        Checks.run("aWeaponIsLeftToTheCharacterByItsOwnSwitch", WeaponSwitchTests::aWeaponIsLeftToTheCharacterByItsOwnSwitch);
        Checks.run("aShotTheCharacterTookIsNotFlashedLater", WeaponSwitchTests::aShotTheCharacterTookIsNotFlashedLater);
    }

    private static void aWeaponIsLeftToTheCharacterByItsOwnSwitch() {
        try {
            check(ViewModel.heldUp(true) && ViewModel.heldUp(false), "both are held up unless switched off");
            Part.GUNS_HELD_UP.set(false);
            check(!ViewModel.heldUp(true) && ViewModel.heldUp(false), "guns off leaves melee held up");
            Part.GUNS_HELD_UP.set(true);
            Part.MELEE_HELD_UP.set(false);
            check(ViewModel.heldUp(true) && !ViewModel.heldUp(false), "melee off leaves guns held up");
        } finally {
            Part.GUNS_HELD_UP.set(true);
            Part.MELEE_HELD_UP.set(true);
        }
    }

    private static void aShotTheCharacterTookIsNotFlashedLater() {
        ViewCamera.Pose camera = new ViewCamera.Pose();
        float[] muzzle = {0f, 0f, -1f}, along = {0f, 0f, -1f};
        MuzzleFlash flash = new MuzzleFlash(0);
        flash.fire();
        check(flash.strength(1_000_000_000L) == 1f, "a shot of a weapon held up flashes");
        flash.fire();
        flash.none();
        flash.place(camera, muzzle, along);
        check(flash.strength(9_000_000_000L) == 0f, "one of a weapon left to the character does not, once another is held up");
    }
}
