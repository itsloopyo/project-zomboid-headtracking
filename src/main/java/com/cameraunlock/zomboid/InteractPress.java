package com.cameraunlock.zomboid;

/**
 * What a press of the Interact key does in first person. It goes first to what the reticle is on.
 * When something there takes it the game is not told of the key until it is let go, or its own
 * handler would act a second time on whatever the character's body faces.
 *
 * Where holding the key does something a tap does not (FirstPerson.holdUse), the key waits to see
 * if it is held: on a window that can be climbed through a tap opens or shuts it and holding climbs,
 * as in the game's own view; on a container with something in it a tap shows it in the loot panel
 * and holding takes all of it; and on a hole shot through something a body fits through, holding
 * climbs through it. A tap then acts as the key comes up.
 *
 * A controller picks a menu's entry with the same button. The game reads the button with the menu
 * still up, shuts the menu later in the same frame, and reads the button again, still down, in the
 * next. So a press is the menu's if the game has the character's buttons off at any point in it, and
 * stays the menu's until it is let go. That is the game's own rule for its handler
 * (TimedInputHandler.updateState), which it applies only after reading the button, where first
 * person acts.
 *
 * Logic thread only.
 */
final class InteractPress {
    static final long HOLD_NANOS = 400_000_000L;

    /** The middle of the view, as the key acts on it. */
    interface Reticle {
        /** Whether first person has the look, so that the key is for what the reticle is on. */
        boolean looking();

        /** Whether holding the key does something there a tap does not. */
        boolean holdable();

        /** Does what a tap does there, or holding the key, and says whether anything took it. */
        boolean use(boolean held);
    }

    private final Reticle reticle;
    private boolean menus, down, taken, waiting;
    private long since;

    InteractPress(Reticle reticle) {
        this.reticle = reticle;
    }

    /**
     * Once each time the game reads the key. Returns what the game is to read.
     *
     * @param stock  whether the key is down
     * @param active whether the game has the character's Interact button on. It is off while a menu or a
     *               panel has the player's controller and while the controller is placing something, and
     *               always on for the keyboard.
     */
    boolean read(boolean stock, boolean active, long now) {
        menus = !active || menus && stock;
        if (menus) {
            waiting = false;
            down = false;
            taken = false;
            return stock;
        }
        if (!stock) {
            if (waiting) {
                waiting = false;
                // Not where the look let go between the press and now: a panel came up, or the game paused.
                if (reticle.looking()) {
                    reticle.use(false);
                }
            }
            down = false;
            taken = false;
            return false;
        }
        if (!down) {
            down = true;
            since = now;
            waiting = reticle.looking() && reticle.holdable();
            taken = waiting || reticle.looking() && reticle.use(false);
        } else if (waiting && now - since >= HOLD_NANOS) {
            waiting = false;
            if (reticle.looking()) {
                reticle.use(true);
            }
        }
        return !taken;
    }
}
