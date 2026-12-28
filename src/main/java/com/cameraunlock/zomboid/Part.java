package com.cameraunlock.zomboid;

import java.util.Set;

/**
 * The parts of the mod a row of CameraUnlock.ini switches off, each on until the player unticks
 * it. A part made of patches of the game's code is read as the game starts: off then, its patches
 * are left out of the game until a start with it on (Agent.sets), so another mod that patches the
 * same methods meets the game's own, and its row says so. A part the mod does by itself is read
 * again while the game runs. A part can be both, as FirstPersonEnabled is.
 *
 * The thread that watches the file and the game's options screen set them; the logic and render
 * threads ask them.
 */
enum Part {
    FIRST_PERSON("General", "FirstPersonEnabled", true, true,
            "true: the mod's first person view is there to switch to. false: saves load in the isometric view whatever FirstPerson\n"
                    + "says, and with FirstPersonInVehicles on, first person comes on as you get into a vehicle. With both off there is no\n"
                    + "first person view, the isometric view is the game's own whatever IsometricQuality says, and nothing more is made\n"
                    + "ready for first person, though what is ready already stays until you leave the save. The first person key, or a\n"
                    + "double tap of Back on a controller, then turns this on and switches to first person, and the graphics key turns it\n"
                    + "on to go to an isometric graphics mode other than Low."),
    THIRD_PERSON("General", "ThirdPersonEnabled", true, false,
            "true: the first person key goes on from first person to a third person view from behind your character, and from\n"
                    + "there on to the over the shoulder view while OverTheShoulderEnabled is on. false: it leaves this view out."),
    OVER_THE_SHOULDER("General", "OverTheShoulderEnabled", true, false,
            "true: the first person key goes on to an over the shoulder view, a third person view closer in and over your\n"
                    + "character's right shoulder, before it goes back to the isometric view. false: it leaves this view out."),
    CUSTOMISE_CHARACTER_HEAD("General", "CustomiseCharacterHead", true, true,
            "true: on the game's Customise Character screen, the character shown turns its head as you turn yours, as your\n"
                    + "reflection would, and with TalkingMouths on its mouth moves with what you say into your microphone, unless\n"
                    + "TalkingMouths and FirstPersonEnabled were both off as the game started. false: it stands as the game poses it."),
    TORCH_FOLLOWS_HEAD("FirstPerson", "TorchFollowsHead", true, false,
            "true: in first person, a flashlight you carry points where your head turns, as far as LightMultiplier says.\n"
                    + "false: it points the way your character faces, whatever your head does."),
    HEAD_FOLLOWS_LOOK("FirstPerson", "HeadFollowsLook", true, false,
            "true: in the mod's views, your character's own head turns to what you look at, as far as a neck goes: seen from\n"
                    + "behind, by the other players on your screen, in mirrors and in your shadow. Head tracking turns it further.\n"
                    + "false: only head tracking turns it."),
    GUN_FOLLOWS_AIM("FirstPerson", "GunFollowsAim", true, false,
            "true: aiming a gun up or down in the third person and over the shoulder views, or in first person with FirstPersonGuns\n"
                    + "off, your character leans back or forward from the waist so the gun points there. Only the picture changes, not\n"
                    + "where shots go. false: your character holds the gun level, as the game animates it."),
    GAUGES_LIT_BY_DAY("FirstPerson", "GaugesLitByDay", true, false,
            "true: in first person in a vehicle, the gauges and displays of the dashboard are lit whenever the engine runs.\n"
                    + "false: they light up only as it gets dark."),
    PLACED_ITEM_SHOWN("FirstPerson", "PlacedItemShown", true, false,
            "true: with the game's Place Item, the mod's views show the item where it would be put down, outlined in green, or in\n"
                    + "red where it does not fit. It needs ItemsAsModels and the game's 3D ground items option on. false: only the\n"
                    + "square it would go on is outlined."),
    HEAR_FROM_THE_EYE("FirstPerson", "HearFromTheEye", false, true,
            "true: in first person you hear from your character's eyes: sounds turn with the view, walls between you and a sound\n"
                    + "muffle it, and rooms echo. false: you hear as the isometric view does, facing north-west on the map."),
    LIGHTNING_BOLTS("FirstPerson", "LightningBolts", false, true,
            "true: in first person, lightning strikes as a bolt from the clouds to the ground and lights up the world while it\n"
                    + "flashes. false: the game's own lightning, a flash that brightens the whole map for a moment."),
    SHOT_IMPACTS("FirstPerson", "ShotImpacts", true, true,
            "true: in first person, in Medium and High, a shot kicks up dust, chips, splinters, sparks or blood where it hits\n"
                    + "and leaves a hole, and in autumn knocks leaves loose from the trees and bushes it passes through. false: shots\n"
                    + "leave no mark and knock no leaves loose, as in the game's own view. Shots still break lamps and glass\n"
                    + "and hole doors, walls and fences when ShotsBreakLamps, ShotsBreakGlass, BlastHoles and BulletHoles are on, and\n"
                    + "while any of them is on, the mod keeps changing the game's code for this."),
    FALLING_DEBRIS("FirstPerson", "FallingDebris", true, false,
            "true: in first person, a fence, lamp post or road barricade a vehicle knocks down throws pieces of itself, and\n"
                    + "what shots cut out of a fence, a wall or a door drops out of it: the pieces bounce, lie a few seconds and sink into the\n"
                    + "ground. They are only in the picture and nothing touches them. false: no pieces: what is knocked down or shot\n"
                    + "out goes from the picture at once."),
    LAMP_SHADOWS("FirstPerson", "LampShadows", true, false,
            "true: in first person, in Medium and High, the street lamps, lamps and ceiling lights nearest you that are on at\n"
                    + "night cast shadows of what stands in their light: fences, furniture, people and zombies. High has more of them\n"
                    + "cast shadows, and sharper. false: what stands under a lamp casts no shadow from it."),
    COLOURED_GLASS_LIGHT("FirstPerson", "ColouredGlassLight", true, false,
            "true: in first person, in Medium and High, sunlight through a stained glass window takes the colours of its\n"
                    + "glass onto whatever it falls on behind it, and into the air of the room. false: a stained glass window lets no\n"
                    + "sunlight through in those modes."),
    FAR_VEHICLES_AND_ZOMBIES("FirstPerson", "FarVehiclesAndZombies", true, false,
            "true: in first person, vehicles, zombies and animals in sight are drawn even past the edge of the game's own\n"
                    + "screen, and so are other players where players cannot fight. false: each is drawn only where the game's own\n"
                    + "view would show it."),
    FAR_LAND_DETAIL("FirstPerson", "FarLandDetail", true, false,
            "true: in first person, the land past the edge of the loaded map takes its colours from what the map lays there:\n"
                    + "each square the colour of its floor, road, pavement, grass or sand, and each building its own walls' and roof's\n"
                    + "colours, its windows where the map has windows, and its roof pitched where the map's roof slopes. false: the land\n"
                    + "there is the colours of the game's map, and its buildings are blocks in a few plain colours with flat roofs."),
    MODDED_VEHICLE_INTERIORS("FirstPerson", "ModdedVehicleInteriors", true, false,
            "true: in first person, from the seat of a vehicle a mod adds, the dashboard, steering wheel and seats the mod puts\n"
                    + "in it are drawn, the windows it adds as parts of their own are left out so you see out through them, and the\n"
                    + "driver's eye is put behind the steering wheel the mod models. Such a cabin keeps its own colours: the mod does\n"
                    + "not repaint its seats and dashboard or darken its footwell, as it does for the game's own cars. Road wheels are\n"
                    + "left out by the vehicle's own list of them. false: any part whose model or shader is named for a wheel is left\n"
                    + "out from the seat, which leaves some vehicle mods with no dashboard, their windows are drawn as solid, and the\n"
                    + "driver's eye is put from the game's seat."),
    QUICK_RAGDOLLS("FirstPerson", "QuickRagdolls", false, true,
            "true: while anyone plays in first person, a body that is hit switches to its ragdoll at once, and a first person\n"
                    + "shot pushes it along the shot from where it went in. false: bodies switch to their ragdolls the way the\n"
                    + "game blends them in."),
    HIT_FLINCH("FirstPerson", "HitFlinch", true, false,
            "true: a zombie shot in first person that stays on its feet reacts where the bullet hit: its head snaps back or\n"
                    + "its shoulder spins round. false: it plays only the game's own stagger."),
    HIT_DIRECTION("FirstPerson", "HitDirection", true, false,
            "true: in first person, a red arc at the edge of the view points to whoever hits you or a zombie that goes for you, and\n"
                    + "follows them as you turn while it fades, and a zombie within two tiles out of your view, that the game would show\n"
                    + "you in its own view, puts a faint red glow on the edge it is on. Where players can hurt each other, a player who\n"
                    + "hits you is pointed to only while the game shows you that player. false: neither."),
    HEAD_LED_VIEW_WHEN_DOWN("FirstPerson", "HeadLedViewWhenDown", true, false,
            "true: in first person, when you are knocked over, lie down, get up or die, the view follows your character's\n"
                    + "head. false: the mouse keeps the view while the game moves the body, and when you die the view stays where it was."),
    ITEMS_AS_MODELS("FirstPerson", "ItemsAsModels", true, true,
            "true: in first person, items on the ground are shown as the game's own 3D models of them, while the game's 3D\n"
                    + "ground items option is on. false: each lies flat as its picture."),
    FINER_SKINS("FirstPerson", "FinerSkins", false, true,
            "true: in first person, people near you wear more detailed skins than the game's: the mod's own, and any finer\n"
                    + "ones in the folder the log names. false: they wear the game's own."),
    LEAVE_OUT_SCREEN_GREY("FirstPerson", "LeaveOutScreenGrey", false, true,
            "true: the game's grey tint for the season, fog and weather is left off the first person picture, which shows those\n"
                    + "with its own lighting. false: the game tints the first person picture as it tints its own view."),
    WET_ON_THE_PLAYER("FirstPerson", "WetOnThePlayer", true, false,
            "true: in first person, in Medium and High, rain wets your hands, your sleeves and what you hold over about a minute:\n"
                    + "cloth and skin darken, metal and wood shine, and drops bead on them and run down the weapon. Snow that melts\n"
                    + "on you indoors wets them too. Out of the rain, indoors, under a roof or in a vehicle they dry over a few minutes,\n"
                    + "and clothes the game has soaked stay dark until the game dries them. false: they stay dry whatever the weather."),
    AIM_BLUR("FirstPerson", "AimBlur", true, false,
            "true: in first person, in Medium and High, with a gun's sights up the background beyond what you aim at softens a\n"
                    + "little, and the nearest parts of the gun a little less, eased in and out as the sights come up and go down. A\n"
                    + "target close by softens the background more than one far off. Never through a scope. false: the picture stays\n"
                    + "sharp from the gun to the horizon."),
    GRAN_TURISMO_TONE_MAPPING("FirstPerson", "GranTurismoToneMapping", true, false,
            "true: in first person, in every graphics mode but Low, light is brought into the screen's range as Gran Turismo 7\n"
                    + "does it, with Polyphony Digital's tone mapping: deeper shadows, brighter middle tones, and bright light reaching\n"
                    + "white sooner. false: the mod's own film curve, softer at both ends."),
    NAME_TAGS_AT_HEADS("FirstPerson", "NameTagsAtHeads", false, true,
            "true: on a server, in first person, the names and speech the game shows over people sit over their heads in the\n"
                    + "picture, and your own are hidden. false: the game shows them where its own view puts them."),
    CAPTIONS_OVER_SETS("FirstPerson", "CaptionsOverSets", false, true,
            "true: in first person, the lines a television, a radio or a car radio shows of what it is playing sit over the\n"
                    + "set in the picture, and those of a radio you carry or of the car you sit in low in the middle, over the panels\n"
                    + "along the bottom. false: the game shows a set's where its own view puts them, and a radio you carry's with\n"
                    + "your own speech, which NameTagsAtHeads hides."),
    HIGHLIGHTS("FirstPerson", "Highlights", true, false,
            "true: in first person, a line is drawn round what the Interact key would act on, and round what the game highlights\n"
                    + "or marks on the ground for you, such as the container the loot panel shows. false: none of them, for immersion.\n"
                    + "The piece of furniture you are placing is still outlined."),
    INTERACT_LABEL("FirstPerson", "InteractLabel", true, false,
            "true: in first person, a short line under the crosshair says what the Interact key would do to what it is on, such\n"
                    + "as Open Door or Grab and the item's name, and what holding the key does where that is different. false: no line."),
    INVENTORY_STAYS_OPEN("FirstPerson", "InventoryStaysOpen", true, false, false,
            "true: in first person, your inventory and the loot panel stay open on the screen while you look around. The loot\n"
                    + "panel shows the container, body or items on the ground the crosshair is on within reach, or with the crosshair\n"
                    + "on none of those, a body you stand over. The inventory key or a middle click brings the mouse pointer out to use\n"
                    + "them, and the same again or Escape goes back to looking, with them open again. They fold while you aim.\n"
                    + "false: they open with the inventory key or Interact on a container, and close again as you go back to looking."),
    QUICK_LOOT("FirstPerson", "QuickLoot", true, true,
            "true: in first person, with the crosshair on a container or a body within reach, a short list of what is in it\n"
                    + "stands beside the crosshair, with the container's weight against what it holds. A tap of the Interact key takes\n"
                    + "the highlighted item, holding it takes everything, and the mouse wheel, or up and down on a controller's d-pad,\n"
                    + "moves the highlight. The inventory key opens the game's panels with the container in the loot panel.\n"
                    + "false: no list, and a tap of the Interact key on a container shows it in the loot panel.",
            "Takes effect at once. With this and QuickActions both off, the mod stops changing the game's own code for this\n"
                    + "from the next start."),
    QUICK_ACTIONS("FirstPerson", "QuickActions", true, true,
            "true: in first person, with the crosshair on a door, a window or a curtain within reach, a short list of what you\n"
                    + "can do with it stands beside the crosshair, where there is more than a tap of the Interact key does already: its\n"
                    + "lock, its curtains, boarding it up and the rest of what the game's own menu has for it. The mouse wheel, or up\n"
                    + "and down on a controller's d-pad, moves the highlight, and a tap of the Interact key does what is highlighted.\n"
                    + "false: no list, and the Interact key opens and shuts them as it does without it.",
            "Takes effect at once. With this and QuickLoot both off, the mod stops changing the game's own code for this\n"
                    + "from the next start."),
    FIGURES_BEHIND_WALLS("FirstPerson", "FiguresBehindWalls", true, false,
            "true: in first person, a zombie, person or animal against a wall, a shut door or a fence you cannot see through is\n"
                    + "not drawn reaching, leaning or poking through it to your side. false: they are drawn as the game poses them, so a\n"
                    + "hand, a shoulder or a head can show through."),
    MELEE_HELD_UP("FirstPerson", "FirstPersonMelee", true, false,
            "true: in first person, a melee weapon or anything you throw is held up in front of you and swung there. false: your\n"
                    + "character carries and swings it as the game animates it, the way other players see it, and you see it when your\n"
                    + "character's hands come into view."),
    GUNS_HELD_UP("FirstPerson", "FirstPersonGuns", true, false,
            "true: in first person, a gun is held up in front of you, aimed down its sights and reloaded there. false: your\n"
                    + "character carries, aims and reloads it as the game animates it, and the mod's sights, scopes and aim blur are not\n"
                    + "drawn. A gun fired from a vehicle seat is always held up in front of you, since your body isn't drawn there."),
    PEOPLE_IN_YOUR_VEHICLE("FirstPerson", "PeopleInYourVehicle", true, false,
            "true: in first person, in a vehicle, you see the other players sitting in it with you. false: their seats look empty,\n"
                    + "as the game never draws anyone inside a vehicle."),
    OVERARM_THROW("FirstPerson", "OverarmThrow", true, false,
            "true: in first person, a Molotov, a pipe bomb or anything else you throw is drawn back over your shoulder and thrown\n"
                    + "overarm. false: it is swung as a one-handed weapon is."),
    FISHING_ROD("FirstPerson", "FishingRod", true, false,
            "true: in first person, a fishing rod out over water is held with your left hand on its reel, swung back and out to\n"
                    + "cast, lifted while you reel in, and its line runs from its tip to the bobber. false: the rod is held as a swung\n"
                    + "weapon is, and no line is drawn. The bobber is drawn where it floats either way."),
    SURROUNDINGS_IN_REFLECTIONS("FirstPerson", "SurroundingsInReflections", true, false,
            "true: in first person, in High, wet roads, puddles, polished floors and window glass also mirror the buildings,\n"
                    + "ground and trees round you that are off the edge of the screen or behind something nearer, from a small picture of\n"
                    + "your surroundings kept up as you move. People and vehicles are not in it. In Custom it needs ShadingAndLight and\n"
                    + "Reflections on and ReflectionScale at 0.75 or more. false: they mirror only what is on the screen, and the sky where\n"
                    + "that runs out."),
    WATCH_GLANCE("FirstPerson", "WatchGlance", true, false, false,
            "true: in first person, with a watch on a wrist and that hand free, looking down and then to that side raises the arm\n"
                    + "and turns the wrist so you can read the watch, standing or walking: the time as the game's clock shows it, in figures\n"
                    + "on a digital watch and as hands on any other. While head tracking is on only your head's look counts, and the mouse\n"
                    + "never raises it; with it off, the mouse's look does. With a watch on each wrist, the one you turn to. Not while\n"
                    + "aiming or attacking. false: the arm stays down."),
    HELD_MAP("FirstPerson", "HeldMap", true, true,
            "true: in first person, a tap of the map key puts the game's map in both hands at once, standing, walking or running,\n"
                    + "the place round you on it, and it stays up until you put it down. In a vehicle seat it is held low in the right hand,\n"
                    + "and a driver keeps the left on the wheel. Another tap puts it down. Holding the map key, or the map button on the side\n"
                    + "bar, opens the game's map over the screen, to pan, zoom and mark. Esc or a middle click puts it down and does nothing\n"
                    + "else. Where the game says it is too dark to read the map, it does not come up. Opening or shutting a door leaves it up.\n"
                    + "Aiming, attacking, starting anything else, getting into or out of a seat, or leaving first person puts it down.\n"
                    + "On a server where players can fight, the game's map opens as it does without the mod. false: the map key opens the\n"
                    + "game's map over the screen, as without the mod."),
    FURNITURE_DECOR("Content", "FurnitureDecor", true, false,
            "true: with the mod's furniture, what the game paints over a piece of it is made as part of the model where the mod\n"
                    + "has a model of it: a kitchen counter's door the game paints standing ajar stands open on its hinges. false: what\n"
                    + "the game paints over the furniture stands on it as the game's picture."),
    SHOTS_FROM_VEHICLE_SEATS("Rules", "ShotsFromVehicleSeats", true, false,
            "true: in first person, sitting in a vehicle with a gun, you can fire through any part of your seat's window, and\n"
                    + "the shot breaks it. false: as in the game, the window has to be opened or broken first. On a server where\n"
                    + "players can hurt each other, the game's rule applies."),
    DRIVE_WHILE_AIMING("Rules", "DriveWhileAiming", true, false,
            "true: in first person, driving with the keyboard, you can still steer, accelerate and brake while aiming a gun.\n"
                    + "false: as in the game, aiming a gun takes over the controls. With a controller, and on a server where\n"
                    + "players can hurt each other, the game's rule applies."),
    HILLS_MOVE_VEHICLES("Rules", "HillsMoveVehicles", true, true,
            "true: offline, driving in first person, hills pull a vehicle down them and can throw it into the air over a crest\n"
                    + "at speed. false: vehicles move as on the game's level ground. On a server they always do.",
            "Takes effect at once. With this and VehiclesStayUprightInTurns both off, the mod stops changing the game's own code\n"
                    + "for this from the next start."),
    HAND_LIGHT_OUT_AT_THE_WHEEL("Rules", "HandLightOutAtTheWheel", true, false,
            "true: in first person, a light in your hands is switched off when you take the driver's seat, since your hands\n"
                    + "are on the wheel. false: it stays as it was."),
    BURNT_BUILDING_FREEZE_FIX("Fixes", "BurntBuildingFreezeFix", false, true,
            "true: stops the game freezing for good while it sets up a burnt-down building whose door or window reaches into a\n"
                    + "chunk that has not loaded yet. false: the game's own code, which can loop on that door forever."),
    CENTRE_THE_WINDOW("Fixes", "CentreTheWindow", false, true,
            "true: the game's window is centred in the part of the monitor the taskbar leaves free. false: the game centres it\n"
                    + "on the whole main monitor, which can leave part of it under the taskbar."),
    CONTROLLER_CHOICE_FIX("Fixes", "ControllerChoiceFix", false, true,
            "true: the controllers you tick in the game's options stay ticked, a 3Dconnexion 6-axis mouse is never used as a\n"
                    + "controller, and the main menu goes to the controller whose A button was pressed. false: the game picks its\n"
                    + "controllers, which with none ticked is the first one, a SpaceMouse if one was plugged in first."),
    CACHED_GAME_LOOKUPS("Optimizations", "CachedGameLookups", false, true,
            "true: the game's lookups of items by name, of component classes, of character state machines and of its messages folder are\n"
                    + "answered from what they found before, and two of its bone updates skip work that changes nothing, in both views. The\n"
                    + "results are the same. false: the game works each one out every time."),
    SKIP_COVERED_GAME_DRAWING("Optimizations", "SkipCoveredGameDrawing", true, true,
            "true: while the first person picture covers the screen, the game skips drawing its own view underneath it: its\n"
                    + "weather, floors, objects, shadows, people and the rest. What you see is the same. false: the game draws its\n"
                    + "whole view under the picture every frame."),
    SKINS_COMPOSED_WHILE_WAITING("Optimizations", "SkinsComposedWhileWaiting", true, true,
            "true: while the first person picture covers the game's view, what characters wear is built into their skins while\n"
                    + "the render thread waits for the next frame, and when a crowd comes into sight at once, the skins of those well\n"
                    + "off are spread over a few frames. The skins look the same. false: the game builds them all in the middle of\n"
                    + "drawing the frame."),
    OUTFIT_LAYERS_DRAWN_TOGETHER("Optimizations", "OutfitLayersDrawnTogether", true, true,
            "true: the layers of what a character wears are drawn into its skin with fewer calls to the graphics driver, which\n"
                    + "takes less of a frame when a crowd comes into sight. The skins are the same. false: as in the game."),
    PICTURES_BETWEEN_FRAMES("Optimizations", "PicturesBetweenFrames", true, true,
            "true: in first person, while the game is still working out its next frame, the last one is drawn again from where\n"
                    + "you are by then, so moving keeps to the screen's rate as far as your PC can, whatever the game's own rate or limit.\n"
                    + "The game itself runs just the same. false: the picture waits for the game."),
    WALKERS_BETWEEN_FRAMES("Optimizations", "WalkersBetweenFrames", true, false,
            "true: in a picture drawn between the game's frames, zombies, animals and other people have gone on the way they were\n"
                    + "going, as your own view has. false: they stay where the game's last frame had them until its next.\n"
                    + "Does nothing with PicturesBetweenFrames off."),
    CHUNK_CHANGE_COUNTS("Optimizations", "ChunkChangeCounts", false, true,
            "true: the game's changes to each chunk are counted as it makes them, so the first person view rebuilds only the\n"
                    + "chunks that changed. What you see is the same. false: the view checks every chunk it draws for changes."),
    UNSEEN_ROOM_ZOMBIES_UNMODELLED("Optimizations", "UnseenRoomZombiesUnmodelled", true, false,
            "true: in first person, a zombie in a room you could not see into, even with every nearby door and curtain open,\n"
                    + "has no model until you come close enough to see in. false: it keeps its model wherever it stands."),
    HOLD_CHUNK_MAP_CENTRE("Optimizations", "HoldChunkMapCentre", true, true,
            "true: the game's map of loaded chunks keeps its centre until you are a tile past a chunk edge, so turning on the\n"
                    + "spot right on an edge does not load a column of chunks again every few seconds. false: as in the game, the\n"
                    + "centre moves to your chunk at once."),
    CHUNKS_TAKEN_EVENLY("Optimizations", "ChunksTakenEvenly", true, true,
            "true: when you play alone, the chunks at the far edge of the map come in one a frame, or a few when many are\n"
                    + "waiting, so a row of them arriving together on a drive does not hold one frame up. false: as in the game, several can come in on one frame."),
    GRAPHICS_MEMORY_STEPS("Optimizations", "GraphicsMemorySteps", true, false,
            "true: on an NVIDIA graphics card without enough memory for what a graphics mode draws, first person starts the\n"
                    + "session drawing less in every mode. false: every mode starts as it is. Checked when first person first\n"
                    + "starts in a session. Either way, when the card runs out of room for something the mod makes, every mode\n"
                    + "drops a step."),
    PREPARE_WHILE_LOADING("Optimizations", "PrepareWhileLoading", true, true,
            "true: a save starts only once the mod's shaders are compiled and the distant land and the skins around you are\n"
                    + "made, so first person does not stutter making them during play. false: the save starts as soon as the game\n"
                    + "is ready, and first person makes them as you play."),
    SPOT_BY_SIGHT("Optimizations", "SpotBySight", true, true,
            "true: under the first person picture, the rooms the game fills with zombies and the squares it counts as seen\n"
                    + "follow what the view sees, a few times a second. false: they follow where the mod has the game work out\n"
                    + "light, which can fill a room you have not looked into. Needs SkipCoveredGameDrawing."),
    BUILD_ON_WORKER_THREADS("Optimizations", "BuildOnWorkerThreads", true, false,
            "true: the first person view rebuilds chunks on threads of its own, all at once, and shows each one a frame\n"
                    + "later. false: each is rebuilt on the game's own thread as the view reaches it, and shows in that frame."),
    REBUILD_FOR_OWN_SPRITES("Optimizations", "RebuildForOwnSprites", true, false,
            "true: a chunk the first person view built before some of its sprites or pictures had loaded is rebuilt once\n"
                    + "those have. false: it is rebuilt whenever any sprite or picture loads, which for the first seconds after\n"
                    + "arriving somewhere is most frames."),
    HIDDEN_WALL_READS_KEPT("Optimizations", "HiddenWallReadsKept", true, false,
            "true: as chunks load, what HiddenWallDecor reads from a building for each room it decorates is kept, and only\n"
                    + "the chunks the game has changed since are read again. The rooms come out the same. Needs ChunkChangeCounts.\n"
                    + "false: the whole building is read again for each chunk that loads, which can hitch in a tall building."),
    BUILDING_FACTS_KEPT("Optimizations", "BuildingFactsKept", true, false,
            "true: what a building's room names say, what kind of place each room is, whether the building is a home and what\n"
                    + "each picture shows are worked out once and kept. The rooms and their pictures come out the same.\n"
                    + "false: they are worked out again for each room, which can hitch in a tall building."),
    UNCHANGED_LIGHT_SKIPPED("Optimizations", "UnchangedLightSkipped", true, false,
            "true: when the game marks the light of part of the map as changed, the first person view first checks whether\n"
                    + "what it shows there is any different, and leaves alone what is not. The light is the same, though a canopy lit\n"
                    + "by a generator can come on a few seconds later. false: it works the light out again for every chunk near a\n"
                    + "mark, which takes time on a drive. Needs ChunkChangeCounts."),
    SPRITE_READING_SPREAD("Optimizations", "SpriteReadingSpread", true, false,
            "true: what the first person view measures of the game's sprites as new ones come near is measured beside the\n"
                    + "drawing. false: all that is waiting on one sheet of sprites is measured before a picture is drawn, which can stutter\n"
                    + "on a drive past buildings you have not seen yet."),
    FURNITURE_SENT_ONCE("Optimizations", "FurnitureSentOnce", true, false,
            "true: where the furniture and props in a picture stand is sent to the graphics card once for that picture, and\n"
                    + "pieces of one model are drawn together. The picture is the same. false: it is sent a second time for the\n"
                    + "second pass over them, which costs processor time where there are many."),
    FRAME_THREADS_KEEP_CORES("Optimizations", "FrameThreadsKeepCores", true, true,
            "true: while you play, the game's logic and drawing threads go straight on from one frame to the next, and with a\n"
                    + "frame rate limit the logic thread rests between them. false: as the game has it, each offers its processor\n"
                    + "core to other programs once a frame, and when the processor is busy can get it back too late for the next\n"
                    + "picture. Switched on in a running game, it waits for the next start."),
    FRAME_THREADS_FIRST("Optimizations", "FrameThreadsFirst", true, false,
            "true: while you play, Windows runs the game's logic and drawing threads before other programs' ordinary ones, so\n"
                    + "something busy in the background does not hold up the picture. false: they take turns with everything else.\n"
                    + "Made for Windows. Needs FrameThreadsKeepCores.");

