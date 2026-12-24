package com.cameraunlock.zomboid;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaCallFrame;
import zombie.Lua.LuaManager;
import zombie.ui.TextManager;
import zombie.ui.UIElement;
import zombie.ui.UIFont;
import zombie.ui.UIManager;

/**
 * The panel right of the crosshair that the quick loot list (QuickLoot) and the list of a door's
 * or a window's actions (QuickActions) each fill with rows of their own: its drawing, its
 * highlight, and the input it takes while it is up. The mouse wheel, or the d-pad up and down on a
 * controller, moves the highlight, and on a controller the game's prompt for Interact says what
 * the list does with it.
 *
 * Logic thread only.
 *
 * @param <T> what a row is of
 */
final class QuickPanel<T> {
    /** How often what the crosshair is on is looked for. */
    static final long LOOK_EVERY_NANOS = 100_000_000L;
    /** How long a frame's word that the list takes the input holds: a view that stops drawing frames stops asking. */
    static final long TAKING_NANOS = 250_000_000L;

    private static final int DESIGN_HEIGHT = 1080;
    /**
     * How far right of the crosshair the list stands, how far below the line under the crosshair
     * (InteractLabel), its narrowest and widest, in pixels on a screen 1080 high.
     */
    private static final float BESIDE = 56f, UNDER_LABEL = 6f, NARROWEST = 260f, WIDEST = 460f, PAD = 6f, ICON_GAP = 6f, BAR = 3f;
    /** The players' entries in the game's JoypadState.players, a player's number plus one, as the Lua keys them. */
    private static final Double[] PAD_KEYS = {1.0, 2.0, 3.0, 4.0};
    /** A surface the game's own UI drawing calls are made on: never in the UI manager, at the screen's corner. */
    private static UIElement canvas;

    /** Draws the picture at the start of a row. */
    interface Icon<T> {
        void draw(UIElement canvas, T of, double x, double y, double size);
    }

    /** What a row is written as: its words, and what stands at its right end. */
    record Words(String name, String right) {}

    final LootList<T> list = new LootList<>();
    private final Icon<T> icon;
    private final PadRepeat up = new PadRepeat(), down = new PadRepeat();
    private boolean looked;
    private long lookedAt;
    /** Whether the list takes the wheel, the d-pad and a tap of Interact this frame: it is up and the look has the input. */
    private boolean taking;
    private long takingAt;
    /** What the list was last worded as (say). */
    private Words title;
    private String empty;
    private List<Words> words = List.of();
    private int widest;

    QuickPanel(Icon<T> icon) {
        this.icon = icon;
    }

    /** Whether it is time to look again for what the crosshair is on. */
    boolean looking(long now) {
        if (looked && now - lookedAt < LOOK_EVERY_NANOS) {
            return false;
        }
        looked = true;
        lookedAt = now;
        return true;
    }

    /**
     * Words the list.
     *
     * @param empty what it says with no rows
     * @param rows  the words of each of its rows
     */
    void say(Words title, String empty, List<Words> rows) {
        this.title = title;
        this.empty = empty;
        words = rows;
        TextManager text = TextManager.instance;
        widest = text.MeasureStringX(UIFont.Small, title.name()) + text.MeasureStringX(UIFont.Small, title.right());
        for (Words row : rows) {
            widest = Math.max(widest, text.MeasureStringX(UIFont.Small, row.name()) + text.MeasureStringX(UIFont.Small, row.right())
                    + text.getFontHeight(UIFont.Small) * 2);
        }
    }

    /** Nothing shown: the look is off what is listed, or the list is not drawn this frame. */
    void hide() {
        list.clear();
        taking = false;
    }

    /** Whether the list takes the input this frame (see taking): only while it has a row. */
    void taking(boolean takes, long now) {
        taking = takes && !list.rows().isEmpty();
        takingAt = now;
    }

    boolean taking(long now) {
        return taking && now - takingAt < TAKING_NANOS;
    }

    /** The mouse wheel turned, 1 a notch towards the player: whether the list took it, moving the highlight. */
    boolean wheel(int notch) {
        if (!taking(System.nanoTime())) {
            return false;
        }
        list.step(notch);
        return true;
    }

