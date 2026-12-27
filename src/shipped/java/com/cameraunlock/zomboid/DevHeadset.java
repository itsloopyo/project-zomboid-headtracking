package com.cameraunlock.zomboid;

/** The build that ships has no scripted headset. See DevKeys for how the two builds differ. */
final class DevHeadset {
    private DevHeadset() {}

    static Headset scripted() {
        return null;
    }
}