    final String section, key, comment;
    /** Whether the row is taken while the game runs, and whether it is read at the start to leave patches out. */
    final boolean live, start;
    /** What the row is when the player has not set it. */
    final boolean byDefault;
    private volatile boolean on, atStart, patched;
    /** FIRST_PERSON's alone: whether any player's FirstPersonInVehicles row is on, which needs first person whatever FirstPersonEnabled says. */
    private volatile boolean forVehicles;
    /** Whether a fault has switched the part off until the game restarts, whatever the file says: see Faults. */
    private volatile boolean broken;

    Part(String section, String key, boolean live, boolean start, String comment) {
        this(section, key, live, start, true, comment);
    }

    /** A part made of patches that another row also keeps in the game's code, so its last line names both. */
    Part(String section, String key, boolean live, boolean start, String comment, String lastLine) {
        this(section, key, live, start, true, comment + "\n" + lastLine, false);
    }

    Part(String section, String key, boolean live, boolean start, boolean byDefault, String comment) {
        this(section, key, live, start, byDefault, comment, true);
    }

    private Part(String section, String key, boolean live, boolean start, boolean byDefault, String comment, boolean ownLastLine) {
        this.section = section;
        this.key = key;
        this.live = live;
        this.start = start;
        this.byDefault = byDefault;
        on = atStart = patched = byDefault;
        this.comment = start && ownLastLine ? comment + "\n" + (live ? LIVE_AND_NEXT_START : NEXT_START) : comment;
    }