    /**
     * What the game's Lua is to read of the d-pad up or down on this player's controller: nothing
     * while the list takes it, and nothing either for a press it took until it is let go, so a press
     * held past the list's going does not open the game's wheel for it. focused: a menu of the
     * game has the controller (padFocused), and has the d-pad as it is.
     */
    boolean pad(boolean held, boolean upward, boolean focused, long now) {
        PadRepeat repeat = upward ? up : down;
        if (focused) {
            repeat.step(false, now);
            return held;
        }
        if (taking(now)) {
            if (repeat.step(held, now)) {
                list.step(upward ? -1 : 1);
            }
            return false;
        }
        if (repeat.down()) {
            repeat.step(held, now);
            return false;
        }
        return held;
    }

    /**
     * Whether a menu or panel of the game has a player's controller (JoypadState.players[n].focus,
     * which the game's Lua sets for its context menus, the loot pane and its crafting windows), so
     * the d-pad and buttons are the menu's.
     */
    static boolean padFocused(int index) {
        return padFocus(index) != null;
    }

    /**
     * Whether what has a player's controller takes the character's attack and shove away for as long
     * (PadTrigger.TAKEN_BY), itself or as the panel it is a part of.
     */
    static boolean padTriggersTaken(int index) {
        for (Object at = padFocus(index); at instanceof KahluaTable panel; at = panel.rawget("parent")) {
            if (UIManager.tableget(panel, "Type") instanceof String type && PadTrigger.TAKEN_BY.contains(type)) {
                return true;
            }
        }
        return false;
    }

    private static Object padFocus(int index) {
        if (!(LuaManager.env.rawget("JoypadState") instanceof KahluaTable state) || !(state.rawget("players") instanceof KahluaTable players)) {
            throw new IllegalStateException("the game's Lua has no JoypadState.players");
        }
        return players.rawget(PAD_KEYS[index]) instanceof KahluaTable pad ? pad.rawget("focus") : null;
    }

    /**
     * Draws the list right of the crosshair and under the line beneath it (InteractLabel), over
     * the player's finished picture, kept inside the player's own part of the screen.
     *
     * @param x across the player's screen to the crosshair, in pixels
     * @param y down it
     * @param width the player's screen's width, in pixels
     * @param height the player's screen's height, in pixels
     */
    void draw(int x, int y, int width, int height) {
        if (list.of() == null || title == null) {
            return;
        }
        if (canvas == null) {
            canvas = new UIElement();
        }
        float unit = (float) height / DESIGN_HEIGHT;
        TextManager text = TextManager.instance;
        int font = text.getFontHeight(UIFont.Small);
        double row = Math.max(font + 4.0 * unit, 22.0 * unit), size = row - 4.0 * unit, pad = PAD * unit;
        double wide = Math.max(NARROWEST * unit, Math.min(WIDEST * unit, widest + size + ICON_GAP * unit + pad * 3));
        int rows = Math.max(1, list.inView());
        double tall = row * (rows + 1) + pad;
        double left = Math.max(0.0, Math.min(x + BESIDE * unit, width - wide));
        // Clear of the line under the crosshair, which is written centred below it and reaches right past where the list starts.
        double top = Math.max(0.0, Math.min(y + (InteractLabel.BELOW + UNDER_LABEL) * unit + font, height - tall));
        canvas.DrawTextureScaledCol(null, left, top, wide, tall, 0.0, 0.0, 0.0, 0.62);
        canvas.DrawTextureScaledCol(null, left, top, wide, row, 0.0, 0.0, 0.0, 0.35);
        double inset = (row - font) / 2.0;
        canvas.DrawText(UIFont.Small, title.name(), left + pad, top + inset, 1.0, 1.0, 0.95, 1.0);
        canvas.DrawTextRight(UIFont.Small, title.right(), left + wide - pad, top + inset, 0.8, 0.8, 0.8, 1.0);
        double first = top + row + pad / 2.0;
        if (list.rows().isEmpty()) {
            canvas.DrawText(UIFont.Small, empty, left + pad, first + inset, 0.7, 0.7, 0.7, 1.0);
            return;
        }
        double scroll = list.rows().size() > LootList.SHOWN ? BAR * unit + pad / 2.0 : 0.0;
        for (int shown = 0; shown < list.inView(); shown++) {
            int i = list.top() + shown;
            double at = first + shown * row;
            boolean lit = i == list.highlight();
            if (lit) {
                canvas.DrawTextureScaledCol(null, left, at, wide - scroll, row, 1.0, 1.0, 1.0, 0.16);
                canvas.DrawTextureScaledCol(null, left, at, 2.0 * unit + 1.0, row, 1.0, 1.0, 0.9, 0.85);
            }
            icon.draw(canvas, list.rows().get(i).items().get(0), left + pad, at + (row - size) / 2.0, size);
            double alpha = lit ? 1.0 : 0.82;
            canvas.DrawText(UIFont.Small, words.get(i).name(), left + pad + size + ICON_GAP * unit, at + inset, 1.0, 1.0, 1.0, alpha);
            canvas.DrawTextRight(UIFont.Small, words.get(i).right(), left + wide - pad - scroll, at + inset, 0.75, 0.75, 0.75, alpha);
        }
        if (scroll > 0.0) {
            double track = row * list.inView(), thumb = track * LootList.SHOWN / list.rows().size();
            double from = first + (track - thumb) * list.top() / (list.rows().size() - LootList.SHOWN);
            canvas.DrawTextureScaledCol(null, left + wide - BAR * unit - pad / 4.0, first, BAR * unit, track, 1.0, 1.0, 1.0, 0.12);
            canvas.DrawTextureScaledCol(null, left + wide - BAR * unit - pad / 4.0, from, BAR * unit, thumb, 1.0, 1.0, 1.0, 0.6);
        }
    }

