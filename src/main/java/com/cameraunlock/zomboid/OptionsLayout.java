package com.cameraunlock.zomboid;

import com.cameraunlock.core.CameraUnlock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How the game's options screen (OptionsPage) shows the mod's settings: the order they come in
 * under titles of their own, the words each goes by, its tooltip, and the quick lists at the top
 * that set a class of them together.
 */
final class OptionsLayout {
    /**
     * A title on the page, what is said under it or null, and the settings under it: those named
     * in ids, in that order, then those of the file's section, if one is named, that no group names,
     * in core's order.
     */
    record Group(String title, String note, String section, String... ids) {}

    static final String QUICK = "Quick settings", HEAD_TRACKING = "Head tracking", FIRST_PERSON = "First person", GRAPHICS = "Graphics",
            CUSTOM_GRAPHICS = "Custom graphics", CONTENT = "Mod content", GAMEPLAY = "Gameplay tweaks", FIXES = "Game fixes",
            OPTIMIZATIONS = "Optimizations", SPLIT_SCREEN = "Split screen", VOICE = "Voice", KEYS = "Keys";

    /** The page from the top. OptionsPage adds the quick lists under the first title and the microphone lists under Voice. */
    static final Group[] PAGE = page();

    private static Group[] page() {
        List<Group> groups = new ArrayList<>(List.of(
                new Group(QUICK, "Each list below switches a whole class of settings on or off. A list shows Mixed when your settings match "
                        + "none of its lines.", null, Tracking.ENABLED_OPTION),
                new Group(FIRST_PERSON, null, "FirstPerson", Part.FIRST_PERSON.key, Config.firstPersonInVehiclesRow(0), Config.firstPersonRow(0),
                        Part.THIRD_PERSON.key, Config.thirdPersonRow(0), Part.OVER_THE_SHOULDER.key, Config.overTheShoulderRow(0),
                        "FieldOfView", "ThirdPersonFieldOfView", "MouseLookSpeed", "StickLookSpeed", "Crosshair", Part.HIT_DIRECTION.key, Part.HIGHLIGHTS.key, Part.INTERACT_LABEL.key, Part.INVENTORY_STAYS_OPEN.key, Part.QUICK_LOOT.key, Part.QUICK_ACTIONS.key, Part.HEAR_FROM_THE_EYE.key, Part.HEAD_LED_VIEW_WHEN_DOWN.key, Part.NAME_TAGS_AT_HEADS.key, Part.CAPTIONS_OVER_SETS.key,
                        Part.QUICK_RAGDOLLS.key, Part.HIT_FLINCH.key, Part.FIGURES_BEHIND_WALLS.key, Part.PEOPLE_IN_YOUR_VEHICLE.key, Part.MELEE_HELD_UP.key, Part.GUNS_HELD_UP.key, Part.OVERARM_THROW.key, Part.HEAD_FOLLOWS_LOOK.key, Part.GUN_FOLLOWS_AIM.key, Part.PLACED_ITEM_SHOWN.key, Part.FISHING_ROD.key, Part.WATCH_GLANCE.key,
                        Part.HELD_MAP.key, "HillHeight"),
                new Group(HEAD_TRACKING, null, null, Tracking.TRACKING_MODE_OPTION, Tracking.AIM_MODE_OPTION, Tracking.YAW_MODE_OPTION,
                        Tracking.LOCAL_SMOOTHING_OPTION, Tracking.REMOTE_SMOOTHING_OPTION, Part.TORCH_FOLLOWS_HEAD.key, Tracking.LIGHT_MULTIPLIER_OPTION,
                        Part.CUSTOMISE_CHARACTER_HEAD.key),
                new Group(GRAPHICS, "Cars, and weapons and items the mod has no model of its own for, are drawn with the game's own textures, which are small and look coarse up close. "
                        + "The game shrinks them further to its Maximum Texture Size and Maximum Vehicle Texture Size, under Display & Performance. "
                        + "Set both to 2048 to see them at the size they were made (the game needs a restart).", null, Config.qualityKey(0), Config.HEADSET_QUALITY, Config.overheadQualityKey(0), Config.styleKey(0), Part.LIGHTNING_BOLTS.key,
                        Part.SHOT_IMPACTS.key, Part.FALLING_DEBRIS.key, Part.LAMP_SHADOWS.key, Part.COLOURED_GLASS_LIGHT.key, "MuzzleFlash", Part.WET_ON_THE_PLAYER.key, Part.AIM_BLUR.key, Part.GRAN_TURISMO_TONE_MAPPING.key, Part.ITEMS_AS_MODELS.key, Part.FINER_SKINS.key, Part.LEAVE_OUT_SCREEN_GREY.key,
                        Part.SURROUNDINGS_IN_REFLECTIONS.key, Part.FAR_VEHICLES_AND_ZOMBIES.key, Part.FAR_LAND_DETAIL.key, Part.MODDED_VEHICLE_INTERIORS.key, Part.GAUGES_LIT_BY_DAY.key, "HiddenWallDecor"),
                new Group(CUSTOM_GRAPHICS, "These show what player 1's first person graphics mode draws. Changing one switches that mode to Custom, "
                        + "which draws these for every player set to Custom, in first person or the isometric view.", "Graphics"),
                new Group(CONTENT, "Untick any of these to have the game's own in place of the mod's.", "Content"),
                new Group(GAMEPLAY, null, "Rules", "ShotsThroughWalls", "ShotsPastTrees", "ShotsBreakGlass", "ShotsBreakLamps", "BlastHoles", "BulletHoles", "ClimbThroughHoles", "ShotsWoundLimbs",
                        Part.SHOTS_FROM_VEHICLE_SEATS.key, "RegripTwoHandedWeapons", "FacesTheView", Part.DRIVE_WHILE_AIMING.key,
                        Part.HILLS_MOVE_VEHICLES.key, "VehiclesSmashThrough", "VehiclesStayUprightInTurns", Part.HAND_LIGHT_OUT_AT_THE_WHEEL.key, "ZombiesSeenAtOnce",
                        "HiddenWallDecorSaved"),
                new Group(FIXES, null, "Fixes"),
                new Group(OPTIMIZATIONS, null, "Optimizations"),
                new Group(SPLIT_SCREEN, null, null, "SplitScreen")));
        for (int player = 1; player < View.COUNT; player++) {
            groups.add(new Group("Player " + (player + 1), null, null, Config.qualityKey(player), Config.overheadQualityKey(player), Config.styleKey(player),
                    Config.firstPersonRow(player), Config.thirdPersonRow(player), Config.overTheShoulderRow(player), Config.firstPersonInVehiclesRow(player)));
        }
        groups.add(new Group(VOICE, null, "Voice"));
        return groups.toArray(Group[]::new);
    }