    /** The last line of the row of a part made of patches, saying when off is taken. */
    static final String NEXT_START = "Takes effect when the game next starts. When off, the mod does not change the game's own code for this.",
            LIVE_AND_NEXT_START = "Takes effect at once. From the next start, off also stops the mod changing the game's own code for this.";

    /** Whether the part is on now: as the start found it, for a part not taken while the game runs. */
    boolean on() {
        return (on || forVehicles) && !broken;
    }

    /** Switches the part off until the game restarts, leaving the file as it is: see Faults. */
    void broke() {
        broken = true;
    }

    boolean broken() {
        return broken;
    }

    /** Whether the part's own row is on: for FIRST_PERSON, FirstPersonEnabled, leaving out FirstPersonInVehicles. */
    boolean row() {
        return on;
    }

    /** Whether any player's FirstPersonInVehicles row is on, which puts first person on whatever FirstPersonEnabled says. */
    static void firstPersonInVehicles(boolean any) {
        FIRST_PERSON.forVehicles = any;
    }

    /** Whether the part was on as the game started, which decides whether its patches are in the game's code. */
    boolean atStart() {
        return atStart;
    }

    /** Whether the part's patches are in the game's code: on as the game started, or switched on since, for a part taken while the game runs. */
    boolean patched() {
        return patched;
    }