    /**
     * The game's controller prompt (ISButtonPrompt) names the Interact button for what the list
     * does with a press of it, with no action of the game's on it, where the list has the press
     * (FirstPerson.quickPrompt). The game works out its prompts for each binding each frame, the
     * Interact action first; each time, the lists are told whether it put a function on the button.
     * It puts words with no function on it for a door or a window, which the Interact key itself
     * works, and so do the lists.
     */
    private static final String PROMPT = """
            local says = ...
            local best = ISButtonPrompt.getBestButtonBindingAction
            ISButtonPrompt.getBestButtonBindingAction = function(self, buttonBinding, dir)
                best(self, buttonBinding, dir)
                local said = self.player and says(self.player, self.aFunc ~= nil)
                if said then
                    self:setButtonBindingPrompt(CharacterJoypadButtonBinding.Interact, said, nil)
                end
            end
            """;

    private static final JavaFunction SAYS = QuickPanel::saysOfInteract;

    /** Whether the prompt has been wrapped, or tried, since the game last loaded its Lua, which forgets it. */
    private static boolean promptWrapped;

    /** Called once the game has loaded its Lua, each time it does: the prompt is wrapped only while a list is on. */
    static void luaLoaded() {
        promptWrapped = false;
        if (Part.QUICK_LOOT.running() || Part.QUICK_ACTIONS.running()) {
            wrapPrompt();
        }
    }

    /**
     * Wraps the game's controller prompt (PROMPT) once a Lua load, where a list is turned on
     * after the load: until it is, every press of Interact is left to the game.
     */
    static void wrapPrompt() {
        if (promptWrapped) {
            return;
        }
        promptWrapped = true;
        if (!(LuaManager.env.rawget("ISButtonPrompt") instanceof KahluaTable prompt) || prompt.rawget("getBestButtonBindingAction") == null) {
            throw new IllegalStateException("the game's Lua has no ISButtonPrompt.getBestButtonBindingAction");
        }
        Object chunk;
        try {
            chunk = ModLua.compile(PROMPT, "the quick lists' controller prompt");
        } catch (IOException refused) {
            throw new IllegalStateException("the game's Lua would not compile the quick lists' controller prompt", refused);
        }
        Object[] ran = LuaManager.caller.pcall(UIManager.getDefaultThread(), chunk, SAYS);
        if (!Boolean.TRUE.equals(ran[0])) {
            throw new IllegalStateException("the quick lists' controller prompt failed in the game's Lua: " + Arrays.toString(ran));
        }
    }

    private static int saysOfInteract(LuaCallFrame frame, int arguments) {
        View view = frame.get(0) instanceof Double number ? View.of(number.intValue()) : null;
        return frame.push(view == null ? null : view.firstPerson.quickPrompt(Boolean.TRUE.equals(frame.get(1))));
    }
}