    /** What each setting is called on the page, by the key of player 1's: core's words for the key are the file's, not a player's. */
    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry(Tracking.ENABLED_OPTION, "Head tracking on"),
            Map.entry(Tracking.TRACKING_MODE_OPTION, "Tracking mode"),
            Map.entry(Tracking.AIM_MODE_OPTION, "Aim mode"),
            Map.entry(Tracking.YAW_MODE_OPTION, "Horizon-relative head turns"),
            Map.entry(Tracking.LOCAL_SMOOTHING_OPTION, "Local smoothing"),
            Map.entry(Tracking.REMOTE_SMOOTHING_OPTION, "Remote smoothing"),
            Map.entry(Part.TORCH_FOLLOWS_HEAD.key, "Flashlight follows your head"),
            Map.entry(Tracking.LIGHT_MULTIPLIER_OPTION, "Flashlight follow amount"),
            Map.entry(Part.CUSTOMISE_CHARACTER_HEAD.key, "Head tracking in Customise Character"),
            Map.entry(Part.FIRST_PERSON.key, "First person view"),
            Map.entry("FirstPerson", "Load saves in first person"),
            Map.entry("FirstPersonInVehicles", "Switch to first person in vehicles"),
            Map.entry(Part.THIRD_PERSON.key, "Third person view"),
            Map.entry("ThirdPerson", "Load saves in third person"),
            Map.entry(Part.OVER_THE_SHOULDER.key, "Over the shoulder view"),
            Map.entry("OverTheShoulder", "Load saves over the shoulder"),
            Map.entry("FieldOfView", "Field of view"),
            Map.entry("ThirdPersonFieldOfView", "Third person and shoulder field of view"),
            Map.entry("MouseLookSpeed", "Mouse look speed"),
            Map.entry("StickLookSpeed", "Controller look speed"),
            Map.entry("Crosshair", "Crosshair"),
            Map.entry(Part.HIT_DIRECTION.key, "Hit direction"),
            Map.entry(Part.HIGHLIGHTS.key, "Highlights"),
            Map.entry(Part.INTERACT_LABEL.key, "What Interact does"),
            Map.entry(Part.INVENTORY_STAYS_OPEN.key, "Keep the inventory open"),
            Map.entry(Part.QUICK_LOOT.key, "Quick loot list"),
            Map.entry(Part.QUICK_ACTIONS.key, "Door and window actions"),
            Map.entry(Part.HEAR_FROM_THE_EYE.key, "First person sound"),
            Map.entry(Part.HEAD_LED_VIEW_WHEN_DOWN.key, "Follow your character's head when down"),
            Map.entry(Part.NAME_TAGS_AT_HEADS.key, "Names over heads"),
            Map.entry(Part.CAPTIONS_OVER_SETS.key, "Captions over TVs and radios"),
            Map.entry(Part.QUICK_RAGDOLLS.key, "Quick ragdolls"),
            Map.entry(Part.HIT_FLINCH.key, "Hit reactions"),
            Map.entry(Part.FIGURES_BEHIND_WALLS.key, "Keep bodies behind walls"),
            Map.entry(Part.PEOPLE_IN_YOUR_VEHICLE.key, "People in your vehicle"),
            Map.entry(Part.MELEE_HELD_UP.key, "Hold melee weapons up"),
            Map.entry(Part.GUNS_HELD_UP.key, "Hold guns up"),
            Map.entry(Part.OVERARM_THROW.key, "Throw overarm"),
            Map.entry(Part.HEAD_FOLLOWS_LOOK.key, "Character's head follows your look"),
            Map.entry(Part.GUN_FOLLOWS_AIM.key, "Character's gun follows your aim"),
            Map.entry(Part.PLACED_ITEM_SHOWN.key, "Show the item being placed"),
            Map.entry(Part.GAUGES_LIT_BY_DAY.key, "Gauges lit by day"),
            Map.entry(Part.FISHING_ROD.key, "Fishing rod and line"),
            Map.entry(Part.WATCH_GLANCE.key, "Glance at your watch"),
            Map.entry(Part.HELD_MAP.key, "Hold the map up"),
            Map.entry("HillHeight", "Hill height"),
            Map.entry("Quality", "First person graphics"),
            Map.entry(Config.HEADSET_QUALITY, "First person graphics in VR"),
            Map.entry("IsometricQuality", "Isometric graphics"),
            Map.entry("Style", "Picture style"),
            Map.entry(Part.LIGHTNING_BOLTS.key, "Lightning bolts"),
            Map.entry(Part.SHOT_IMPACTS.key, "Bullet impacts"),
            Map.entry(Part.FALLING_DEBRIS.key, "Falling debris"),
            Map.entry(Part.LAMP_SHADOWS.key, "Lamp shadows"),
            Map.entry(Part.COLOURED_GLASS_LIGHT.key, "Coloured light through glass"),
            Map.entry("MuzzleFlash", "Muzzle flash"),
            Map.entry(Part.WET_ON_THE_PLAYER.key, "Rain on hands and weapon"),
            Map.entry(Part.AIM_BLUR.key, "Background blur while aiming"),
            Map.entry(Part.GRAN_TURISMO_TONE_MAPPING.key, "Gran Turismo 7 tone mapping"),
            Map.entry(Part.ITEMS_AS_MODELS.key, "Ground items as 3D models"),
            Map.entry(Part.FINER_SKINS.key, "Detailed skins"),
            Map.entry(Part.LEAVE_OUT_SCREEN_GREY.key, "Leave out the grey weather tint"),
            Map.entry(Part.SURROUNDINGS_IN_REFLECTIONS.key, "Surroundings in reflections"),
            Map.entry(Part.FAR_VEHICLES_AND_ZOMBIES.key, "Distant vehicles and zombies"),
            Map.entry(Part.FAR_LAND_DETAIL.key, "Distant land in its own colours"),
            Map.entry(Part.MODDED_VEHICLE_INTERIORS.key, "Modded vehicle interiors"),
            Map.entry("HiddenWallDecor", "Pictures on hidden walls"),
            Map.entry("TreeQuality", "Trees"),
            Map.entry("GrassDensity", "Grass density"),
            Map.entry("GrassDistance", "Grass distance"),
            Map.entry("RenderScale", "Render scale"),
            Map.entry("ViewDistance", "View distance"),
            Map.entry("ZombiesAndPropsDrawDistance", "Zombie and prop distance"),
            Map.entry("FarTreeDistance", "Far tree distance"),
            Map.entry("RainOnGlass", "Rain on glass"),
            Map.entry("ShadingAndLight", "Shading and light"),
            Map.entry("Reflections", "Reflections"),
            Map.entry("ReflectionScale", "Reflection resolution"),
            Map.entry("FullSizeTextures", "Full size textures"),
            Map.entry("SurfaceDepth", "Surface depth"),
            Map.entry("SharpShadows", "Sharp shadows"),
            Map.entry("WholeFigureShadows", "Full figure shadows"),
            Map.entry("FrameBlending", "Frame blending"),
            Map.entry("Antialiasing", "Anti-aliasing"),
            Map.entry("Upscaling", "Upscaling"),
            Map.entry("LightDistance", "Lamp light distance"),
            Map.entry("CorpseModels", "Corpse models"),
            Map.entry("VanillaWeapons", "Weapons"),
            Map.entry("VanillaFurniture", "Furniture and fittings"),
            Map.entry("VanillaPictures", "Pictures and TV screens"),
            Map.entry("VanillaPlants", "Plants and rocks"),
            Map.entry("VanillaTextures", "Surface textures"),
            Map.entry("VanillaBuildings", "Windows, doors and fences"),
            Map.entry("VanillaZombies", "Zombie skins"),
            Map.entry("VanillaPeople", "People's skins"),
            Map.entry("VanillaArms", "Arms and hands"),
            Map.entry("VanillaClothes", "Clothes and hair"),
            Map.entry("VanillaAnimals", "Animal skins"),
            Map.entry("VanillaFire", "Smoke and firelight"),
            Map.entry("VanillaCabins", "Vehicle interiors"),
            Map.entry(Part.FURNITURE_DECOR.key, "Furniture decor as models"),
            Map.entry("ShotsThroughWalls", "Bullets through thin walls"),
            Map.entry("ShotsPastTrees", "Bullets past tree trunks"),
            Map.entry("ShotsBreakGlass", "Bullets break windows"),
            Map.entry("ShotsBreakLamps", "Bullets break lamps"),
            Map.entry("BlastHoles", "Shotguns blow holes in doors and fences"),
            Map.entry("BulletHoles", "Bullet holes through walls and doors"),
            Map.entry("ClimbThroughHoles", "Climb through shot holes"),
            Map.entry("ShotsWoundLimbs", "Limb damage"),
            Map.entry(Part.SHOTS_FROM_VEHICLE_SEATS.key, "Shoot from vehicle seats"),
            Map.entry("RegripTwoHandedWeapons", "Regrip two-handed weapons"),
            Map.entry("FacesTheView", "Face where you look"),
            Map.entry(Part.DRIVE_WHILE_AIMING.key, "Drive while aiming"),
            Map.entry(Part.HILLS_MOVE_VEHICLES.key, "Hills move vehicles"),
            Map.entry("VehiclesSmashThrough", "Vehicles smash through"),
            Map.entry("VehiclesStayUprightInTurns", "Vehicles stay upright in turns"),
            Map.entry(Part.HAND_LIGHT_OUT_AT_THE_WHEEL.key, "Hand light off when driving"),
            Map.entry("ZombiesSeenAtOnce", "Zombies show as soon as in sight"),
            Map.entry("HiddenWallDecorSaved", "Add mirrors and clocks to hidden walls"),
            Map.entry("Rewind30s", "Rewind 30 seconds on death"),
            Map.entry(Part.BURNT_BUILDING_FREEZE_FIX.key, "Burnt building freeze fix"),
            Map.entry(Part.CENTRE_THE_WINDOW.key, "Centre the window"),
            Map.entry(Part.CONTROLLER_CHOICE_FIX.key, "Controller selection fix"),
            Map.entry("SpreadLightUpdates", "Spread out light updates"),
            Map.entry(Part.CACHED_GAME_LOOKUPS.key, "Cache game lookups"),
            Map.entry(Part.SKIP_COVERED_GAME_DRAWING.key, "Skip drawing under first person"),
            Map.entry(Part.SKINS_COMPOSED_WHILE_WAITING.key, "Build skins between frames"),
            Map.entry(Part.OUTFIT_LAYERS_DRAWN_TOGETHER.key, "Draw outfits in fewer steps"),
            Map.entry(Part.PICTURES_BETWEEN_FRAMES.key, "Draw between the game's frames"),
            Map.entry(Part.WALKERS_BETWEEN_FRAMES.key, "Move people between frames"),
            Map.entry(Part.CHUNK_CHANGE_COUNTS.key, "Count chunk changes"),
            Map.entry(Part.UNSEEN_ROOM_ZOMBIES_UNMODELLED.key, "Skip zombies in unseen rooms"),
            Map.entry(Part.HOLD_CHUNK_MAP_CENTRE.key, "Steady chunk loading"),
            Map.entry(Part.CHUNKS_TAKEN_EVENLY.key, "Load chunks one at a time"),
            Map.entry(Part.GRAPHICS_MEMORY_STEPS.key, "Fit to graphics memory"),
            Map.entry(Part.PREPARE_WHILE_LOADING.key, "Prepare while loading"),
            Map.entry(Part.SPOT_BY_SIGHT.key, "Sight from the first person view"),
            Map.entry(Part.BUILD_ON_WORKER_THREADS.key, "Build on worker threads"),
            Map.entry(Part.REBUILD_FOR_OWN_SPRITES.key, "Rebuild chunks only when needed"),
            Map.entry(Part.HIDDEN_WALL_READS_KEPT.key, "Cache hidden wall reads"),
            Map.entry(Part.BUILDING_FACTS_KEPT.key, "Cache building facts"),
            Map.entry(Part.UNCHANGED_LIGHT_SKIPPED.key, "Skip unchanged light"),
            Map.entry(Part.SPRITE_READING_SPREAD.key, "Spread out sprite reading"),
            Map.entry(Part.FURNITURE_SENT_ONCE.key, "Send furniture once"),
            Map.entry(Part.FRAME_THREADS_KEEP_CORES.key, "Keep frame threads running"),
            Map.entry(Part.FRAME_THREADS_FIRST.key, "Run frame threads first"),
            Map.entry("SplitScreen", "Split screen layout"),
            Map.entry(Config.TALKING_MOUTHS, "Talking mouths"));

    /** Tooltips that say on the page what the file's comment says for the file, by the key of player 1's. */
    private static final Map<String, String> TIPS = Map.of(
            Tracking.ENABLED_OPTION,
            "On: your tracker moves the first person view and turns your character's head in the isometric view. Off: head tracking "
                    + "is off. No key turns it on or off.",
            Tracking.TRACKING_MODE_OPTION,
            "Which head movements move the view. Rotation and position: turning and leaning your head. Rotation only: turning. "
                    + "Position only: leaning.",
            Tracking.AIM_MODE_OPTION,
            "What head tracking does while you aim down the sights. Sights locked: when you lean, your eye stays on the sights. "
                    + "Free look with marker: the weapon stays where it is and your head moves freely around it, and the game's own reticle "
                    + "shows where the shot will land. Stock sights: your head's turning and leaning ease out while you aim, so the sight "
                    + "picture is the game's own. Tilting still works.",
            "SplitScreen",
            "How two players share one screen: side by side, as in the game, or above and below. Takes effect at once. With side "
                    + "by side, the game's own split screen is used from the next start.");

    /** The lines of a list where core's words for the row's choices are the file's. */
    private static final Map<String, String[]> LINES = Map.of("SplitScreen", SplitScreen.LABELS);

    /** The rows of [Content], which say whether the game's own is drawn: the page ticks each for the mod's own, so it is ticked for 0. */
    static final Set<String> INVERTED = Set.of(Config.VANILLA_KEYS);

    private OptionsLayout() {}

    /** The key of player 1's row a row of [Players] is the same as: SecondPlayerQuality is Quality. */
    static String basis(String id) {
        for (int player = 1; player < Config.PLAYER_ROW.length; player++) {
            String prefix = Config.PLAYER_ROW[player];
            if (id.startsWith(prefix)) {
                return id.substring(prefix.length());
            }
        }
        return id;
    }

    /** The name a row of the file goes by on the options screen. */
    static String label(String key) {
        String label = LABELS.get(key);
        if (label == null) {
            throw new IllegalArgumentException("the options screen has no name for " + key);
        }
        return label;
    }

    /** What a setting is called on the page. */
    static String label(CameraUnlock.Option described) {
        String label = LABELS.get(basis(described.id));
        return label != null ? label : described.label;
    }

    /** The lines a list shows for its choices, in core's order. */
    static String[] lines(CameraUnlock.Option described) {
        String[] lines = LINES.get(described.id);
        if (lines == null) {
            return described.choices;
        }
        if (lines.length != described.choices.length) {
            throw new IllegalStateException(described.id + " has " + described.choices.length + " choices and the page names " + lines.length);
        }
        return lines;
    }

    /**
     * A setting's tooltip on the page: the file's comment above its row, said for the page. A
     * comment's true and false are On and Off, the other settings it names are named as the page
     * names them, and a row of [Content] says the mod's own first, as its tick box is ticked for it.
     * Players 2, 3 and 4's rows have player 1's tooltips.
     *
     * @param options every setting of the page, whose page names stand for their keys
     */
    static String tip(CameraUnlock.Option described, CameraUnlock.Option[] options) {
        String id = basis(described.id);
        String tip = TIPS.get(id);
        if (tip == null) {
            CameraUnlock.Option own = described;
            if (!id.equals(described.id)) {
                own = Arrays.stream(options).filter(option -> option.id.equals(id)).findFirst()
                        .orElseThrow(() -> new IllegalStateException(described.id + " has no row " + id + " for player 1 on the page"));
            }
            tip = said(own.comment, options);
        }
        if (!INVERTED.contains(id)) {
            return tip;
        }
        int off = tip.indexOf(" Off: ");
        if (!tip.startsWith("On: ") || off < 0 || tip.indexOf(" Off: ", off + 1) >= 0) {
            throw new IllegalStateException(described.id + "'s comment is not one On and one Off, which its tick box shows the other way round");
        }
        return "On: " + tip.substring(off + " Off: ".length()) + " Off: " + tip.substring("On: ".length(), off);
    }

    private static final Pattern KEY = Pattern.compile("\\b[A-Z][a-z]+(?:[A-Z][a-z0-9]*)+\\b");

    /** A comment of the file as the page says it. */
    private static String said(String comment, CameraUnlock.Option[] options) {
        String said = comment.replace('\n', ' ');
        if (said.startsWith("true: ")) {
            said = "On: " + said.substring("true: ".length());
        }
        said = said.replace(" false: ", " Off: ").replace("the [Graphics] rows", "what you set under " + CUSTOM_GRAPHICS);
        Map<String, String> named = new HashMap<>();
        for (CameraUnlock.Option option : options) {
            named.put(option.id, label(option));
        }
        Matcher keys = KEY.matcher(said);
        StringBuilder out = new StringBuilder();
        while (keys.find()) {
            String label = named.get(keys.group());
            keys.appendReplacement(out, Matcher.quoteReplacement(label == null ? keys.group() : "\"" + label + "\""));
        }
        keys.appendTail(out);
        return out.toString();
    }

    /** A key list row the page lets the player change: its key in the file, what the page calls it and its tooltip. */
    record KeyRow(String id, String label, String tip) {}

    /** The rows of [Hotkeys] under Keys, in the order the page shows them. */
    static final KeyRow[] KEY_ROWS = {
        new KeyRow("FirstPersonKey", "Switch view",
                "Goes from the isometric view to first person, on to third person and back. Tap once for player 1, twice for player 2, "
                        + "three times for player 3, four times for player 4. Held, it puts every player into first person if any is in "
                        + "the isometric view, or else every player back into it. While Project Viewpoint, another mod, runs, Delete is "
                        + "left out, as Viewpoint opens its settings window on Delete."),
        new KeyRow("CycleQualityKey", "Next graphics mode",
                "Goes to the next graphics mode of the view you are in. Tapped and held as the first person key is. While Project "
                        + "Viewpoint, another mod, runs, F9 is left out, as Viewpoint takes a screenshot on F9."),
        new KeyRow("CycleStyleKey", "Next picture style", "Goes to the next picture style. Tapped and held as the first person key is."),
        new KeyRow("SplitScreenKey", "Switch split screen layout",
                "With two players at the screen, switches between side by side and above and below."),
        new KeyRow("CycleTrackingModeKey", "Next tracking mode", "Goes to the next tracking mode: rotation and position, rotation only, position only."),
        new KeyRow("YawModeKey", "Switch horizon-relative head turns", "Switches horizon-relative head turns on or off."),
        new KeyRow("TrueFreeLookKey", "Next aim mode", "Goes to the next aim mode: sights locked, free look with a marker, stock sights."),
    };

    /** What the page says under Keys, above the keys themselves. */
    static String keysNote() {
        return "Click a key to change it, then press the new key, with Shift, Ctrl or Alt if you like. Esc cancels. The mod listens for "
                + "the new key as soon as you apply. On a controller, tap Back twice to switch first person. CameraUnlock.ini in the "
                + "game's folder holds the tracker's UDP ports and how far you can lean.";
    }

    /**
     * A key row's tooltip: what the key does, and where the file holds more than the one key the
     * page shows, what it holds, which a key chosen on the page replaces.
     */
    static String keyTip(KeyRow row, String held) {
        return KeyNames.shownWhole(held) ? row.tip
                : row.tip + " CameraUnlock.ini holds " + keys(held) + ", and a key chosen here takes the place of all of it.";
    }

    /**
     * A key list as core holds it in words: "Delete", or "Page Up or 5 or Ctrl+Shift+G" for
     * "PageUp, Alpha5, Ctrl+Shift+G", and "none" for an empty list.
     */
    static String keys(String list) {
        List<String> keys = new ArrayList<>();
        for (String key : list.split(",")) {
            if (!key.isBlank()) {
                List<String> chord = new ArrayList<>();
                for (String part : key.trim().split("\\+")) {
                    chord.add(keyWord(part.trim()));
                }
                keys.add(String.join("+", chord));
            }
        }
        return keys.isEmpty() ? "none" : String.join(" or ", keys);
    }

    /** "Page Up" for PageUp, "Keypad 5" for Keypad5, "5" for the number row's Alpha5, and a key with no name as core writes its code, 0xBA. */
    private static String keyWord(String name) {
        if (name.startsWith("0x")) {
            return name;
        }
        if (name.matches("Alpha[0-9]")) {
            return name.substring("Alpha".length());
        }
        return name.replaceAll("(?<=[a-z])(?=[A-Z0-9])", " ");
    }

    /**
     * The places in options of the settings under each group of a page, in the order the page
     * shows them. Throws for a setting under no title or under two, and for a name that is no setting.
     */
    static int[][] of(Group[] page, CameraUnlock.Option[] options) {
        int[] groupOf = new int[options.length];
        Arrays.fill(groupOf, -1);
        Map<String, Integer> places = new HashMap<>();
        for (int option = 0; option < options.length; option++) {
            places.put(options[option].id, option);
        }
        for (int group = 0; group < page.length; group++) {
            for (String id : page[group].ids) {
                Integer option = places.get(id);
                if (option == null) {
                    throw new IllegalStateException(id + " is put under " + page[group].title + " on the options screen and is no setting there");
                }
                if (groupOf[option] >= 0) {
                    throw new IllegalStateException(id + " is under both " + page[groupOf[option]].title + " and " + page[group].title + " on the options screen");
                }
                groupOf[option] = group;
            }
        }
        int[][] layout = new int[page.length][];
        for (int group = 0; group < page.length; group++) {
            List<Integer> under = new ArrayList<>();
            for (String id : page[group].ids) {
                under.add(places.get(id));
            }
            for (int option = 0; option < options.length; option++) {
                if (groupOf[option] < 0 && options[option].section.equals(page[group].section)) {
                    groupOf[option] = group;
                    under.add(option);
                }
            }
            layout[group] = under.stream().mapToInt(Integer::intValue).toArray();
        }
        for (int option = 0; option < options.length; option++) {
            if (groupOf[option] < 0) {
                throw new IllegalStateException(options[option].id + " of [" + options[option].section + "] is under no title of the options screen");
            }
        }
        return layout;
    }

    /** The settings a line of a quick list puts on the page, by key, as the page holds them now (now, by key). */
    interface Targets {
        Map<String, Double> given(ToDoubleFunction<String> now);
    }

    /** A list at the top of the page that switches a class of settings: its key on the page, its label and tooltip, and its lines after Mixed. */
    record QuickList(String id, String label, String tip, String[] lines, List<Targets> sets) {}

    /** The first line of every quick list, which stands for the settings it switches holding none of its other lines, and sets nothing. */
    static final String MIXED = "Mixed";

    /**
     * The tick boxes no quick list's On ticks, though an Off unticks them: the inventory kept open,
     * which covers the view and comes back each time the player closes it, and Rewind30s, offered in
     * a development build.
     */
    private static final Set<String> NEVER_SWITCHED_ON = Set.of(Part.INVENTORY_STAYS_OPEN.key, "Rewind30s");

    /**
     * The quick lists of a page, from the settings it shows. Each switches the tick boxes of a
     * class of them, and Everything switches every tick box on the page but those of Custom
     * graphics, head tracking off, talking mouths, which opens a microphone, horizon-relative head
     * turns and the view each player loads in and takes in vehicles, which are how a player plays
     * and not parts of the mod. Its Off still turns first person in vehicles off with
     * FirstPersonEnabled, since either one alone keeps first person there. What is in
     * NEVER_SWITCHED_ON is only ever switched off.
     */
    static List<QuickList> quickLists(CameraUnlock.Option[] options, int[][] layout) {
        List<String> graphics = ticks(options, layout, GRAPHICS), content = ticks(options, layout, CONTENT),
                gameplay = ticks(options, layout, GAMEPLAY), optimizations = ticks(options, layout, OPTIMIZATIONS), every = new ArrayList<>();
        Set<String> leftOut = Set.of(Tracking.ENABLED_OPTION, Config.TALKING_MOUTHS, Tracking.YAW_MODE_OPTION);
        int customGraphics = group(CUSTOM_GRAPHICS);
        for (int group = 0; group < layout.length; group++) {
            // The rows of Custom graphics are a picture, which a tick of one would switch player 1 to.
            if (group == customGraphics) {
                continue;
            }
            for (int option : layout[group]) {
                String id = options[option].id;
                if (options[option].kind == CameraUnlock.OPTION_BOOL && !leftOut.contains(id) && !isFirstPersonUse(id)) {
                    every.add(id);
                }
            }
        }
        return List.of(
                new QuickList("Everything", "Everything",
                        "On: everything the mod does, head tracking included, with every player's first person graphics at High, but Keep the inventory open stays as you have it. Off: everything but head tracking and talking mouths, so you can "
                                + "switch back on only what you want. Talking mouths, which uses your microphone, is left as it is, and split screen goes back to side by side. Some settings "
                                + "take effect only when the game next starts.",
                        new String[] {"On", "Off"},
                        List.of(now -> {
                            Map<String, Double> values = switched(every, true);
                            values.put(Tracking.ENABLED_OPTION, 1.0);
                            for (int player = 0; player < View.COUNT; player++) {
                                values.put(Config.qualityKey(player), (double) Quality.HIGH);
                            }
                            return values;
                        }, now -> {
                            Map<String, Double> values = switched(every, false);
                            values.putAll(firstPersonUse(false, false));
                            values.putAll(graphicsModesLow());
                            values.put("SplitScreen", (double) SplitScreen.VERTICAL);
                            return values;
                        })),
                new QuickList("FirstPersonUse", "First person",
                        "On: the first person view is there to switch to with the first person key. In vehicles only: saves load in the "
                                + "isometric view, getting into a vehicle switches to first person and getting out switches back. Off: no "
                                + "first person view until you press the first person key.",
                        new String[] {"On", "In vehicles only", "Off"},
                        List.of(now -> firstPersonUse(true, false), now -> firstPersonUse(false, true), now -> firstPersonUse(false, false))),
                new QuickList("EnhancedGraphics", "Enhanced graphics",
                        "On: the mod's own models, pictures and skins and every tick box under Graphics, with first person graphics at "
                                + "High where they were at Low. Off: the game's own look, with first person and isometric graphics at "
                                + "Low. Some settings take effect only when the game next starts.",
                        new String[] {"On", "Off"},
                        List.of(now -> {
                            Map<String, Double> values = switched(graphics, true);
                            values.putAll(switched(content, true));
                            values.putAll(graphicsModesUp(now));
                            return values;
                        }, now -> {
                            Map<String, Double> values = switched(graphics, false);
                            values.putAll(switched(content, false));
                            values.putAll(graphicsModesLow());
                            return values;
                        })),
                new QuickList("GameplayTweaks", "Gameplay tweaks",
                        "Switches every setting under Gameplay tweaks on or off. Some take effect only when the game next starts.",
                        new String[] {"On", "Off"},
                        List.of(now -> switched(gameplay, true), now -> switched(gameplay, false))),
                new QuickList("OptimizationsAll", "Optimizations",
                        "Switches every setting under Optimizations on or off. Some take effect only when the game next starts.",
                        new String[] {"On", "Off"},
                        List.of(now -> switched(optimizations, true), now -> switched(optimizations, false))));
    }

    /** The line of a quick list whose settings the page holds now, 1 for the first after Mixed, or 0 for Mixed where it holds none. */
    static int lineHeld(QuickList list, ToDoubleFunction<String> now) {
        for (int line = 0; line < list.sets().size(); line++) {
            boolean holds = true;
            for (Map.Entry<String, Double> value : list.sets().get(line).given(now).entrySet()) {
                holds &= now.applyAsDouble(value.getKey()) == value.getValue();
            }
            if (holds) {
                return line + 1;
            }
        }
        return 0;
    }

    /** The tick boxes under a title, by key. */
    private static List<String> ticks(CameraUnlock.Option[] options, int[][] layout, String title) {
        List<String> ids = new ArrayList<>();
        for (int option : layout[group(title)]) {
            if (options[option].kind == CameraUnlock.OPTION_BOOL) {
                ids.add(options[option].id);
            }
        }
        return ids;
    }

    /** The place in PAGE of the group under a title. */
    private static int group(String title) {
        for (int group = 0; group < PAGE.length; group++) {
            if (PAGE[group].title.equals(title)) {
                return group;
            }
        }
        throw new IllegalStateException("the options screen has no title " + title);
    }

    /** Tick boxes all ticked or all unticked, as numbers of their rows: a row of [Content] is 0 where its box is ticked. Those of NEVER_SWITCHED_ON are only ever unticked. */
    private static Map<String, Double> switched(List<String> ids, boolean on) {
        Map<String, Double> values = new LinkedHashMap<>();
        for (String id : ids) {
            if (!(on && NEVER_SWITCHED_ON.contains(id))) {
                values.put(id, on != INVERTED.contains(id) ? 1.0 : 0.0);
            }
        }
        return values;
    }

    /** Whether a key is a player's FirstPerson, ThirdPerson, OverTheShoulder or FirstPersonInVehicles row. */
    private static boolean isFirstPersonUse(String id) {
        String own = basis(id);
        return own.equals(Config.firstPersonRow(0)) || own.equals(Config.thirdPersonRow(0)) || own.equals(Config.overTheShoulderRow(0)) || own.equals(Config.firstPersonInVehiclesRow(0));
    }

    /**
     * What the First person list sets: FirstPersonEnabled, and every player's FirstPersonInVehicles.
     * On: first person, with no switch on getting into a vehicle. In vehicles only: FirstPersonEnabled
     * off, so every player's save loads in the isometric view, and first person on getting into a
     * vehicle and off on getting out. Off: neither.
     */
    private static Map<String, Double> firstPersonUse(boolean enabled, boolean inVehicles) {
        Map<String, Double> values = new LinkedHashMap<>();
        values.put(Part.FIRST_PERSON.key, enabled ? 1.0 : 0.0);
        for (int player = 0; player < View.COUNT; player++) {
            values.put(Config.firstPersonInVehiclesRow(player), inVehicles ? 1.0 : 0.0);
        }
        return values;
    }

    /** Each player's first person graphics mode at High where it is at Low, and left as it is where it is not. */
    private static Map<String, Double> graphicsModesUp(ToDoubleFunction<String> now) {
        Map<String, Double> values = new LinkedHashMap<>();
        for (int player = 0; player < View.COUNT; player++) {
            String key = Config.qualityKey(player);
            values.put(key, now.applyAsDouble(key) == Quality.LOW ? Quality.HIGH : now.applyAsDouble(key));
        }
        return values;
    }

    /** Each player's first person and isometric graphics modes at Low, the game's own picture. */
    private static Map<String, Double> graphicsModesLow() {
        Map<String, Double> values = new LinkedHashMap<>();
        for (int player = 0; player < View.COUNT; player++) {
            values.put(Config.qualityKey(player), (double) Quality.LOW);
            values.put(Config.overheadQualityKey(player), 0.0);
        }
        return values;
    }
}