    /** Whether the part works now: on, and for a part of patches, with its patches in. */
    boolean running() {
        return on() && (patched || !start);
    }

    /** Whether a row is a part's that is taken only when the game next starts. */
    static boolean nextStart(String key) {
        for (Part part : values()) {
            if (part.key.equals(key)) {
                return !part.live;
            }
        }
        return false;
    }

    /** Marks each part taken while the game runs that is on as in the game's code, once Agent.takeIn has put its patches in. */
    static void takenIn() {
        for (Part part : values()) {
            if (part.live && part.on()) {
                part.patched = true;
            }
        }
    }

    /** Every part as the file holds it at the start, by those it has on, once firstPersonInVehicles has been told the file. */
    static void start(Set<Part> filesOn) {
        for (Part part : values()) {
            part.on = filesOn.contains(part);
            part.atStart = part.patched = part.on();
        }
    }

    /** The parts taken while the game runs as the file holds them now, where that is not as it held them before. The rest stay as the start found them. */
    static void take(Set<Part> filesOn, Set<Part> before) {
        for (Part part : values()) {
            if (part.live && filesOn.contains(part) != before.contains(part)) {
                part.on = filesOn.contains(part);
            }
        }
    }

    /** A part taken while the game runs, set from the options screen. */
    void set(boolean to) {
        if (!live) {
            throw new IllegalStateException(key + " is read only as the game starts");
        }
        on = to;
    }

    /** The parts that are off now, in words, for the log. */
    static String described() {
        StringBuilder off = new StringBuilder();
        for (Part part : values()) {
            if (part.broken) {
                off.append(off.length() == 0 ? "" : ", ").append(part.key).append(" off after a fault");
            } else if (!part.on || part.start && !part.patched) {
                off.append(off.length() == 0 ? "" : ", ").append(part.key)
                        .append(part.on ? " on from the next start" : part.on() ? " off, but on for FirstPersonInVehicles" : " off");
            }
        }
        return off.length() == 0 ? "every part of the mod is on" : "switched off: " + off;
    }
}
