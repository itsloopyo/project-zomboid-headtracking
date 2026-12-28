package com.cameraunlock.zomboid;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

public final class Tests {
    private static final FieldOfView fieldOfView = new FieldOfView();
    private static final Flight flight = new Flight();
    private static final MuzzleFlash muzzleFlash = new MuzzleFlash(0);
    private static final HeadFollowLight headFollowLight = new HeadFollowLight();

    public static int hookCalls;

    public static void hook() {
        hookCalls++;
    }

    public static void target() {}

    /** Where the log of the run is written. */
    private static Path logs;

    public static void main(String[] args) throws Throwable {
        // Under build, which each build clears: cameraunlock-core keeps the log open until the process ends.
        logs = Files.createDirectories(Path.of("build", "test-run").toAbsolutePath());
        Log.open(logs);
        // Until the file is read the session is in the Low graphics mode, which shows nothing the mod made. The tests of what it made are of High.
        Quality.set(0, Quality.HIGH);
        // And of a game in which the pictures the mod's own is drawn from have been made, which a test has no graphics card to make.
        Own.picturesMade(true);
        Checks.run("aSquaresPlaceComesBackFromItsKey", Tests::aSquaresPlaceComesBackFromItsKey);
        Checks.run("cameraLooksAlongItsYaw", Tests::cameraLooksAlongItsYaw);
        Checks.run("keysAheadAreToldFromKeysAside", Tests::keysAheadAreToldFromKeysAside);
        Checks.run("cameraFollowsTheAnimatedHead", Tests::cameraFollowsTheAnimatedHead);
        Checks.run("theHeadIsTakenToTheEyeInAPaletteOfMoreBonesThanTheShaderHolds", Tests::theHeadIsTakenToTheEyeInAPaletteOfMoreBonesThanTheShaderHolds);
        Checks.run("anIdleSwayOfTheHeadLeavesTheEyeWhereItIs", Tests::anIdleSwayOfTheHeadLeavesTheEyeWhereItIs);
        Checks.run("cameraPutsPlusYOnTheRightWhenFacingPlusX", Tests::cameraPutsPlusYOnTheRightWhenFacingPlusX);
        Checks.run("cameraPutsHigherPointsHigher", Tests::cameraPutsHigherPointsHigher);
        Checks.run("cameraPitchLooksUp", Tests::cameraPitchLooksUp);
        Checks.run("cameraTurnsRightWithPositiveYaw", Tests::cameraTurnsRightWithPositiveYaw);
        Checks.run("headYawTurnsTheViewRight", Tests::headYawTurnsTheViewRight);
        Checks.run("headPitchLooksUp", Tests::headPitchLooksUp);
        Checks.run("headRollTiltsTheViewLeft", Tests::headRollTiltsTheViewLeft);
        Checks.run("worldYawKeepsTheHorizonLevel", Tests::worldYawKeepsTheHorizonLevel);
        Checks.run("flightLeavesTheOverheadCameraAndLandsOnTheTrackedView", Tests::flightLeavesTheOverheadCameraAndLandsOnTheTrackedView);
        Checks.run("flightTakesItsTimeWhateverTheFrames", Tests::flightTakesItsTimeWhateverTheFrames);
        Checks.run("flightMixesThePicturesOnlyWhileTheCameraIsStill", Tests::flightMixesThePicturesOnlyWhileTheCameraIsStill);
        Checks.run("flightOverAnotherFirstPersonPictureMixesInAtTheEye", Tests::flightOverAnotherFirstPersonPictureMixesInAtTheEye);
        Checks.run("projectionAgreesWithTheViewMatrix", Tests::projectionAgreesWithTheViewMatrix);
        Checks.run("reticleStaysCentredUnderRollAndMovesStraightUnderPitch", Tests::reticleStaysCentredUnderRollAndMovesStraightUnderPitch);
        Checks.run("reticleFollowsThePointWhenTheEyeLeans", Tests::reticleFollowsThePointWhenTheEyeLeans);
        Checks.run("reticleFollowsTheFieldOfView", Tests::reticleFollowsTheFieldOfView);
        Checks.run("nearPlaneKeepsItsCornersInsideTheLeanSkin", Tests::nearPlaneKeepsItsCornersInsideTheLeanSkin);
        Checks.run("fieldOfViewSetIsTheOneDrawnWith", Tests::fieldOfViewSetIsTheOneDrawnWith);
        Checks.run("lightTakesTheHeadingOfItsAngles", Tests::lightTakesTheHeadingOfItsAngles);
        Checks.run("gridTraceFindsTheFirstBlockedEdge", Tests::gridTraceFindsTheFirstBlockedEdge);
        Checks.run("anEyeFlushAgainstAWallIsHeldOffItByTheMargin", Tests::anEyeFlushAgainstAWallIsHeldOffItByTheMargin);
        Checks.run("aFenceBetweenTwoSquaresIsTheSouthOrEastSquaresOwn", Tests::aFenceBetweenTwoSquaresIsTheSouthOrEastSquaresOwn);
        Checks.run("CabinTests", CabinTests::run);
        Checks.run("SetCaptionsTests", SetCaptionsTests::run);
        Checks.run("ThirdPersonTests", ThirdPersonTests::run);
        Checks.run("FeedbackTests", FeedbackTests::run);
        Checks.run("FaultsTests", FaultsTests::run);
        Checks.run("GlassPullTests", GlassPullTests::run);
        Checks.run("GlassPlaceTests", GlassPlaceTests::run);
        Checks.run("MoversTests", MoversTests::run);
        Checks.run("FineSkinRangeTests", FineSkinRangeTests::run);
        Checks.run("CompositeQueueTests", CompositeQueueTests::run);
        Checks.run("RoomLineTests", RoomLineTests::run);
        Checks.run("SnowPrintTests", SnowPrintTests::run);
        Checks.run("SnowCoverTests", SnowCoverTests::run);
        Checks.run("SnowOnPlantsTests", SnowOnPlantsTests::run);
        Checks.run("TorchLessTests", TorchLessTests::run);
        Checks.run("AimTests", AimTests::run);
        Checks.run("ArmTests", ArmTests::run);
        Checks.run("OwnArmTests", OwnArmTests::run);
        Checks.run("RiderTests", RiderTests::run);
        Checks.run("WeaponSwitchTests", WeaponSwitchTests::run);
        Checks.run("GripTests", GripTests::run);
        Checks.run("HandClipTests", HandClipTests::run);
        Checks.run("RevolverTests", RevolverTests::run);
        Checks.run("DoubleTests", DoubleTests::run);
        Checks.run("TimedActsTests", TimedActsTests::run);
        Checks.run("ThrowTests", ThrowTests::run);
        Checks.run("FishingHoldTests", FishingHoldTests::run);
        Checks.run("WatchTests", WatchTests::run);
        Checks.run("MeleeTests", MeleeTests::run);
        Checks.run("BufferTests", BufferTests::run);
        Checks.run("FrameThreadsTests", FrameThreadsTests::run);
        Checks.run("PatchLoadsNothingTests", PatchLoadsNothingTests::run);
        Checks.run("PicturePaceTests", PicturePaceTests::run);
        Checks.run("LightSiteTests", LightSiteTests::run);
        Checks.run("DepthFightTests", DepthFightTests::run);
        Checks.run("PictureTests", PictureTests::run);
        Checks.run("LinkTests", LinkTests::run);
        Checks.run("RoadPaintTests", RoadPaintTests::run);
        Checks.run("BloodTests", BloodTests::run);
        Checks.run("GamepadsTests", GamepadsTests::run);
        Checks.run("shotStopsOnACharacter", Tests::shotStopsOnACharacter);
        Checks.run("insertAfterAddsTheHookOnce", Tests::insertAfterAddsTheHookOnce);
        Checks.run("insertAfterRejectsAMissingCall", Tests::insertAfterRejectsAMissingCall);
        Checks.run("insertAfterRejectsTwoCalls", Tests::insertAfterRejectsTwoCalls);
        Checks.run("insertAfterEachAddsTheHookAfterEveryCall", Tests::insertAfterEachAddsTheHookAfterEveryCall);
        Checks.run("returnedBooleanGoesThroughTheFilter", Tests::returnedBooleanGoesThroughTheFilter);
        Checks.run("staticIntFieldIsRequiredAsDeclared", Tests::staticIntFieldIsRequiredAsDeclared);
        Checks.run("attackHoldsTheAimForAShortTail", Tests::attackHoldsTheAimForAShortTail);
        Checks.run("aFirearmsShotWaitsForTheAimToBear", Tests::aFirearmsShotWaitsForTheAimToBear);
        Checks.run("aFirearmsShotWaitsForThePhysicsWorld", Tests::aFirearmsShotWaitsForThePhysicsWorld);
        Checks.run("keysHeldThroughTheLandingKeepTheirWalk", Tests::keysHeldThroughTheLandingKeepTheirWalk);
        Checks.run("theGroundLosesItsLightWithTheSun", Tests::theGroundLosesItsLightWithTheSun);
        Checks.run("theOverheadViewIsLitAsTheEyeIs", Tests::theOverheadViewIsLitAsTheEyeIs);
        Checks.run("fieldOfViewEasesToTheAimedZoomAndBack", Tests::fieldOfViewEasesToTheAimedZoomAndBack);
        Checks.run("firstPersonKeysReplaceTheStockOnes", Tests::firstPersonKeysReplaceTheStockOnes);
        Checks.run("aKeyChosenOnTheOptionsScreenIsWrittenAsTheFileSpellsIt", Tests::aKeyChosenOnTheOptionsScreenIsWrittenAsTheFileSpellsIt);
        Checks.run("onLinuxEachKeyCoreAsksAboutIsTheGamesKeyOfThatName", Tests::onLinuxEachKeyCoreAsksAboutIsTheGamesKeyOfThatName);
        Checks.run("onLinuxTheHotkeysHearTheKeysTheGameRead", Tests::onLinuxTheHotkeysHearTheKeysTheGameRead);
        Checks.run("onLinuxTheHotkeysHearTheMouseButtons", Tests::onLinuxTheHotkeysHearTheMouseButtons);
        Checks.run("aHotkeyTheGameAlsoActsOnIsSaid", Tests::aHotkeyTheGameAlsoActsOnIsSaid);
        Checks.run("aPressForAnotherViewThatCameToNothingIsSaid", Tests::aPressForAnotherViewThatCameToNothingIsSaid);
        Checks.run("escOutOfTheOptionsScreenGivesTheKeysBack", Tests::escOutOfTheOptionsScreenGivesTheKeysBack);
        Checks.run("aPortThatStaysShutIsSaidOnce", Tests::aPortThatStaysShutIsSaidOnce);
        Checks.run("viewpointsCameraLetsGoOfASaveLeft", Tests::viewpointsCameraLetsGoOfASaveLeft);
        Checks.run("headTrackingReachesTheCaptureOfEitherViewpointVersion", Tests::headTrackingReachesTheCaptureOfEitherViewpointVersion);
        Checks.run("headstartsPortIsReadWithRoomForEveryPlayer", Tests::headstartsPortIsReadWithRoomForEveryPlayer);
        Checks.run("pointerComesOutForTheInventoryKeyAPanelAndAClickedButton", Tests::pointerComesOutForTheInventoryKeyAPanelAndAClickedButton);
        Checks.run("lootPanelFollowsTheCrosshairOncePerThing", Tests::lootPanelFollowsTheCrosshairOncePerThing);
        Checks.run("keptPanelsShowAfterThePointerFoldWhileAimingAndAreLetGo", Tests::keptPanelsShowAfterThePointerFoldWhileAimingAndAreLetGo);
        Checks.run("heldInteractTakesAllFromAContainerWithSomethingInIt", Tests::heldInteractTakesAllFromAContainerWithSomethingInIt);
        Checks.run("QuickLootTests", QuickLootTests::run);
        Checks.run("QuickActionsTests", QuickActionsTests::run);
        Checks.run("transformerHasNoGapOnceEveryPatchIsIn", Tests::transformerHasNoGapOnceEveryPatchIsIn);
        Checks.run("exceptionTheGameCaughtFromTheModIsWrittenOnce", Tests::exceptionTheGameCaughtFromTheModIsWrittenOnce);
        Checks.run("exceptionWhoseCausesLoopIsLookedThroughOnce", Tests::exceptionWhoseCausesLoopIsLookedThroughOnce);
        Checks.run("hookIsGivenAStaticMethodsFirstArgument", Tests::hookIsGivenAStaticMethodsFirstArgument);
        Checks.run("transformerLeavesAClassItCannotPatchAloneAndNamesTheGap", Tests::transformerLeavesAClassItCannotPatchAloneAndNamesTheGap);
        Checks.run("transformerNamesAClassTheGameDoesNotHave", Tests::transformerNamesAClassTheGameDoesNotHave);
        Checks.run("transformerOfPatchesApartNamesEachThatIsNotIn", Tests::transformerOfPatchesApartNamesEachThatIsNotIn);
        Checks.run("floorFaceShowsTheSpritesDiamond", Tests::floorFaceShowsTheSpritesDiamond);
        Checks.run("flatFloorTakesItsTexelsFromWhereItLies", Tests::flatFloorTakesItsTexelsFromWhereItLies);
        Checks.run("faceMadeTheShortWayIsTheFaceMadeTheLongWay", Tests::faceMadeTheShortWayIsTheFaceMadeTheLongWay);
        Checks.run("wallFaceIsClippedToTheTrimmedSprite", Tests::wallFaceIsClippedToTheTrimmedSprite);
        Checks.run("faceOutsideTheTrimmedSpriteAddsNothing", Tests::faceOutsideTheTrimmedSpriteAddsNothing);
        Checks.run("uprightSpriteStandsOnItsAnchor", Tests::uprightSpriteStandsOnItsAnchor);
        Checks.run("smoothNormalsAgreeAcrossASeam", Tests::smoothNormalsAgreeAcrossASeam);
        Checks.run("partsAreToldByTheirNames", Tests::partsAreToldByTheirNames);
        Checks.run("textureRunsDownAMeshTheSameEitherSideOfASeam", Tests::textureRunsDownAMeshTheSameEitherSideOfASeam);
        Checks.run("fringeThinsOutWithDistance", Tests::fringeThinsOutWithDistance);
        Checks.run("fineSkinFileIsNamedAfterTheGamesTexture", Tests::fineSkinFileIsNamedAfterTheGamesTexture);
        Checks.run("hookBeforeAReturnGetsTheResultAndTheFirstArgument", Tests::hookBeforeAReturnGetsTheResultAndTheFirstArgument);
        Checks.run("hookOnEveryWayOutRunsOnAThrowAndTheThrowGoesOn", Tests::hookOnEveryWayOutRunsOnAThrowAndTheThrowGoesOn);
        Checks.run("packedModelIsReadBack", Tests::packedModelIsReadBack);
        Checks.run("brokenModelFilesAreRefused", Tests::brokenModelFilesAreRefused);
        Checks.run("quarterTurnsCarryAModelsFrontRoundTheCompass", Tests::quarterTurnsCarryAModelsFrontRoundTheCompass);
        Checks.run("modelsAreLaidOutOneAfterAnotherForTheGraphicsCard", Tests::modelsAreLaidOutOneAfterAnotherForTheGraphicsCard);
        Checks.run("pieceIsPackedAsThePictureIsToldIt", Tests::pieceIsPackedAsThePictureIsToldIt);
        Checks.run("pieceStandsWhereTheModelTurnedScaledAndMovedIs", Tests::pieceStandsWhereTheModelTurnedScaledAndMovedIs);
        Checks.run("pieceCarriesTheLightOfItsSquaresCorners", Tests::pieceCarriesTheLightOfItsSquaresCorners);
        Checks.run("blockIsLitAtItsOuterCorners", Tests::blockIsLitAtItsOuterCorners);
        Checks.run("pieceIsHeldByItsBall", Tests::pieceIsHeldByItsBall);
        Checks.run("paintingOnAWallIsFoundWhereItHangs", Tests::paintingOnAWallIsFoundWhereItHangs);
        Checks.run("spriteDrawnForAnotherWallIsNoPainting", Tests::spriteDrawnForAnotherWallIsNoPainting);
        Checks.run("pictureLiesOverItsFrameAsTheSpritePaintsIt", Tests::pictureLiesOverItsFrameAsTheSpritePaintsIt);
        Checks.run("frameIsChosenByThePicturesShape", Tests::frameIsChosenByThePicturesShape);
        Checks.run("jarHoldsEveryModelStoodOnTheFloor", Tests::jarHoldsEveryModelStoodOnTheFloor);
        Checks.run("wallTintSurvivesItsPacking", Tests::wallTintSurvivesItsPacking);
        Checks.run("meshesAreKeptByTextureAndTint", Tests::meshesAreKeptByTextureAndTint);
        Checks.run("OutdoorTests", OutdoorTests::run);
        Checks.run("IndustryTests", IndustryTests::run);
        Checks.run("OverheadTests", OverheadTests::run);
        Checks.run("CampTests", CampTests::run);
        Checks.run("FarmTests", FarmTests::run);
        Checks.run("LeisureTests", LeisureTests::run);
        Checks.run("GalleryTests", GalleryTests::run);
        Checks.run("FurnitureTests", FurnitureTests::run);
        Checks.run("DisplayCaseTests", DisplayCaseTests::run);
        Checks.run("ClinicTests", ClinicTests::run);
        Checks.run("LidsTests", LidsTests::run);
        Checks.run("TallHallsTests", TallHallsTests::run);
        Checks.run("PapersTests", PapersTests::run);
        Checks.run("SeeThroughTests", SeeThroughTests::run);
        Checks.run("RoomsSeenTests", RoomsSeenTests::run);
        Checks.run("ShopFittingTests", ShopFittingTests::run);
        Checks.run("PropsTests", PropsTests::run);
        Checks.run("BuildingTests", BuildingTests::run);
        Checks.run("TrimTests", TrimTests::run);
        Checks.run("SpriteColourTests", SpriteColourTests::run);
        Checks.run("RoofTests", RoofTests::run);
        Checks.run("ShapeTests", ShapeTests::run);
        Checks.run("RugTests", RugTests::run);
        Checks.run("CrownTests", CrownTests::run);
        Checks.run("PlantKindTests", PlantKindTests::run);
        Checks.run("FlowerbedTests", FlowerbedTests::run);
        Checks.run("GrassTests", GrassTests::run);
        Checks.run("WindTests", WindTests::run);
        Checks.run("WindowTests", WindowTests::run);
        Checks.run("WallTileTests", WallTileTests::run);
        Checks.run("DoorTests", DoorTests::run);
        Checks.run("GateTests", GateTests::run);
        Checks.run("GarageDoorTests", GarageDoorTests::run);
        Checks.run("WindowGlassTests", WindowGlassTests::run);
        Checks.run("GlassExitTests", GlassExitTests::run);
        Checks.run("LookingGlassTests", LookingGlassTests::run);
        Checks.run("WaterMirrorTests", WaterMirrorTests::run);
        Checks.run("HeadsetTests", HeadsetTests::run);
        Checks.run("DecorTests", DecorTests::run);
        Checks.run("OwnTests", OwnTests::run);
        Checks.run("RulesTests", RulesTests::run);
        Checks.run("HiddenWallsTests", HiddenWallsTests::run);
        Checks.run("RewindTests", RewindTests::run);
        Checks.run("SidestepTests", SidestepTests::run);
        Checks.run("MouthTests", MouthTests::run);
        Checks.run("GameMouthsTests", GameMouthsTests::run);
        Checks.run("LowTests", LowTests::run);
        Checks.run("ScopeTests", ScopeTests::run);
        Checks.run("RifleTests", RifleTests::run);
        Checks.run("PistolTests", PistolTests::run);
        Checks.run("LongGunTests", LongGunTests::run);
        Checks.run("MuzzleFlashTests", MuzzleFlashTests::run);
        Checks.run("TorchBeamTests", TorchBeamTests::run);
        Checks.run("ShadowCastTests", ShadowCastTests::run);
        Checks.run("FiresTests", FiresTests::run);
        Checks.run("LampShadowsTests", LampShadowsTests::run);
        Checks.run("SunGlassTests", SunGlassTests::run);
        Checks.run("RoomLampsTests", RoomLampsTests::run);
        Checks.run("LightningTests", LightningTests::run);
        Checks.run("RainTests", RainTests::run);
        Checks.run("ImpactTests", ImpactTests::run);
        Checks.run("KerbTests", KerbTests::run);
        Checks.run("LanesTests", LanesTests::run);
        Checks.run("SeasonsTests", SeasonsTests::run);
        Checks.run("LitterTests", LitterTests::run);
        Checks.run("LeafFallTests", LeafFallTests::run);
        Checks.run("TreeFormTests", TreeFormTests::run);
        Checks.run("PlasterTests", PlasterTests::run);
        Checks.run("CloudDomeTests", CloudDomeTests::run);
        Checks.run("CloudShadowTests", CloudShadowTests::run);
        Checks.run("ScreenGreyTests", ScreenGreyTests::run);
        Checks.run("MoonlightTests", MoonlightTests::run);
        Checks.run("FigureSnowTests", FigureSnowTests::run);
        Checks.run("FigureWallsTests", FigureWallsTests::run);
        Checks.run("HeldLightTests", HeldLightTests::run);
        Checks.run("StairTests", StairTests::run);
        Checks.run("FlightTests", FlightTests::run);
        Checks.run("TrackTests", TrackTests::run);
        Checks.run("CutawayTests", CutawayTests::run);
        Checks.run("SkinCutsTests", SkinCutsTests::run);
        Checks.run("CanopyTests", CanopyTests::run);
        Checks.run("ShelterTests", ShelterTests::run);
        Checks.run("SightlineTests", SightlineTests::run);
        Checks.run("LineOfFireTests", LineOfFireTests::run);
        Checks.run("PenetrationTests", PenetrationTests::run);
        Checks.run("ReusedObjectTests", ReusedObjectTests::run);
        Checks.run("BlastTests", BlastTests::run);
        Checks.run("BreakageTests", BreakageTests::run);
        Checks.run("ShotMarkTests", ShotMarkTests::run);
        Checks.run("ShotPicketTests", ShotPicketTests::run);
        Checks.run("InsideWallTests", InsideWallTests::run);
        Checks.run("TrunksTests", TrunksTests::run);
        Checks.run("SightRuleTests", SightRuleTests::run);
        Checks.run("RoomSightTests", RoomSightTests::run);
        Checks.run("FigureRoomsTests", FigureRoomsTests::run);
        Checks.run("RoomDaylightTests", RoomDaylightTests::run);
        Checks.run("TerrainTests", TerrainTests::run);
        Checks.run("FootingTests", FootingTests::run);
        Checks.run("LongTableTests", LongTableTests::run);
        Checks.run("PavingTests", PavingTests::run);
        Checks.run("FacadeTests", FacadeTests::run);
        Checks.run("BattenTests", BattenTests::run);
        Checks.run("SpanTests", SpanTests::run);
        Checks.run("ParasolTests", ParasolTests::run);
        Checks.run("GroundItemTests", GroundItemTests::run);
        Checks.run("AwningTests", AwningTests::run);
        Checks.run("PorchGableTests", PorchGableTests::run);
        Checks.run("WallFinishTests", WallFinishTests::run);
        Checks.run("SpreadGroundTests", SpreadGroundTests::run);
        Checks.run("TentTests", TentTests::run);
        Checks.run("TowerTests", TowerTests::run);
        Checks.run("AerialTests", AerialTests::run);
        Checks.run("LightsTests", LightsTests::run);
        Checks.run("BannerTests", BannerTests::run);
        Checks.run("WallDrapeTests", WallDrapeTests::run);
        Checks.run("SignRunTests", SignRunTests::run);
        Checks.run("WallObjectTests", WallObjectTests::run);
        Checks.run("BrokenFenceTests", BrokenFenceTests::run);
        Checks.run("FenceTests", FenceTests::run);
        Checks.run("PylonWireTests", PylonWireTests::run);
        Checks.run("MastArmTests", MastArmTests::run);
        Checks.run("QualityTests", QualityTests::run);
        Checks.run("GlFloorTests", GlFloorTests::run);
        Checks.run("DrawDistanceTests", DrawDistanceTests::run);
        Checks.run("StyleTests", StyleTests::run);
        Checks.run("SightTests", SightTests::run);
        Checks.run("TooDarkTests", TooDarkTests::run);
        Checks.run("DevelopTests", DevelopTests::run);
        Checks.run("GameFixTests", GameFixTests::run);
        Checks.run("MarkTests", MarkTests::run);
        Checks.run("PendingLightsTests", PendingLightsTests::run);
        Checks.run("LightChangesTests", LightChangesTests::run);
        Checks.run("BesideTests", BesideTests::run);
        Checks.run("SpottingTests", SpottingTests::run);
        Checks.run("FarLandTests", FarLandTests::run);
        Checks.run("FarTreeTests", FarTreeTests::run);
        Checks.run("MapAheadTests", MapAheadTests::run);
        Checks.run("VehicleSlopeTests", VehicleSlopeTests::run);
        Checks.run("SuspensionTests", SuspensionTests::run);
        Checks.run("AirtimeTests", AirtimeTests::run);
        Checks.run("VideoMemoryTests", VideoMemoryTests::run);
        Checks.run("WreckTests", WreckTests::run);
        Checks.run("RolloverTests", RolloverTests::run);
        Checks.run("TurnRollTests", TurnRollTests::run);
        Checks.run("OnlineTests", OnlineTests::run);
        Checks.run("KnockdownTests", KnockdownTests::run);
        Checks.run("DebrisTests", DebrisTests::run);
        Checks.run("SurroundingsTests", SurroundingsTests::run);
        Checks.run("ShotLightsTests", ShotLightsTests::run);
        Checks.run("ShotGlassTests", ShotGlassTests::run);
        Checks.run("EyesightTests", EyesightTests::run);
        Checks.run("HearingTests", HearingTests::run);
        Checks.run("AcousticsTests", AcousticsTests::run);
        Checks.run("CapsuleTests", CapsuleTests::run);
        Checks.run("RagdollTests", RagdollTests::run);
        Checks.run("KickTests", KickTests::run);
        Checks.run("HitArcsTests", HitArcsTests::run);
        Checks.run("SelfLoaderTests", SelfLoaderTests::run);
        Checks.run("MeleeFeelTests", MeleeFeelTests::run);
        Checks.run("BodyLedTests", BodyLedTests::run);
        Checks.run("AimGroundTests", AimGroundTests::run);
        Checks.run("SplitScreenTests", SplitScreenTests::run);
        Checks.run("LuaOriginTests", LuaOriginTests::run);
        Checks.run("LuaKeyTests", LuaKeyTests::run);
        Checks.run("PadTriggerTests", PadTriggerTests::run);
        Checks.run("ChunkCentreTests", ChunkCentreTests::run);
        Checks.run("ChunkLoadsTests", ChunkLoadsTests::run);
        Checks.run("OutfitLayersTests", OutfitLayersTests::run);
        Checks.run("DoubleTapTests", DoubleTapTests::run);
        Checks.run("InteractPressTests", InteractPressTests::run);
        Checks.run("InteractWordsTests", InteractWordsTests::run);
        Checks.run("ClickRulesTests", ClickRulesTests::run);
        Checks.run("WoundsTests", WoundsTests::run);
        Checks.run("PieceMotionTests", PieceMotionTests::run);
        Checks.run("LimbDecalsTests", LimbDecalsTests::run);
        Checks.run("CrowdTests", CrowdTests::run);
        Checks.run("TailorTests", TailorTests::run);
        Checks.run("SoakedTests", SoakedTests::run);
        Checks.run("AimBlurTests", AimBlurTests::run);
        Checks.run("GranTurismoToneTests", GranTurismoToneTests::run);
        Checks.run("usualColourIsWhatMostOfTheSpriteIsPaintedIn", Tests::usualColourIsWhatMostOfTheSpriteIsPaintedIn);
        Checks.run("theBuildThatShipsHasNoDevelopmentKeys", Tests::theBuildThatShipsHasNoDevelopmentKeys);
        Checks.run("heldWeaponPointsAheadWithItsBarrelOnTheLineAsked", Tests::heldWeaponPointsAheadWithItsBarrelOnTheLineAsked);
        Checks.run("heldWeaponKeepsItsShapeAndTheGamesMirror", Tests::heldWeaponKeepsItsShapeAndTheGamesMirror);
        Checks.run("weaponWithoutAMuzzleIsHeldByItsGrip", Tests::weaponWithoutAMuzzleIsHeldByItsGrip);
        Checks.run("weaponWithNoFrameIsNotHeld", Tests::weaponWithNoFrameIsNotHeld);
        Checks.run("weaponTurnsAboutItsGrip", Tests::weaponTurnsAboutItsGrip);
        Checks.run("easingCoversAllButOneOverEInItsConstantAtAnyFrameRate", Tests::easingCoversAllButOneOverEInItsConstantAtAnyFrameRate);
        Checks.run("recoilIsOverInAHundredAndFiftyMilliseconds", Tests::recoilIsOverInAHundredAndFiftyMilliseconds);
        Checks.run("stepBobsTheWeaponDownAndAcross", Tests::stepBobsTheWeaponDownAndAcross);
        Checks.run("ridingInASeatIsNoWalk", Tests::ridingInASeatIsNoWalk);
        Checks.run("theCharacterBeingMadeTurnsItsHeadAsAReflectionWould", Tests::theCharacterBeingMadeTurnsItsHeadAsAReflectionWould);
        Checks.run("flashIsBrightestAtTheShotAndGoneAfterItsTime", Tests::flashIsBrightestAtTheShotAndGoneAfterItsTime);
        Checks.run("plantsStandWhereTheyStoodAndAreNeverTooMany", Tests::plantsStandWhereTheyStoodAndAreNeverTooMany);
        Checks.run("fallenLeavesAreAsDeepFromEitherChunkThatSharesACorner", Tests::fallenLeavesAreAsDeepFromEitherChunkThatSharesACorner);
        Checks.run("tuftCarriesHowWellItsGrassDoes", Tests::tuftCarriesHowWellItsGrassDoes);
        Checks.run("boleIsClosedAboveItsFoot", Tests::boleIsClosedAboveItsFoot);
        Checks.run("barkIsAsLargeRoundABoleAsUpIt", Tests::barkIsAsLargeRoundABoleAsUpIt);
        Checks.run("ivyKeepsToTheBoleAndSaysHowFarUpItIs", Tests::ivyKeepsToTheBoleAndSaysHowFarUpItIs);
        Checks.run("boulderIsClosed", Tests::boulderIsClosed);
        Checks.run("fernGrowsFromItsRoot", Tests::fernGrowsFromItsRoot);
        Checks.run("litterShowsAsMuchAsItsCornersSay", Tests::litterShowsAsMuchAsItsCornersSay);
        Checks.run("aCornerKeepsWhatItHasOfALightTheGameHasNotGiven", Tests::aCornerKeepsWhatItHasOfALightTheGameHasNotGiven);
        Checks.run("eachStoreyOfABuildingHasMeshesOfItsOwn", Tests::eachStoreyOfABuildingHasMeshesOfItsOwn);
        Checks.run("aThingOwnsWhatItDrewInEveryMesh", Tests::aThingOwnsWhatItDrewInEveryMesh);
        Checks.run("elbowKeepsBothBonesTheirLengthsAndDropsTheWayThePolePoints", Tests::elbowKeepsBothBonesTheirLengthsAndDropsTheWayThePolePoints);
        Checks.run("pumpGoesBackAndComesForwardAgain", Tests::pumpGoesBackAndComesForwardAgain);
        Checks.run("pumpWaitsOutTheKickAndFillsTheGamesRack", Tests::pumpWaitsOutTheKickAndFillsTheGamesRack);
        Checks.run("pumpFromTheHipStartsAtOnce", Tests::pumpFromTheHipStartsAtOnce);
        Checks.run("pumpRunsOnWhenTheGameLetsGoOfItsRack", Tests::pumpRunsOnWhenTheGameLetsGoOfItsRack);
        Checks.run("pumpStoppedShortEasesHomeWithNoShell", Tests::pumpStoppedShortEasesHomeWithNoShell);
        Checks.run("pumpRackedAgainWhileGoingHomeTakesItUp", Tests::pumpRackedAgainWhileGoingHomeTakesItUp);
        Checks.run("armTooShortToReachBringsItsShoulderWithIt", Tests::armTooShortToReachBringsItsShoulderWithIt);
        Checks.run("armWithNoWayForItsElbowToDropHasNone", Tests::armWithNoWayForItsElbowToDropHasNone);
        Checks.run("attackStartsAndEndsWhereTheWeaponIsHeld", Tests::attackStartsAndEndsWhereTheWeaponIsHeld);
        Checks.run("swingDrawsBackToTheRightAndSweepsAcrossToTheLeft", Tests::swingDrawsBackToTheRightAndSweepsAcrossToTheLeft);
        Checks.run("attackComesInFasterAndFasterUntilItLands", Tests::attackComesInFasterAndFasterUntilItLands);
        Checks.run("attackMovesWithoutAJump", Tests::attackMovesWithoutAJump);
        Checks.run("attackIsShownAFrameBehindAndLandsOnce", Tests::attackIsShownAFrameBehindAndLandsOnce);
        Checks.run("attacksHeldOneAfterAnotherEachBegin", Tests::attacksHeldOneAfterAnotherEachBegin);
        Checks.run("attackLetGoOfRunsOnAndOnePausedStandsStill", Tests::attackLetGoOfRunsOnAndOnePausedStandsStill);
        Checks.run("attackThatLandsAtItsVeryStartOrEndIsStillANumber", Tests::attackThatLandsAtItsVeryStartOrEndIsStillANumber);
        Checks.run("raiseLeavesTheStraightLineOnlyBetweenItsEnds", Tests::raiseLeavesTheStraightLineOnlyBetweenItsEnds);
        Checks.run("meshSaysWhereItsWristAndElbowAreAndWhatItsSleeveWears", Tests::meshSaysWhereItsWristAndElbowAreAndWhatItsSleeveWears);
        Checks.run("ShaderTests", ShaderTests::run);
        MethodSizeTests.run();
        SmoothMotionTests.run();
        PoseHistoryTests.run();
        WalkersTests.run();
        Checks.tally();
    }

    private static float apart(float[] a, float[] b) {
        return (float) Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    private static void pumpGoesBackAndComesForwardAgain() {
        for (PumpStroke.Rack rack : new PumpStroke.Rack[] {PumpStroke.AIMED, PumpStroke.HIP}) {
            check(rack.at(0f) == 0f && rack.at(rack.backFrom()) == 0f, "the hand is still until the pull");
            check(rack.at(rack.backTo()) == 1f && rack.at(rack.forwardFrom()) == 1f, "the fore-end stands right back between the pull and the shove");
            check(rack.at(rack.forwardTo()) == 0f && rack.at(1f) == 0f, "and is home again before the game's rack is over");
            int steps = 100;
            float last = 0f;
            for (int step = 0; step <= steps; step++) {
                float now = rack.at(rack.backTo() * step / steps);
                check(now >= last, "the pull only goes back");
                last = now;
            }
            for (int step = 0; step <= steps; step++) {
                float now = rack.at(rack.forwardFrom() + (1f - rack.forwardFrom()) * step / steps);
                check(now <= last, "the shove only goes forward");
                last = now;
            }
        }
    }

    /** The game's sights-up rack takes 0.77 s at its usual pace and starts as the shot is fired. Measured in the game, it lets go of it at 0.80. */
    private static final float RACK_TAKES = 0.77f, RACK_LET_GO = 0.8f, FRAME = 1f / 60f;

    private static void pumpWaitsOutTheKickAndFillsTheGamesRack() {
        PumpStroke stroke = new PumpStroke();
        Kick kick = new Kick();
        kick.fire(1f, 0f);
        float started = -1f, home = -1f, peak = 0f, before = 0f;
        int thrown = 0;
        for (float t = 0f; t < RACK_TAKES; t += FRAME) {
            stroke.step(t / RACK_TAKES < RACK_LET_GO ? t / RACK_TAKES : PumpStroke.NO_RACK, true, FRAME);
            kick.step(FRAME);
            peak = Math.max(peak, Math.abs(kick.weaponPitch.at));
            if (started < 0f && stroke.back > 0f) {
                started = t;
                check(Math.abs(kick.weaponPitch.at) < 0.25f * peak, "the pull starts once the kick has mostly died away: " + Math.abs(kick.weaponPitch.at) / peak + " of its peak");
            }
            if (started >= 0f && home < 0f && stroke.back == 0f) {
                home = t;
            }
            thrown += PumpStroke.throwsShell(before, stroke.back) ? 1 : 0;
            before = stroke.back;
        }
        check(started > 0.15f, "the hand waits after the shot: " + started);
        check(home - started >= 0.3f && home - started <= 0.5f, "a practised stroke, 0.3 to 0.5 s: " + (home - started));
        check(home > 0f && home <= RACK_LET_GO * RACK_TAKES, "and home before the game lets go of its rack: " + home);
        check(thrown == 1, "one shell thrown, at the back of the stroke: " + thrown);
    }

    private static void pumpFromTheHipStartsAtOnce() {
        PumpStroke stroke = new PumpStroke();
        float takes = PumpStroke.HIP.takes(), started = -1f, back = -1f, home = -1f, before = 0f;
        int thrown = 0;
        for (float t = 0f; t < takes; t += FRAME) {
            stroke.step(t / takes, false, FRAME);
            if (started < 0f && stroke.back > 0f) {
                started = t;
            }
            if (back < 0f && stroke.back == 1f) {
                back = t;
            }
            if (back >= 0f && home < 0f && stroke.back == 0f) {
                home = t;
            }
            thrown += PumpStroke.throwsShell(before, stroke.back) ? 1 : 0;
            before = stroke.back;
        }
        check(started >= 0f && started < 0.1f * takes, "racked from the hip, with no kick to wait out, the pull is under way at once: " + started);
        check(back > 0f && back <= 0.31f * takes, "right back by the end of the game's own pull: " + back);
        check(home > back && home <= 0.76f * takes && stroke.back == 0f, "home by the end of the game's own shove, and staying there: " + home);
        check(thrown == 1, "one shell thrown: " + thrown);
        PumpStroke cut = new PumpStroke();
        for (float t = 0f; t < 0.5f * takes; t += FRAME) {
            cut.step(t / takes, false, FRAME);
        }
        float last = cut.back;
        int frames = 0;
        for (; frames < 200 && cut.back > 0f; frames++) {
            cut.step(PumpStroke.NO_RACK, false, FRAME);
            check(cut.back <= last && last - cut.back < 0.1f, "let go of in the shove, the hip stroke runs on home without a jump");
            last = cut.back;
        }
        float expected = (PumpStroke.HIP.forwardTo() - 0.5f) * takes / FRAME;
        check(cut.back == 0f && Math.abs(frames - expected) <= 2f, "at the hip rack's own pace: " + frames + " frames, " + expected + " expected");
    }

    private static void pumpRunsOnWhenTheGameLetsGoOfItsRack() {
        PumpStroke stroke = new PumpStroke();
        float t = 0f, last = 0f;
        for (; t < 0.6f * RACK_TAKES; t += FRAME) {
            stroke.step(t / RACK_TAKES, true, FRAME);
            last = stroke.back;
        }
        check(last > 0.5f, "part way through the shove when the game lets go: " + last);
        float frames = 0;
        while (stroke.back > 0f && frames < 200) {
            stroke.step(PumpStroke.NO_RACK, true, FRAME);
            check(stroke.back <= last + 1e-6f && last - stroke.back < 0.2f, "the fore-end goes on home at the rack's pace, without a jump");
            last = stroke.back;
            frames++;
        }
        check(stroke.back == 0f && frames < 30, "and gets there: " + frames + " frames");
        PumpStroke paused = new PumpStroke();
        for (t = 0f; t < 0.65f * RACK_TAKES; t += FRAME) {
            paused.step(t / RACK_TAKES, true, FRAME);
        }
        paused.step(PumpStroke.NO_RACK, true, FRAME);
        float held = paused.back;
        for (int frame = 0; frame < 10; frame++) {
            paused.step(PumpStroke.NO_RACK, true, 0f);
        }
        check(held > 0f && paused.back == held, "a pause while it runs on holds the fore-end where it is: " + held + " " + paused.back);
        PumpStroke hitched = new PumpStroke();
        hitched.step(0.6f, true, FRAME);
        hitched.step(0.62f, true, 0.3f);
        hitched.step(PumpStroke.NO_RACK, true, FRAME);
        PumpStroke even = new PumpStroke();
        even.step(0.62f, true, FRAME);
        even.step(PumpStroke.NO_RACK, true, FRAME);
        check(hitched.back == even.back, "a hitch before the game lets go does not change the pace it runs on at: " + hitched.back + " " + even.back);
        stroke.step(PumpStroke.NO_RACK, true, FRAME);
        check(stroke.back == 0f, "and stays there");
        stroke.step(0.4f, true, FRAME);
        stroke.rest();
        check(stroke.back == 0f, "a weapon put away is home");
    }

    /** Racks a stroke frame by frame through a share of the game's rack, from one share to another, and counts the shells thrown. */
    private static int racked(PumpStroke stroke, boolean aimed, float takes, float from, float to, float[] most) {
        int thrown = 0;
        for (float t = from * takes; t < to * takes; t += FRAME) {
            float before = stroke.back;
            stroke.step(t / takes, aimed, FRAME);
            thrown += PumpStroke.throwsShell(before, stroke.back) ? 1 : 0;
            most[0] = Math.max(most[0], stroke.back);
        }
        return thrown;
    }

    private static void pumpStoppedShortEasesHomeWithNoShell() {
        for (boolean aimed : new boolean[] {true, false}) {
            PumpStroke.Rack rack = aimed ? PumpStroke.AIMED : PumpStroke.HIP;
            float[] most = {0f};
            PumpStroke stroke = new PumpStroke();
            int thrown = racked(stroke, aimed, rack.takes(), 0f, 0.1f, most);
            for (int frame = 0; frame < 120; frame++) {
                float before = stroke.back;
                stroke.step(PumpStroke.NO_RACK, aimed, FRAME);
                thrown += PumpStroke.throwsShell(before, stroke.back) ? 1 : 0;
                most[0] = Math.max(most[0], stroke.back);
            }
            check(thrown == 0 && most[0] < 0.5f && stroke.back == 0f, "a rack stopped before the pull draws no stroke and throws no shell: most " + most[0] + ", " + thrown + " thrown");
            stroke = new PumpStroke();
            racked(stroke, aimed, rack.takes(), 0f, (rack.backFrom() + rack.backTo()) / 2f, most);
            float last = stroke.back;
            thrown = 0;
            int frames = 0;
            for (; frames < 120 && stroke.back > 0f; frames++) {
                stroke.step(PumpStroke.NO_RACK, aimed, FRAME);
                thrown += PumpStroke.throwsShell(last, stroke.back) ? 1 : 0;
                check(stroke.back <= last && last - stroke.back < 0.2f, "one stopped in the pull eases home without a jump");
                last = stroke.back;
            }
            check(thrown == 0 && stroke.back == 0f && frames > 2, "and throws no shell on the way: " + thrown + " thrown, home in " + frames + " frames");
        }
    }

    private static void pumpRackedAgainWhileGoingHomeTakesItUp() {
        PumpStroke stroke = new PumpStroke();
        float[] most = {0f};
        int thrown = racked(stroke, false, PumpStroke.HIP.takes(), 0f, 0.5f, most);
        stroke.step(PumpStroke.NO_RACK, false, FRAME);
        stroke.step(PumpStroke.NO_RACK, false, FRAME);
        float last = stroke.back;
        check(last > 0.3f, "running on home in the shove: " + last);
        for (float t = 0f; t < RACK_TAKES; t += FRAME) {
            float before = stroke.back;
            stroke.step(t / RACK_TAKES, true, FRAME);
            thrown += PumpStroke.throwsShell(before, stroke.back) ? 1 : 0;
            check(Math.abs(stroke.back - before) < 0.2f, "a rack started again takes the fore-end up where it is, without a jump: " + before + " to " + stroke.back);
        }
        check(thrown == 2 && stroke.back == 0f, "each rack throws its one shell and ends home: " + thrown);
    }

    private static void elbowKeepsBothBonesTheirLengthsAndDropsTheWayThePolePoints() {
        float[] rightShoulder = {0.2f, -0.26f, 0.05f}, leftShoulder = {-0.2f, -0.26f, 0.05f};
        float[] rightPole = {0.45f, -1f, 0.1f}, leftPole = {-0.45f, -1f, 0.1f};
        float[] shoulder = rightShoulder.clone(), wrist = {0.17f, -0.2f, -0.3f}, elbow = new float[3];
        check(ViewModelMath.elbow(shoulder, wrist, 0.3f, 0.27f, rightPole, elbow), "an arm within reach has an elbow");
        check(apart(shoulder, rightShoulder) < 1e-5f, "its shoulder stays where it is");
        check(near(apart(shoulder, elbow), 0.3f) && near(apart(elbow, wrist), 0.27f), "both bones are their own lengths");
        float alongLine = ((elbow[2] - shoulder[2]) / (wrist[2] - shoulder[2]));
        float lineY = shoulder[1] + (wrist[1] - shoulder[1]) * alongLine, lineX = shoulder[0] + (wrist[0] - shoulder[0]) * alongLine;
        check(elbow[1] < lineY - 0.05f, "the elbow is below the line from shoulder to wrist");
        check(elbow[0] > lineX, "and the right elbow is out to the right of it");
        float[] left = leftShoulder.clone(), leftWrist = {-0.17f, -0.2f, -0.3f}, leftElbow = new float[3];
        check(ViewModelMath.elbow(left, leftWrist, 0.3f, 0.27f, leftPole, leftElbow), "the left arm has one too");
        check(near(leftElbow[0], -elbow[0]) && near(leftElbow[1], elbow[1]) && near(leftElbow[2], elbow[2]), "the mirror of the right arm's");
    }

    private static void armTooShortToReachBringsItsShoulderWithIt() {
        float[] shoulder = ViewModel.LEFT_SHOULDER.clone(), wrist = {0.1f, -0.12f, -0.8f}, elbow = new float[3];
        check(ViewModelMath.elbow(shoulder, wrist, 0.3f, 0.27f, ViewModel.LEFT_ELBOW, elbow), "a wrist out of reach still has an arm");
        check(near(apart(shoulder, elbow), 0.3f) && near(apart(elbow, wrist), 0.27f), "whose bones are their own lengths");
        check(near(apart(shoulder, wrist), 0.57f * ViewModelMath.STRAIGHTEST), "drawn out as far as an arm goes");
        float[] was = ViewModel.LEFT_SHOULDER;
        float cross = (shoulder[1] - wrist[1]) * (was[2] - wrist[2]) - (shoulder[2] - wrist[2]) * (was[1] - wrist[1]);
        check(Math.abs(cross) < 1e-4f && shoulder[2] < was[2], "the shoulder has come forward along the line to the wrist");
        float[] close = ViewModel.RIGHT_SHOULDER.clone(), touching = {0.2f, -0.26f, 0.04f};
        check(ViewModelMath.elbow(close, touching, 0.3f, 0.27f, ViewModel.RIGHT_ELBOW, elbow), "a wrist at the shoulder has an arm");
        check(near(apart(close, elbow), 0.3f) && near(apart(elbow, touching), 0.27f), "which is not folded shorter than its bones");
    }

    private static void armWithNoWayForItsElbowToDropHasNone() {
        float[] shoulder = {0f, 0f, 0f}, elbow = {7f, 7f, 7f};
        check(!ViewModelMath.elbow(shoulder, new float[] {0f, -0.4f, 0f}, 0.3f, 0.27f, new float[] {0f, -1f, 0f}, elbow), "a pole along the arm places no elbow");
        check(!ViewModelMath.elbow(shoulder, new float[] {0f, 0f, 0f}, 0.3f, 0.27f, new float[] {0f, -1f, 0f}, elbow), "nor does a wrist at the shoulder itself");
        check(elbow[0] == 7f && shoulder[1] == 0f, "and nothing is changed");
    }

    private static final float[] HELD = {1.0f, -0.2f, -0.17f, 0.2f, -0.22f, 0.38f, 0f};

    private static void attackStartsAndEndsWhereTheWeaponIsHeld() {
        float[] at = new float[ViewModelMath.HOLD];
        for (int way = ViewModelMath.SWUNG; way <= ViewModelMath.THROWN; way++) {
            for (boolean struck : new boolean[] {false, true}) {
                ViewModelMath.attack(way, 0f, 0f, struck, HELD, at);
                for (int part = 0; part < ViewModelMath.HOLD; part++) {
                    check(at[part] == HELD[part], "an attack starts from where the weapon is held");
                }
                ViewModelMath.attack(way, 1f, 1f, struck, HELD, at);
                for (int part = 0; part < ViewModelMath.HOLD; part++) {
                    check(Math.abs(at[part] - HELD[part]) < 1e-6f, "and ends there");
                }
                ViewModelMath.attack(way, 1f, 3f, struck, HELD, at);
                check(Math.abs(at[1] - HELD[1]) < 1e-6f, "and stays there after");
            }
        }
    }

    private static void swingDrawsBackToTheRightAndSweepsAcrossToTheLeft() {
        float[] at = new float[ViewModelMath.HOLD];
        ViewModelMath.attack(ViewModelMath.SWUNG, ViewModelMath.WINDS, 0f, false, HELD, at);
        check(at[1] > 0.6f && at[3] > HELD[3] && at[5] < HELD[5] && at[6] > 0.3f,
                "drawn back it is turned and moved to the right and towards the viewer, and the body is turned with it");
        float wasRight = at[3], woundYaw = at[1], wasTurned = at[6], trailed = at[1];
        for (float reached = ViewModelMath.WINDS + 0.02f; reached <= 1f; reached += 0.02f) {
            ViewModelMath.attack(ViewModelMath.SWUNG, reached, 0f, false, HELD, at);
            check(at[3] < wasRight && at[6] < wasTurned, "the hands and the body come round from right to left all the way to landing");
            wasRight = at[3];
            wasTurned = at[6];
            trailed = Math.max(trailed, at[1]);
        }
        float landedYaw = at[1];
        check(trailed > woundYaw + 0.2f && landedYaw < woundYaw - 1.5f, "the far end trails behind the hands as they start round, and is across to the left as it lands");
        ViewModelMath.attack(ViewModelMath.SWUNG, 1f, ViewModelMath.FOLLOWS, false, HELD, at);
        check(at[1] < landedYaw - 0.8f && at[3] < 0f && at[0] < 0f, "landed on nothing it goes on through, well to the left with its end brought down");
        ViewModelMath.attack(ViewModelMath.SWUNG, 1f, ViewModelMath.SPRINGS, true, HELD, at);
        check(at[1] > landedYaw && at[3] > 0f, "landed on something it is stopped there and springs back the way it came");
    }

    private static void attackComesInFasterAndFasterUntilItLands() {
        float[] at = new float[ViewModelMath.HOLD], before = new float[ViewModelMath.HOLD];
        for (int way = ViewModelMath.SWUNG; way <= ViewModelMath.THROWN; way++) {
            float slow = 0f, fast = 0f;
            for (int step = 0; step <= 100; step++) {
                float reached = ViewModelMath.WINDS + (1f - ViewModelMath.WINDS) * step / 100f;
                ViewModelMath.attack(way, reached, 0f, false, HELD, at);
                float moved = 0f;
                for (int part = 0; part < ViewModelMath.HOLD; part++) {
                    moved += Math.abs(at[part] - before[part]);
                }
                if (step >= 1 && step <= 10) {
                    slow += moved;
                } else if (step > 90) {
                    fast += moved;
                }
                System.arraycopy(at, 0, before, 0, ViewModelMath.HOLD);
            }
            check(fast > slow * 3f, "the last tenth of the way in covers several times what the first does");
        }
    }

    private static void attackMovesWithoutAJump() {
        float[] at = new float[ViewModelMath.HOLD], before = new float[ViewModelMath.HOLD];
        for (int way = ViewModelMath.SWUNG; way <= ViewModelMath.THROWN; way++) {
            for (boolean struck : new boolean[] {false, true}) {
                System.arraycopy(HELD, 0, before, 0, ViewModelMath.HOLD);
                for (int step = 1; step <= 2000; step++) {
                    float reached = Math.min(step / 1000f, 1f), past = Math.max(step / 1000f - 1f, 0f);
                    ViewModelMath.attack(way, reached, past, struck, HELD, at);
                    for (int part = 0; part < ViewModelMath.HOLD; part++) {
                        check(Math.abs(at[part] - before[part]) < 0.04f, "no part of an attack moves far in a thousandth of the way in or the way back");
                    }
                    System.arraycopy(at, 0, before, 0, ViewModelMath.HOLD);
                }
            }
        }
        ViewModelMath.attack(ViewModelMath.SWUNG, -3f, 0f, false, HELD, at);
        check(at[1] == HELD[1], "before an attack there is none");
    }

    private static void attackIsShownAFrameBehindAndLandsOnce() {
        AttackClock clock = new AttackClock();
        float frame = 1f / 60f;
        clock.step(false, 0f, 0f, frame);
        check(clock.reached() == 0f && clock.past() == 0f && !clock.began, "with no attack there is none");
        clock.step(true, 0.05f, 0.25f, frame);
        check(clock.began && clock.reached() == 0f, "an attack begins from where the weapon is held");
        int landings = 0;
        float shown = 0f;
        for (float fraction = 0.1f; fraction < 0.99f; fraction += 0.05f) {
            float before = fraction - 0.05f;
            clock.step(true, fraction, 0.25f, frame);
            check(!clock.began, "and begins once");
            check(Math.abs(clock.reached() - Math.min(before / 0.25f, 1f)) < 1e-4f, "the picture is where the animation was the frame before");
            if (clock.landed) {
                landings++;
                check(before >= 0.25f && before - 0.05f < 0.25f, "it lands on the frame after the animation passed its landing, which is the frame the game lands it");
            }
            check(clock.past() >= shown, "and goes one way only");
            shown = clock.past();
        }
        check(landings == 1, "it lands once");
        check(clock.past() == 1f, "and what was swung is held again before the animation is over");
    }

    private static void attacksHeldOneAfterAnotherEachBegin() {
        AttackClock clock = new AttackClock();
        float frame = 1f / 60f;
        for (float fraction = 0f; fraction < 0.95f; fraction += 0.1f) {
            clock.step(true, fraction, 0.25f, frame);
        }
        clock.step(true, 0.02f, 0.25f, frame);
        check(clock.began && clock.reached() == 0f && clock.past() == 0f, "an animation that starts again is a new attack, from the start");
        clock.step(true, 0.12f, 0.25f, frame);
        check(!clock.began && !clock.landed && clock.reached() > 0f, "which goes on as the first did");
        clock.reset();
        check(clock.reached() == 0f, "and a clock that is reset has no attack");
        clock.step(true, 0.5f, 0.25f, frame);
        check(clock.began, "so the next thing it sees is one beginning");
    }

    private static void attackThatLandsAtItsVeryStartOrEndIsStillANumber() {
        float frame = 1f / 60f;
        for (float lands : new float[] {0f, AttackClock.HELD_AGAIN, 1f}) {
            AttackClock clock = new AttackClock();
            clock.step(true, 0f, lands, frame);
            clock.step(true, 0.02f, lands, frame);
            check(clock.reached() >= 0f && clock.reached() <= 1f && clock.past() >= 0f && clock.past() <= 1f, "an attack said to land " + lands + " of the way through is somewhere between its start and its end");
            check(clock.past() < 1f, "and is not over as it begins");
        }
    }

    private static void attackLetGoOfRunsOnAndOnePausedStandsStill() {
        AttackClock clock = new AttackClock();
        float frame = 1f / 60f;
        clock.step(true, 0f, 0.25f, frame);
        clock.step(true, 0.1f, 0.25f, frame);
        clock.step(true, 0.2f, 0.25f, frame);
        clock.step(true, 0.3f, 0.25f, frame);
        check(!clock.landed, "the animation is past its landing and the picture is not yet");
        float before = clock.reached();
        for (int i = 0; i < 5; i++) {
            clock.step(true, 0.3f, 0.25f, frame);
        }
        check(clock.reached() == before && !clock.landed, "while the game is paused the picture stands still and nothing lands");
        clock.step(true, 0.4f, 0.25f, frame);
        check(clock.landed, "and it lands on the frame the game goes on");
        float past = clock.past();
        boolean over = false;
        for (int i = 0; i < 60 && !over; i++) {
            clock.step(false, 0f, 0f, frame);
            check(!clock.landed && !clock.began, "let go of, it neither begins nor lands again");
            over = clock.reached() == 0f;
            check(over || clock.past() > past, "and runs on at the pace it had");
            past = clock.past();
        }
        check(over, "to its end");
        clock.step(true, 0f, 0.25f, frame);
        clock.step(true, 0.1f, 0.25f, frame);
        clock.step(false, 0f, 0f, frame);
        for (int i = 0; i < 60; i++) {
            clock.step(false, 0f, 0f, frame);
            check(!clock.landed, "an attack let go of before it landed never lands");
        }
    }

    private static void raiseLeavesTheStraightLineOnlyBetweenItsEnds() {
        check(ViewModelMath.arc(0f) == 0f && Math.abs(ViewModelMath.arc(1f)) < 1e-6f, "at the hip and at the sights the weapon is on the line");
        check(near(ViewModelMath.arc(0.5f), 1f), "and furthest off it half way");
        check(ViewModelMath.smooth(0f) == 0f && ViewModelMath.smooth(1f) == 1f && near(ViewModelMath.smooth(0.5f), 0.5f), "the raise starts and ends at rest");
        check(ViewModelMath.smooth(0.1f) < 0.1f && ViewModelMath.smooth(0.9f) > 0.9f, "slow at both ends");
    }

    /**
     * A right arm of four square rings along x: one of the upper arm at 0, two of the forearm
     * at 1 and 2, one of the hand at 3. Each ring's texture places are its place along the arm.
     */
    private static void meshSaysWhereItsWristAndElbowAreAndWhatItsSleeveWears() {
        int rings = 4;
        float[] places = new float[rings * 4 * 3], uvs = new float[rings * 4 * 2];
        int[] kinds = new int[rings * 4];
        int[] ringKind = {CharacterDraw.UPPER, CharacterDraw.FORE, CharacterDraw.FORE, CharacterDraw.HAND};
        for (int ring = 0; ring < rings; ring++) {
            for (int corner = 0; corner < 4; corner++) {
                int vertex = ring * 4 + corner;
                places[vertex * 3] = ring;
                places[vertex * 3 + 1] = corner == 0 || corner == 3 ? -0.1f : 0.1f;
                places[vertex * 3 + 2] = corner < 2 ? -0.1f : 0.1f;
                uvs[vertex * 2] = ring / 3f;
                uvs[vertex * 2 + 1] = corner / 4f;
                kinds[vertex] = ringKind[ring];
            }
        }
        int[] elements = new int[(rings - 1) * 4 * 6];
        int at = 0;
        for (int ring = 0; ring + 1 < rings; ring++) {
            for (int corner = 0; corner < 4; corner++) {
                int here = ring * 4 + corner, next = ring * 4 + (corner + 1) % 4;
                elements[at++] = here;
                elements[at++] = next;
                elements[at++] = here + 4;
                elements[at++] = next;
                elements[at++] = next + 4;
                elements[at++] = here + 4;
            }
        }
        Limb arm = Limb.read(places, uvs, kinds, elements, elements.length, 0);
        check(near(arm.wrist[0], 2.5f) && near(arm.wrist[1], 0f) && near(arm.wrist[2], 0f), "the wrist is midway between the hand's ring and the forearm's last");
        check(near(arm.elbow[0], 0.5f) && near(arm.elbow[1], 0f), "the elbow midway between the upper arm's ring and the forearm's first");
        check(near(arm.palm[0], 3f) && near(arm.palm[1], 0f) && near(arm.palm[2], 0f), "the middle of the hand is the middle of its own ring");
        check(arm.foreUv.length == Limb.SAMPLES * 2 && arm.upperUv.length == Limb.SAMPLES * 2, "each length of the arm has its samples");
        for (int sample = 0; sample < Limb.SAMPLES; sample++) {
            check(arm.foreUv[sample * 2] > 1f / 3f && arm.foreUv[sample * 2] < 2f / 3f, "the forearm is read between its own two rings");
            check(arm.upperUv[sample * 2] < 1f / 3f, "the upper arm on its own side of the elbow");
        }
        check(arm.shoulder == null, "a mesh of an arm alone does not say where it joins a body");
        // The upper arm's ring made the body's, and the forearm's first the upper arm's: they meet between those two.
        for (int corner = 0; corner < 4; corner++) {
            kinds[corner] = 0;
            kinds[4 + corner] = CharacterDraw.UPPER;
        }
        Limb joined = Limb.read(places, uvs, kinds, elements, elements.length, 0);
        check(near(joined.shoulder[0], 0.5f) && near(joined.shoulder[1], 0f) && near(joined.shoulder[2], 0f), "the shoulder is midway between the body's ring and the upper arm's");
        check(near(joined.elbow[0], 1.5f), "and the elbow still between the upper arm's and the forearm's");
        Limb other = Limb.read(places, uvs, kinds, elements, elements.length, 1);
        check(other.wrist == null && other.elbow == null && other.foreUv == null && other.upperUv == null, "a mesh with nothing of the left arm says nothing of it");
    }

    /** A weapon posed off every axis: its grip, the way it points, its top, and its muzzle a little above the grip's line. */
    private static final float[] POSED_GRIP = {0.3f, 0.9f, -0.2f}, POSED_FORWARD = {0.6f, -1.2f, 0.4f}, POSED_TOP = {0.5f, 0.5f, 1f};

    private static float[] posedMuzzle() {
        float length = (float) Math.sqrt(0.36f + 1.44f + 0.16f);
        float[] muzzle = new float[3];
        for (int i = 0; i < 3; i++) {
            muzzle[i] = POSED_GRIP[i] + POSED_FORWARD[i] / length * 0.4f + POSED_TOP[i] * 0.03f;
        }
        return muzzle;
    }

    private static float[] placed(float[] matrix, float[] point) {
        float[] out = new float[3];
        ViewModelMath.place(matrix, point[0], point[1], point[2], out);
        return out;
    }

    private static void heldWeaponPointsAheadWithItsBarrelOnTheLineAsked() {
        float[] matrix = new float[16];
        float[] muzzle = posedMuzzle();
        check(ViewModelMath.hold(POSED_GRIP, POSED_FORWARD, POSED_TOP, muzzle, 1.5f, 0.17f, -0.16f, 0.42f, matrix), "a posed weapon is held");
        float[] grip = placed(matrix, POSED_GRIP), end = placed(matrix, muzzle);
        check(near(grip[2], -0.42f), "the grip is the distance asked ahead of the eye");
        check(near(end[0], 0.17f) && near(end[1], -0.16f), "the muzzle is on the line asked");
        check(end[2] < grip[2] - 0.5f, "and further ahead than the grip, by the barrel's length at the scale drawn");
        float[] further = placed(matrix, new float[] {muzzle[0] + POSED_FORWARD[0], muzzle[1] + POSED_FORWARD[1], muzzle[2] + POSED_FORWARD[2]});
        check(near(further[0], end[0]) && near(further[1], end[1]) && further[2] < end[2], "the barrel points straight ahead");
        check(grip[1] < end[1], "the grip hangs below the barrel");
    }

    private static void heldWeaponKeepsItsShapeAndTheGamesMirror() {
        float[] matrix = new float[16];
        ViewModelMath.hold(POSED_GRIP, POSED_FORWARD, POSED_TOP, posedMuzzle(), 1.5f, 0f, -0.06f, 0.36f, matrix);
        float[] a = {0.1f, 0.2f, 0.3f}, b = {-0.4f, 0.7f, 0.1f};
        float[] heldA = placed(matrix, a), heldB = placed(matrix, b);
        float before = (float) Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
        float after = (float) Math.sqrt((heldA[0] - heldB[0]) * (heldA[0] - heldB[0]) + (heldA[1] - heldB[1]) * (heldA[1] - heldB[1])
                + (heldA[2] - heldB[2]) * (heldA[2] - heldB[2]));
        check(near(after, before * 1.5f), "two points of the model stay as far apart, at the scale drawn");
        float determinant = matrix[0] * (matrix[5] * matrix[10] - matrix[9] * matrix[6]) - matrix[4] * (matrix[1] * matrix[10] - matrix[9] * matrix[2])
                + matrix[8] * (matrix[1] * matrix[6] - matrix[5] * matrix[2]);
        check(near(determinant, -1.5f * 1.5f * 1.5f), "the model is mirrored, as the game draws it");
    }

    private static void weaponWithoutAMuzzleIsHeldByItsGrip() {
        float[] matrix = new float[16];
        check(ViewModelMath.hold(POSED_GRIP, POSED_FORWARD, POSED_TOP, null, 1.5f, 0.22f, -0.25f, 0.4f, matrix), "a weapon with no muzzle is held");
        float[] grip = placed(matrix, POSED_GRIP);
        check(near(grip[0], 0.22f) && near(grip[1], -0.25f) && near(grip[2], -0.4f), "its grip is at the place asked");
        float[] above = placed(matrix, new float[] {POSED_GRIP[0] + POSED_TOP[0], POSED_GRIP[1] + POSED_TOP[1], POSED_GRIP[2] + POSED_TOP[2]});
        check(above[1] > grip[1], "its top is up");
    }

    private static void weaponWithNoFrameIsNotHeld() {
        float[] matrix = new float[16];
        check(!ViewModelMath.hold(POSED_GRIP, new float[3], POSED_TOP, null, 1.5f, 0f, 0f, 0.4f, matrix), "a weapon that points nowhere is not held");
        check(!ViewModelMath.hold(POSED_GRIP, POSED_FORWARD, POSED_FORWARD, null, 1.5f, 0f, 0f, 0.4f, matrix), "nor one whose top is along its barrel");
    }

    private static void weaponTurnsAboutItsGrip() {
        float[] matrix = new float[16];
        ViewModelMath.hold(POSED_GRIP, POSED_FORWARD, POSED_TOP, null, 1.5f, 0.2f, -0.2f, 0.4f, matrix);
        float[] ahead = {POSED_GRIP[0] + POSED_FORWARD[0], POSED_GRIP[1] + POSED_FORWARD[1], POSED_GRIP[2] + POSED_FORWARD[2]};
        float[] raised = matrix.clone();
        ViewModelMath.turn(raised, 0.3f, 0f, 0f, 0.2f, -0.2f, -0.4f, 0f, 0f, 0f);
        float[] grip = placed(raised, POSED_GRIP);
        check(near(grip[0], 0.2f) && near(grip[1], -0.2f) && near(grip[2], -0.4f), "the grip stays where it is");
        check(placed(raised, ahead)[1] > placed(matrix, ahead)[1] + 0.1f, "positive pitch raises the muzzle");
        float[] swung = matrix.clone();
        ViewModelMath.turn(swung, 0f, 0.3f, 0f, 0.2f, -0.2f, -0.4f, 0f, 0f, 0f);
        check(placed(swung, ahead)[0] > placed(matrix, ahead)[0] + 0.1f, "positive yaw swings it to the right");
        float[] kicked = matrix.clone();
        ViewModelMath.turn(kicked, 0f, 0f, 0f, 0.2f, -0.2f, -0.4f, 0.01f, 0.02f, 0.03f);
        grip = placed(kicked, POSED_GRIP);
        check(near(grip[0], 0.21f) && near(grip[1], -0.18f) && near(grip[2], -0.37f), "a move carries the grip with it");
    }

    private static void easingCoversAllButOneOverEInItsConstantAtAnyFrameRate() {
        float once = ViewModelMath.ease(0f, 1f, 0.07f, 0.07f);
        check(near(once, 1f - 1f / (float) Math.E), "one time constant covers all but 1/e of the way");
        float stepped = 0f;
        for (int i = 0; i < 7; i++) {
            stepped = ViewModelMath.ease(stepped, 1f, 0.01f, 0.07f);
        }
        check(near(stepped, once), "in seven frames or in one");
        check(near(ViewModelMath.turned((float) Math.toRadians(170), (float) Math.toRadians(-170)), (float) Math.toRadians(20)),
                "a turn past half a circle is taken the short way");
    }

    private static void recoilIsOverInAHundredAndFiftyMilliseconds() {
        float kick = 1f;
        for (int frame = 0; frame < 9; frame++) {
            kick = ViewModelMath.ease(kick, 0f, 0.15f / 9f, ViewModel.RECOIL_SECONDS);
        }
        check(kick < 0.06f && kick > 0f, "all but a twentieth of a kick has gone 150 ms after the shot");
        check(ViewModelMath.ease(1f, 0f, 0.016f, ViewModel.RECOIL_SECONDS) > 0.7f, "and most of it is still there a frame after");
    }

    private static void stepBobsTheWeaponDownAndAcross() {
        float[] at = new float[2];
        ViewModelMath.bob(1.3f, 0f, at);
        check(at[0] == 0f && at[1] == 0f, "standing still the weapon is still");
        ViewModelMath.bob((float) (Math.PI / 2), 1f, at);
        check(near(at[0], ViewModelMath.BOB_ACROSS) && near(at[1], -ViewModelMath.BOB_DOWN), "mid step it is across and down");
        ViewModelMath.bob((float) (3 * Math.PI / 2), 1f, at);
        check(near(at[0], -ViewModelMath.BOB_ACROSS) && near(at[1], -ViewModelMath.BOB_DOWN), "the next step it is across the other way, and down again");
    }

    private static void ridingInASeatIsNoWalk() {
        check(near(ViewModelMath.walked(0.016f, 0f, 0.01f, 12f, false), 1.6f), "on foot the bob goes at the walk");
        check(ViewModelMath.walked(0.058f, 0f, 0.01f, 12f, true) == 0f, "seated at 21 km/h the weapon has no step to bob with");
        check(ViewModelMath.walked(0.5f, 0f, 0.01f, 12f, false) == 0f, "a teleport is no walk");
    }

    private static void theCharacterBeingMadeTurnsItsHeadAsAReflectionWould() {
        float right = (float) Math.toRadians(30), up = (float) Math.toRadians(12), tiltLeft = (float) Math.toRadians(8);
        float[] turned = new float[3];
        CustomiseCharacter.mirror(new float[] {right, up, tiltLeft}, turned);
        check(turned[0] == -right, "a head turned to the player's right turns the character's, which faces them, to its own left");
        check(turned[1] == up, "a head looking up looks up");
        check(turned[2] == -tiltLeft, "a head tilted to the player's left tilts the character's to its own right");
    }

    private static void flashIsBrightestAtTheShotAndGoneAfterItsTime() {
        check(MuzzleFlash.left(0f) == 1f, "a flash is whole at the shot");
        check(near(MuzzleFlash.left(MuzzleFlash.SECONDS / 2f), 0.5f), "half gone half way");
        check(MuzzleFlash.left(MuzzleFlash.SECONDS) == 0f && MuzzleFlash.left(1f) == 0f, "and gone after its time");
        float[] light = {9f, 9f, 9f, 9f, 9f, 9f, 9f};
        muzzleFlash.light(light, System.nanoTime());
        check(light[0] == 0f && light[3] == 0f && light[4] > 0f, "with no weapon drawn there is no light, only its colour");
    }

    private static void plantsStandWhereTheyStoodAndAreNeverTooMany() {
        int flowered = 0, bare = 0, weeds = 0, ferned = 0;
        for (int x = -40; x < 40; x++) {
            for (int y = 10900; y < 10980; y++) {
                int flowers = Flora.flowers(x, y);
                check(flowers == Flora.flowers(x, y), "a square has the same flowers every time it is built");
                check(flowers >= 0 && flowers <= Flora.FLOWERS_MOST, "a square never has more flowers than the most");
                for (int flower = 0; flower < flowers; flower++) {
                    int kind = Flora.flowerKind(x, y, flower);
                    check(kind == Flora.flowerKind(x, y, flower) && kind >= Flora.WHITE && kind <= Flora.PURPLE, "a flower is one of the three, and the same one");
                }
                flowered += flowers > 0 ? 1 : 0;
                bare += flowers == 0 ? 1 : 0;
                weeds += Flora.weed(x, y) ? 1 : 0;
                check(Flora.ferns(x, y, 0f) == 0, "open ground has no ferns");
                for (float wooded = 0.1f; wooded <= 1f; wooded += 0.3f) {
                    int ferns = Flora.ferns(x, y, wooded);
                    check(ferns == Flora.ferns(x, y, wooded), "a wooded square has the same ferns every time");
                    check(ferns >= 0 && ferns <= Flora.FERNS_MOST, "and never more than the most");
                }
                check(Flora.ferns(x, y, 1f) >= Flora.ferns(x, y, 0.4f), "deeper in a wood there are no fewer ferns");
                ferned += Flora.ferns(x, y, 1f) > 0 ? 1 : 0;
                check(Flora.ivied(x, y) == Flora.ivied(x, y), "a tree has ivy every time or never");
            }
        }
        check(flowered > 500 && bare > 3000, "flowers are on some squares and most have none");
        check(weeds > 300 && weeds < 1500, "a weed grows on about one square in eight");
        check(ferned > 3000 && ferned < 5000, "ferns grow on over half the squares of a wood, and not on all");
        aFlowerStandsOnAStalk();
    }

    private static void aFlowerStandsOnAStalk() {
        SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
        SpriteGeometry.Frame frame = LightSiteTests.sited(new SpriteGeometry.Frame());
        float ground = 0.3f, tall = 0.5f, half = 0.04f;
        Flora.addFlower(mesh, 10.5f, 20.5f, ground, tall, half, 0.0, Flora.PURPLE, 5, frame);
        int each = SpriteGeometry.VERTEX_FLOATS;
        check(mesh.triangles() == 4, "a flower is its head and its stalk, two triangles each");
        float[] v = mesh.vertices;
        boolean foot = false, top = false;
        for (int vertex = 0; vertex < 12; vertex++) {
            int at = vertex * each;
            boolean stalk = vertex >= 6;
            check(Math.floor(v[at + 3] / 2f) == (stalk ? Flora.STALK : Flora.PURPLE), "the head's card says which flower and the stalk's that it is a stalk");
            check(Math.floor((v[at + 4] + 0.5f) / 2f) == 5f, "and both say the same step of distance to be left out from");
            check(v[at + 14] == (stalk ? 1f : 0f), "the stalk's card turns to the eye and the head's does not");
            float sway = (float) Math.sqrt(v[at + 9] * v[at + 9] + v[at + 10] * v[at + 10] + v[at + 11] * v[at + 11]) - 1f;
            if (!stalk) {
                check(near(sway, 1f), "the head moves whole with the wind");
                continue;
            }
            check(near(Math.abs(v[at + 12]), half * Flora.STALK_CARD), "the stalk's card is narrower than the head");
            if (v[at + 2] > ground) {
                top = true;
                check(v[at] == 10.5f && v[at + 1] == 20.5f && near(v[at + 2], ground + tall) && near(sway, 1f),
                        "the stalk's top is at the middle of the head and moves with it");
            } else {
                foot = true;
                check(near(v[at], 10.5f + tall * Flora.STALK_LEANS) && v[at + 1] == 20.5f && near(v[at + 2], ground - Flora.STALK_SUNK) && near(sway, 0f),
                        "its foot is in the ground, a little way off the way the head nods from, and stays put");
            }
        }
        check(foot && top, "a stalk has a foot and a top");
    }

    private static void fallenLeavesAreAsDeepFromEitherChunkThatSharesACorner() {
        int tiles = Terrain.CHUNK_TILES, span = tiles + 2 * Litter.RING, across = tiles + 1;
        float[] west = new float[across * across], east = new float[across * across], none = new float[across * across];
        Flora.wooded(woodAround(0, 0, span, 5), tiles, west);
        Flora.wooded(woodAround(tiles, 0, span, 5), tiles, east);
        boolean some = false, whole = false;
        for (int j = 0; j < across; j++) {
            check(near(west[tiles * across + j], east[j]), "the corners two chunks share are as deep in leaves from either");
        }
        for (float depth : west) {
            check(depth >= 0f && depth <= 1f, "leaves are no deeper than all the way");
            some |= depth > 0f && depth < 1f;
        }
        check(some, "a thin wood has corners part way deep in leaves");
        Flora.wooded(new byte[span * span], tiles, none);
        for (float depth : none) {
            check(depth == 0f, "ground with no tree near has no fallen leaves");
        }
        Flora.wooded(woodAround(0, 0, span, 1), tiles, west);
        for (float depth : west) {
            whole |= depth == 1f;
        }
        check(whole, "a wood with a tree on every square is all leaves");
        byte[] lone = new byte[span * span];
        lone[(4 + Litter.RING) * span + 4 + Litter.RING] = Litter.LEAF;
        Flora.wooded(lone, tiles, west);
        check(west[4 * across + 4] > 0.3f && west[4 * across + 4] < 1f, "one tree has a scatter of leaves at its foot");
        check(west[0] == 0f && west[8 * across + 4] == 0f, "and none four squares away");
    }

    /**
     * What tree stands on each square of a chunk at (chunkX, chunkY) and of the ring round it, in
     * a land with one on every so many squares, of every kind Litter tells apart.
     */
    static byte[] woodAround(int chunkX, int chunkY, int span, int every) {
        byte[] trees = new byte[span * span];
        for (int i = 0; i < span; i++) {
            for (int j = 0; j < span; j++) {
                int hash = Flora.mix(chunkX + i - Litter.RING, chunkY + j - Litter.RING, 3);
                trees[i * span + j] = Math.floorMod(hash, every) == 0 ? (byte) (Litter.LEAF + Math.floorMod(hash >>> 8, Litter.HOLLY)) : Litter.NONE;
            }
        }
        return trees;
    }

    private static void tuftCarriesHowWellItsGrassDoes() {
        for (float vigour : new float[] {0f, 0.35f, 1f}) {
            SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
            new SpriteGeometry().addTuft(mesh, wholeFrame(), 3, 4, 0.5f, 0.5f, 0.6f, 0.8f, 0.3f, 0.4f, SpriteGeometry.LONG_GRASS, vigour);
            check(mesh.triangles() == 2, "a tuft is two triangles");
            for (int at = 0; at < mesh.floats; at += SpriteGeometry.VERTEX_FLOATS) {
                float[] f = mesh.vertices;
                float length = (float) Math.sqrt(f[at + 9] * f[at + 9] + f[at + 10] * f[at + 10] + f[at + 11] * f[at + 11]);
                check(near(f[at + 11] / length, SpriteGeometry.TUFT_UP_LEAST + SpriteGeometry.TUFT_UP_SPAN * vigour),
                        "a tuft's normal leans up by how well its grass does, at its root and its top alike");
                check(near(f[at + 9] * 0.6f + f[at + 10] * 0.8f, 0f), "and still looks square across the tuft");
            }
        }
    }

    /** How many triangles of a mesh meet along each of its edges, by the two ends of the edge. */
    private static HashMap<String, Integer> edges(SpriteGeometry.Mesh mesh) {
        HashMap<String, Integer> edges = new HashMap<>();
        int triangle = 3 * SpriteGeometry.VERTEX_FLOATS;
        for (int at = 0; at < mesh.floats; at += triangle) {
            for (int corner = 0; corner < 3; corner++) {
                String from = place(mesh, at + corner * SpriteGeometry.VERTEX_FLOATS);
                String to = place(mesh, at + (corner + 1) % 3 * SpriteGeometry.VERTEX_FLOATS);
                edges.merge(from.compareTo(to) < 0 ? from + " " + to : to + " " + from, 1, Integer::sum);
            }
        }
        return edges;
    }

    private static String place(SpriteGeometry.Mesh mesh, int at) {
        return Math.round(mesh.vertices[at] * 10000f) + "," + Math.round(mesh.vertices[at + 1] * 10000f) + "," + Math.round(mesh.vertices[at + 2] * 10000f);
    }

    private static void boleIsClosedAboveItsFoot() {
        SpriteGeometry.Frame frame = wholeFrame();
        for (int seed : new int[] {7, 0x12345678, -99}) {
            SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
            int triangles = new Flora().addTrunk(mesh, 10.5f, 20.5f, 1f, 0.15f, 2f, true, Flora.BARK_PINE, seed, frame);
            check(triangles == mesh.triangles() && triangles == 3 * Flora.TRUNK_SIDES * 2 + Flora.TRUNK_SIDES, "a bole near the eye is three bands and a point");
            int open = 0;
            for (Map.Entry<String, Integer> edge : edges(mesh).entrySet()) {
                check(edge.getValue() <= 2, "no edge of a bole has three faces on it");
                if (edge.getValue() == 1) {
                    open++;
                    String[] ends = edge.getKey().split("[ ,]");
                    check(Integer.parseInt(ends[2]) < 10000 && Integer.parseInt(ends[5]) < 10000, "a bole is open only round its foot, under the ground");
                }
            }
            check(open == Flora.TRUNK_SIDES, "and its foot is one ring");
            float widest = 0f;
            for (int at = 0; at < mesh.floats; at += SpriteGeometry.VERTEX_FLOATS) {
                float away = (float) Math.hypot(mesh.vertices[at] - 10.5f, mesh.vertices[at + 1] - 20.5f);
                widest = Math.max(widest, away);
                if (mesh.vertices[at + 2] > 1.5f) {
                    check(away <= 0.15f + 1e-4f, "a bole is no thicker than its radius above its roots");
                }
                check(mesh.vertices[at + 2] <= 1f + 2f * (1f + Flora.SPIRE) + 1e-4f, "and ends in a point that far above its height");
            }
            check(widest > 0.28f && widest < 0.4f, "its longest root runs out to about twice its radius or a little more");
        }
        SpriteGeometry.Mesh far = new SpriteGeometry.Mesh();
        check(new Flora().addTrunk(far, 10.5f, 20.5f, 1f, 0.15f, 2f, false, Flora.BARK_OAK, 7, frame) == Flora.TRUNK_SIDES_FAR * 2 && far.triangles() == Flora.TRUNK_SIDES_FAR * 2,
                "a bole far off is one band of six sides");
    }

    private static void barkIsAsLargeRoundABoleAsUpIt() {
        SpriteGeometry.Frame frame = wholeFrame();
        for (float radius : new float[] {0.05f, 0.11f, 0.2f, 0.4f}) {
            for (int seed : new int[] {7, 0x12345678, -99}) {
                SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
                new Flora().addTrunk(mesh, 10.5f, 20.5f, 1f, radius, 2f, false, Flora.BARK_HEMLOCK, seed, frame);
                float[] f = mesh.vertices;
                float steps = (float) Math.floor(f[3] / Flora.BARK_ACROSS);
                float wraps = (steps % Flora.BARK_WRAPS_MOST + 1f) / 4f;
                float least = Float.MAX_VALUE, most = -Float.MAX_VALUE, low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
                for (int at = 0; at < mesh.floats; at += SpriteGeometry.VERTEX_FLOATS) {
                    check(Math.floor(f[at + 3] / Flora.BARK_ACROSS) == steps, "every vertex of a bole says the same of how its bark is laid");
                    check(Math.floor(f[at + 4] / Flora.BARK_UP) == Flora.BARK_HEMLOCK, "and which bark it is");
                    least = Math.min(least, f[at + 3] - Flora.BARK_ACROSS * steps);
                    most = Math.max(most, f[at + 3] - Flora.BARK_ACROSS * steps);
                    low = Math.min(low, f[at + 4] - Flora.BARK_UP * Flora.BARK_HEMLOCK);
                    high = Math.max(high, f[at + 4] - Flora.BARK_UP * Flora.BARK_HEMLOCK);
                }
                check(near(least, 0f) && near(most, wraps), "the bark goes round a bole as many quarters of its picture as the bole says");
                float span = 2f * (float) Math.PI * radius / wraps;
                check(span > 0.35f && span < 0.65f, "a picture of bark covers about as much of a sapling as of a great tree");
                // A bole far off is one band, from 1.1 of its radius under the ground to 0.78 of it at its top.
                float run = (float) Math.hypot(2f + 0.12f, radius * (1.1f - 0.78f));
                check(Math.abs((high - low) * span - run) < 0.01f, "and is as large up the bole as round it");
            }
        }
        check(Flora.barkOf("e_americanholly_1_3", 7) == Flora.BARK_HOLLY && Flora.barkOf("e_riverbirch_1_0", 7) == Flora.BARK_BIRCH
                && Flora.barkOf("e_virginiapine_1_2", 7) == Flora.BARK_PINE && Flora.barkOf("e_canadianhemlock_1_2", 7) == Flora.BARK_HEMLOCK,
                "a tree has the bark of its species");
        boolean[] seen = new boolean[8];
        for (int seed = 0; seed < 4096; seed += 37) {
            seen[Flora.barkOf("e_americanlinden_1_1", Flora.mix(seed, 3, 81))] = true;
        }
        check(seen[Flora.BARK_OAK] && seen[Flora.BARK_MAPLE] && seen[Flora.BARK_LINDEN], "and where its species has none of its own, one of several");
    }

    private static void ivyKeepsToTheBoleAndSaysHowFarUpItIs() {
        SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
        int triangles = new Flora().addIvy(mesh, 10.5f, 20.5f, 1f, 0.15f, 2f, 1.4f, 7, wholeFrame());
        check(triangles == mesh.triangles() && triangles == 2 * Flora.TRUNK_SIDES * 2, "ivy is two bands round the bole");
        boolean foot = false, top = false;
        for (int at = 0; at < mesh.floats; at += SpriteGeometry.VERTEX_FLOATS) {
            float[] f = mesh.vertices;
            float away = (float) Math.hypot(f[at] - 10.5f, f[at + 1] - 20.5f);
            check(f[at + 2] <= 2.4f + 1e-4f && f[at + 2] > 1f, "ivy starts above the ground and stops where it is told to");
            check(away > 0.15f * 0.78f && away < 0.3f, "and stands just off the bark, clear of the roots' ends");
            float up = (float) Math.sqrt(f[at + 9] * f[at + 9] + f[at + 10] * f[at + 10] + f[at + 11] * f[at + 11]) - 1f;
            check(up >= -1e-4f && up <= 1f + 1e-4f, "a vertex says how far up the ivy it is");
            foot |= near(up, 0f);
            top |= near(up, 1f) && near(f[at + 2], 2.4f);
        }
        check(foot && top, "from none at its foot to all at its top");
    }

    private static void boulderIsClosed() {
        for (int seed : new int[] {1, 99991, -5}) {
            SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
            int triangles = new Flora().addRock(mesh, 3.5f, 4.5f, 0.2f, 0.4f, 0.6f, true, seed, 0f, wholeFrame());
            check(triangles == 80 && mesh.triangles() == 80, "a boulder near the eye has eighty faces");
            for (int shared : edges(mesh).values()) {
                check(shared == 2, "every edge of a boulder has a face on each side");
            }
            boolean above = false;
            for (int at = 0; at < mesh.floats; at += SpriteGeometry.VERTEX_FLOATS) {
                float[] f = mesh.vertices;
                check(Math.hypot(f[at] - 3.5f, f[at + 1] - 4.5f) < 0.4f * 1.2f, "a boulder keeps within its width, give or take its lumps");
                check(f[at + 2] < 0.2f + 0.6f * 1.2f, "and its height");
                above |= f[at + 2] > 0.2f + 0.4f;
            }
            check(above, "and stands most of that height");
        }
        SpriteGeometry.Mesh far = new SpriteGeometry.Mesh();
        check(new Flora().addRock(far, 3.5f, 4.5f, 0.2f, 0.4f, 0.6f, false, 1, 0f, wholeFrame()) == 20, "a boulder far off has twenty faces");
        for (int shared : edges(far).values()) {
            check(shared == 2, "and is closed too");
        }
    }

    private static void fernGrowsFromItsRoot() {
        SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
        check(Flora.addFern(mesh, 2.5f, 3.5f, 0.1f, 0.5f, 0f, 6, 12345, wholeFrame()) == 24 && mesh.triangles() == 24, "a fern is four triangles a frond");
        boolean rooted = false;
        for (int at = 0; at < mesh.floats; at += SpriteGeometry.VERTEX_FLOATS) {
            float[] f = mesh.vertices;
            check(Math.hypot(f[at] - 2.5f, f[at + 1] - 3.5f) < 0.5f * 1.1f * 1.4f && f[at + 2] >= 0.1f - 1e-4f && f[at + 2] < 0.1f + 0.5f * 1.1f,
                    "a frond reaches no further than its length and its width allow");
            check(f[at + 3] >= 0f && f[at + 3] <= 1f && f[at + 4] >= 0f && f[at + 4] <= 1f, "and shows its picture once");
            rooted |= near(f[at + 4], 0f) && near(f[at + 2], 0.1f);
        }
        check(rooted, "every frond starts on the ground");
    }

    private static void aThingOwnsWhatItDrewInEveryMesh() {
        SpriteGeometry.MeshSet set = new SpriteGeometry.MeshSet();
        SpriteGeometry.Mesh first = LightSiteTests.constant(set.get(1)), second = LightSiteTests.constant(set.get(2)), idle = set.get(3);
        first.add(0f, 0f, 0f, 0f, 0f, 1f, 1f, 1f);
        set.own(5L);
        first.add(0f, 0f, 0f, 0f, 0f, 1f, 1f, 1f);
        second.add(0f, 0f, 0f, 0f, 0f, 1f, 1f, 1f);
        second.add(0f, 0f, 0f, 0f, 0f, 1f, 1f, 1f);
        set.own(6L);
        second.add(0f, 0f, 0f, 0f, 0f, 1f, 1f, 1f);
        set.own(Outlines.NONE);
        int v = SpriteGeometry.VERTEX_FLOATS;
        check(first.spans == 1 && first.spanKey[0] == 5L && first.spanFrom[0] == v && first.spanTo[0] == 2 * v, "a thing owns what it drew in one mesh, and not what was drawn before it was owned");
        check(second.spans == 2 && second.spanKey[0] == 5L && second.spanFrom[0] == 0 && second.spanTo[0] == 2 * v
                && second.spanKey[1] == 6L && second.spanFrom[1] == 2 * v && second.spanTo[1] == 3 * v, "and in another, each thing its own run");
        check(idle.spans == 0, "and a mesh nothing drew in owns nothing");
    }

    private static void eachStoreyOfABuildingHasMeshesOfItsOwn() {
        SpriteGeometry.MeshSet set = new SpriteGeometry.MeshSet();
        set.storey(7L, 3);
        SpriteGeometry.Mesh third = set.get(11);
        set.storey(7L, 4);
        SpriteGeometry.Mesh fourth = set.get(11);
        set.storey(8L, 3);
        SpriteGeometry.Mesh another = set.get(11);
        set.storey(SpriteGeometry.NO_BUILDING, 5);
        SpriteGeometry.Mesh none = set.get(11);
        set.storey(SpriteGeometry.NO_BUILDING, 9);
        check(third != fourth && third != another && fourth != another, "a storey of a building, and the same storey of another, each have a mesh of their own");
        check(none == set.get(11) && none.level == 0 && none.building == SpriteGeometry.NO_BUILDING, "what is of no building's storey shares one mesh whatever the level");
        set.storey(7L, 3);
        check(set.get(11) == third && third.level == 3 && third.building == 7L, "and asking again for a storey gives its mesh back");
    }

    private static void aCornerKeepsWhatItHasOfALightTheGameHasNotGiven() {
        SpriteGeometry.Frame frame = new SpriteGeometry.Frame();
        frame.light(0.4f, 0.4f, 0.4f);
        check(frame.unlitAt(0.25f, 0.25f, 0.25f, 0.25f) == SpriteGeometry.AS_FACE, "a frame lit as one light is lit as its faces say");
        frame.unlitKind = WorldScene.ROOM_LIT;
        frame.cornerUnlit[0] = 0f;
        frame.cornerUnlit[1] = 0.5f;
        frame.cornerUnlit[2] = 1f;
        frame.cornerUnlit[3] = 0.5f;
        float coded = frame.unlitAt(0f, 0.5f, 0.5f, 0f);
        check(near(coded, WorldScene.ROOM_LIT * SpriteGeometry.UNLIT_KIND_STEP + 0.75f), "a vertex between corners has their shares in its own share, over the kind of light");
        check(near(frame.unlitAt(1f, 0f, 0f, 0f), WorldScene.ROOM_LIT * SpriteGeometry.UNLIT_KIND_STEP), "a corner of squares the game has lit has none of it");
        // What the picture makes of it: the unlit square counted as 1, then that share of the mean made this frame's light.
        float lit = 0.6f, room = 0.3f, shade = 0.7f;
        float corner = (lit + 1f) / 2f, share = WorldScene.Frame.unlitShare(lit, 1);
        check(near(corner * (1f + share * (room - 1f)), (lit + room) / 2f), "a corner where a lit square meets an unlit one is the mean of the two lights");
        check(near(shade * corner * (1f + share * (room - 1f)), shade * (lit + room) / 2f), "and a shade laid on the corner's light is laid on that mean");
        check(WorldScene.Frame.unlitShare(0.8f, 0) == 0f && WorldScene.Frame.unlitShare(0f, 2) == 1f, "a corner of lit squares has none of it, one of unlit squares is all of it");
        SpriteGeometry.Mesh mesh = LightSiteTests.constant(new SpriteGeometry.Mesh());
        mesh.unlit = coded;
        mesh.add(0f, 0f, 0f, 0f, 0f, 1f, 1f, 1f);
        mesh.unlit = SpriteGeometry.AS_FACE;
        mesh.add(0f, 0f, 0f, 0f, 0f, 1f, 1f, 1f);
        check(mesh.vertices[SpriteGeometry.UNLIT_AT] == coded && mesh.vertices[SpriteGeometry.VERTEX_FLOATS + SpriteGeometry.UNLIT_AT] == SpriteGeometry.AS_FACE,
                "each vertex carries what it was added with");
        // The day a room lets in runs across the square as the rest of its light does, and goes back with the corners.
        frame.cornerDay[0] = 0.8f;
        frame.cornerDay[1] = 0.4f;
        frame.cornerDay[2] = 0f;
        frame.cornerDay[3] = 0.4f;
        check(near(frame.dayAt(0.5f, 0.5f, 0f, 0f), 0.6f), "a vertex between corners has the mean of their day");
        float[] red = new float[4], green = new float[4], blue = new float[4], unlit = new float[SpriteGeometry.Frame.UNLIT_FLOATS];
        int site = LightSiteTests.sited(frame).site;
        frame.cornersInto(red, green, blue, unlit);
        frame.light(0.4f, 0.4f, 0.4f);
        check(frame.dayAt(1f, 0f, 0f, 0f) == 0f && frame.site == LightSites.NO_SITE, "a frame lit as one light has none of the day, and is of no site");
        frame.cornersFrom(red, green, blue, unlit);
        check(near(frame.dayAt(1f, 0f, 0f, 0f), 0.8f) && frame.unlitKind == WorldScene.ROOM_LIT && frame.site == site, "corners put back have their day, their kind and their site");
        SpriteGeometry.Mesh daylit = new SpriteGeometry.Mesh();
        daylit.litAt(frame, 1f, 0f, 1f, 1f, 1f);
        daylit.add(0f, 0f, 0f, 0f, 0f, 0.4f, 0.4f, 0.4f);
        daylit.litAsFace();
        daylit.lightStatic();
        daylit.add(0f, 0f, 0f, 0f, 0f, 1f, 1f, 1f);
        float[] daylight = LightSiteTests.lit(daylit);
        check(near(daylight[SpriteGeometry.DAY_AT], 0.4f) && daylight[SpriteGeometry.VERTEX_FLOATS + SpriteGeometry.DAY_AT] == 0f,
                "each vertex carries the day it was added with, and none once put back");
    }

    private static void litterShowsAsMuchAsItsCornersSay() {
        SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
        mesh.layers.lie(SpriteGeometry.LAYERS_UP, 3f);
        float[] light = {0.5f, 0.5f, 0.5f, 0.5f, 0.5f};
        byte red = (byte) (Litter.LEAF + Flora.SCARLET_LEAF);
        // The corners' light as the square's corners give it, which the frame holds: what a corner has of a light the game has not given, over its kind.
        SpriteGeometry.Frame square = new SpriteGeometry.Frame();
        square.light(0.5f, 0.5f, 0.5f);
        square.unlitKind = 2f;
        System.arraycopy(new float[] {3f, 3.5f, 4f, 3f}, 0, square.cornerUnlit, 0, 4);
        LightSiteTests.sited(square);
        Flora.addLitter(mesh, 4, new float[] {5f, 5.5f, 5.5f, 5f}, new float[] {6f, 6f, 6.5f, 6.5f}, new float[] {0f, 0.1f, 0.2f, 0.1f}, new float[] {1f, 0.25f, 0f, 0.5f},
                new float[] {0f, 0.5f, 1f, 0f}, red, light, light, light, new float[] {35f, 35.5f, 36f, 35f}, new float[4], square, new float[] {0f, 1f, 1f, 0f},
                new float[] {0f, 0f, 1f, 1f});
        check(mesh.triangles() == 2, "a piece of litter of four corners is two triangles");
        float[] f = LightSiteTests.lit(mesh);
        for (int at = 0; at < mesh.floats; at += SpriteGeometry.VERTEX_FLOATS) {
            float length = (float) Math.sqrt(f[at + 9] * f[at + 9] + f[at + 10] * f[at + 10] + f[at + 11] * f[at + 11]);
            check(near(length, 1f), "litter does not blow about");
            boolean east = near(f[at], 5.5f), south = near(f[at + 1], 6.5f);
            check(near(f[at + 3], Flora.LITTER_KIND_STEP * red + (east ? south ? 0f : 0.25f : south ? 0.5f : 1f)), "each corner carries the leaf it was given, over its kind");
            check(f[at + 11] > 0f, "and faces up");
            check(near(f[at + 4], east ? south ? 1f : 0.5f : 0f), "and the needles");
            check(near(f[at + 2], east ? south ? 0.2f : 0.1f : south ? 0.1f : 0f), "and lies on the ground there");
            check(f[at + 12] == 3f && f[at + 14] == SpriteGeometry.LAYERS_UP, "as many layers over it as it was laid by, which the picture makes room for");
            check(near(f[at + 8], Flora.LITTER * 32f), "and is marked as litter");
            check(near(f[at + SpriteGeometry.UNLIT_AT], east ? south ? 36f : 35.5f : 35f), "and carries what it has of a light the game has not given, corner by corner");
        }
        check(mesh.unlit == SpriteGeometry.AS_FACE, "litter leaves its mesh lit as its faces say for what is added next");
        SpriteGeometry.Mesh cut = new SpriteGeometry.Mesh();
        // Clockwise this time, as a cut along a kerb may give it: it still faces up.
        SpriteGeometry.Frame even = new SpriteGeometry.Frame();
        even.light(0.5f, 0.5f, 0.5f);
        Arrays.fill(even.cornerUnlit, 0f);
        LightSiteTests.sited(even);
        float[] across = {0f, 0f, 0.5f, 1f, 1f}, down = {0f, 1f, 1f, 0.4f, 0f};
        Flora.addLitter(cut, 5, across, down, new float[5], new float[5], new float[5], red, light, light, light, new float[5], new float[5], even, across, down);
        check(cut.triangles() == 3, "a piece of five corners is three triangles");
        for (int at = 0; at < cut.floats; at += SpriteGeometry.VERTEX_FLOATS) {
            check(near(cut.vertices[at + 11], 1f), "a flat piece faces straight up whichever way round its corners go");
        }
    }

    /** One triangle called "wedge": a wooden corner on the floor, a cloth one a metre up and a metal one to the side. */
    private static ByteBuffer packedWedge() {
        return packedWedges("wedge");
    }

    /**
     * The same three vertices under each of the names, one model after another. The whole one
     * is a triangle seen from both sides, so two that share their vertices, and the plain one
     * the one triangle. They are said to be a quarter of a metre apart.
     */
    private static ByteBuffer packedWedges(String... names) {
        ByteBuffer out = ByteBuffer.allocate(256 * names.length).order(ByteOrder.LITTLE_ENDIAN);
        out.put(new byte[] {'C', 'U', 'F', 'M'}).putInt(3).putInt(names.length);
        for (String name : names) {
            out.put((byte) name.length()).put(name.getBytes(StandardCharsets.US_ASCII));
            out.putFloat(-1f).putFloat(-2f).putFloat(0f).putFloat(1f).putFloat(2f).putFloat(1f);
            out.putFloat(0.25f);
            for (int triangles = 2; triangles >= 1; triangles--) {
                out.putInt(3).putInt(triangles);
                out.putFloat(-1f).putFloat(-2f).putFloat(0f).putFloat(0f).putFloat(-1f).putFloat(0f).put((byte) Models.WOOD).put((byte) 255);
                out.putFloat(0f).putFloat(2f).putFloat(1f).putFloat(0f).putFloat(0f).putFloat(1f).put((byte) Models.CLOTH).put((byte) 51);
                out.putFloat(1f).putFloat(0f).putFloat(0.5f).putFloat(1f).putFloat(0f).putFloat(0f).put((byte) Models.METAL).put((byte) 0);
                if (triangles == 2) {
                    out.putShort((short) 2).putShort((short) 1).putShort((short) 0);
                }
                out.putShort((short) 0).putShort((short) 1).putShort((short) 2);
            }
        }
        return out.flip();
    }

    private static InputStream gzipped(ByteBuffer plain) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream packed = new GZIPOutputStream(bytes)) {
            packed.write(plain.array(), 0, plain.limit());
        }
        return new ByteArrayInputStream(bytes.toByteArray());
    }

    private static Models.Model wedge() throws IOException {
        return Models.read(gzipped(packedWedge())).get("wedge");
    }

    private static void packedModelIsReadBack() throws IOException {
        Map<String, Models.Model> models = Models.read(gzipped(packedWedge()));
        check(models.size() == 1 && models.containsKey("wedge"), "the file's one model is read under its name");
        Models.Model wedge = models.get("wedge");
        check(wedge.triangles() == 2 && wedge.surface.length == 3, "it has its two triangles, and the vertices they share once");
        check(Arrays.equals(wedge.corners, new int[] {2, 1, 0, 0, 1, 2}), "a triangle is three of its vertices, in the order packed");
        check(wedge.plain.triangles() == 1 && wedge.plain.plain == null && Arrays.equals(wedge.plain.corners, new int[] {0, 1, 2}),
                "its plain one is read after it");
        check(near(wedge.apart, 0.25f) && near(wedge.plain.width(), 2f), "with how far apart the two are, and the plain one is said to be as big");
        check(near(wedge.width(), 2f) && near(wedge.depth(), 4f) && near(wedge.height(), 1f), "its bounds give its size");
        check(near(wedge.vertices[6], 0f) && near(wedge.vertices[7], 2f) && near(wedge.vertices[8], 1f), "the second vertex is where it was packed");
        check(near(wedge.vertices[11], 1f), "and looks up, as packed");
        check(wedge.surface[0] == Models.WOOD && wedge.surface[1] == Models.CLOTH && wedge.surface[2] == Models.METAL, "each vertex keeps its surface");
        check(wedge.first[Models.WOOD] == 0 && wedge.first[Models.DARK_WOOD] == 1 && wedge.first[Models.CLOTH] == 1 && wedge.first[Models.LINEN] == 2
                && wedge.first[Models.METAL] == 2 && wedge.first[Models.PAINT] == 3 && wedge.first[Models.SURFACES] == 3,
                "each surface's vertices are a run, an empty one for a surface the model has none of");
        check(near(wedge.reached[0], 1f) && near(wedge.reached[1], 0.2f) && near(wedge.reached[2], 0f), "and how much light reaches it, as a share");
    }

    private static void brokenModelFilesAreRefused() throws IOException {
        ByteBuffer otherFile = packedWedge();
        otherFile.put(0, (byte) 'X');
        refused(otherFile, "does not start with CUFM");
        ByteBuffer laterFormat = packedWedge();
        laterFormat.putInt(4, 4);
        refused(laterFormat, "format 4");
        ByteBuffer cutShort = packedWedge();
        cutShort.limit(cutShort.limit() - 10);
        refused(cutShort, "the file ends before that many");
        ByteBuffer unknownSurface = packedWedge();
        // The file ends with the plain one's last vertex, of metal, and its one triangle.
        int lastSurface = unknownSurface.limit() - 3 * Short.BYTES - 2;
        unknownSurface.put(lastSurface, (byte) Models.SURFACES);
        refused(unknownSurface, "surface " + Models.SURFACES);
        ByteBuffer shuffled = packedWedge();
        shuffled.put(lastSurface, (byte) Models.WOOD);
        refused(shuffled, "out of the order of their surfaces");
        ByteBuffer strayCorner = packedWedge();
        strayCorner.putShort(strayCorner.limit() - Short.BYTES, (short) 3);
        refused(strayCorner, "a triangle at vertex 3");
        ByteBuffer trailing = packedWedge();
        trailing.limit(trailing.limit() + 3);
        refused(trailing, "3 bytes follow the last model");
    }

    private static void refused(ByteBuffer plain, String why) throws IOException {
        try {
            Models.read(gzipped(plain));
        } catch (IOException e) {
            check(e.getMessage().contains(why), "a broken file of models is refused for what is wrong with it, got: " + e.getMessage());
            return;
        }
        throw new AssertionError("a file of models was read that should be refused: " + why);
    }

    private static void quarterTurnsCarryAModelsFrontRoundTheCompass() {
        float[] out = new float[2];
        // The map's x runs east and its y south. A model's front is its -y.
        float[][] fronts = {{0f, -1f}, {1f, 0f}, {0f, 1f}, {-1f, 0f}};
        for (int turns = 0; turns < 4; turns++) {
            Models.turn(turns, 0f, -1f, out);
            check(near(out[0], fronts[turns][0]) && near(out[1], fronts[turns][1]), "the front faces north, east, south and west in turn, at turn " + turns);
            // Seen from above the map, with north up, clockwise is from north to east. Whoever
            // stands in front of the piece looking at it has the model's +x on their right.
            float lookX = -out[0], lookY = -out[1];
            Models.turn(turns, 1f, 0f, out);
            check(near(out[0], -lookY) && near(out[1], lookX), "the model's +x is on the right of whoever faces its front, at turn " + turns);
            Models.turn(turns, 3f, 4f, out);
            check(near(out[0] * out[0] + out[1] * out[1], 25f), "a turn keeps lengths, at turn " + turns);
        }
        Models.turn(5, 0f, -1f, out);
        check(near(out[0], 1f) && near(out[1], 0f), "five quarter turns are one");
    }

    private static void modelsAreLaidOutOneAfterAnotherForTheGraphicsCard() throws IOException {
        Map<String, Models.Model> models = Models.read(gzipped(packedWedges("first", "second")));
        Models.Model first = models.get("first"), second = models.get("second");
        check(first.start == 0 && first.plain.start == 3 && second.start == 6 && second.plain.start == 9,
                "each model starts where the one before it ends, and its plain one after it");
        float[] buffer = Models.buffer(models.values());
        check(buffer.length == 12 * Models.BUFFER_FLOATS, "every vertex of every model is there");
        int[] corners = Models.corners(models.values());
        check(corners.length == 18 && second.from == 9 && second.plain.from == 15, "and every triangle, a model's from where it says");
        check(Arrays.equals(Arrays.copyOfRange(corners, 9, 18), new int[] {8, 7, 6, 6, 7, 8, 9, 10, 11}),
                "a triangle names its vertices by where they are among every model's");
        int cloth = (second.start + 1) * Models.BUFFER_FLOATS;
        check(near(buffer[cloth], 0f) && near(buffer[cloth + 1], 2f) && near(buffer[cloth + 2], 1f), "a vertex is where the model has it, not turned or moved");
        check(near(buffer[cloth + 3], 0f) && near(buffer[cloth + 4], 0f) && near(buffer[cloth + 5], 1f), "and looks the way the model has it look");
        check(near(buffer[cloth + 6], Models.CLOTH), "it says what it is made of");
        // The picture raises the light a vertex carries to the power 2.2, which leaves the fifth of it the vertex was packed with.
        check(near(buffer[cloth + 7], (float) Math.pow(0.2, 1.0 / 2.2)), "and how much of its square's light the model lets through to it");
        check(near(buffer[7], 1f) && near(buffer[2 * Models.BUFFER_FLOATS + 6], Models.METAL), "the first model's vertices are before it");
    }

    /** A wedge stood facing east at half size, its middle at (10.5, 20.5), on a floor 2.5 up, out of doors. Its cloth is dyed, and its metal from a second place. */
    private static Models.Instances stoodWedge(Models.Model wedge) {
        SpriteGeometry.Frame light = new SpriteGeometry.Frame();
        light.light(0.5f, 0.6f, 0.7f);
        light.open = 1f;
        LightSiteTests.sited(light);
        Models.Instances pieces = new Models.Instances();
        pieces.add(wedge, light, 10, 20, 10.5f, 20.5f, 2.5f, 1, 0.5f, 0.25f, 77, 1 << Models.CLOTH, 0.25f, 0.75f,
                1 << Models.METAL | 1 << Models.CLOTH, 0.3f, 0.4f);
        return pieces;
    }

    private static void pieceIsPackedAsThePictureIsToldIt() throws IOException {
        Map<String, Models.Model> models = Models.read(gzipped(packedWedges("first", "second")));
        Models.Instances pieces = stoodWedge(models.get("second"));
        check(pieces.count == 1 && pieces.triangles() == 2, "a piece is one record whatever its model holds");
        float[] f = pieces.floats;
        int[] whole = pieces.ints;
        check(whole[Models.Instances.FIRST] == 9 && whole[Models.Instances.COUNT] == 6, "it says which triangles of every model's are its model");
        check(whole[Models.Instances.PLAIN_FIRST] == 15 && whole[Models.Instances.PLAIN_COUNT] == 3, "and which are its plain one");
        // Stood at half size along the ground and a quarter up, so the greater of the two.
        check(near(f[Models.Instances.APART], 0.125f), "how far apart the two are is in tiles, as the piece is stood");
        float pixel = 2f / 1080f, least = 0.125f / (pixel * Models.Instances.SEEN_APART) + f[Models.Instances.BALL + 3];
        check(!pieces.plain(0, least - 0.01f, pixel), "a piece near enough for that to show is drawn whole");
        check(pieces.plain(0, least + 0.01f, pixel), "and from further off, where it does not, plain");
        check(!pieces.plain(0, -1f, pixel), "a piece the eye is inside of is drawn whole");
        check(whole[Models.Instances.TEXTURE] == 77, "and which texture dyes it");
        check(whole[Models.Instances.BUILT] == 0, "it is drawn as far as props are");
        pieces.built();
        check(whole[Models.Instances.BUILT] == 1, "and once said to be part of a building, as far as the buildings are");
        check(near(f[Models.Instances.PLACE], 10f) && near(f[Models.Instances.PLACE + 1], 20f), "it is lit by the square it was stood on");
        check(near(f[Models.Instances.PLACE + 2], 0.5f) && near(f[Models.Instances.PLACE + 3], 0.25f), "it keeps its size along the ground and its size up apart");
        check(near(f[Models.Instances.FOOT], 0.5f) && near(f[Models.Instances.FOOT + 1], 0.5f) && near(f[Models.Instances.FOOT + 2], 2.5f),
                "its origin is given from that square's corner, and its foot is on the floor");
        check(near(f[Models.Instances.SURFACES], 1f), "it is out of doors as its square is");
        check(f[Models.Instances.SURFACES + 1] == (1 << Models.CLOTH), "the dyed surfaces are a bit each");
        check(f[Models.Instances.SURFACES + 2] == (1 << Models.METAL), "a surface dyed from the first place is not also dyed from the second");
        check(near(f[Models.Instances.DYE], 0.25f) && near(f[Models.Instances.DYE + 1], 0.75f) && near(f[Models.Instances.DYE + 2], 0.3f)
                && near(f[Models.Instances.DYE + 3], 0.4f), "each dye looks at its own place on the sprite");
        check(Models.FIRST_DYED_MATERIAL - Models.FIRST_MATERIAL >= Models.SURFACES, "the dyed surfaces are numbered clear of the plain ones");
        check((1 << Models.SURFACES) - 1 < 1 << 24, "every set of surfaces is a whole number a float holds exactly");

        pieces.add(models.get("first"), LightSiteTests.sited(new SpriteGeometry.Frame()), 3, 4, 3.5f, 4.5f, 0f, 0, 1f, 1f, 0, 0, 0f, 0f, 0, 0f, 0f);
        for (int i = 0; i < 20; i++) {
            pieces.add(models.get("second"), LightSiteTests.sited(new SpriteGeometry.Frame()), i, 0, i + 0.5f, 0.5f, 0f, i, 1f, 1f, 0, 0, 0f, 0f, 0, 0f, 0f);
        }
        f = pieces.floats;
        whole = pieces.ints;
        check(pieces.count == 22 && pieces.triangles() == 44, "pieces are kept however many there are");
        check(near(f[Models.Instances.PLACE], 10f) && whole[Models.Instances.TEXTURE] == 77, "and the first is as it was");
        check(whole[Models.Instances.INTS + Models.Instances.FIRST] == 0 && whole[Models.Instances.INTS + Models.Instances.TEXTURE] == 0,
                "a piece that takes no dye names no texture");
        check(near(f[21 * Models.Instances.FLOATS + Models.Instances.PLACE], 19f) && whole[21 * Models.Instances.INTS + Models.Instances.FIRST] == 9,
                "the last is where the last was put");
        check(whole[Models.Instances.BUILT] == 1 && whole[Models.Instances.INTS + Models.Instances.BUILT] == 0 && whole[21 * Models.Instances.INTS + Models.Instances.BUILT] == 0,
                "the first is still part of a building, and none stood after it is");
        pieces.clear();
        check(pieces.count == 0 && pieces.triangles() == 0, "a chunk built again starts with none");
    }

    /**
     * What a stood vertex is held to, bit for bit: the model's, turned, then made the size it
     * is told along the ground and up, then moved to where the model stands.
     */
    private static void pieceStandsWhereTheModelTurnedScaledAndMovedIs() throws IOException {
        Models.Model wedge = wedge();
        SpriteGeometry.Frame light = LightSiteTests.sited(new SpriteGeometry.Frame());
        float[] turned = new float[2], stood = new float[3], rows = new float[4];
        float[][] sizes = {{1f, 1f}, {0.5f, 0.5f}, {0.97f, 1.4f}, {2f, 0.2f}};
        for (int turns = 0; turns < 4; turns++) {
            for (float[] size : sizes) {
                int tileX = 10712, tileY = 9604;
                float centreX = tileX + 1.5f, centreY = tileY + 0.31f, baseUp = 2.5f;
                Models.Instances pieces = new Models.Instances();
                pieces.add(wedge, light, tileX, tileY, centreX, centreY, baseUp, turns, size[0], size[1], 0, 0, 0f, 0f, 0, 0f, 0f);
                String when = " at turn " + turns + " and size " + size[0] + " by " + size[1];
                for (int at = 0; at < wedge.vertices.length; at += Models.VERTEX_FLOATS) {
                    float[] v = wedge.vertices;
                    Models.turn(turns, v[at], v[at + 1], turned);
                    float overX = centreX - tileX + turned[0] * size[0], overY = centreY - tileY + turned[1] * size[0];
                    pieces.stand(0, v[at], v[at + 1], v[at + 2], stood, 0);
                    check(stood[0] == tileX + overX && stood[1] == tileY + overY && stood[2] == baseUp + v[at + 2] * size[1],
                            "a vertex stands where it was written before," + when);
                    // The way a vertex looks is turned with the model and nothing else.
                    Models.turn(turns, v[at + 3], v[at + 4], turned);
                    System.arraycopy(pieces.floats, Models.Instances.TURN, rows, 0, 4);
                    check(rows[0] * v[at + 3] + rows[1] * v[at + 4] == turned[0] && rows[2] * v[at + 3] + rows[3] * v[at + 4] == turned[1],
                            "and looks the way it did," + when);
                }
                // The picture's programs are told the turn and the kind of unlit light as one number, and work both back out as here.
                // The kind plus 1 is 0 for a piece lit as its openness says, and up to 4.
                System.arraycopy(pieces.floats, Models.Instances.TURN, rows, 0, 4);
                for (int kindPlusOne = 0; kindPlusOne <= 4; kindPlusOne++) {
                    pieces.floats[Models.Instances.UNLIT + 4] = kindPlusOne;
                    float told = Models.Instances.turnAndUnlit(pieces.floats, 0);
                    float kind = (float) Math.floor((told + 0.5f) / 8f), first = told - 8f * kind - 2f;
                    float rowX = Math.abs(first) < 1.5f ? first : 0f, rowY = Math.abs(first) < 1.5f ? 0f : 0.5f * first;
                    check(rows[0] == rowX && rows[1] == rowY && rows[2] == rowY && rows[3] == -rowX && kind == kindPlusOne,
                            "and its turn and unlit kind " + kindPlusOne + " come back out of the one number the picture is told," + when);
                }
                pieces.floats[Models.Instances.UNLIT + 4] = 0f;
            }
        }
        Models.Instances east = stoodWedge(wedge);
        // The model's (-1, -2, 0) faces east: its -y is the map's +x, its +x the map's -y.
        east.stand(0, -1f, -2f, 0f, stood, 0);
        check(near(stood[0], 11.5f) && near(stood[1], 21f) && near(stood[2], 2.5f), "a vertex is turned, scaled and moved to where the model stands");
        east.stand(0, 0f, 2f, 1f, stood, 0);
        check(near(stood[0], 9.5f) && near(stood[1], 20.5f) && near(stood[2], 2.75f), "and is as high as the model is told to be, whatever its size along the ground");
    }

    private static void pieceCarriesTheLightOfItsSquaresCorners() throws IOException {
        SpriteGeometry.Frame light = new SpriteGeometry.Frame();
        // The square's four corners, (0, 0), (1, 0), (1, 1) then (0, 1), each a light of its own.
        float[][] corners = {{0.1f, 0.5f, 0.9f, 0.3f}, {0.2f, 0.4f, 0.6f, 0.8f}, {1f, 0f, 0.5f, 0.25f}};
        System.arraycopy(corners[0], 0, light.cornerRed, 0, 4);
        System.arraycopy(corners[1], 0, light.cornerGreen, 0, 4);
        System.arraycopy(corners[2], 0, light.cornerBlue, 0, 4);
        LightSiteTests.sited(light);
        Models.Instances pieces = new Models.Instances();
        pieces.add(wedge(), light, 0, 0, 0.5f, 0.5f, 0f, 0, 0.2f, 0.2f, 0, 0, 0f, 0f, 0, 0f, 0f);
        float[] f = pieces.floats;
        float[][] places = {{0f, 0f}, {1f, 0f}, {1f, 1f}, {0f, 1f}, {0.7f, 0.1f}, {0.5f, 0.9f}};
        for (float[] place : places) {
            float a = place[0], b = place[1];
            float[] weights = {(1f - a) * (1f - b), a * (1f - b), a * b, (1f - a) * b};
            for (int colour = 0; colour < 3; colour++) {
                float want = 0f;
                for (int corner = 0; corner < 4; corner++) {
                    want += weights[corner] * corners[colour][corner];
                }
                int at = Models.Instances.LIGHT + colour;
                // The sum the picture does for a vertex that far along and down its square.
                float got = f[at] + a * f[at + 3] + b * f[at + 6] + a * b * f[at + 9];
                check(near(got, want), "a place over the square takes of each corner's light by how near that corner it is, at " + a + ", " + b);
            }
        }
        check(f[Models.Instances.SPAN] == 1f && f[Models.Instances.SPAN + 1] == 1f, "a piece is lit across its one square unless told otherwise");
        // A bed over two squares along x, whose light is the block's at its outer corners.
        pieces.add(wedge(), light, 0, 0, 1f, 0.5f, 0f, 0, 0.2f, 0.2f, 0, 0, 0f, 0f, 0, 0f, 0f);
        pieces.span(2, 1);
        f = pieces.floats;
        int at = Models.Instances.FLOATS;
        check(f[at + Models.Instances.SPAN] == 2f && f[at + Models.Instances.SPAN + 1] == 1f, "a piece over a block of squares carries how many along each way");
        check(f[Models.Instances.LAMP] == 0f && f[at + Models.Instances.LAMP] == 0f, "a piece is no switched lamp unless told it is");
        pieces.add(wedge(), light, 0, 0, 0.5f, 0.5f, 0f, 0, 0.2f, 0.2f, 0, 0, 0f, 0f, 0, 0f, 0f);
        pieces.lamp(false);
        pieces.add(wedge(), light, 0, 0, 0.5f, 0.5f, 0f, 0, 0.2f, 0.2f, 0, 0, 0f, 0f, 0, 0f, 0f);
        pieces.lamp(true);
        f = pieces.floats;
        check(f[2 * Models.Instances.FLOATS + Models.Instances.LAMP] == 1f && f[3 * Models.Instances.FLOATS + Models.Instances.LAMP] == 2f,
                "a switched lamp carries whether it burns, which its shade glows by, whatever light the game gives its square");
    }

    private static void blockIsLitAtItsOuterCorners() {
        int span = WorldScene.LIGHT_SPAN, size = span * span;
        float[] red = new float[size], green = new float[size], blue = new float[size], day = new float[size];
        byte[] open = new byte[size], unseen = new byte[size];
        // Red rises along x and green along y, a tenth a square of the grid, which has a square of the next chunk round the chunk.
        for (int at = 0; at < size; at++) {
            red[at] = at / span * 0.1f;
            green[at] = at % span * 0.1f;
            blue[at] = 0.5f;
        }
        // A bed on the chunk's squares (2, 3) and (3, 3), built from the first.
        int own = 3 * span + 4;
        SpriteGeometry.Frame block = new SpriteGeometry.Frame();
        check(WorldScene.Frame.blockLights(red, green, blue, open, unseen, day, 2, 3, 3, 3, own, WorldScene.OWN_LIGHT, block), "a block lit alike is lit as one");
        // Each corner is the mean of the four squares round it: the first along x is between the grid's 2 and 3, the far one between 4 and 5.
        check(near(block.cornerRed[0], 0.25f) && near(block.cornerRed[1], 0.45f) && near(block.cornerRed[2], 0.45f) && near(block.cornerRed[3], 0.25f),
                "the block's near corners take the light of its first square's near edge, its far ones its last square's far edge");
        check(near(block.cornerGreen[0], 0.35f) && near(block.cornerGreen[1], 0.35f) && near(block.cornerGreen[2], 0.45f) && near(block.cornerGreen[3], 0.45f),
                "and across the bed its one square deep");
        SpriteGeometry.Frame square = new SpriteGeometry.Frame();
        WorldScene.Frame.cornerLight(red, green, blue, open, unseen, day, 3, 3, own, WorldScene.OWN_LIGHT, 1, square);
        check(near(square.cornerRed[1], block.cornerRed[1]), "the far corner is the one the far square has there");
        open[4 * span + 4] = 1;
        check(!WorldScene.Frame.blockLights(red, green, blue, open, unseen, day, 2, 3, 3, 3, own, WorldScene.OWN_LIGHT, block),
                "a block with a square out of doors where the first is roofed is not lit as one");
        open[4 * span + 4] = 0;
        unseen[4 * span + 4] = WorldScene.LAMP_LIT;
        check(!WorldScene.Frame.blockLights(red, green, blue, open, unseen, day, 2, 3, 3, 3, own, WorldScene.ROOM_LIT, block),
                "nor one with a square lit by another kind of light the game has not given");
    }

    private static void pieceIsHeldByItsBall() throws IOException {
        Models.Model wedge = wedge();
        SpriteGeometry.Frame light = LightSiteTests.sited(new SpriteGeometry.Frame());
        float[] stood = new float[3];
        for (int turns = 0; turns < 4; turns++) {
            Models.Instances pieces = new Models.Instances();
            pieces.add(wedge, light, 5, 7, 5.2f, 7.9f, 1f, turns, 0.6f, 1.7f, 0, 0, 0f, 0f, 0, 0f, 0f);
            float[] f = pieces.floats;
            int ball = Models.Instances.BALL;
            for (int corner = 0; corner < 8; corner++) {
                pieces.stand(0, (corner & 1) == 0 ? wedge.minX : wedge.maxX, (corner & 2) == 0 ? wedge.minY : wedge.maxY,
                        (corner & 4) == 0 ? wedge.minZ : wedge.maxZ, stood, 0);
                float away = (float) Math.sqrt((stood[0] - f[ball]) * (stood[0] - f[ball]) + (stood[1] - f[ball + 1]) * (stood[1] - f[ball + 1])
                        + (stood[2] - f[ball + 2]) * (stood[2] - f[ball + 2]));
                check(away <= f[ball + 3] + 1e-4f, "every corner of the piece is inside the ball it is left out of the picture by, at turn " + turns);
                check(away >= f[ball + 3] - 1e-4f, "and the ball is no bigger than that takes");
            }
        }
    }

    /**
     * A sprite at twice the game's first size whose trimmed rectangle is what a rectangle on a
     * wall of its square paints: from 0.2 to 0.7 along the wall, 0.3 to 0.6 of a level up.
     */
    private static SpriteGeometry.Frame paintedOn(int wall) {
        SpriteGeometry.Frame frame = new SpriteGeometry.Frame();
        frame.scale = 2f;
        frame.originU = 64f;
        frame.originV = 192f;
        float left = Float.MAX_VALUE, right = -Float.MAX_VALUE, top = Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
        for (float along : new float[] {0.2f, 0.7f}) {
            for (float high : new float[] {0.3f, 0.6f}) {
                float u = SpriteGeometry.frameU(frame, WallHung.a(wall, along), WallHung.b(wall, along));
                float v = SpriteGeometry.frameV(frame, WallHung.a(wall, along), WallHung.b(wall, along), high);
                left = Math.min(left, u);
                right = Math.max(right, u);
                top = Math.min(top, v);
                bottom = Math.max(bottom, v);
            }
        }
        // The outermost half texel each way is the sprite's soft edge.
        frame.left = left - 0.5f;
        frame.top = top - 0.5f;
        frame.width = right - left + 1f;
        frame.height = bottom - top + 1f;
        frame.uStart = 0.25f;
        frame.uEnd = 0.5f;
        frame.vStart = 0.5f;
        frame.vEnd = 0.75f;
        return frame;
    }

    private static void paintingOnAWallIsFoundWhereItHangs() {
        float[] at = new float[4];
        for (int wall : new int[] {WallHung.NORTH, WallHung.WEST, WallHung.SOUTH, WallHung.EAST}) {
            check(WallHung.painted(paintedOn(wall), wall, at), "a rectangle painted on wall " + wall + " is something hung there");
            check(near(at[WallHung.FROM], 0.2f) && near(at[WallHung.TO], 0.7f), "it is found where along wall " + wall + " it is, from "
                    + at[WallHung.FROM] + " to " + at[WallHung.TO]);
            check(near(at[WallHung.BOTTOM], 0.3f) && near(at[WallHung.TOP], 0.6f), "and how high up wall " + wall + ", from "
                    + at[WallHung.BOTTOM] + " to " + at[WallHung.TOP]);
        }
        check(near(WallHung.a(WallHung.NORTH, 0.3f), 0.3f) && near(WallHung.b(WallHung.NORTH, 0.3f), 0f), "the north wall runs along the square's first edge");
        check(near(WallHung.a(WallHung.EAST, 0.3f), 1f) && near(WallHung.b(WallHung.EAST, 0.3f), 0.3f), "the east wall runs down its far edge");
    }

    private static void spriteDrawnForAnotherWallIsNoPainting() {
        float[] at = new float[4];
        // The same painting, taken for one on the wall across the square: it comes out off that wall's end.
        check(!WallHung.painted(paintedOn(WallHung.NORTH), WallHung.WEST, at), "a north wall's picture is not on the west wall");
        check(!WallHung.painted(paintedOn(WallHung.WEST), WallHung.NORTH, at), "nor a west wall's on the north");
        SpriteGeometry.Frame speck = paintedOn(WallHung.NORTH);
        speck.width = 3f;
        check(!WallHung.painted(speck, WallHung.NORTH, at), "a sliver of paint is nothing hung on a wall");
    }

    private static void pictureLiesOverItsFrameAsTheSpritePaintsIt() throws IOException {
        for (int wall : new int[] {WallHung.NORTH, WallHung.WEST}) {
            SpriteGeometry.Frame frame = paintedOn(wall);
            float[] at = new float[4], shows = new float[6], way = new float[2];
            check(WallHung.painted(frame, wall, at), "the picture is found");
            // A model half a metre wide and a metre high, hung to fill what was found, facing into the square.
            int turns = wall == WallHung.NORTH ? 2 : 1;
            float along = (at[WallHung.FROM] + at[WallHung.TO]) / 2f, scale = (at[WallHung.TO] - at[WallHung.FROM]) / 0.5f;
            float up = at[WallHung.TOP] - at[WallHung.BOTTOM];
            Models.turn(turns, 1f, 0f, way);
            WallHung.shows(frame, WallHung.a(wall, along), WallHung.b(wall, along), at[WallHung.BOTTOM], way[0] * scale, way[1] * scale, up, shows);
            // Each corner of the model's face shows what the sprite paints at that corner of the rectangle on the wall.
            for (float x : new float[] {-0.25f, 0.25f}) {
                for (float z : new float[] {0f, 1f}) {
                    float where = along + (way[0] + way[1]) * x * scale, high = at[WallHung.BOTTOM] + z * up;
                    float u = SpriteGeometry.frameU(frame, WallHung.a(wall, where), WallHung.b(wall, where));
                    float v = SpriteGeometry.frameV(frame, WallHung.a(wall, where), WallHung.b(wall, where), high);
                    float wantU = frame.uStart + (u - frame.left) / frame.width * (frame.uEnd - frame.uStart);
                    float wantV = frame.vStart + (v - frame.top) / frame.height * (frame.vEnd - frame.vStart);
                    check(near(shows[0] + x * shows[2] + z * shows[4], wantU) && near(shows[1] + x * shows[3] + z * shows[5], wantV),
                            "the corner " + x + ", " + z + " of a picture on wall " + wall + " shows the sprite's own corner");
                    check(wantU >= frame.uStart && wantU <= frame.uEnd && wantV >= frame.vStart && wantV <= frame.vEnd, "which is inside the sprite");
                }
            }
            // Seen from inside the square, what is on the right of the picture is on the right of the sprite, on either wall.
            check(shows[2] > 0f, "the picture is not mirrored on wall " + wall);
            check(shows[5] < 0f, "and its top is the sprite's top");
        }
        Models.Instances pieces = stoodWedge(wedge());
        pieces.picture(new float[] {0.1f, 0.2f, 0.3f, 0.4f, 0f, 0.6f});
        float[] f = pieces.floats;
        check(near(f[Models.Instances.DYE], 0.1f) && near(f[Models.Instances.DYE + 1], 0.2f), "a picture's origin is where its piece's first colour was taken");
        check(near(f[Models.Instances.PICTURE], 0.3f) && near(f[Models.Instances.PICTURE + 1], 0.4f) && near(f[Models.Instances.PICTURE + 2], 0f)
                && near(f[Models.Instances.PICTURE + 3], 0.6f), "and how it lies over the model goes with the piece");
        pieces.add(wedge(), LightSiteTests.sited(new SpriteGeometry.Frame()), 3, 4, 3.5f, 4.5f, 0f, 0, 1f, 1f, 0, 0, 0f, 0f, 0, 0f, 0f);
        check(near(pieces.floats[Models.Instances.FLOATS + Models.Instances.PICTURE + 3], 0f), "a piece with no picture has none left over from another");
    }

    private static void frameIsChosenByThePicturesShape() {
        check(WallHung.frameFor(0.6f / 0.9f) == 0 && WallHung.frameFor(1f) == 1 && WallHung.frameFor(0.9f / 0.6f) == 2, "each frame is chosen for a picture of its own shape");
        check(WallHung.frameFor(0.3f) == 0 && WallHung.frameFor(4f) == 2, "and the nearest for one of no frame's shape");
        Models.Model tall = Models.get("frame_tall"), wide = Models.get("frame_wide");
        check(tall.height() > tall.width() && wide.width() > wide.height(), "the tall frame is the tall one");
        check(tall.first[Models.PANE + 1] > tall.first[Models.PANE], "a frame holds a pane");
    }

    private static void jarHoldsEveryModelStoodOnTheFloor() {
        String[] names = {"double_bed", "single_bed", "wardrobe", "dining_chair", "small_table", "sofa", "armchair", "bedside_cabinet", "dresser", "desk",
                "office_chair", "counter", "counter_sink", "counter_corner", "wall_cupboard", "wall_cupboard_corner", "fridge", "oven", "bookcase", "locker",
                "tv", "tv_wide", "tv_console", "lit_screen", "table_lamp", "toilet", "bath", "washing_machine", "front_loader", "wheelie_bin", "litter_bin", "mailbox", "postbox", "park_bench",
                "picnic_table", "crate", "barrel", "frame_tall", "frame_square", "frame_wide", "canvas", "wall_clock", "table_2", "table_3", "table_4",
                "narrow_table", "low_table", "low_table_2", "round_table", "office_desk", "shop_counter", "low_shelves", "wall_shelf", "wall_shelves",
                "metal_rack", "store_shelves", "plastic_chair", "garden_chair", "patio_table", "folding_chair", "booth", "stool", "vending_machine", "arcade_machine", "dumpster_sloped", "dumpster_domed",
                "radio", "microwave", "dishwasher", "ice_chest", "register", "counter_rack", "open_counter", "deposit_boxes", "shower", "shower_head", "kettle_barbecue", "gas_barbecue",
                "mini_fridge", "large_fridge", "glass_fridge", "glass_cooler",
                "pool_table"};
        for (String name : names) {
            Models.Model model = Models.get(name);
            // A length of canvas is a bare slab. Everything else has parts.
            check((model.triangles() > 100 || name.equals("canvas")) && model.triangles() <= 6000,
                    name + " is a model of a size to draw, at " + model.triangles() + " triangles");
            check(model.plain.triangles() < model.triangles(), name + " has a plain model of fewer triangles: " + model.plain.triangles());
            check(model.apart < 0.02f, name + "'s plain model is nowhere far from it: " + model.apart);
            check(near(model.minZ, 0f), name + " stands on the floor");
            if (name.startsWith("shower")) {
                // Built on its square, the wall at its back.
                check(model.minX >= -0.5f && model.maxX <= 0.5f && model.minY >= -0.5f && model.maxY <= 0.5f, name + " lies inside the square it stands on");
                check(model.maxY > 0.4f, name + " reaches the wall behind it");
            } else if (name.endsWith("_corner")) {
                // The corner of a run fills a square and is built round the middle of that square.
                check(model.minX >= -0.5f && model.maxX <= 0.5f && model.minY >= -0.5f && model.maxY <= 0.5f, name + " lies inside the square it fills");
                check(near(model.maxX, 0.5f) && near(model.minY, -0.5f), name + " reaches the two edges of its square that the run goes on from");
            } else {
                check(Math.abs(model.minX + model.maxX) < 1e-3f && Math.abs(model.minY + model.maxY) < 1e-3f, name + " has its origin at the middle of its footprint");
            }
            float least = 1f;
            for (int at = 0; at < model.vertices.length; at += Models.VERTEX_FLOATS) {
                float[] v = model.vertices;
                float length = (float) Math.sqrt(v[at + 3] * v[at + 3] + v[at + 4] * v[at + 4] + v[at + 5] * v[at + 5]);
                // The picture reads a longer normal as a plant that moves with the wind.
                check(Math.abs(length - 1f) < 1e-3f, name + " has unit normals, and one is " + length);
                check(v[at] >= model.minX - 1e-4f && v[at] <= model.maxX + 1e-4f && v[at + 2] <= model.maxZ + 1e-4f, name + " lies inside its bounds");
                least = Math.min(least, model.reached[at / Models.VERTEX_FLOATS]);
            }
            check(least >= 0.29f, name + " is nowhere left with less light than the darkest joint keeps, and has " + least);
        }
    }

    private static void wallTintSurvivesItsPacking() {
        float[] tint = new float[4];
        WallSides.tint(0, tint);
        check(tint[0] == 0f && tint[1] == 0f && tint[2] == 0f && tint[3] == 0f, "no key is no tint, which the picture reads as the sprite's own colour");
        float step = 0.5f / 15f + 1e-4f;
        for (float[] colour : new float[][] {{0.8f, 0.42f, 0.13f}, {1f, 1f, 1f}, {0.03f, 0.5f, 0.97f}}) {
            for (int how : new int[] {WallSides.FLAT, WallSides.SIDING}) {
                int key = WallSides.key(colour[0], colour[1], colour[2], how);
                check(key != 0, "a colour's key is never the key that means none");
                WallSides.tint(key, tint);
                check(Math.abs(tint[0] - colour[0]) <= step && Math.abs(tint[1] - colour[1]) <= step && Math.abs(tint[2] - colour[2]) <= step,
                        "the colour comes back to within half a step of sixteen");
                check(tint[3] == how, "and so does how it is painted");
                check(WallSides.key(tint[0], tint[1], tint[2], how) == key, "what came back packs to itself");
            }
        }
        check(WallSides.key(0f, 0f, 0f, WallSides.FLAT) != 0, "black paint is still a tint");
        check(WallSides.multiplied(1f, 1f, 1f) == 0, "a white tint leaves the sprite as it is, under no key");
        int tinted = WallSides.multiplied(0.69f, 0.82f, 0.13f);
        WallSides.tint(tinted, tint);
        check(Math.abs(tint[0] - 0.69f) <= 0.5f / 255f && Math.abs(tint[1] - 0.82f) <= 0.5f / 255f && Math.abs(tint[2] - 0.13f) <= 0.5f / 255f && tint[3] == -1f,
                "a sprite's tint comes back to a 255th, told as multiplying it");
        WallSides.joint(tinted, tint);
        check(tint[0] == 0f && tint[1] == 0f && tint[2] == 0f, "and it has no joints");
        WallSides.tint(WallSides.STAIN, tint);
        check(tint[0] == 0f && tint[1] == 0f && tint[2] == 0f && tint[3] == 16f, "a stain is told as 16, which no way of painting is");
        WallSides.joint(WallSides.STAIN, tint);
        check(tint[0] == 0f && tint[1] == 0f && tint[2] == 0f, "and it has no joints");
        check(WallSides.multiplied(0f, 0f, 0f) != WallSides.STAIN && WallSides.multiplied(0f, 0f, 1f / 255f) != WallSides.STAIN,
                "no tint packs to a stain");
        WallSides.tint(WallSides.SLATS, tint);
        check(tint[0] == 0f && tint[1] == 0f && tint[2] == 0f && tint[3] == 17f, "a roller door's slats are told as 17, which no other way of painting is");
        WallSides.joint(WallSides.SLATS, tint);
        check(tint[0] == 0f && tint[1] == 0f && tint[2] == 0f, "and they have no joints");
        check(WallSides.SLATS != WallSides.STAIN && WallSides.multiplied(0f, 0f, 0f) != WallSides.SLATS && WallSides.multiplied(0f, 0f, 1f / 255f) != WallSides.SLATS
                && WallSides.multiplied(0f, 0f, 2f / 255f) != WallSides.SLATS, "no tint or stain packs to slats");
        int stones = WallSides.laid(0.4f, 0.5f, 0.6f, 0.8f, 0.7f, 0.6f, WallSides.TILED), mortared = WallSides.mortared(stones);
        float[] tiles = new float[4], plainJoint = new float[3];
        WallSides.tint(stones, tiles);
        WallSides.joint(stones, plainJoint);
        WallSides.tint(mortared, tint);
        check(tint[0] == tiles[0] && tint[1] == tiles[1] && tint[2] == tiles[2] && tint[3] == WallSides.MORTARED && tiles[3] == WallSides.TILED,
                "stones on a bed of mortar are told in their colour as MORTARED, tiles as TILED");
        WallSides.joint(mortared, tint);
        check(tint[0] == plainJoint[0] && tint[1] == plainJoint[1] && tint[2] == plainJoint[2] && plainJoint[0] > 0.7f, "and with their mortar's colour");
        check(mortared != stones && mortared != WallSides.STAIN && mortared != WallSides.SLATS, "stones on mortar are a key of their own");
        int floorGrime = WallSides.floorStain(0.2f, 0.3f, 0.4f);
        WallSides.tint(floorGrime, tint);
        check(Math.abs(tint[0] - 0.2f) < 0.003f && Math.abs(tint[1] - 0.3f) < 0.003f && Math.abs(tint[2] - 0.4f) < 0.003f && tint[3] == 18f,
                "grime over a floor is told in its colour as 18, which no other way of painting is");
        WallSides.joint(floorGrime, tint);
        check(tint[0] == 0f && tint[1] == 0f && tint[2] == 0f, "and it has no joints");
        check(WallSides.floorStained(floorGrime) && WallSides.floorStained(WallSides.floorStain(0f, 0f, 0f)), "a floor's grime is told as one whatever its colour");
        check(!WallSides.floorStained(WallSides.STAIN) && !WallSides.floorStained(WallSides.SLATS) && !WallSides.floorStained(mortared)
                && !WallSides.floorStained(WallSides.multiplied(0.2f, 0.3f, 0.4f)) && !WallSides.floorStained(stones) && !WallSides.floorStained(0),
                "and no other key is");
        check(WallSides.rollerDoor("walls_garage_01_48") && WallSides.rollerDoor("walls_garage_01_53") && WallSides.rollerDoor("walls_garage_01_16")
                && WallSides.rollerDoor("walls_garage_01_21") && WallSides.rollerDoor("walls_garage_02_0") && WallSides.rollerDoor("walls_garage_02_5")
                && WallSides.rollerDoor("industry_trucks_01_32") && WallSides.rollerDoor("industry_trucks_01_37"),
                "the grey and the green garage doors, the dark grey ones and the trucks' are roller doors");
        check(!WallSides.rollerDoor("walls_garage_01_24") && !WallSides.rollerDoor("walls_garage_01_29") && !WallSides.rollerDoor("walls_garage_01_56")
                && !WallSides.rollerDoor("walls_garage_01_61") && !WallSides.rollerDoor("walls_garage_02_8") && !WallSides.rollerDoor("walls_garage_02_13")
                && !WallSides.rollerDoor("industry_trucks_01_40") && !WallSides.rollerDoor("industry_trucks_01_45"),
                "open, each is the sprite eight on, the band of the rolled door over the opening, which has no slats to lay");
        check(!WallSides.rollerDoor("walls_garage_01_0") && !WallSides.rollerDoor("walls_garage_01_5") && !WallSides.rollerDoor("walls_garage_02_32")
                && !WallSides.rollerDoor("walls_garage_02_48") && !WallSides.rollerDoor("walls_garage_01_160")
                && !WallSides.rollerDoor(null), "the panelled doors and the doors with windows are not, nor is a name that only starts like one");
        check(WallBuilder.laysSlats(true, 0, true, "walls_garage_02_3"), "a shut dark grey roller door has its slats laid");
        check(!WallBuilder.laysSlats(false, 0, true, "walls_garage_02_3"), "without the mod's own textures a roller door is its sprite");
        check(!WallBuilder.laysSlats(true, 0, false, "walls_garage_01_48"), "a sprite of slats that is no garage door is its sprite");
        check(!WallBuilder.laysSlats(true, 1, true, "walls_garage_01_48"), "nor is one laid over another wall");
        check(!WallBuilder.laysSlats(true, 0, true, "walls_garage_02_11"), "an open door's band is its sprite");
        SpriteGeometry.MeshSet set = new SpriteGeometry.MeshSet();
        SpriteGeometry.Mesh slatted = set.get(7, WallSides.SLATS), squared = WallBuilder.standSquare(set, slatted, 9);
        check(squared.texture == 9 && squared.tint == WallSides.SLATS, "a roller door stands square with its slats");
        SpriteGeometry.Mesh plain = set.get(7);
        check(WallBuilder.standSquare(set, plain, 9) == set.get(9) && WallBuilder.standSquare(set, plain, 0) == plain, "a wall of its own sprite stands square where it can");
        SpriteGeometry.Mesh papered = set.get(7, WallSides.key(0.4f, 0.4f, 0.4f, WallSides.FLAT));
        check(WallBuilder.standSquare(set, papered, 9) == papered && WallBuilder.standSquare(set, set.get(7, WallSides.STAIN), 9).texture == 7,
                "one painted over, or a stain, does not");
        check(WallSides.key(0.4f, 0.4f, 0.4f, WallSides.FLAT) == WallSides.key(0.41f, 0.39f, 0.4f, WallSides.FLAT), "colours a hair apart share a key, and so a draw");
        check(WallSides.key(0.4f, 0.4f, 0.4f, WallSides.FLAT) != WallSides.key(0.4f, 0.4f, 0.4f, WallSides.SIDING), "paint and boards of one colour are two draws");
    }

    private static void meshesAreKeptByTextureAndTint() {
        SpriteGeometry.MeshSet meshes = new SpriteGeometry.MeshSet();
        SpriteGeometry.Mesh plain = meshes.get(7), tinted = meshes.get(7, 0x8421);
        check(plain != tinted && plain.tint == 0 && tinted.tint == 0x8421 && tinted.texture == 7, "one texture in two tints is two meshes");
        for (int texture = 1; texture < 200; texture++) {
            meshes.get(texture, texture % 3 == 0 ? 0x1111 * (texture % 5 + 1) : 0);
        }
        check(meshes.get(7) == plain && meshes.get(7, 0x8421) == tinted, "and each is found again after the table has grown");
    }

    private static void usualColourIsWhatMostOfTheSpriteIsPaintedIn() {
        int width = 8, height = 6;
        ByteBuffer pixels = ByteBuffer.allocate(width * height * 4);
        // A sheet of red, with the sprite on it from (2, 1) to before (7, 5): 20 pixels, of
        // which 12 are a pale blue, 4 a dark frame, 2 unpainted and 2 a little lighter blue.
        for (int i = 0; i < width * height; i++) {
            pixels.put(i * 4, (byte) 255).put(i * 4 + 3, (byte) 255);
        }
        int[][] kinds = {{100, 150, 200, 255}, {20, 20, 20, 255}, {255, 255, 255, 0}, {110, 160, 210, 255}};
        int[] counts = {12, 4, 2, 2};
        int kind = 0, used = 0;
        for (int y = 1; y < 5; y++) {
            for (int x = 2; x < 7; x++) {
                if (used == counts[kind]) {
                    kind++;
                    used = 0;
                }
                used++;
                for (int channel = 0; channel < 4; channel++) {
                    pixels.put((y * width + x) * 4 + channel, (byte) kinds[kind][channel]);
                }
            }
        }
        float[] colour = new float[4];
        check(WallSides.usualColour(pixels, width, 2, 1, 7, 5, colour), "a painted sprite has a colour");
        float red = (12 * 100 + 2 * 110) / (14 * 255f), green = (12 * 150 + 2 * 160) / (14 * 255f), blue = (12 * 200 + 2 * 210) / (14 * 255f);
        check(near(colour[0], red) && near(colour[1], green) && near(colour[2], blue),
                "it is the mean of the brightness most of it has: not the frame, the unpainted pixels or the sheet round it");
        check(near(colour[3], 0.299f * red + 0.587f * green + 0.114f * blue), "with the brightness of that colour");
        check(!WallSides.usualColour(pixels, width, 2, 1, 2, 5, colour), "a sprite of no width has none");
        for (int i = 0; i < width * height; i++) {
            pixels.put(i * 4 + 3, (byte) 0);
        }
        check(!WallSides.usualColour(pixels, width, 2, 1, 7, 5, colour), "nor has one with nothing painted");
        // Pieces that stand side by side in a run are a tile wide, so that they meet.
        for (String name : new String[] {"counter", "counter_sink", "wall_cupboard"}) {
            check(near(Models.get(name).width(), 1f), name + " is a metre wide");
        }
        check(near(Models.get("counter").depth(), Models.get("counter_sink").depth()), "a counter with a basin is as deep as one without, and stands where it would");
    }

    private static void fineSkinFileIsNamedAfterTheGamesTexture() {
        check("F_Hair_Braids.png".equals(FineSkins.Pack.relative(
                "C:\\Program Files (x86)\\Steam\\steamapps\\common\\ProjectZomboid\\media\\textures\\F_Hair_Braids.png")),
                "a texture straight under the game's folder is a file straight under the pack's");
        check("Body/MaleBody01.png".equals(FineSkins.Pack.relative("D:/Games/ProjectZomboid/media/textures/Body/MaleBody01.png")),
                "a texture in a folder is in the same folder of the pack");
        check("Body/Masks/Mask_Chest.PNG".equals(FineSkins.Pack.relative("C:\\pz\\MEDIA\\Textures\\Body/Masks\\Mask_Chest.PNG")),
                "either slash and any case of the game's folder, with the rest as the game spells it");
        check("Body/MaleBody01.png".equals(FineSkins.Pack.relative("media/textures/Body/MaleBody01.png")),
                "a name that starts at the game's folder");
        check("Clothes/Shirt.png".equals(FineSkins.Pack.relative("C:/pz/mods/Mine/media/textures/old/media/textures/Clothes/Shirt.png")),
                "the last folder of that name is the one the file is under");
        check(FineSkins.Pack.relative("SmartTexture") == null, "a composed texture has no file");
        check(FineSkins.Pack.relative(null) == null, "nor has a texture with no name");
        check(FineSkins.Pack.relative("C:/pz/multimedia/textures/Body/MaleBody01.png") == null, "a folder that only ends like the game's is not it");
        check(FineSkins.Pack.relative("C:/pz/media/textures/../../secret.png") == null, "a name that climbs out of the folder names nothing");
        check(FineSkins.Pack.relative("C:/pz/media/textures/Body//MaleBody01.png") == null, "nor does one with an empty piece");
        check("/skins/body/m_zedbody01_level2.jpg".equals(FineSkins.Jar.resource("Body/M_ZedBody01_Level2.PNG")),
                "the mod's own skin for one of the game's is under the same path in the jar, in small letters");
        check("/skins/shirtdecals/pizza.cut.png".equals(FineSkins.Jar.cut("/skins/shirtdecals/pizza.jpg")), "and what of a print shows is beside it");
        // A skin the jar lacks is no error to the mod, which then draws the game's own: only this says one has gone missing.
        for (String sex : new String[] {"M", "F"}) {
            for (int tone = 1; tone <= 4; tone++) {
                for (String state : new String[] {"", "_level1", "_level2", "_level3"}) {
                    String skin = FineSkins.Jar.resource("Body/" + sex + "_ZedBody0" + tone + state + ".png");
                    check(FineSkins.class.getResource(skin) != null, "the jar has the zombie skin " + skin);
                    check(FineSkins.class.getResource(FineSkins.Jar.cut(skin)) == null, "and nothing of the game's body model beside it, " + FineSkins.Jar.cut(skin));
                }
            }
        }
        check(FineSkins.Pack.relative("C:/pz/media/textures/D:secret.png") == null, "nor does one that names another drive");
        check(FineSkins.Pack.relative("C:/pz/media/textures/Body/skin.png:hidden.png") == null, "nor one that names a stream of a file");
        check(FineSkins.Pack.relative("C:/pz/media/textures/Body/MaleBody01.txt") == null, "only pictures are in the pack");
        check(FineSkins.Pack.relative("C:/pz/media/textures/.png") == null, "a picture has a name");
        check(FineSkins.Pack.folder("D:/pz-data").equals(Path.of("D:/pz-data","CameraUnlock", "skins")),
                "the pack is in the game's own Zomboid folder, wherever -cachedir puts it");
    }

    public static String resultAndArgument(String result, String argument) {
        return result + " from " + argument;
    }

    private static void hookBeforeAReturnGetsTheResultAndTheFirstArgument() throws Throwable {
        ClassDesc string = ConstantDescs.CD_String;
        MethodTypeDesc make = MethodTypeDesc.of(string, string);
        byte[] subject = ClassFile.of().build(ClassDesc.of("com.cameraunlock.zomboid.SubjectWithArgument"), type -> type
                .withFlags(ClassFile.ACC_PUBLIC)
                .withMethodBody(ConstantDescs.INIT_NAME, ConstantDescs.MTD_void, ClassFile.ACC_PUBLIC, code ->
                        code.aload(0).invokespecial(ConstantDescs.CD_Object, ConstantDescs.INIT_NAME, ConstantDescs.MTD_void).return_())
                .withMethodBody("make", make, ClassFile.ACC_PUBLIC, code -> code.ldc("made").areturn()));
        CallSite.Method within = new CallSite.Method("com/cameraunlock/zomboid/SubjectWithArgument", "make", "(Ljava/lang/String;)Ljava/lang/String;");
        CallSite.Method hook = new CallSite.Method("com/cameraunlock/zomboid/Tests", "resultAndArgument",
                "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;");
        byte[] hooked = CallSite.insertBeforeReturns(subject, within, code -> CallSite.passFirstArgument(code, hook));
        Class<?> defined = MethodHandles.lookup().defineClass(hooked);
        Object made = defined.getMethod("make", String.class).invoke(defined.getConstructor().newInstance(), "steps");
        check("made from steps".equals(made), "the hook is given what the method was about to return and the method's first argument, and its answer is returned");
    }

    private static int waysOut;

    public static void wayOut() {
        waysOut++;
    }

    private static void hookOnEveryWayOutRunsOnAThrowAndTheThrowGoesOn() throws Throwable {
        ClassDesc thrown = ClassDesc.of("java.lang.IllegalStateException");
        byte[] subject = ClassFile.of().build(ClassDesc.of("com.cameraunlock.zomboid.SubjectThatMayThrow"), type -> type
                .withFlags(ClassFile.ACC_PUBLIC)
                .withMethodBody("write", MethodTypeDesc.of(ConstantDescs.CD_void, ConstantDescs.CD_boolean), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code -> code
                        .iload(0)
                        .ifThen(java.lang.classfile.Opcode.IFNE, fails -> fails.new_(thrown).dup().invokespecial(thrown, ConstantDescs.INIT_NAME, ConstantDescs.MTD_void).athrow())
                        .return_()));
        CallSite.Method within = new CallSite.Method("com/cameraunlock/zomboid/SubjectThatMayThrow", "write", "(Z)V");
        CallSite.Method hook = new CallSite.Method("com/cameraunlock/zomboid/Tests", "wayOut", "()V");
        Method write = MethodHandles.lookup().defineClass(CallSite.insertOnEveryWayOut(subject, within, code -> CallSite.invokeStatic(code, hook)))
                .getMethod("write", boolean.class);
        waysOut = 0;
        write.invoke(null, false);
        check(waysOut == 1, "the hook runs once before a return, ran " + waysOut);
        Throwable out = null;
        try {
            write.invoke(null, true);
        } catch (java.lang.reflect.InvocationTargetException invoked) {
            out = invoked.getCause();
        }
        check(waysOut == 2, "the hook runs once as the method throws, ran " + (waysOut - 1));
        check(out instanceof IllegalStateException, "what the method threw is thrown on, got " + out);
    }

    private static void partsAreToldByTheirNames() {
        String media = "C:\\Games\\Leather Goods\\ProjectZomboid\\media\\textures\\";
        check(CharacterDraw.wearOf("skinned/hair/m_hair_picard", media + "F_Hair_White.png", false) == CharacterDraw.HAIR, "a head of hair is hair by its model's name");
        check(CharacterDraw.wearOf("Bob_Beard_Full", "SmartTexture", false) == CharacterDraw.HAIR, "a beard is hair");
        check(CharacterDraw.wearOf("FemaleBody", "SmartTexture", true) == CharacterDraw.BODY, "a character's composed skin is a body");
        check(CharacterDraw.wearOf("Skinned\\MaleBody", media + "Body\\M_ZedBody01.png", false) == CharacterDraw.BODY, "a body is a body by its name");
        check(CharacterDraw.wearOf("Bob_Jacket", media + "Clothes\\Jacket\\Jacket_Denim.png", false) == CharacterDraw.TWILL,
                "denim is twill, and the folder the game is installed in says nothing of it");
        check(CharacterDraw.wearOf("Kate_JacketLeather", "SmartTexture", false) == CharacterDraw.LEATHER, "leather is told by the model when the texture is composed");
        check(CharacterDraw.wearOf("Bob_Jumper", media + "Clothes\\Jumper\\Jumper_Roundneck.png", false) == CharacterDraw.KNIT, "a jumper is knitted");
        check(CharacterDraw.wearOf("Bob_JacketPadded", "SmartTexture", false) == CharacterDraw.WEAVE, "a padded jacket is cloth, not a pad");
        check(CharacterDraw.wearOf("Bob_Kneepad_L", "SmartTexture", false) == CharacterDraw.SLEEK, "a knee pad is hard and smooth");
        check(CharacterDraw.wearOf("Bob_Poncho", null, false) == CharacterDraw.WEAVE, "what nothing is known of is plain cloth");
    }

    private static void textureRunsDownAMeshTheSameEitherSideOfASeam() {
        // A square of four triangles round its middle, which the mesh holds twice. The
        // texture is laid on it upright, twice as wide as the square and half as high.
        float[] places = {0f, 0.5f, 0f, -1f, 1f, 0f, 1f, 1f, 0f, 1f, 0f, 0f, -1f, 0f, 0f, 0f, 0.5f, 0f};
        float[] uvs = new float[12];
        for (int vertex = 0; vertex < 6; vertex++) {
            uvs[vertex * 2] = places[vertex * 3] / 2f;
            uvs[vertex * 2 + 1] = (1f - places[vertex * 3 + 1]) * 2f;
        }
        int[] elements = {0, 1, 2, 0, 2, 3, 5, 3, 4, 5, 4, 1};
        float[] along = CharacterDraw.along(places, uvs, elements, 12);
        for (int vertex = 0; vertex < 6; vertex++) {
            check(near(along[vertex * 4], 0f) && near(along[vertex * 4 + 1], -1f) && near(along[vertex * 4 + 2], 0f), "the texture runs straight down the mesh at every vertex");
            check(along[vertex * 4 + 3] == (vertex == 0 || vertex == 5 ? 0f : 1f), "the middle is inside the mesh though it is held twice, and the corners are on its open edge");
        }
        float[] lay = CharacterDraw.laid(places, uvs, elements, 12);
        check(near(lay[0], 2f) && near(lay[1], 0.5f), "a whole width of the texture goes two units over the mesh and a whole height half a unit");
        float[] nowhere = CharacterDraw.laid(places, new float[12], elements, 12);
        check(nowhere[0] == 0f && nowhere[1] == 0f, "a mesh whose texture is laid nowhere has no lie");
        float[] unsaid = CharacterDraw.along(places, new float[12], elements, 12);
        check(unsaid[0] == 0f && unsaid[1] == 0f && unsaid[2] == 0f, "and its texture runs no way");
    }

    private static void fringeThinsOutWithDistance() {
        check(CharacterDraw.fringe(CharacterDraw.HAIR, 1.3f) > CharacterDraw.fringe(CharacterDraw.HAIR, 4f), "hair near the eye has more layers of fringe than hair further off");
        check(CharacterDraw.fringe(CharacterDraw.HAIR, 4f) > 0 && CharacterDraw.fringe(CharacterDraw.HAIR, 9f) == 0, "and far off it has none");
        check(CharacterDraw.fringe(CharacterDraw.KNIT, 1f) == 0, "nothing but hair has a fringe");
    }

    private static void smoothNormalsAgreeAcrossASeam() {
        // A ridge with a wing down either side. The mesh holds the ridge's two ends twice,
        // once for each wing, and lists the wings' corners opposite ways round.
        float h = (float) Math.sqrt(0.5);
        float[] places = {0f, 1f, 0f, 0f, 1f, 1f, -1f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 0f, 0f, 5f, 5f, 5f};
        float[] normals = {-h, h, 0f, -h, h, 0f, -h, h, 0f, h, h, 0f, h, h, 0f, h, h, 0f, 0f, 0f, 1f};
        float[] smooth = CharacterDraw.smoothNormals(places, normals, new int[] {0, 1, 2, 3, 4, 5}, 6);
        for (int ridge : new int[] {0, 1, 3, 4}) {
            check(near(smooth[ridge * 3], 0f) && near(smooth[ridge * 3 + 1], 1f) && near(smooth[ridge * 3 + 2], 0f),
                    "every copy of a vertex on the seam faces the way the two wings do between them");
        }
        check(near(smooth[6], -h) && near(smooth[7], h) && near(smooth[8], 0f), "a vertex of one face faces as the face does");
        check(near(smooth[15], h) && near(smooth[16], h) && near(smooth[17], 0f), "whichever way round the face's corners are listed");
        check(smooth[18] == 0f && smooth[19] == 0f && smooth[20] == 1f, "a vertex no triangle uses keeps its own normal");
    }

    private static final float[] PROJECTION = ViewCamera.projection((float) Math.tan(Math.toRadians(35)), 16f / 9f, 0.05f, 200f);

    /** Normalised device coordinates of a world point, or null when it is behind the eye. */
    private static float[] project(float[] view, float x, float y, float up) {
        float[] eye = multiply(view, new float[] {x, y, up, 1f});
        float[] clip = multiply(PROJECTION, eye);
        if (clip[3] <= 0f) {
            return null;
        }
        return new float[] {clip[0] / clip[3], clip[1] / clip[3], clip[2] / clip[3]};
    }

    private static float[] multiply(float[] m, float[] v) {
        float[] out = new float[4];
        for (int row = 0; row < 4; row++) {
            out[row] = m[row] * v[0] + m[4 + row] * v[1] + m[8 + row] * v[2] + m[12 + row] * v[3];
        }
        return out;
    }

    private static ViewCamera.Pose cleanPose(float x, float y, float up, float yaw, float pitch) {
        ViewCamera.Pose pose = new ViewCamera.Pose();
        ViewCamera.clean(pose, x, y, up, yaw, pitch);
        return pose;
    }

    private static float[] cleanView(float x, float y, float up, float yaw, float pitch) {
        return ViewCamera.view(cleanPose(x, y, up, yaw, pitch));
    }

    private static final float OVERHEAD_AWAY = 6000f, OVERHEAD_TAN = 12f / 6000f;

    private static void flightLeavesTheOverheadCameraAndLandsOnTheTrackedView() {
        float yawFrom = radians(-135), pitchFrom = radians(-30), yawTo = radians(100), pitchTo = radians(-10);
        ViewCamera.Pose overhead = cleanPose(0f, 0f, 0f, yawFrom, pitchFrom);
        float atX = 20f, atY = 30f, atUp = 0f;
        overhead.eyeX = atX - overhead.forwardX * OVERHEAD_AWAY;
        overhead.eyeY = atY - overhead.forwardY * OVERHEAD_AWAY;
        overhead.eyeUp = atUp - overhead.forwardUp * OVERHEAD_AWAY;
        ViewCamera.Pose clean = cleanPose(21f, 31f, 1.6f, yawTo, pitchTo);
        ViewCamera.Pose tracked = cleanPose(21.1f, 31f, 1.65f, yawTo, pitchTo);
        ViewCamera.turn(tracked, radians(25), radians(-8), radians(5), true);
        ViewCamera.Pose out = new ViewCamera.Pose();

        flight.cut(false);
        flight.camera(overhead, OVERHEAD_TAN, OVERHEAD_AWAY, yawFrom, pitchFrom, clean, tracked, yawTo, pitchTo, TAN_HALF_FOV, out);
        check(apart(out, overhead) < 1e-2f && turnedApart(out, overhead) < 1e-5f, "before it sets off the camera is the overhead one, whatever the head is doing");
        check(flight.tanHalfFieldOfView() == OVERHEAD_TAN && near(flight.away(), OVERHEAD_AWAY), "with its field of view and its distance");

        flight.cut(true);
        flight.camera(overhead, OVERHEAD_TAN, OVERHEAD_AWAY, yawFrom, pitchFrom, clean, tracked, yawTo, pitchTo, TAN_HALF_FOV, out);
        check(apart(out, tracked) < 1e-4f && turnedApart(out, tracked) < 1e-5f, "landed it is the tracked view, the head's turn and lean in it");
        check(flight.tanHalfFieldOfView() == TAN_HALF_FOV && flight.away() == 0f, "with the first-person field of view, at the eye");

        flight.cut(false);
        float wasAway = OVERHEAD_AWAY, wasTan = OVERHEAD_TAN;
        while (!flight.landed()) {
            flight.advance(true, Flight.SECONDS / 20f, false);
            flight.camera(overhead, OVERHEAD_TAN, OVERHEAD_AWAY, yawFrom, pitchFrom, clean, tracked, yawTo, pitchTo, TAN_HALF_FOV, out);
            check(near(out.rightX * out.rightX + out.rightY * out.rightY + out.rightUp * out.rightUp, 1f)
                    && near(out.upX * out.upX + out.upY * out.upY + out.upUp * out.upUp, 1f)
                    && near(out.forwardX * out.forwardX + out.forwardY * out.forwardY + out.forwardUp * out.forwardUp, 1f), "on the way its axes are each a unit long");
            check(near(out.rightX * out.upX + out.rightY * out.upY + out.rightUp * out.upUp, 0f)
                    && near(out.rightX * out.forwardX + out.rightY * out.forwardY + out.rightUp * out.forwardUp, 0f)
                    && near(out.upX * out.forwardX + out.upY * out.forwardY + out.upUp * out.forwardUp, 0f), "and square to each other");
            float cross = (out.rightY * out.upUp - out.rightUp * out.upY) * out.forwardX + (out.rightUp * out.upX - out.rightX * out.upUp) * out.forwardY
                    + (out.rightX * out.upY - out.rightY * out.upX) * out.forwardUp;
            check(cross > 0.99f, "and of the same hand as a clean view's, so the picture is never mirrored");
            check(flight.away() < wasAway && flight.tanHalfFieldOfView() > wasTan, "it only comes nearer, and its field of view only opens");
            wasAway = flight.away();
            wasTan = flight.tanHalfFieldOfView();
            float s = flight.share();
            float lookedX = out.eyeX + out.forwardX * flight.away(), lookedY = out.eyeY + out.forwardY * flight.away();
            check(Math.abs(lookedX - (atX + (tracked.eyeX - atX) * s)) < 1e-2f && Math.abs(lookedY - (atY + (tracked.eyeY - atY) * s)) < 1e-2f,
                    "and the place it looks at goes straight from the middle of the screen to the eye");
        }
        flight.cut(false);
    }

    private static void flightTakesItsTimeWhateverTheFrames() {
        flight.cut(false);
        flight.advance(true, 5f, false);
        check(flight.share() < 0.1f, "a frame many times too long does not carry the camera half way");
        check(flight.shown() == 1f, "over a view the renderer draws already, its picture is whole from the first frame");
        int frames = 1;
        while (!flight.landed()) {
            flight.advance(true, 1f / 60f, false);
            frames++;
        }
        check(Math.abs(frames / 60f - Flight.SECONDS) < 0.1f, "at sixty frames a second the way in takes the time it is given");
        check(flight.share() == 1f, "and ends at the eye");
        flight.advance(false, 1f / 60f, false);
        check(!flight.landed() && !flight.home(), "turned back, it is on its way out from where it was");
        while (flight.share() > 0f) {
            flight.advance(false, 1f / 60f, false);
        }
        check(flight.home(), "and is home as soon as it is back overhead");
    }

    private static void flightMixesThePicturesOnlyWhileTheCameraIsStill() {
        flight.cut(false);
        float was = 0f;
        int frames = 0;
        while (flight.shown() < 1f) {
            flight.advance(true, 1f / 60f, true);
            check(flight.shown() > was && flight.share() == 0f, "over the game's own picture the renderer's comes in with the camera still overhead");
            was = flight.shown();
            frames++;
        }
        check(Math.abs(frames / 60f - Flight.MIX_SECONDS) < 0.05f, "in the time the mix is given");
        flight.advance(true, 1f / 60f, true);
        check(flight.share() > 0f, "and only then does the camera set off");
        while (!flight.landed()) {
            flight.advance(true, 1f / 60f, true);
        }
        while (flight.share() > 0f) {
            check(flight.shown() == 1f, "on the way out the picture is whole until the camera is back overhead");
            flight.advance(false, 1f / 60f, true);
        }
        check(flight.shown() == 1f && !flight.home(), "where it is still whole, and the game's view is not back yet");
        was = 1f;
        while (!flight.home()) {
            flight.advance(false, 1f / 60f, true);
            check(flight.shown() < was && flight.share() == 0f, "and goes out over the game's own picture with the camera still");
            was = flight.shown();
        }
    }

    private static void flightOverAnotherFirstPersonPictureMixesInAtTheEye() {
        flight.cut(false);
        flight.atTheEye();
        check(flight.landed() && flight.share() == 1f && flight.shown() == 0f, "over another first person picture the camera starts at the eye with nothing of its own shown");
        float was = 0f;
        int frames = 0;
        while (flight.shown() < 1f) {
            flight.advance(true, 1f / 60f, true);
            check(flight.shown() > was && flight.landed(), "and its picture mixes in over the other with the camera kept at the eye");
            was = flight.shown();
            frames++;
        }
        check(Math.abs(frames / 60f - Flight.MIX_SECONDS) < 0.05f, "in the time the mix is given");
        flight.cut(false);
    }

    private static float apart(ViewCamera.Pose a, ViewCamera.Pose b) {
        return (float) Math.sqrt((a.eyeX - b.eyeX) * (a.eyeX - b.eyeX) + (a.eyeY - b.eyeY) * (a.eyeY - b.eyeY) + (a.eyeUp - b.eyeUp) * (a.eyeUp - b.eyeUp));
    }

    /** The most any part of one pose's axes differs from the other's. */
    private static float turnedApart(ViewCamera.Pose a, ViewCamera.Pose b) {
        float most = Math.max(Math.abs(a.rightX - b.rightX), Math.max(Math.abs(a.rightY - b.rightY), Math.abs(a.rightUp - b.rightUp)));
        most = Math.max(most, Math.max(Math.abs(a.upX - b.upX), Math.max(Math.abs(a.upY - b.upY), Math.abs(a.upUp - b.upUp))));
        return Math.max(most, Math.max(Math.abs(a.forwardX - b.forwardX), Math.max(Math.abs(a.forwardY - b.forwardY), Math.abs(a.forwardUp - b.forwardUp))));
    }

    private static float radians(double degrees) {
        return (float) Math.toRadians(degrees);
    }

    private static final float TAN_HALF_FOV = (float) Math.tan(Math.toRadians(35));
    private static final float ASPECT = 16f / 9f;

    private static void headYawTurnsTheViewRight() {
        for (boolean worldYaw : new boolean[] {true, false}) {
            ViewCamera.Pose pose = cleanPose(0f, 0f, 1.6f, 0f, 0f);
            ViewCamera.turn(pose, radians(20), 0f, 0f, worldYaw);
            float[] ahead = project(ViewCamera.view(pose), 10f, 0f, 1.6f);
            check(ahead[0] < 0f && near(ahead[1], 0f), "positive head yaw turns right: what was ahead moves left");
        }
    }

    private static void headPitchLooksUp() {
        ViewCamera.Pose pose = cleanPose(0f, 0f, 1.6f, 0f, 0f);
        ViewCamera.turn(pose, 0f, radians(20), 0f, true);
        float[] ahead = project(ViewCamera.view(pose), 10f, 0f, 1.6f);
        check(ahead[1] < 0f && near(ahead[0], 0f), "positive head pitch looks up: what was ahead moves down");
    }

    private static void headRollTiltsTheViewLeft() {
        ViewCamera.Pose pose = cleanPose(0f, 0f, 1.6f, 0f, 0f);
        ViewCamera.turn(pose, 0f, 0f, radians(20), true);
        float[] above = project(ViewCamera.view(pose), 10f, 0f, 3f);
        check(above[0] > 0f, "positive head roll tilts left: a point above the centre swings to the right");
        float[] ahead = project(ViewCamera.view(pose), 10f, 0f, 1.6f);
        check(near(ahead[0], 0f) && near(ahead[1], 0f), "roll leaves the view centre where it was");
    }

    private static void worldYawKeepsTheHorizonLevel() {
        ViewCamera.Pose world = cleanPose(0f, 0f, 1.6f, 0f, radians(-60));
        ViewCamera.turn(world, radians(30), 0f, 0f, true);
        check(near(world.rightUp, 0f), "yaw about straight up leaves the right vector level");
        check(near(world.forwardUp, (float) Math.sin(radians(-60))), "and the pitch unchanged");

        ViewCamera.Pose local = cleanPose(0f, 0f, 1.6f, 0f, radians(-60));
        ViewCamera.turn(local, radians(30), 0f, 0f, false);
        check(Math.abs(local.rightUp) > 0.1f, "yaw about the view's own up tips the horizon when looking down");
    }

    private static void projectionAgreesWithTheViewMatrix() {
        ViewCamera.Pose pose = cleanPose(3f, 7f, 1.6f, radians(40), radians(-10));
        ViewCamera.turn(pose, radians(25), radians(15), radians(-20), true);
        pose.eyeX += 0.2f;
        pose.eyeY -= 0.1f;
        pose.eyeUp += 0.15f;
        float[] matrix = ViewCamera.projection(TAN_HALF_FOV, ASPECT, 0.05f, 200f);
        float[] eye = multiply(ViewCamera.view(pose), new float[] {9f, 14f, 0.5f, 1f});
        float[] clip = multiply(matrix, eye);
        float[] ndc = new float[2];
        check(ViewCamera.project(pose, TAN_HALF_FOV, ASPECT, 9f, 14f, 0.5f, ndc), "the point is in front of the eye");
        check(near(ndc[0], clip[0] / clip[3]) && near(ndc[1], clip[1] / clip[3]),
                "the reticle's projection lands where the frame's matrices put the same point");
        check(!ViewCamera.project(pose, TAN_HALF_FOV, ASPECT, pose.eyeX - pose.forwardX, pose.eyeY - pose.forwardY,
                pose.eyeUp - pose.forwardUp, ndc), "a point behind the eye has no place on the screen");
    }

    /** Where the clean aim's direction falls in a view turned by the head, the eye not moved. */
    private static float[] aimInTurnedView(float cleanPitch, float yaw, float pitch, float roll, boolean worldYaw) {
        ViewCamera.Pose clean = cleanPose(0f, 0f, 1.6f, radians(30), cleanPitch);
        ViewCamera.Pose turned = new ViewCamera.Pose();
        turned.set(clean);
        ViewCamera.turn(turned, yaw, pitch, roll, worldYaw);
        float[] ndc = new float[2];
        check(ViewCamera.project(turned, TAN_HALF_FOV, ASPECT, clean.eyeX + clean.forwardX, clean.eyeY + clean.forwardY,
                clean.eyeUp + clean.forwardUp, ndc), "the aim is in front of the turned view");
        return ndc;
    }

    private static void reticleStaysCentredUnderRollAndMovesStraightUnderPitch() {
        float[] rolled = aimInTurnedView(0f, 0f, 0f, radians(25), true);
        check(near(rolled[0], 0f) && near(rolled[1], 0f), "roll alone leaves the reticle at the centre");

        float[] pitched = aimInTurnedView(0f, 0f, radians(15), 0f, true);
        check(near(pitched[0], 0f) && pitched[1] < 0f, "pitch alone moves the reticle straight down the screen");

        // Roll is the outermost turn, so it swings the reticle round the centre at the distance
        // pitch put it: the distance from the centre in tangent space does not change with roll.
        float[] both = aimInTurnedView(0f, 0f, radians(15), radians(25), true);
        float radius = (float) Math.hypot(both[0] * ASPECT, both[1]);
        check(near(radius, Math.abs(pitched[1])), "pitch and roll together keep the reticle on the aim");

        float[] down = aimInTurnedView(radians(-89.9f), radians(40), 0f, 0f, true);
        check(Math.abs(down[0]) < 2e-3f && Math.abs(down[1]) < 2e-3f,
                "looking straight down, yaw about straight up spins the world round a reticle that stays put");
    }

    private static void reticleFollowsThePointWhenTheEyeLeans() {
        ViewCamera.Pose clean = cleanPose(0f, 0f, 1.6f, 0f, 0f);
        ViewCamera.Pose leaned = new ViewCamera.Pose();
        leaned.set(clean);
        leaned.eyeY += 0.3f;
        float[] nearPoint = new float[2];
        float[] farPoint = new float[2];
        ViewCamera.project(leaned, TAN_HALF_FOV, ASPECT, 1f, 0f, 1.6f, nearPoint);
        ViewCamera.project(leaned, TAN_HALF_FOV, ASPECT, 20f, 0f, 1.6f, farPoint);
        check(near(nearPoint[0], -0.3f / 1f / (TAN_HALF_FOV * ASPECT)), "a lean to the right puts a near aim point left by lean over distance");
        check(near(farPoint[0], -0.3f / 20f / (TAN_HALF_FOV * ASPECT)), "and a far one left by much less");
        check(near(nearPoint[1], 0f) && near(farPoint[1], 0f), "with no vertical movement");
    }

    private static void reticleFollowsTheFieldOfView() {
        ViewCamera.Pose clean = cleanPose(3f, 7f, 1.6f, radians(40), radians(-10));
        ViewCamera.Pose tracked = new ViewCamera.Pose();
        tracked.set(clean);
        ViewCamera.turn(tracked, radians(20), radians(10), radians(15), true);
        tracked.eyeY += 0.25f;
        float aimX = clean.eyeX + clean.forwardX * 6f, aimY = clean.eyeY + clean.forwardY * 6f,
                aimUp = clean.eyeUp + clean.forwardUp * 6f;
        float referenceTanHalf = (float) Math.tan(Math.toRadians(65) / 2);
        float[] reference = new float[2];
        ViewCamera.project(tracked, referenceTanHalf, ASPECT, aimX, aimY, aimUp, reference);
        for (float degrees : new float[] {40f, 65f, 90f, 110f}) {
            for (float aspect : new float[] {4f / 3f, ASPECT, 32f / 9f}) {
                float tanHalf = (float) Math.tan(Math.toRadians(degrees) / 2);
                float[] matrix = ViewCamera.projection(tanHalf, aspect,
                        ViewCamera.nearPlane(WorldScene.NEAR_CORNER_DISTANCE, tanHalf, aspect), 150f);
                float[] clip = multiply(matrix, multiply(ViewCamera.view(tracked), new float[] {aimX, aimY, aimUp, 1f}));
                float[] ndc = new float[2];
                check(ViewCamera.project(tracked, tanHalf, aspect, aimX, aimY, aimUp, ndc), "the aim point is in front of the eye");
                check(near(ndc[0], clip[0] / clip[3]) && near(ndc[1], clip[1] / clip[3]),
                        "the reticle lands where the frame's matrices put the aim point at " + degrees + " degrees, aspect " + aspect);
                float scale = referenceTanHalf / tanHalf;
                check(near(ndc[1], reference[1] * scale) && near(ndc[0] * aspect, reference[0] * ASPECT * scale),
                        "a wider field of view draws the reticle nearer the centre by the ratio of the tangents");
            }
        }
    }

    private static void nearPlaneKeepsItsCornersInsideTheLeanSkin() {
        for (float degrees : new float[] {40f, 65f, 110f}) {
            for (float aspect : new float[] {4f / 3f, ASPECT, 32f / 9f, 48f / 9f}) {
                float tanHalf = (float) Math.tan(Math.toRadians(degrees) / 2);
                float nearPlane = ViewCamera.nearPlane(WorldScene.NEAR_CORNER_DISTANCE, tanHalf, aspect);
                float corner = (float) Math.sqrt(nearPlane * nearPlane * (1 + tanHalf * tanHalf * (1 + aspect * aspect)));
                check(near(corner, WorldScene.NEAR_CORNER_DISTANCE), "the near plane's corners are the asked distance from the eye");
            }
        }
        check(WorldScene.NEAR_CORNER_DISTANCE < Float.parseFloat(Config.COLLISION_MARGIN), "the near plane's corners are nearer than a lean is held off a wall");
    }

    private static void fieldOfViewSetIsTheOneDrawnWith() {
        float before = FieldOfView.degrees();
        check(before == FieldOfView.DEFAULT_DEGREES, "with no file read the field of view is the row's default");
        FieldOfView.set(90f);
        check(near(fieldOfView.tanHalfVertical(), 1f), "a field of view of 90 degrees has a half tangent of 1");
        check(near(fieldOfView.drawnDegrees(), 90f), "and is the angle the picture is drawn with");
        FieldOfView.set(before);
    }

    /** The angles are the light's own, as cameraunlock-core hands them over: the head's by LightMultiplier. */
    private static void lightTakesTheHeadingOfItsAngles() {
        ViewCamera.Pose level = cleanPose(0f, 0f, 1.6f, radians(200), 0f);
        ViewCamera.Pose down = cleanPose(0f, 0f, 1.6f, radians(200), radians(-60));
        ViewCamera.Pose up = cleanPose(0f, 0f, 1.6f, radians(200), radians(89));
        check(near(HeadFollowLight.headingTurn(level, radians(30), 0f, 0f, true), radians(30)), "the beam turns by the light's yaw");
        check(near(HeadFollowLight.headingTurn(level, radians(-30), 0f, 0f, false), radians(-30)),
                "to the left too, and the same about the view's own up while the view is level");
        check(near(HeadFollowLight.headingTurn(down, radians(30), 0f, 0f, true), radians(30)), "looking down changes nothing about straight up");
        check(near(HeadFollowLight.headingTurn(up, radians(90), 0f, 0f, true), radians(90)), "nor does looking almost straight up");
        check(near(HeadFollowLight.headingTurn(down, radians(30), radians(22.5f), radians(30), true), radians(30)),
                "pitch and roll turn no heading when the yaw is about straight up");
        // Yaw about a tipped up vector swings the view centre further over the ground: tan(turn) = tan(yaw) / cos(pitch).
        check(near(HeadFollowLight.headingTurn(down, radians(30), 0f, 0f, false),
                (float) Math.atan(Math.tan(Math.toRadians(30)) / 0.5)), "about the view's own up it is the heading the view centre would take");

        ViewCamera.Pose view = cleanPose(0f, 0f, 1.6f, radians(200), radians(-60));
        ViewCamera.turn(view, radians(25), radians(10), radians(15), false);
        float viewTurn = (float) Math.atan2(view.forwardY, view.forwardX) + radians(360) - radians(200);
        check(near(HeadFollowLight.headingTurn(down, radians(25), radians(10), radians(15), false), viewTurn),
                "given the view's own angles the beam has the heading of the view");

        headFollowLight.follow(level, radians(90), 0f, 0f, true);
        check(near(headFollowLight.turn(), radians(90)), "a followed head turns the beam");
        headFollowLight.release();
        check(headFollowLight.turn() == 0f, "and a released beam is the game's");
        check(HeadFollowLight.headingTurn(level, 0f, 0f, 0f, true) == 0f, "angles of nought, which a multiplier of 0 gives, leave the beam on the aim");
    }

    private static void gridTraceFindsTheFirstBlockedEdge() {
        GridTrace trace = new GridTrace();
        GridTrace.Edges wallAtXFive = (fromX, fromY, toX, toY) -> fromX == 4 && toX == 5 || fromX == 5 && toX == 4;
        check(near(trace.firstBlockedEdge(wallAtXFive, 4.25f, 0.5f, 1f, 0f, 2f), 0.75f) && trace.hitFacesX,
                "a wall across the ray is met at its distance");
        check(trace.firstBlockedEdge(wallAtXFive, 4.25f, 0.5f, 1f, 0f, 0.5f) == Float.POSITIVE_INFINITY,
                "a wall past the reach is not met");
        check(trace.firstBlockedEdge(wallAtXFive, 4.25f, 0.5f, 0f, 1f, 10f) == Float.POSITIVE_INFINITY,
                "a ray along the wall never crosses it");
        float diagonal = (float) Math.sqrt(0.5);
        check(near(trace.firstBlockedEdge(wallAtXFive, 4.25f, 0.5f, diagonal, diagonal, 5f), 0.75f / diagonal),
                "a ray at an angle meets it further along");
        check(near(trace.firstBlockedEdge(wallAtXFive, 5.5f, 0.5f, -1f, 0f, 2f), 0.5f), "and from the other side");
    }

    private static void anEyeFlushAgainstAWallIsHeldOffItByTheMargin() {
        GridTrace trace = new GridTrace();
        // The west wall of a building at x = 12807, as rr's second walk left the body against it, 0.03 of a tile off.
        GridTrace.Edges westWall = (fromX, fromY, toX, toY) -> fromX == 12806 && toX == 12807 || fromX == 12807 && toX == 12806;
        double[] eye = {12806.97, 1450.5};
        WorldQuery.offWalls(trace, westWall, eye, 12806.97, 1450.5, 0.12f);
        check(Math.abs(eye[0] - 12806.88) < 1e-4 && eye[1] == 1450.5, "an eye 0.03 off a wall goes back to the margin from it, and no way along it: " + eye[0] + ", " + eye[1]);
        eye[0] = 12806.5;
        WorldQuery.offWalls(trace, westWall, eye, 12806.5, 1450.5, 0.12f);
        check(eye[0] == 12806.5, "an eye further off than the margin stays where it is");
        eye[0] = 12807.0;
        WorldQuery.offWalls(trace, westWall, eye, 12806.97, 1450.5, 0.12f);
        check(Math.abs(eye[0] - 12806.88) < 1e-4, "an eye on the wall itself goes back to the body's side of it: " + eye[0]);
        eye[0] = 12807.05;
        WorldQuery.offWalls(trace, westWall, eye, 12807.1, 1450.5, 0.12f);
        check(Math.abs(eye[0] - 12807.12) < 1e-4, "and from inside, to the inside: " + eye[0]);
        eye[0] = 12806.97;
        WorldQuery.offWalls(trace, westWall, eye, 12806.97, 1450.5, 1f);
        check(Math.abs(eye[0] - (12807 - (double) WorldQuery.MOST_HELD_OFF)) < 1e-4, "a margin of a square holds the eye under half a square off, in its own square: " + eye[0]);
        // In a corner, a wall north of the square as well: held off both.
        GridTrace.Edges corner = (fromX, fromY, toX, toY) -> westWall.blocked(fromX, fromY, toX, toY)
                || fromX == toX && (fromY == 1449 && toY == 1450 || fromY == 1450 && toY == 1449);
        double[] cornered = {12806.98, 1450.02};
        WorldQuery.offWalls(trace, corner, cornered, 12806.98, 1450.02, 0.12f);
        check(Math.abs(cornered[0] - 12806.88) < 1e-4 && Math.abs(cornered[1] - 1450.12) < 1e-4, "an eye in a corner is held off both walls: " + cornered[0] + ", " + cornered[1]);
    }

    private static void aFenceBetweenTwoSquaresIsTheSouthOrEastSquaresOwn() {
        check(WorldQuery.fenceBetween(5, 5, 5, 4, true, false, false, false), "north, on the square left");
        check(!WorldQuery.fenceBetween(5, 5, 5, 4, false, false, true, false), "north, on the far square's north edge");
        check(WorldQuery.fenceBetween(5, 4, 5, 5, false, false, true, false), "south, on the square reached");
        check(!WorldQuery.fenceBetween(5, 4, 5, 5, true, false, false, false), "south, on the square left's north edge");
        check(WorldQuery.fenceBetween(5, 5, 4, 5, false, true, false, false), "west, on the square left");
        check(WorldQuery.fenceBetween(4, 5, 5, 5, false, false, false, true), "east, on the square reached");
        check(!WorldQuery.fenceBetween(4, 5, 5, 5, false, true, true, false), "east, the fences on other edges");
    }

    private static void shotStopsOnACharacter() {
        ViewCamera.Pose aim = cleanPose(0f, 0f, 1.6f, 0f, 0f);
        check(near(WorldQuery.cylinderDistance(aim, 5f, 0f, 0f), 5f - WorldQuery.CHARACTER_RADIUS), "a figure dead ahead is hit on its near side");
        check(WorldQuery.cylinderDistance(aim, 5f, 1f, 0f) == Float.POSITIVE_INFINITY, "a figure beside the aim is missed");
        check(WorldQuery.cylinderDistance(aim, -5f, 0f, 0f) == Float.POSITIVE_INFINITY, "a figure behind is missed");
        ViewCamera.Pose over = cleanPose(0f, 0f, 1.6f, 0f, radians(20));
        check(WorldQuery.cylinderDistance(over, 5f, 0f, 0f) == Float.POSITIVE_INFINITY, "an aim over its head is missed");
    }

    /** These tests run on the classes the installer's jar is made of. */
    private static void theBuildThatShipsHasNoDevelopmentKeys() {
        check(!DevKeys.PRESENT, "the classes that ship have the empty DevKeys");
        check(DevKeys.class.getDeclaredFields().length == 1 && DevKeys.class.getDeclaredMethods().length == 1
                && DevKeys.class.getNestMembers().length == 1, "and it holds nothing but its flag and an empty poll");
        check(DevPatches.list().isEmpty(), "and nothing of the game's is patched for them");
        // A key put in the wrong source tree would pass all of that. What a development key does it does by calling
        // the game, and a class names every method it calls: none of the classes that ship may name one of these.
        try (Stream<Path> files = Files.walk(Path.of("build/classes"))) {
            int read = 0;
            for (Path file : files.filter(each -> each.toString().endsWith(".class")).toList()) {
                String names = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
                read++;
                for (String cheat : CHEATS) {
                    check(!names.contains(cheat), file.getFileName() + " ships and names " + cheat + ", which only a development key calls");
                }
            }
            check(read > 100, "the classes that ship were read: " + read);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * What of the game a cheat calls and nothing that ships does: the clock, the weather, health
     * and damage, the game's own cheats, making and removing zombies, moving the player, and
     * taking a vehicle. All but the three of the game's own modes are what the development keys call.
     */
    private static final String[] CHEATS = {"setTimeOfDay", "setNightsSurvived", "setAdminValue", "setEnableAdmin", "setForceSnow", "RestoreToFullHealth",
            "setAvoidDamage", "PlayerCheats", "isCheatAllowed", "setGodMod", "setGhostMode", "setInvisible", "createRealZombieNow",
            "removeFromWorld", "removeFromSquare", "teleportTo", "setHotwired", "setContainerContentAmount", "setCurrentAmmoCount"};

    private static void check(boolean condition, String what) {
        Checks.check(condition, what);
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 1e-4f;
    }

    private static void theHeadIsTakenToTheEyeInAPaletteOfMoreBonesThanTheShaderHolds() {
        java.nio.FloatBuffer bones = ByteBuffer.allocateDirect(65 * 16 * Float.BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for (int at = 0; at < 65 * 16; at++) {
            bones.put(at, at);
        }
        java.nio.FloatBuffer into = ByteBuffer.allocateDirect(60 * 16 * Float.BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer();
        java.nio.FloatBuffer made = CharacterDraw.headAt(new int[] {5, 59, 62}, bones, 1f, 2f, 3f, into);
        check(made.remaining() == 60 * 16, "the palette handed on is the shader's 60 bones, got " + made.remaining() + " floats");
        check(made.get(4 * 16 + 7) == 4 * 16 + 7, "a bone not of the head is the game's");
        for (int head : new int[] {5, 59}) {
            int at = head * 16;
            check(made.get(at) == 0f && made.get(at + 5) == 0f && made.get(at + 10) == 0f, "head bone " + head + " has no turn left in it");
            check(made.get(at + 3) == 1f && made.get(at + 7) == 2f && made.get(at + 11) == 3f, "head bone " + head + " takes its corners to the eye");
            check(made.get(at + 15) == at + 15, "head bone " + head + " keeps its last row");
        }
        check(bones.position() == 0 && bones.limit() == 65 * 16, "the game's palette is left as it was");
    }

    private static void cameraFollowsTheAnimatedHead() {
        float[] standing = new float[3], crouching = new float[3], turned = new float[3];
        ViewCamera.eyeOffset(0f, 0.825f, 0.03f, 0f, 0f, standing);
        ViewCamera.eyeOffset(0f, 0.41f, -0.186f, 0f, 0f, crouching);
        check(near(standing[2], 1.3875f), "standing eye is above the animated head joint, not a fixed 1.6 tiles");
        check(near(crouching[2], 0.765f), "crouching eye follows the lowered head joint");
        check(near(crouching[1] - standing[1], -0.324f), "crouching follows the head's horizontal displacement too");
        ViewCamera.eyeOffset(0f, 0.41f, -0.186f, (float) (Math.PI / 2), (float) (Math.PI / 2), turned);
        check(near(turned[0], -crouching[1]) && near(turned[1], crouching[0]) && near(turned[2], crouching[2]),
                "turning the body and look together rotates the eye offset without changing its height");
    }

    private static void anIdleSwayOfTheHeadLeavesTheEyeWhereItIs() {
        // Standing idle the eased joint sways over 0.001 of the model's measure (0.0015 tiles), as logged at Louisville.
        float held = 0.825f;
        for (int frame = 0; frame < 600; frame++) {
            held = ModelHead.held(held, 0.825f + 0.0005f * (float) Math.sin(frame * 0.05));
            check(held == 0.825f, "an idle sway leaves the eye still, " + held);
        }
        // Crouching, the eased joint goes down 0.4 in half a second, and back up.
        float steady = 0.825f, most = 0f;
        for (int frame = 0; frame < 120; frame++) {
            float was = held;
            steady = frame < 60 ? 0.825f - 0.4f * Math.min(1f, frame / 30f) : 0.425f + 0.4f * Math.min(1f, (frame - 60) / 30f);
            held = ModelHead.held(held, steady);
            most = Math.max(most, Math.abs(held - was));
            check(Math.abs(held - steady) <= ModelHead.HELD + 1e-6f, "the eye keeps within HELD of the joint, " + held + " for " + steady);
            if (frame == 59) {
                check(held - 0.425f < ModelHead.HELD + 1e-6f && held > 0.425f, "a crouch takes the eye down with it, " + held);
            }
        }
        check(most <= 0.4f / 30f + 1e-6f, "the eye moves no further in a frame than the joint does, " + most);
        check(held < 0.825f && 0.825f - held <= ModelHead.HELD + 1e-6f, "and up again as the character stands, " + held);
    }

    private static void keysAheadAreToldFromKeysAside() {
        // As the game hands them over: forward is up the screen, and one key is 1.95 long.
        check(!Stride.aside(0f, -1.95f), "forward is ahead");
        check(!Stride.aside(1.38f, -1.38f), "forward with the right key is ahead");
        check(!Stride.aside(-1.38f, -1.38f), "forward with the left key is ahead");
        check(Stride.aside(1.95f, 0f), "the right key alone is aside");
        check(Stride.aside(-1.95f, 0f), "the left key alone is aside");
        check(Stride.aside(0f, 1.95f), "back is aside");
        check(Stride.aside(1.38f, 1.38f), "back with a sideways key is aside");
        check(!Stride.aside(0f, 0f), "no key is no walk at all");
    }

    private static void aSquaresPlaceComesBackFromItsKey() {
        int[][] places = {{0, 0, 0}, {10688, 10343, 0}, {19999, 15999, 7}, {12000, 9000, -32}, {1, 2, -1}};
        for (int[] at : places) {
            long key = FigureLights.key(at[0], at[1], at[2]);
            check(key != FigureLights.NOWHERE && FigureLights.x(key) == at[0] && FigureLights.y(key) == at[1] && FigureLights.z(key) == at[2],
                    "the square at " + at[0] + ", " + at[1] + ", " + at[2] + " is given back by its key, not " + FigureLights.x(key) + ", " + FigureLights.y(key) + ", " + FigureLights.z(key));
        }
    }

    private static void cameraLooksAlongItsYaw() {
        float[] ahead = project(cleanView(3f, 7f, 1.6f, 0f, 0f), 13f, 7f, 1.6f);
        check(near(ahead[0], 0f) && near(ahead[1], 0f), "a point straight ahead along +x is at the screen centre");
        check(project(cleanView(3f, 7f, 1.6f, 0f, 0f), -7f, 7f, 1.6f) == null, "a point behind the eye is not drawn");

        float yaw = (float) (Math.PI / 2);
        float[] aheadY = project(cleanView(3f, 7f, 1.6f, yaw, 0f), 3f, 17f, 1.6f);
        check(near(aheadY[0], 0f) && near(aheadY[1], 0f), "at a quarter turn the camera looks along +y");
    }

    private static void cameraPutsPlusYOnTheRightWhenFacingPlusX() {
        float[] view = cleanView(0f, 0f, 1.6f, 0f, 0f);
        check(project(view, 10f, 2f, 1.6f)[0] > 0f, "+y is on the right when facing +x");
        check(project(view, 10f, -2f, 1.6f)[0] < 0f, "-y is on the left when facing +x");
    }

    private static void cameraPutsHigherPointsHigher() {
        float[] view = cleanView(0f, 0f, 1.6f, 0f, 0f);
        check(project(view, 10f, 0f, 3f)[1] > 0f, "a point above eye height is in the top half");
        check(project(view, 10f, 0f, 0f)[1] < 0f, "the ground is in the bottom half");
    }

    private static void cameraPitchLooksUp() {
        float[] view = cleanView(0f, 0f, 1.6f, 0f, (float) Math.toRadians(20));
        check(project(view, 10f, 0f, 1.6f)[1] < 0f, "looking up moves the horizon down the screen");
    }

    private static void cameraTurnsRightWithPositiveYaw() {
        float[] view = cleanView(0f, 0f, 1.6f, (float) Math.toRadians(20), 0f);
        check(project(view, 10f, 0f, 1.6f)[0] < 0f, "turning right moves what was ahead to the left");
    }

    /** A 128x256 frame at tile scale 2 held whole in a texture, as the game's doubled tiles are. */
    private static SpriteGeometry.Frame wholeFrame() {
        SpriteGeometry.Frame frame = new SpriteGeometry.Frame();
        frame.scale = 2f;
        frame.originU = 64f;
        frame.originV = 192f;
        frame.left = 0f;
        frame.top = 0f;
        frame.width = 128f;
        frame.height = 256f;
        frame.uStart = 0f;
        frame.vStart = 0f;
        frame.uEnd = 1f;
        frame.vEnd = 1f;
        return LightSiteTests.sited(frame);
    }

    /** A face takes its texels from a little inside its edge, so a corner is near its texel, not on it. */
    private static final float TEXEL_SLACK = 0.03f;

    private static boolean hasVertex(SpriteGeometry.Mesh mesh, float x, float y, float up, float u, float v) {
        for (int at = 0; at < mesh.floats; at += SpriteGeometry.VERTEX_FLOATS) {
            float[] f = mesh.vertices;
            if (near(f[at], x) && near(f[at + 1], y) && near(f[at + 2], up)
                    && Math.abs(f[at + 3] - u) < TEXEL_SLACK && Math.abs(f[at + 4] - v) < TEXEL_SLACK) {
                return true;
            }
        }
        return false;
    }

    private static void floorFaceShowsTheSpritesDiamond() {
        SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
        int triangles = new SpriteGeometry().addFace(mesh, wholeFrame(), 10, 20, 0, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f);
        check(triangles == 2, "a floor inside the frame is two triangles");
        check(hasVertex(mesh, 10f, 20f, 0f, 0.5f, 0.75f), "the tile's own corner is the top of the diamond");
        check(hasVertex(mesh, 11f, 20f, 0f, 1f, 0.875f), "the +x corner is the right of the diamond");
        check(hasVertex(mesh, 11f, 21f, 0f, 0.5f, 1f), "the far corner is the bottom of the diamond");
        check(hasVertex(mesh, 10f, 21f, 0f, 0f, 0.875f), "the +y corner is the left of the diamond");
    }

    private static void flatFloorTakesItsTexelsFromWhereItLies() {
        SpriteGeometry.Frame frame = wholeFrame();
        frame.flat = SpriteGeometry.FLAT_FLOOR;
        SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
        float from = Flats.FROM, to = Flats.FROM + Flats.SPAN;
        check(new SpriteGeometry().addFace(mesh, frame, 10, 20, 0, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f) == 2, "a flat floor is two triangles");
        check(hasVertex(mesh, 10f, 20f, 0f, from, from) && hasVertex(mesh, 11f, 20f, 0f, to, from) && hasVertex(mesh, 11f, 21f, 0f, to, to)
                && hasVertex(mesh, 10f, 21f, 0f, from, to), "the square's corners are the corners of the picture inside its rim, so the square beside goes on where this one stops");
        // A part of the square, as a kerb leaves it: the texels are still those of where it lies.
        SpriteGeometry.Mesh part = new SpriteGeometry.Mesh();
        new SpriteGeometry().addFace(part, frame, 10, 20, 0, 0.25f, 0.5f, 0f, 0.5f, 0f, 0f, 0f, 0.25f, 0f);
        check(hasVertex(part, 10.25f, 20.5f, 0f, from + 0.25f * Flats.SPAN, from + 0.5f * Flats.SPAN)
                && hasVertex(part, 10.75f, 20.75f, 0f, from + 0.75f * Flats.SPAN, from + 0.75f * Flats.SPAN), "a part of the square takes its own part of the picture");
        // A wall stood square: its texels go by how far along the edge and how high, whichever edge it is.
        for (int as = SpriteGeometry.FLAT_NORTH; as <= SpriteGeometry.FLAT_WEST; as++) {
            boolean north = as == SpriteGeometry.FLAT_NORTH;
            frame.flat = as;
            SpriteGeometry.Mesh wall = new SpriteGeometry.Mesh();
            new SpriteGeometry().addFace(wall, frame, 10, 20, 0, 0f, 0f, 0f, north ? 0.5f : 0f, north ? 0f : 0.5f, 0f, 0f, 0f, 0.5f);
            float half = Flats.WALL_FROM + 0.5f * Flats.WALL_SPAN;
            check(hasVertex(wall, 10f, 20f, 0f, Flats.WALL_FROM, 1f) && hasVertex(wall, north ? 10.5f : 10f, north ? 20f : 20.5f, 0.5f * ViewCamera.LEVEL_HEIGHT, half, 0.5f),
                    "a wall stood square takes its texels by how far along it and how high, " + (north ? "north" : "west"));
        }
    }

    /**
     * A face is clipped once where the sprite covers it whole and each of its corners is
     * worked out once: every float of it is what clipping it twice and working each corner
     * out for every triangle gives.
     */
    private static void faceMadeTheShortWayIsTheFaceMadeTheLongWay() {
        int cut = 0, whole = 0;
        for (int trim = 0; trim < 6; trim++) {
            SpriteGeometry.Frame frame = wholeFrame();
            // Whole, then trimmed from each side and from two: faces the sprite covers, cuts square and cuts across a corner.
            frame.left = trim == 1 || trim == 5 ? 40f : 0f;
            frame.width = (trim == 2 ? 90f : 128f) - frame.left;
            frame.top = trim == 3 || trim == 5 ? 150f : 0f;
            frame.height = (trim == 4 ? 215f : 256f) - frame.top;
            frame.uStart = frame.left / 128f;
            frame.uEnd = (frame.left + frame.width) / 128f;
            frame.vStart = frame.top / 256f;
            frame.vEnd = (frame.top + frame.height) / 256f;
            frame.light(0.7f, 0.6f, 0.5f);
            LightSiteTests.sited(frame);
            float[][] faces = {{0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f}, {0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f}, {0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f},
                    {0.2f, 0.1f, 0.3f, 0.6f, 0f, 0f, 0f, 0.7f, 0f}, {0f, 0f, 0f, 1f, 0f, 0.4f, 0f, 1f, 0f}};
            for (float[] f : faces) {
                SpriteGeometry.Mesh shortWay = new SpriteGeometry.Mesh(), longWay = new SpriteGeometry.Mesh();
                SpriteGeometry quick = new SpriteGeometry(), plain = new SpriteGeometry();
                plain.afresh = true;
                int made = quick.addFace(shortWay, frame, 3, 4, 1, f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8]);
                check(made == plain.addFace(longWay, frame, 3, 4, 1, f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8])
                        && shortWay.floats == longWay.floats, "a face is as many triangles made either way");
                for (int at = 0; at < shortWay.floats; at++) {
                    check(Float.floatToRawIntBits(shortWay.vertices[at]) == Float.floatToRawIntBits(longWay.vertices[at]),
                            "float " + at + " of a face is the same made either way, trim " + trim);
                }
                cut += made > 2 ? 1 : 0;
                whole += made == 2 ? 1 : 0;
            }
        }
        check(cut >= 4 && whole >= 4, "the faces tried are some whole and some cut to more corners, not " + whole + " and " + cut);
    }

    private static void wallFaceIsClippedToTheTrimmedSprite() {
        SpriteGeometry.Frame frame = wholeFrame();
        frame.top = 128f;
        frame.height = 128f;
        frame.vStart = 0.5f;
        SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
        new SpriteGeometry().addFace(mesh, frame, 0, 0, 1, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f);
        check(mesh.triangles() > 0, "a wall that overlaps the trimmed sprite is drawn");
        for (int at = 0; at < mesh.floats; at += SpriteGeometry.VERTEX_FLOATS) {
            check(mesh.vertices[at + 4] >= 0.5f - 1e-4f, "no vertex reaches above the trimmed sprite");
            check(near(mesh.vertices[at], 0f), "a west wall stays on the tile's west edge");
        }
        check(hasVertex(mesh, 0f, 0f, ViewCamera.LEVEL_HEIGHT * (1f + 64f / 192f), 0.5f, 0.5f),
                "the cut is along the sprite's top row: a sprite that stops well short of the face is not stretched");
    }

    private static void faceOutsideTheTrimmedSpriteAddsNothing() {
        SpriteGeometry.Frame frame = wholeFrame();
        frame.left = 64f;
        frame.width = 64f;
        frame.uStart = 0.5f;
        SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
        int triangles = new SpriteGeometry().addFace(mesh, frame, 0, 0, 0, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f);
        check(triangles == 0 && mesh.floats == 0, "a west wall draws nothing from a sprite that only has a right half");
    }

    private static void uprightSpriteStandsOnItsAnchor() {
        SpriteGeometry.Mesh mesh = new SpriteGeometry.Mesh();
        new SpriteGeometry().addUpright(mesh, wholeFrame(), 4, 6, 0, 0.5f, 0.5f, 0f, 0f, 1f, false, false);
        check(mesh.triangles() == 2, "an upright sprite is two triangles");
        float halfWidth = (float) (Math.sqrt(2.0) / 2.0);
        check(hasVertex(mesh, 4.5f, 6.5f - halfWidth, ViewCamera.LEVEL_HEIGHT * 224f / 192f, 0f, 0f),
                "the frame's top left is half a tile diagonal to the left and 224 pixels up");
        check(hasVertex(mesh, 4.5f, 6.5f + halfWidth, -ViewCamera.LEVEL_HEIGHT * 32f / 192f, 1f, 1f),
                "the frame's bottom right is below the anchor by the rows under it");
    }

    private static final ClassDesc TESTS = ClassDesc.of("com.cameraunlock.zomboid.Tests");
    private static final CallSite.Method RUN = new CallSite.Method("com/cameraunlock/zomboid/Subject", "run", "()V");
    private static final CallSite.Method TARGET = new CallSite.Method("com/cameraunlock/zomboid/Tests", "target", "()V");
    private static final CallSite.Method HOOK = new CallSite.Method("com/cameraunlock/zomboid/Tests", "hook", "()V");

    private static byte[] subjectCallingTarget(int times) {
        return subjectCallingTarget("Subject", times);
    }

    private static byte[] subjectCallingTarget(String name, int times) {
        MethodTypeDesc noArgs = MethodTypeDesc.of(ConstantDescs.CD_void);
        return ClassFile.of().build(ClassDesc.of("com.cameraunlock.zomboid." + name), type ->
                type.withFlags(ClassFile.ACC_PUBLIC).withMethodBody("run", noArgs, ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code -> {
                    for (int i = 0; i < times; i++) {
                        code.invokestatic(TESTS, "target", noArgs);
                    }
                    code.return_();
                }));
    }

    private static void insertAfterAddsTheHookOnce() throws Throwable {
        byte[] hooked = CallSite.insertAfter(subjectCallingTarget(1), RUN, TARGET, HOOK);
        Class<?> subject = MethodHandles.lookup().defineClass(hooked);
        hookCalls = 0;
        subject.getMethod("run").invoke(null);
        check(hookCalls == 1, "the hook runs once per call of the hooked method");
    }

    private static void insertAfterRejectsAMissingCall() {
        try {
            CallSite.insertAfter(subjectCallingTarget(0), RUN, TARGET, HOOK);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("a method without the call is rejected");
    }

    private static void insertAfterRejectsTwoCalls() {
        try {
            CallSite.insertAfter(subjectCallingTarget(2), RUN, TARGET, HOOK);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("a method with the call twice is rejected");
    }

    private static void insertAfterEachAddsTheHookAfterEveryCall() throws Throwable {
        byte[] hooked = CallSite.insertAfterEach(subjectCallingTarget("SubjectCallingTwice", 2), RUN, TARGET, HOOK, 2);
        Class<?> subject = MethodHandles.lookup().defineClass(hooked);
        hookCalls = 0;
        subject.getMethod("run").invoke(null);
        check(hookCalls == 2, "the hook runs after each of the two calls");
        boolean refused = false;
        try {
            CallSite.insertAfterEach(subjectCallingTarget(1), RUN, TARGET, HOOK, 2);
        } catch (IllegalStateException expected) {
            refused = true;
        }
        check(refused, "a method with fewer calls than expected is rejected");
    }

    public static boolean opposite(boolean value) {
        return !value;
    }

    private static void returnedBooleanGoesThroughTheFilter() throws Throwable {
        MethodTypeDesc booleanToBoolean = MethodTypeDesc.of(ConstantDescs.CD_boolean, ConstantDescs.CD_boolean);
        byte[] subject = ClassFile.of().build(ClassDesc.of("com.cameraunlock.zomboid.SubjectReturningBoolean"), type -> type
                .withFlags(ClassFile.ACC_PUBLIC)
                .withMethodBody("same", booleanToBoolean, ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code ->
                        code.iload(0).ifThenElse(yes -> yes.iconst_1().ireturn(), no -> no.iconst_0().ireturn())));
        CallSite.Method within = new CallSite.Method("com/cameraunlock/zomboid/SubjectReturningBoolean", "same", "(Z)Z");
        CallSite.Method filter = new CallSite.Method("com/cameraunlock/zomboid/Tests", "opposite", "(Z)Z");
        Class<?> defined = MethodHandles.lookup().defineClass(CallSite.filterReturn(subject, within, filter));
        Method same = defined.getMethod("same", boolean.class);
        check(Boolean.FALSE.equals(same.invoke(null, true)) && Boolean.TRUE.equals(same.invoke(null, false)),
                "every return of the method hands back what the filter made of its value");
        boolean refused = false;
        try {
            CallSite.filterReturn(subject, new CallSite.Method(within.owner(), "missing", "(Z)Z"), filter);
        } catch (IllegalStateException expected) {
            refused = true;
        }
        check(refused, "a class without the method is rejected");
    }

    private static void theGroundLosesItsLightWithTheSun() {
        float night = Evening.NIGHT_OPEN;
        check(Evening.open(0.9f, night) == 1f, "with the sun high the open ground has all its light");
        check(near(Evening.open(SkyState.FULL_NIGHT, night), night) && near(Evening.open(-0.8f, night), night),
                "by the time the sky is the night's the ground has the night's light");
        float last = 1f;
        for (float sunUp = 0.3f; sunUp >= SkyState.FULL_NIGHT; sunUp -= 0.01f) {
            float light = Evening.open(sunUp, night);
            check(light <= last && last - light < 0.03f, "the light goes evenly as the sun goes down");
            last = light;
        }
        check(near(Evening.kept(-0.3f, 1f, night), night), "the game still at full daylight under a night sky is taken down to the night's");
        check(Evening.kept(-0.3f, night, night) == 1f && Evening.kept(-0.3f, 0.1f, night) == 1f, "a game as dark as the night or darker is left as it is");
        check(Evening.kept(0.9f, 1f, night) == 1f, "by day nothing is taken");
        check(near(Evening.dimmed(0.5f, 0.9f, 0.2f), 0.1f), "a square with no more than the open ground's light loses its share");
        check(near(Evening.dimmed(1f, 0.6f, 0.5f), 0.7f), "what a square has over the open ground's light came from a lamp and stays");
    }

    private static void theOverheadViewIsLitAsTheEyeIs() {
        // Medium and High over the map are the first person picture seen from above, night and all.
        String scene = LowTests.scene().replaceAll("\\s+", " ");
        check(!scene.contains("Evening.seenFrom"), "the camera over the map keeps no more of the daylight than the eye does");
        check(scene.contains("sky.daylightKept = Evening.kept(sky.sunUp, gameOpen, nightOpen);"), "the daylight kept is the eye's wherever the camera is");
        check(scene.contains("sky.roomKept = Quality.plain(view.index) ? 1f :"), "Low lights a room as the game does");
        float room = Evening.dimmed(0.8f, 0.9f, Evening.ROOM_DAYLIGHT);
        check(near(room, 0.8f * Evening.ROOM_DAYLIGHT), "a room lit by the day alone has the room's share of it");
        check(near(Evening.dimmed(1f, 0.6f, Evening.ROOM_DAYLIGHT), 0.4f + 0.6f * Evening.ROOM_DAYLIGHT), "and a lamp's light in it stays whole");
    }

    private static void keysHeldThroughTheLandingKeepTheirWalk() {
        long start = Long.MAX_VALUE - Stride.ADJUST_NANOS / 2, late = start + Stride.ADJUST_NANOS;
        float stock = radians(-135), facing = radians(-45), turned = radians(-30);

        Stride stride = new Stride();
        stride.begin(1f, 0f, facing);
        check(stride.turn(1f, 0f, facing, stock, start - 1) == 0f, "a key held as first person is asked for goes on the way it was walking");
        check(stride.turn(0f, -1f, facing, stock, start - 1) == 0f, "and another key pressed while the camera flies in keeps that walk");
        stride.landed(start);
        check(near(stride.turn(0f, -1f, turned, stock, late - 1), turned - facing), "as it does within the time to adjust, turning with the view, across the clock's wrap");
        check(near(stride.turn(0f, -1f, turned, stock, late), turned - stock), "and goes by the view once the time is up");
        check(near(stride.turn(1f, 0f, turned, stock, late), turned - stock), "as the first key does from then on");

        stride.begin(1f, 0f, facing);
        stride.landed(start);
        check(near(stride.turn(1f, 0f, turned, stock, late + late), turned - facing), "a key held all the while keeps its walk for as long as it is held");

        stride.begin(0f, 0f, facing);
        check(near(stride.turn(0f, -1f, facing, stock, start), facing - stock), "with no key down at the press, a key pressed while the camera flies in goes by the view");

        stride.begin(1f, 0f, facing);
        stride.reset();
        check(near(stride.turn(1f, 0f, facing, stock, start), facing - stock), "a walk that stopped is not kept");
    }

    private static void attackHoldsTheAimForAShortTail() {
        // The physics world updated once a frame, as at a hundred frames a second.
        int updates = 0;
        long start = Long.MAX_VALUE - AimInput.TAIL_NANOS / 2, frame = 16_000_000L;
        AimInput aim = new AimInput();
        check(!aim.held(false, false, start), "nothing pressed is no aim");
        check(aim.held(true, false, start), "the game's own aim input is passed on");
        // What is in hand is not a firearm, and the game reads its attack button after its aim input.
        check(aim.held(false, true, start) && !aim.attack(true, false), "the attack button holds the aim");
        aim.frame(++updates);
        // The click is passed on over the frames after it, and the tail runs from the last of them.
        long passed = start;
        for (int i = 0; i <= AimInput.FRAMES_PRESSED; i++) {
            passed = start + (i + 1) * frame;
            check(aim.held(false, false, passed), "the aim stays held on the frames after a one frame click");
            aim.attack(false, false);
            aim.frame(++updates);
        }
        check(aim.held(false, false, passed + AimInput.TAIL_NANOS - 1), "and to the end of the tail, across the clock's wrap");
        check(!aim.held(false, false, passed + AimInput.TAIL_NANOS), "and no longer");
        aim = new AimInput();
        aim.held(false, true, start);
        aim.attack(true, false);
        aim.frame(++updates);
        aim.held(false, true, start + 10 * frame);
        aim.attack(true, false);
        aim.frame(++updates);
        aim.attack(true, false);
        aim.frame(++updates);
        aim.attack(true, false);
        check(aim.held(false, false, start + 10 * frame + AimInput.TAIL_NANOS - 1), "the tail runs from the last frame the button was down");
        aim.held(false, true, start);
        aim.reset();
        check(!aim.held(false, false, start + frame), "a tail that was reset holds nothing");
        check(aim.held(true, false, start + frame), "but the game's own aim input still does");
    }

    private static void aFirearmsShotWaitsForTheAimToBear() {
        // The physics world updated once a frame, as at a hundred frames a second.
        int updates = 0;
        long now = 1_000L, frame = 16_000_000L;
        AimInput aim = new AimInput();
        // A click of one frame with nothing aimed.
        check(aim.held(false, true, now) && !aim.attack(true, true), "a click holds the aim and is not yet an attack");
        aim.frame(++updates);
        for (int i = 1; i < AimInput.FRAMES_TO_BEAR; i++) {
            now += frame;
            check(aim.held(false, false, now), "the aim stays held for a click the game has not been told of, frame " + i);
            check(!aim.attack(false, true), "and the game is not told of it, frame " + i);
            aim.frame(++updates);
        }
        for (int i = 0; i < AimInput.FRAMES_PRESSED; i++) {
            now += frame;
            check(aim.held(false, false, now) && aim.attack(false, true), "then the click is passed on, held down, frame " + i);
            aim.frame(++updates);
        }
        now += frame;
        check(aim.held(false, false, now), "the tail runs from the click's last frame");
        check(!aim.attack(false, true), "and the click is over");
        check(!aim.held(false, false, now + AimInput.TAIL_NANOS + frame), "the aim goes down after the tail");

        // The button held down: fire for as long as it is.
        aim = new AimInput();
        for (int i = 0; i < AimInput.FRAMES_TO_BEAR; i++) {
            aim.held(false, true, now);
            check(!aim.attack(true, true), "a held button waits as a click does, frame " + i);
            aim.frame(++updates);
        }
        for (int i = 0; i < 10; i++) {
            aim.held(false, true, now);
            check(aim.attack(true, true), "and is then down for as long as it is held, frame " + i);
            aim.frame(++updates);
        }
        aim.held(false, false, now);
        aim.frame(++updates);
        aim.held(false, false, now);
        aim.frame(++updates);
        aim.held(false, false, now);
        check(!aim.attack(false, true), "and up soon after it is let go");

        // The sights already up: no wait.
        aim = new AimInput();
        for (int i = 0; i < AimInput.FRAMES_TO_BEAR; i++) {
            aim.held(true, false, now);
            aim.frame(++updates);
        }
        aim.held(true, true, now);
        check(aim.attack(true, true), "with the aim long held a click is an attack at once");
        for (int held = 0; held < AimInput.FRAMES_OWED + 5; held++) {
            aim.frame(++updates);
            aim.held(true, false, now);
            aim.attack(false, true);
        }
        aim.held(true, true, now);
        check(aim.attack(true, true), "a quick click with the aim held a second is an attack");
        for (int i = 1; i < AimInput.FRAMES_PRESSED; i++) {
            aim.frame(++updates);
            check(aim.held(true, false, now) && aim.attack(false, true), "and is held down for the frames the game needs, frame " + i);
        }
        aim.frame(++updates);
        aim.held(true, false, now);
        check(!aim.attack(false, true), "and is then over");

        // Not a firearm: the game takes the attack on the frame after the aim went up, and a click of one frame is still passed on.
        aim = new AimInput();
        check(aim.held(false, true, now) && !aim.attack(true, false), "what is swung is not an attack on the frame of the click, when the game would not take it");
        aim.frame(++updates);
        for (int i = 0; i < AimInput.FRAMES_PRESSED; i++) {
            check(aim.held(false, false, now + frame) && aim.attack(false, false), "a click of one frame is passed on the frame after, held down, frame " + i);
            aim.frame(++updates);
        }
        check(!aim.attack(false, false), "and is then over");
        aim = new AimInput();
        aim.held(true, false, now);
        aim.frame(++updates);
        aim.held(true, true, now);
        check(aim.attack(true, false), "with the aim already held a click of what is swung is an attack at once");
        aim.frame(++updates);
        aim.frame(++updates);
        aim.frame(++updates);
        aim.held(true, true, now);
        check(aim.attack(true, false), "and the button held down goes on being one");

        // A game that is not taking attacks does not have its aim held for good.
        aim = new AimInput();
        aim.held(false, true, now);
        for (int i = 0; i < 20; i++) {
            aim.frame(++updates);
            aim.held(false, false, now);
        }
        check(!aim.held(false, false, now + AimInput.TAIL_NANOS + frame), "a click the game never asked after is dropped");
    }

    private static void aFirearmsShotWaitsForThePhysicsWorld() {
        long now = 1_000L;
        AimInput aim = new AimInput();
        // Two hundred frames a second: the physics world updates on every other frame.
        int frames = 0;
        check(aim.held(false, true, now) && !aim.attack(true, true), "a click holds the aim and is not yet an attack");
        aim.frame(++frames / 2);
        int waited = 1;
        while (!aim.attack(false, true)) {
            check(aim.held(false, false, now), "the aim stays held while the shot waits, frame " + waited);
            aim.frame(++frames / 2);
            waited++;
        }
        check(waited > AimInput.FRAMES_TO_BEAR, "the shot waited past FRAMES_TO_BEAR frames, " + waited);
        check(frames / 2 >= AimInput.UPDATES_TO_BEAR, "for UPDATES_TO_BEAR updates of the physics world, " + frames / 2);
        for (int i = 1; i < AimInput.FRAMES_PRESSED; i++) {
            aim.frame(++frames / 2);
            check(aim.held(false, false, now) && aim.attack(false, true), "and the click is then held down, frame " + i);
        }

        // The count the game keeps runs on from wherever it stood when the aim went up.
        aim = new AimInput();
        aim.frame(1000);
        aim.held(false, true, now);
        for (int i = 0; i < AimInput.FRAMES_TO_BEAR; i++) {
            aim.frame(1001);
            aim.held(false, true, now);
        }
        check(!aim.attack(true, true), "FRAMES_TO_BEAR frames with one update of the physics world are not enough");
        aim.frame(1001 + AimInput.UPDATES_TO_BEAR);
        aim.held(false, true, now);
        check(aim.attack(true, true), "and once the updates are in, the shot goes");

        // Paused: the physics world is not updated at all.
        aim = new AimInput();
        aim.frame(5);
        aim.held(false, true, now);
        aim.attack(true, true);
        for (int i = 0; i <= AimInput.FRAMES_OWED; i++) {
            aim.frame(5);
            aim.held(false, false, now);
            check(!aim.attack(false, true), "a click while paused is not an attack, frame " + i);
        }
        check(!aim.held(false, false, now + AimInput.TAIL_NANOS + 1), "and is dropped, the aim down after its tail");
        aim.frame(50);
        check(!aim.attack(false, true), "so it does not go off once the game runs again");
    }

    private static void fieldOfViewEasesToTheAimedZoomAndBack() {
        fieldOfView.rest();
        float set = FieldOfView.setTanHalfVertical();
        check(fieldOfView.zoom() == 1f && fieldOfView.tanHalfVertical() == set, "unaimed, the picture is drawn at the field of view that was set");
        fieldOfView.ease(false, 0.016f);
        check(fieldOfView.zoom() == 1f, "and stays there");
        fieldOfView.ease(true, FieldOfView.ZOOM_SECONDS);
        float afterOne = fieldOfView.zoom();
        check(near(afterOne, FieldOfView.AIMED_ZOOM + (1f - FieldOfView.AIMED_ZOOM) / (float) Math.E),
                "one time constant covers all but 1/e of the way");
        fieldOfView.rest();
        for (int i = 0; i < 7; i++) {
            fieldOfView.ease(true, FieldOfView.ZOOM_SECONDS / 7f);
        }
        check(near(fieldOfView.zoom(), afterOne), "the easing does not depend on the frame rate");
        for (int i = 0; i < 120; i++) {
            fieldOfView.ease(true, 0.016f);
        }
        check(fieldOfView.zoom() == FieldOfView.AIMED_ZOOM, "it settles on the aimed zoom exactly");
        check(near(fieldOfView.tanHalfVertical(), set * FieldOfView.AIMED_ZOOM), "which narrows the tangent the picture is drawn with");
        check(near(FieldOfView.setTanHalfVertical(), set), "and leaves the field of view that was set");
        fieldOfView.ease(false, 0.016f);
        check(fieldOfView.zoom() > FieldOfView.AIMED_ZOOM && fieldOfView.zoom() < 1f, "lowering the sights eases back, never at once");
        for (int i = 0; i < 120; i++) {
            fieldOfView.ease(false, 0.016f);
        }
        check(fieldOfView.zoom() == 1f, "and settles on exactly 1");
        fieldOfView.ease(true, 0.016f);
        fieldOfView.rest();
        check(fieldOfView.zoom() == 1f, "with no picture drawn it is unzoomed at once");
    }

    private static void headTrackingReachesTheCaptureOfEitherViewpointVersion() {
        Agent.Patch capture = Agent.viewpointPatches().get(0);
        for (String descriptor : List.of("(Lviewpoint/core/Frame;Lzombie/iso/IsoCell;Lzombie/characters/IsoGameCharacter;F)V",
                "(Lviewpoint/core/Frame;Lzombie/iso/IsoCell;Lzombie/characters/IsoGameCharacter;FFLjava/util/function/Predicate;)V")) {
            byte[] subject = ClassFile.of().build(ClassDesc.ofInternalName("viewpoint/camera/ThirdPerson"), type -> type
                    .withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL)
                    .withMethodBody("capture", MethodTypeDesc.ofDescriptor(descriptor), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                            code -> code.return_()));
            java.lang.classfile.MethodModel patched = ClassFile.of().parse(capture.rewrite().apply(subject)).methods().get(0);
            boolean hooked = patched.code().orElseThrow().elementStream().anyMatch(element ->
                    element instanceof java.lang.classfile.instruction.InvokeInstruction call && call.name().equalsString("viewpointShot"));
            check(hooked, "the head's turn is added as Project Viewpoint's capture " + descriptor + " returns");
        }
    }

    private static void viewpointsCameraLetsGoOfASaveLeft() throws ReflectiveOperationException {
        java.lang.reflect.Field world = ViewpointCamera.class.getDeclaredField("world"), player = ViewpointCamera.class.getDeclaredField("capturedFor");
        world.setAccessible(true);
        player.setAccessible(true);
        WorldQuery map = (WorldQuery) world.get(null);
        map.look(new zombie.iso.IsoCell(), 0);
        player.set(null, new zombie.characters.IsoPlayer() {});
        java.lang.reflect.Field lean = ViewpointCamera.class.getDeclaredField("leanX");
        lean.setAccessible(true);
        lean.setFloat(null, 0.3f);
        ViewpointCamera.forget();
        check(!map.mapped() && player.get(null) == null,
                "a save left, Project Viewpoint's camera holds neither the map nor the player it was last drawn for into the next");
        float[] eye = new float[3];
        ViewpointCamera.leanTheEye(eye);
        check(eye[0] == 0f && eye[1] == 0f && eye[2] == 0f, "nor the lean it last added at the eye");
    }

    /** LinuxKeys answers core by Windows' virtual-key code, which cameraunlock-core's keys.json gives for each name. */
    private static void onLinuxEachKeyCoreAsksAboutIsTheGamesKeyOfThatName() throws IOException {
        Map<String, Integer> fromCore = new HashMap<>();
        java.util.regex.Matcher entry = java.util.regex.Pattern.compile("\\{\"name\": \"(\\w+)\", \"vk\": \"0x([0-9A-F]{2})\"")
                .matcher(Files.readString(Path.of("cameraunlock-core", "data", "keys.json")));
        while (entry.find()) {
            fromCore.put(entry.group(1), Integer.parseInt(entry.group(2), 16));
        }
        Map<String, Integer> ours = KeyNames.virtualKeys();
        check(fromCore.size() > 90 && !ours.isEmpty(), "keys.json is read: " + fromCore.size() + " names with a code");
        for (Map.Entry<String, Integer> name : ours.entrySet()) {
            check(name.getValue().equals(fromCore.get(name.getKey())),
                    name.getKey() + " is asked about as 0x" + Integer.toHexString(name.getValue()) + ", which keys.json gives as " + fromCore.get(name.getKey()));
        }
        int pageUp = 201, leftShift = 42, rightShift = 54, enter = 28, keypadEnter = 156, escape = 1;
        check(Arrays.equals(KeyNames.codes(0x21), new int[] {pageUp}) && Arrays.equals(KeyNames.codes(0x10), new int[] {leftShift, rightShift})
                        && Arrays.equals(KeyNames.codes(0xA0), new int[] {leftShift}) && Arrays.equals(KeyNames.codes(0x0D), new int[] {enter, keypadEnter})
                        && Arrays.equals(KeyNames.codes(0x1B), new int[] {escape}),
                "a key is the game's key of its name, Shift either Shift, and Enter either Enter, as Windows reports them");
        int leftCtrl = 29, rightCtrl = 157, leftAlt = 56, rightAlt = 184;
        check(Arrays.equals(KeyNames.codes(0x11), new int[] {leftCtrl, rightCtrl}) && Arrays.equals(KeyNames.codes(0x12), new int[] {leftAlt, rightAlt})
                        && Arrays.equals(KeyNames.codes(0xA1), new int[] {rightShift}) && Arrays.equals(KeyNames.codes(0xA2), new int[] {leftCtrl})
                        && Arrays.equals(KeyNames.codes(0xA3), new int[] {rightCtrl}) && Arrays.equals(KeyNames.codes(0xA4), new int[] {leftAlt})
                        && Arrays.equals(KeyNames.codes(0xA5), new int[] {rightAlt}),
                "Ctrl and Alt are either of the pair, and each side its own key");
        check(KeyNames.codes(0xBA) == null && KeyNames.codes(0x87) == null && KeyNames.codes(0x2C) == null && KeyNames.codes(0x5D) == null,
                "and a punctuation key, F24, Print and Menu, which the game does not read, are none");
    }

    /** LinuxKeys: core's key source on Linux, answered from the game's keys as the logic thread last read them. */
    private static void onLinuxTheHotkeysHearTheKeysTheGameRead() {
        int pageUp = 201, leftShift = 42;
        java.util.Set<Integer> gameDown = new java.util.HashSet<>();
        long now = 1_000_000_000L, frame = TimeUnit.MILLISECONDS.toNanos(16);
        LinuxKeys.letGo();
        check(!LinuxKeys.down(0x21) && !LinuxKeys.down(0x10) && !LinuxKeys.down(0x2C) && !LinuxKeys.down(300),
                "a key is up until a reading says otherwise, and a code past 255 is never down");
        gameDown.add(pageUp);
        gameDown.add(leftShift);
        check(!LinuxKeys.read(gameDown::contains, NO_BUTTON, now), "the first reading after the keys were let go does not follow on");
        check(LinuxKeys.down(0x21) && LinuxKeys.down(0x10) && LinuxKeys.down(0xA0) && !LinuxKeys.down(0xA1),
                "a key core asked about is down once the game reads it down, and Shift is read before core first asks about it, so a"
                        + " chord's first press has it");
        gameDown.remove(leftShift);
        LinuxKeys.read(gameDown::contains, NO_BUTTON, now += frame);
        gameDown.add(leftShift);
        check(LinuxKeys.read(gameDown::contains, NO_BUTTON, now += frame) && LinuxKeys.down(0x10) && LinuxKeys.down(0x21),
                "the next frame's reading follows on, and Shift is down for the left Shift");
        gameDown.clear();
        check(!LinuxKeys.read(gameDown::contains, NO_BUTTON, now += LinuxKeys.LONGEST_GAP_NANOS + 1) && !LinuxKeys.down(0x21),
                "a reading after a long frame does not follow on, so what core heard across it is dropped");
        gameDown.add(pageUp);
        LinuxKeys.read(gameDown::contains, NO_BUTTON, now += frame);
        LinuxKeys.letGo();
        check(!LinuxKeys.down(0x21), "a save left lets every key go");
    }

    /** A hotkey one of the game's key bindings is also on is said, chord or not, and by its name or its code. */
    private static void aHotkeyTheGameAlsoActsOnIsSaid() {
        int b = 48, f9 = 67, k = 37;
        java.util.Map<String, String> rows = new java.util.TreeMap<>(java.util.Map.of("FirstPersonKey", "Delete, ScrollLock, Ctrl+Shift+B",
                "CycleQualityKey", "F9, Pause", "SplitScreenKey", "0x4B", "CycleStyleKey", ""));
        List<String> lines = Tracking.keysTheGameShares(rows, code -> code == b ? binding("Crafting UI", false)
                : code == f9 ? binding("Toggle Voice", true) : code == k ? binding("Display FPS", false) : null);
        check(lines.equals(List.of(
                        "CycleQualityKey F9 is also the game's key binding \"Toggle Voice\" on Ctrl+Shift+that key, so a press of it with Ctrl+Shift held does both",
                        "FirstPersonKey Ctrl+Shift+B is also the game's key binding \"Crafting UI\", which the game acts on whatever Shift, Ctrl or Alt is held, so a press of it does both",
                        "SplitScreenKey 0x4B is also the game's key binding \"Display FPS\", which the game acts on whatever Shift, Ctrl or Alt is held, so a press of it does both")),
                "a chord on B, F9 and K by its code are each said with the binding on them and the modifiers it needs, and an empty row is passed over: " + lines);
        check(Tracking.keysTheGameShares(rows, code -> null).isEmpty(), "and nothing is said where the game has no binding on them");
    }

    /** A press of the first person key core never answers is said, one it answers is not, and a key the file has lost is named. */
    private static void aPressForAnotherViewThatCameToNothingIsSaid() {
        long ms = 1_000_000L, late = SwitchKeyWatch.ANSWER_NANOS + ms;
        java.util.function.IntPredicate none = code -> false, scrollLock = code -> code == 70, delete = code -> code == 211;
        SwitchKeyWatch watch = new SwitchKeyWatch();
        watch.listen("ScrollLock", "ScrollLock", "Delete, ScrollLock");
        check(watch.frame(scrollLock, none, false, 0) == null && watch.frame(none, none, true, 400 * ms) == null
                && watch.frame(none, none, false, 400 * ms + late) == null, "a press core answers is not said");
        watch.frame(scrollLock, none, false, 0);
        check(watch.frame(none, none, false, SwitchKeyWatch.ANSWER_NANOS) == null, "nor one it may still answer");
        String lost = watch.frame(none, none, false, late);
        check(lost != null && lost.startsWith("FirstPersonKey ScrollLock went down"), "one it never answers is: " + lost);
        check(watch.frame(none, none, false, 2 * late) == null, "and once");
        watch.frame(scrollLock, none, false, 0);
        watch.frame(scrollLock, none, false, 1200 * ms);
        check(watch.frame(none, none, false, 1200 * ms + SwitchKeyWatch.ANSWER_NANOS) == null, "each tap of several is waited for from its own press");
        check(watch.frame(none, scrollLock, false, 1200 * ms + late) == null, "a key still down is not given up on");
        check(watch.frame(none, none, false, 1200 * ms + late) != null, "and is once it is let go");
        watch.frame(scrollLock, none, false, 0);
        String dropped = watch.dropped("the game is taking text", scrollLock);
        check(dropped != null && dropped.contains("the game is taking text"), "a press the mod drops is said with why: " + dropped);
        check(watch.dropped("the game is taking text", scrollLock) == null && watch.dropped("the options screen is up", none) == null,
                "once for each reason, and never with no key down");
        check(watch.frame(none, none, false, late) == null, "and core is not waited on for it");
        String unbound = watch.frame(delete, none, false, 0);
        check(unbound != null && unbound.startsWith("Delete was pressed") && unbound.contains("the row holds ScrollLock"),
                "a key the row comes with and the file does not name is said: " + unbound);
        check(watch.frame(delete, none, false, 0) == null, "once");
        SwitchKeyWatch beside = new SwitchKeyWatch();
        beside.listen("ScrollLock", "ScrollLock", "ScrollLock");
        check(beside.frame(delete, none, false, 0) == null, "Delete left out for Project Viewpoint is not missing");
        SwitchKeyWatch chord = new SwitchKeyWatch();
        chord.listen("Ctrl+Delete", "Ctrl+Delete", "Delete");
        check(chord.frame(delete, none, false, 0) == null, "nor is a key the file names in a chord");
    }

    /** Esc in a save takes down the game's menu and leaves the options screen in it marked visible: the hotkeys were dropped from then on. */
    private static void escOutOfTheOptionsScreenGivesTheKeysBack() {
        check("the options screen is up".equals(Tracking.whyDropped(false, true, false, true, true)), "with the options screen up, a key pressed is one being chosen");
        check(Tracking.whyDropped(false, true, false, false, true) == null, "with the menu gone the options screen is gone with it, whatever it is marked");
        check(Tracking.whyDropped(false, true, false, true, false) == null, "nor is it up in the menu alone");
        check(Tracking.whyDropped(true, true, false, false, false) != null && Tracking.whyDropped(false, false, false, false, false) != null
                && Tracking.whyDropped(false, true, true, false, false) != null, "a new save, a long frame and the game's text boxes drop the keys as before");
    }

    /** The screen says a port that stays shut, once each time it is lost, and nothing while head tracking is off. */
    private static void aPortThatStaysShutIsSaidOnce() {
        long over = PortWatch.UNHEARD_NANOS;
        PortWatch port = new PortWatch();
        check(!port.unheard(false, false, 0) && !port.unheard(false, false, 2 * over), "nothing is said while head tracking is not wanted");
        check(!port.unheard(true, false, 3 * over) && !port.unheard(true, true, 3 * over + 1) && !port.unheard(true, false, 4 * over + 1),
                "nor of a port another program lets go of in time");
        check(!port.unheard(false, false, 5 * over) && !port.unheard(true, false, 5 * over), "and the time head tracking was off is not counted");
        check(port.unheard(true, false, 6 * over) && !port.unheard(true, false, 9 * over), "a port that stays shut is said, once");
        check(!port.unheard(true, true, 10 * over) && !port.unheard(true, false, 11 * over) && port.unheard(true, false, 12 * over), "and again when it is lost again");
    }

    /** The port Headstart passes, with every player's port after it still a port, and anything else refused with the property named. */
    private static void headstartsPortIsReadWithRoomForEveryPlayer() {
        check(Tracking.givenPort("4300") == 4300, "a port is read as itself");
        check(Tracking.givenPort(String.valueOf(65536 - View.COUNT)) == 65536 - View.COUNT, "the highest port that leaves the last player 65535 is taken");
        for (String bad : new String[] {"", "x", "0", "-1", String.valueOf(65537 - View.COUNT)}) {
            try {
                Tracking.givenPort(bad);
                check(false, "\"" + bad + "\" is refused");
            } catch (IllegalArgumentException refused) {
                check(refused.getMessage().contains(Agent.UDP_PORT_PROPERTY), "\"" + bad + "\" is refused, naming the property: " + refused.getMessage());
            }
        }
    }

    private static Tracking.GameBinding binding(String name, boolean chord) {
        return new Tracking.GameBinding(name, chord, chord, false);
    }

    private static final java.util.function.IntPredicate NO_BUTTON = button -> false;

    /** A mouse button in a key row, written as its Windows virtual-key code, is heard on Linux from the game's mouse. */
    private static void onLinuxTheHotkeysHearTheMouseButtons() {
        java.util.Set<Integer> buttonsDown = new java.util.HashSet<>();
        long now = 2_000_000_000L, frame = TimeUnit.MILLISECONDS.toNanos(16);
        LinuxKeys.letGo();
        check(!LinuxKeys.down(0x04) && !LinuxKeys.down(0x06) && !LinuxKeys.down(0x01) && !LinuxKeys.down(0x02) && !LinuxKeys.down(0x05),
                "a mouse button is up until a reading says otherwise");
        buttonsDown.add(2);
        LinuxKeys.read(key -> false, buttonsDown::contains, now);
        check(LinuxKeys.down(0x04) && !LinuxKeys.down(0x01) && !LinuxKeys.down(0x02), "the middle button, the game's 2, is 0x04, and left and right stay up");
        buttonsDown.clear();
        buttonsDown.add(0);
        buttonsDown.add(1);
        buttonsDown.add(4);
        LinuxKeys.read(key -> false, buttonsDown::contains, now += frame);
        check(LinuxKeys.down(0x01) && LinuxKeys.down(0x02) && LinuxKeys.down(0x06) && !LinuxKeys.down(0x04) && !LinuxKeys.down(0x05),
                "left is 0x01, right 0x02 and the second side button 0x06");
        LinuxKeys.down(0x03);
        LinuxKeys.read(key -> true, button -> true, now += frame);
        check(!LinuxKeys.down(0x03), "and 0x03, Ctrl+Break, is no mouse button and no key the game reads");
        LinuxKeys.letGo();
    }

    private static void aKeyChosenOnTheOptionsScreenIsWrittenAsTheFileSpellsIt() {
        int pageUp = 201, f6 = 64, two = 3, keypad5 = 76, backslash = 43, leftShift = 42, minus = 12, keypadEnter = 156;
        check(KeyNames.text(new KeyNames.Binding(pageUp, false, false, false)).equals("PageUp")
                        && KeyNames.text(new KeyNames.Binding(f6, false, true, false)).equals("Ctrl+F6")
                        && KeyNames.text(new KeyNames.Binding(two, true, false, false)).equals("Shift+Alpha2")
                        && KeyNames.text(new KeyNames.Binding(keypad5, false, false, true)).equals("Alt+Keypad5"),
                "a key and its modifier are written as CameraUnlock.ini spells them");
        check(KeyNames.text(new KeyNames.Binding(0, false, false, false)).isEmpty(), "and no key as an empty list");
        check(!KeyNames.usable(backslash) && !KeyNames.usable(minus) && !KeyNames.usable(leftShift) && !KeyNames.usable(keypadEnter)
                        && !KeyNames.usable(KeyNames.ESCAPE) && !KeyNames.usable(10001) && KeyNames.usable(pageUp),
                "punctuation, a modifier on its own, Enter on the keypad, Esc and the mouse buttons are not keys a row can name");
        check(KeyNames.shown("PageUp").equals(new KeyNames.Binding(pageUp, false, false, false))
                        && KeyNames.shown("Ctrl+F6").equals(new KeyNames.Binding(f6, false, true, false))
                        && KeyNames.shown("").equals(new KeyNames.Binding(0, false, false, false)),
                "a key list of one key shows as that key, and an empty one as none");
        check(KeyNames.shown("Ctrl+Shift+G, 0xBA, F6").equals(new KeyNames.Binding(f6, false, false, false)) && !KeyNames.shownWhole("Ctrl+Shift+G, 0xBA, F6")
                        && KeyNames.shownWhole("Alt+Keypad5") && KeyNames.shownWhole(""),
                "a list the game's control cannot show whole shows the first of it that it can, and is said not to be shown whole");
        check(KeyNames.shown("Ctrl+Shift+G").equals(new KeyNames.Binding(0, false, false, false)), "and one with no key the control can show shows none");
        for (Map.Entry<String, String> defaults : Config.DEFAULT_KEYS.entrySet()) {
            if (!defaults.getKey().equals("FirstPersonKey") && !defaults.getKey().equals("CycleQualityKey")) {
                check(KeyNames.shownWhole(defaults.getValue()), "the keys a row comes with, " + defaults.getValue() + ", show whole on the options screen");
            }
        }
        // FirstPersonKey and CycleQualityKey come with more keys by owner ruling than the game's control shows.
        String firstPerson = Config.DEFAULT_KEYS.get("FirstPersonKey"), quality = Config.DEFAULT_KEYS.get("CycleQualityKey");
        int delete = 211, f9 = 67;
        check(KeyNames.shown(firstPerson).equals(new KeyNames.Binding(delete, false, false, false))
                        && OptionsLayout.keyTip(OptionsLayout.KEY_ROWS[0], firstPerson).contains("CameraUnlock.ini holds Delete or Scroll Lock"),
                "the first person key's three show as Delete, with its tip naming all three: "
                        + OptionsLayout.keyTip(OptionsLayout.KEY_ROWS[0], firstPerson));
        check(KeyNames.shown(quality).equals(new KeyNames.Binding(f9, false, false, false))
                        && OptionsLayout.keyTip(OptionsLayout.KEY_ROWS[1], quality).contains("CameraUnlock.ini holds F9 or Pause"),
                "the graphics mode key's two show as F9, with its tip naming both: " + OptionsLayout.keyTip(OptionsLayout.KEY_ROWS[1], quality));
        for (OptionsLayout.KeyRow row : OptionsLayout.KEY_ROWS) {
            check(Config.DEFAULT_KEYS.containsKey(row.id()), row.id() + " on the options screen is a key list row with keys it comes with");
        }
        check(OptionsLayout.KEY_ROWS.length == Config.DEFAULT_KEYS.size(), "and every key list row is on the options screen");
    }

    private static void firstPersonKeysReplaceTheStockOnes() {
        int shift = KeySubstitutions.LEFT_SHIFT, alt = KeySubstitutions.LEFT_ALT, control = KeySubstitutions.LEFT_CONTROL;
        int rightMouse = KeySubstitutions.RIGHT_MOUSE, c = KeySubstitutions.C, x = 45;
        check(new KeySubstitutions.Keys(shift, 0).equals(KeySubstitutions.substitute("Sprint", alt, 0)), "Left Shift sprints");
        check(new KeySubstitutions.Keys(alt, 0).equals(KeySubstitutions.substitute("Run", shift, 0)), "the jog moves to Left Alt");
        check(KeySubstitutions.substitute("Sprint", shift, 0) == null, "a sprint already on Left Shift is the player's own binding");
        check(new KeySubstitutions.Keys(rightMouse, 0).equals(KeySubstitutions.substitute("Aim", control, rightMouse)),
                "the aim gives up Left Ctrl and keeps the right mouse button");
        check(new KeySubstitutions.Keys(x, 0).equals(KeySubstitutions.substitute("Aim", x, control)), "wherever Left Ctrl was");
        check(new KeySubstitutions.Keys(rightMouse, 0).equals(KeySubstitutions.substitute("Aim", control, 0)),
                "an aim that was on Left Ctrl alone goes to the right mouse button");
        check(KeySubstitutions.substitute("Aim", x, rightMouse) == null, "an aim that was never on Left Ctrl is left alone");
        check(new KeySubstitutions.Keys(c, control).equals(KeySubstitutions.substitute("Crouch", c, 0)), "C and Left Ctrl crouch");
        check(new KeySubstitutions.Keys(x, control).equals(KeySubstitutions.substitute("Crouch", x, 0)),
                "a crouch the player moved keeps its key and gains Left Ctrl");
        check(new KeySubstitutions.Keys(c, control).equals(KeySubstitutions.substitute("Crouch", 0, 0)), "an unbound crouch gets both");
        check(KeySubstitutions.substitute("Crouch", control, 0) == null, "a crouch already on Left Ctrl is left alone");
        for (String vanilla : new String[] {"ReloadWeapon", "Melee", "Interact", "Attack/Click", "Hotbar 1",
                "Equip/Turn On/Off Light Source", "Toggle Inventory", "Rack Firearm", "ManualFloorAtk"}) {
            check(KeySubstitutions.substitute(vanilla, 19, 0) == null, vanilla + " is left as the player has it");
        }
        for (String name : KeySubstitutions.NAMES) {
            check(KeySubstitutions.substitute(name, 0, 0) != null, name + " is named as substituted and is");
        }
    }

    private static void pointerComesOutForTheInventoryKeyAPanelAndAClickedButton() {
        PointerMode.Inventory leave = PointerMode.Inventory.LEAVE, open = PointerMode.Inventory.OPEN, close = PointerMode.Inventory.CLOSE;
        PointerMode pointer = new PointerMode();
        check(pointer.update(false, false, false, 0) == leave && !pointer.on(), "the look has the mouse to begin with");
        check("false".equals(pointer.describe()), "and the trace says so");

        check(pointer.update(true, false, false, 0) == open && pointer.on() && pointer.byKey(),
                "the inventory key opens the inventory and brings the pointer out");
        check("true key".equals(pointer.describe()), "for the key");
        check(pointer.update(false, false, false, 0) == leave && pointer.on(), "and it stays out");
        check(pointer.update(true, false, false, 0) == close && !pointer.on(), "the key again closes the inventory and goes back to the look");

        pointer.update(true, false, false, 0);
        check(pointer.update(false, true, false, 0) == close && !pointer.on(), "Escape closes it too");
        check(pointer.update(false, true, false, 0) == leave && !pointer.on(), "and Escape with the inventory shut is the game's own");

        check(pointer.update(false, false, true, 0) == leave && pointer.on(), "a click of the button brings the pointer out and leaves the inventory alone");
        check("true clicked".equals(pointer.describe()), "for the click");
        check(pointer.update(false, false, false, 0) == leave && pointer.on() && pointer.escapeTakes(), "and it stays out once the button is let go");
        check(pointer.update(false, false, true, 0) == leave && !pointer.on(), "the next click puts it back");
        pointer.update(false, false, true, 0);
        check(pointer.update(false, true, false, 0) == leave && !pointer.on(), "and so does Escape, which leaves the inventory alone");
        pointer.update(false, false, true, 0);
        pointer.update(true, false, false, 0);
        check(pointer.update(true, false, false, 0) == close && !pointer.on(), "closing the inventory goes back to the look past a click too");

        pointer.update(false, false, true, 0);
        pointer.update(false, false, false, 1);
        check("true panel+clicked".equals(pointer.describe()), "a menu opened from it keeps the pointer");
        check(pointer.update(false, false, true, 1) == leave && !pointer.on(), "until the button is clicked again, past the menu");
        check(pointer.update(false, false, false, 1) == leave && !pointer.on(), "which no longer holds it");
        pointer.update(false, false, false, 0);

        pointer.update(true, false, false, 0);
        check(pointer.update(false, false, true, 0) == close && !pointer.on(), "a click with the inventory key's pointer out closes the inventory and goes back to the look");
        pointer.open();
        check(pointer.update(false, false, true, 0) == close && !pointer.on(), "and so does a click with a container opened from the look");
        pointer.update(false, false, false, 1);
        check(pointer.on(), "a panel opening brings the pointer out");
        check(pointer.update(false, false, true, 1) == leave && !pointer.on(), "and a click puts it back, leaving the panel open");
        check(pointer.update(false, false, true, 1) == leave && pointer.on(), "the next click brings it out again");
        pointer.update(false, false, true, 1);
        pointer.update(false, false, false, 0);

        pointer.update(false, false, false, 2);
        check(pointer.on(), "two panels open");
        pointer.update(false, false, false, 1);
        check(pointer.on(), "one of them closed");
        check(pointer.update(false, true, false, 1) == leave && pointer.on(), "Escape does not take the pointer from a panel");
        check(pointer.update(true, false, false, 1) == open && "true key+panel".equals(pointer.describe()), "the inventory opens beside a panel");
        check(pointer.update(true, false, false, 1) == close && !pointer.on(), "closing the inventory goes back to the look past the panel left open");
        pointer.update(false, false, false, 1);
        check(!pointer.on(), "which no longer brings the pointer out");
        pointer.update(false, false, false, 2);
        check(pointer.on(), "another panel opening does");
        pointer.update(false, false, false, 1);
        check(!pointer.on(), "until it closes");
        pointer.update(false, false, false, 0);
        pointer.update(false, false, false, 1);
        check(pointer.on(), "a panel closed and opened again brings the pointer out again");

        pointer.update(true, false, false, 1);
        pointer.reset();
        check(!pointer.on() && !pointer.byKey(), "turning the view off puts everything back");
        check(pointer.update(false, false, false, 3) == leave && !pointer.on(), "panels already open when the view comes on do not take the look");
        pointer.update(false, false, false, 4);
        check(pointer.on(), "one more does");

        pointer.reset();
        pointer.update(false, false, true, 0);
        pointer.forNewest(1);
        pointer.update(false, false, false, 1);
        check(pointer.on(), "a menu opened with the button's pointer out holds it");
        pointer.menuShut();
        check(pointer.update(false, false, false, 0) == leave && !pointer.on(), "taking the menu down goes back to the look, past the click");
        pointer.update(true, false, false, 0);
        pointer.forNewest(1);
        pointer.menuShut();
        check(pointer.update(false, false, false, 0) == leave && pointer.on() && pointer.byKey(), "but leaves the inventory open");

        PointerMode kept = new PointerMode();
        kept.keepPanels(true);
        check(kept.update(true, false, false, 0) == open && kept.on(), "with the panels kept up, the inventory key still brings the pointer out");
        check(kept.update(true, false, false, 0) == leave && !kept.on(), "and the key again goes back to the look, leaving the panels up");
        kept.update(true, false, false, 0);
        check(kept.update(false, true, false, 0) == leave && !kept.on(), "Escape goes back to the look and leaves them up");
        kept.update(true, false, false, 0);
        check(kept.update(false, false, true, 0) == leave && !kept.on(), "so does a click of the button");
        kept.open();
        check(kept.update(false, false, true, 0) == leave && !kept.on(), "and one after a container opened from the look");
        kept.keepPanels(false);
        kept.update(true, false, false, 0);
        check(kept.update(true, false, false, 0) == close, "with the panels no longer kept, the key closes them again");
    }

    private static void lootPanelFollowsTheCrosshairOncePerThing() {
        LootFollow follow = new LootFollow();
        long ms = 1_000_000L;
        check(follow.looking(0), "the first frame looks for what the crosshair is on");
        check(!follow.looking(50 * ms), "the next frames do not");
        check(follow.looking(100 * ms), "a tenth of a second later it looks again");
        Object shelf = new Object(), fridge = new Object();
        check(!follow.asks(null, 0), "the crosshair on nothing asks for nothing");
        check(follow.asks(shelf, 0), "on a shelf, the panel is asked to show it");
        follow.taken(true);
        check(!follow.asks(shelf, 1000 * ms), "and once it shows it, not again while the crosshair stays on it");
        check(follow.asks(fridge, 1000 * ms), "a fridge next is asked for");
        follow.taken(false);
        check(!follow.asks(fridge, 1100 * ms), "one the panel did not take is not asked for at once");
        check(follow.asks(fridge, 1250 * ms), "but a quarter of a second later");
        follow.taken(true);
        check(!follow.asks(null, 1300 * ms) && follow.asks(fridge, 1400 * ms), "looking away and back at it asks again");
        follow.reset();
        check(follow.looking(1401 * ms) && follow.asks(fridge, 1401 * ms), "after a reset it looks and asks at once");
    }

    private static void keptPanelsShowAfterThePointerFoldWhileAimingAndAreLetGo() {
        KeptPanels kept = new KeptPanels();
        check(kept.frame(false, true, false) == KeptPanels.Act.NONE && !kept.kept(), "with the option off nothing is asked of the panels");
        check(kept.frame(true, true, false) == KeptPanels.Act.SHOW && kept.kept(), "the option coming on shows them");
        kept.notShown();
        check(kept.kept(), "where the game had not made them they are still kept, so I and Esc go on leaving them open");
        check(kept.frame(true, true, false) == KeptPanels.Act.SHOW, "and they are shown on the next frame");
        check(kept.frame(true, true, false) == KeptPanels.Act.NONE, "and then left as they are while the look has the mouse");
        check(kept.frame(true, false, false) == KeptPanels.Act.NONE && kept.frame(true, false, false) == KeptPanels.Act.NONE,
                "with the pointer out they are the game's, folding as it folds them");
        check(kept.frame(true, true, false) == KeptPanels.Act.SHOW, "the look taking the mouse back shows them again");
        check(kept.frame(true, true, true) == KeptPanels.Act.FOLD, "aiming folds them");
        check(kept.frame(true, true, true) == KeptPanels.Act.NONE, "once");
        check(kept.frame(true, false, true) == KeptPanels.Act.NONE && kept.frame(true, true, true) == KeptPanels.Act.NONE,
                "while the sights are up, the pointer going out and the look coming back do not show them");
        check(kept.frame(true, true, false) == KeptPanels.Act.SHOW, "lowering the sights shows them again");
        check(kept.frame(false, true, false) == KeptPanels.Act.LET_GO && !kept.kept(), "the option going off lets go of them");
        check(kept.frame(false, true, false) == KeptPanels.Act.NONE, "once");
        kept.frame(true, true, true);
        kept.reset();
        check(!kept.kept() && kept.frame(true, true, false) == KeptPanels.Act.SHOW, "after a reset, as on leaving the save, they are shown as from the start");
        KeptPanels owed = new KeptPanels();
        owed.frame(true, true, false);
        owed.notShown();
        check(owed.frame(false, true, false) == KeptPanels.Act.LET_GO && !owed.kept(), "the option going off before they could be shown lets go of them all the same");
        owed.frame(true, true, false);
        owed.notShown();
        check(owed.frame(true, true, true) == KeptPanels.Act.FOLD && owed.frame(true, true, false) == KeptPanels.Act.SHOW,
                "a show still owed as the sights come up gives way to the fold, and they are shown as the sights go down");
        KeptPanels aimingFirst = new KeptPanels();
        check(aimingFirst.frame(true, true, true) == KeptPanels.Act.SHOW && aimingFirst.frame(true, true, true) == KeptPanels.Act.FOLD,
                "the option coming on while aiming shows them and then folds them for the sights");
    }

    private static void heldInteractTakesAllFromAContainerWithSomethingInIt() {
        check(ClickRules.held(false, true, false, false) == ClickRules.Held.TAKE_ALL, "held on a container a tap would show, with something in it, it takes all of it");
        check(ClickRules.held(false, true, true, false) == ClickRules.Held.AS_TAP, "held on an empty one, it does what a tap does");
        check(ClickRules.held(false, false, false, false) == ClickRules.Held.AS_TAP, "and on what a tap does not show in the loot panel");
        check(ClickRules.held(true, false, false, true) == ClickRules.Held.CLIMB && ClickRules.held(true, true, false, true) == ClickRules.Held.CLIMB,
                "held on a window that can be climbed through, it climbs, before anything else there");
        check(ClickRules.held(false, true, false, true) == ClickRules.Held.TAKE_ALL, "a container to take from comes before a hole at the reticle");
        check(ClickRules.held(false, true, true, true) == ClickRules.Held.HOLE, "past an empty container the hole is climbed through");
        check(ClickRules.held(false, false, false, true) == ClickRules.Held.HOLE, "as it is with nothing else there");
        check(!ClickRules.holeMatters(true, false, false) && !ClickRules.holeMatters(false, true, false),
                "no hole is looked for where a window or a container decides the hold");
        check(ClickRules.holeMatters(false, true, true) && ClickRules.holeMatters(false, false, false), "and one is where nothing else does");
        check(InteractWords.line("E", "Loot Shelves", "Take All").equals("[E] Loot Shelves   [Hold E] Take All"), "the label says both, the key named from its binding");
        check(InteractWords.line("E", "Loot Shelves", "Loot Shelves").equals("[E] Loot Shelves"), "and only the tap where holding does the same");
        check(InteractWords.Does.TAKE_ALL.key.equals("IGUI_invpage_Loot_all") && !InteractWords.Does.TAKE_ALL.named, "in the loot panel's own words for its button");
    }

    private static byte[] subjectWithField(String name, ClassDesc type, int flags) {
        return ClassFile.of().build(ClassDesc.of("com.cameraunlock.zomboid.Subject"), subject ->
                subject.withFlags(ClassFile.ACC_PUBLIC).withField(name, type, flags));
    }

    private static boolean staticIntAccepted(byte[] classBytes, String field) {
        try {
            CallSite.requireStaticInt(classBytes, field);
            return true;
        } catch (IllegalStateException rejected) {
            return false;
        }
    }

    private static void staticIntFieldIsRequiredAsDeclared() {
        int publicStatic = ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC;
        if (!staticIntAccepted(subjectWithField("x", ConstantDescs.CD_int, publicStatic), "x")) {
            throw new AssertionError("a static int field is accepted");
        }
        if (staticIntAccepted(subjectWithField("column", ConstantDescs.CD_int, publicStatic), "x")) {
            throw new AssertionError("a class without the field is rejected");
        }
        if (staticIntAccepted(subjectWithField("x", ConstantDescs.CD_float, publicStatic), "x")) {
            throw new AssertionError("a field of another type is rejected");
        }
        if (staticIntAccepted(subjectWithField("x", ConstantDescs.CD_int, ClassFile.ACC_PUBLIC), "x")) {
            throw new AssertionError("an instance field is rejected");
        }
        if (staticIntAccepted(subjectWithField("x", ConstantDescs.CD_int, publicStatic | ClassFile.ACC_FINAL), "x")) {
            throw new AssertionError("a final field is rejected");
        }
    }

    private static Agent.Patch hookAfterTarget(String owner) {
        return new Agent.Patch(owner, "run after target", classBytes -> CallSite.insertAfter(classBytes, RUN, TARGET, HOOK));
    }

    private static void transformerHasNoGapOnceEveryPatchIsIn() throws Throwable {
        Agent.PatchTransformer transformer = new Agent.PatchTransformer(List.of(hookAfterTarget(RUN.owner())));
        if (transformer.transform(null, "com/cameraunlock/zomboid/Other", null, null, subjectCallingTarget(1)) != null) {
            throw new AssertionError("a class no patch names is left alone");
        }
        byte[] hooked = transformer.transform(null, RUN.owner(), null, null, subjectCallingTarget(1));
        if (hooked == null) {
            throw new AssertionError("the class a patch names is rewritten");
        }
        if (transformer.gap() != null) {
            throw new AssertionError("no gap once the one patch is in, got: " + transformer.gap());
        }
    }

    private static void exceptionTheGameCaughtFromTheModIsWrittenOnce() throws Exception {
        // What the tests before this wrote is no part of what is read back.
        int before = Files.readString(logs.resolve(Log.FILE_NAME)).length();
        RuntimeException theGames = new RuntimeException("the game's own");
        theGames.setStackTrace(new StackTraceElement[] {new StackTraceElement("zombie.gameStates.IngameState", "render", "IngameState.java", 1)});
        Log.caughtByTheGame(theGames);
        for (int frame = 0; frame < 3; frame++) {
            RuntimeException fromTheMod = new RuntimeException("thrown in a hook");
            fromTheMod.setStackTrace(new StackTraceElement[] {
                    new StackTraceElement("com.cameraunlock.zomboid.FirstPerson", "afterWorldRender", "FirstPerson.java", 1),
                    new StackTraceElement("zombie.gameStates.IngameState", "renderFrameInternal", "IngameState.java", 1)});
            Log.caughtByTheGame(new IllegalStateException("wrapped by the game", fromTheMod));
        }
        String written = Files.readString(logs.resolve(Log.FILE_NAME)).substring(before);
        check(!written.contains("the game's own"), "an exception none of which came through the mod is left to the game's log");
        check(written.split("the game caught this from the mod", -1).length == 2, "a fault that comes every frame is written once, got: " + written);
        check(written.contains("thrown in a hook") && written.contains("FirstPerson.afterWorldRender"), "it is written with its cause and where in the mod it was thrown");
    }

    private static void exceptionWhoseCausesLoopIsLookedThroughOnce() {
        RuntimeException outer = new RuntimeException("the game's wrapper");
        RuntimeException inner = new RuntimeException("its cause", outer);
        outer.initCause(inner);
        for (RuntimeException each : new RuntimeException[] {outer, inner}) {
            each.setStackTrace(new StackTraceElement[] {new StackTraceElement("zombie.gameStates.IngameState", "render", "IngameState.java", 1)});
        }
        // A daemon, so that one looping for ever fails the check and the run still ends.
        ExecutorService looking = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "cause loop check");
            thread.setDaemon(true);
            return thread;
        });
        try {
            looking.submit(() -> Log.caughtByTheGame(outer)).get(10, TimeUnit.SECONDS);
        } catch (Exception failed) {
            throw new AssertionError("an exception whose causes loop is looked through and left, got: " + failed, failed);
        } finally {
            looking.shutdownNow();
        }
    }

    private static String takenByTheHook;

    public static void takes(String argument) {
        takenByTheHook = argument;
    }

    private static void hookIsGivenAStaticMethodsFirstArgument() throws Throwable {
        ClassDesc string = ConstantDescs.CD_String;
        MethodTypeDesc take = MethodTypeDesc.of(ConstantDescs.CD_void, string, string);
        byte[] subject = ClassFile.of().build(ClassDesc.of("com.cameraunlock.zomboid.SubjectWithStaticMethod"), type -> type
                .withFlags(ClassFile.ACC_PUBLIC)
                .withMethodBody("take", take, ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, code -> code.return_()));
        CallSite.Method within = new CallSite.Method("com/cameraunlock/zomboid/SubjectWithStaticMethod", "take", "(Ljava/lang/String;Ljava/lang/String;)V");
        CallSite.Method hook = new CallSite.Method("com/cameraunlock/zomboid/Tests", "takes", "(Ljava/lang/String;)V");
        byte[] hooked = CallSite.insertBeforeReturns(subject, within, code -> CallSite.passFirstStaticArgument(code, hook));
        MethodHandles.lookup().defineClass(hooked).getMethod("take", String.class, String.class).invoke(null, "first", "second");
        check("first".equals(takenByTheHook), "the hook is given the first argument of a static method, got: " + takenByTheHook);
    }

    private static void transformerLeavesAClassItCannotPatchAloneAndNamesTheGap() throws Throwable {
        // Two patches on a class that is really loaded, so the gap is not "no class". The first
        // fits and the second does not: nothing that went in before makes up for the one missing.
        String loaded = "com/cameraunlock/zomboid/Tests";
        Agent.Patch fits = hookAfterTarget(loaded);
        Agent.Patch doesNotFit = new Agent.Patch(loaded, "missing after target", classBytes ->
                CallSite.insertAfter(classBytes, new CallSite.Method(RUN.owner(), "missing", "()V"), TARGET, HOOK));
        Agent.PatchTransformer transformer = new Agent.PatchTransformer(List.of(fits, doesNotFit));
        byte[] hooked = transformer.transform(null, loaded, null, null, subjectCallingTarget(1));
        if (hooked == null) {
            throw new AssertionError("the patch that fits still goes in");
        }
        String gap = transformer.gap();
        if (gap == null || !gap.contains("missing after target")) {
            throw new AssertionError("the gap names the patch that is not in, got: " + gap);
        }

        Agent.PatchTransformer alone = new Agent.PatchTransformer(List.of(hookAfterTarget(loaded)));
        if (alone.transform(null, loaded, null, null, subjectCallingTarget(2)) != null) {
            throw new AssertionError("a class whose only patch does not fit is loaded unchanged");
        }
        if (alone.gap() == null) {
            throw new AssertionError("a patch that did not fit is a gap");
        }
    }

    private static void transformerNamesAClassTheGameDoesNotHave() {
        Agent.PatchTransformer transformer = new Agent.PatchTransformer(
                List.of(hookAfterTarget("com/cameraunlock/zomboid/NoSuchClass")));
        String gap = transformer.gap();
        if (gap == null || !gap.contains("no class com/cameraunlock/zomboid/NoSuchClass")) {
            throw new AssertionError("a class that cannot be found is a gap, got: " + gap);
        }
    }

    private static void transformerOfPatchesApartNamesEachThatIsNotIn() {
        String loaded = "com/cameraunlock/zomboid/Tests";
        Agent.Patch missing = new Agent.Patch(loaded, "missing after target", classBytes ->
                CallSite.insertAfter(classBytes, new CallSite.Method(RUN.owner(), "missing", "()V"), TARGET, HOOK));
        Agent.Patch absent = new Agent.Patch(loaded, "absent after target", classBytes ->
                CallSite.insertAfter(classBytes, new CallSite.Method(RUN.owner(), "absent", "()V"), TARGET, HOOK));
        Agent.PatchTransformer transformer = new Agent.PatchTransformer(List.of(missing, hookAfterTarget(loaded), absent,
                hookAfterTarget("com/cameraunlock/zomboid/NoSuchClass")));
        transformer.transform(null, loaded, null, null, subjectCallingTarget(1));
        String gaps = transformer.gaps();
        if (gaps == null || !gaps.contains("missing after target") || !gaps.contains("absent after target")
                || !gaps.contains("no class com/cameraunlock/zomboid/NoSuchClass") || gaps.contains("Tests.run after target")) {
            throw new AssertionError("each patch that is not in is named, and the one that is in is not, got: " + gaps);
        }
        Agent.PatchTransformer whole = new Agent.PatchTransformer(List.of(hookAfterTarget(loaded)));
        whole.transform(null, loaded, null, null, subjectCallingTarget(1));
        if (whole.gaps() != null) {
            throw new AssertionError("with every patch in there is nothing to name, got: " + whole.gaps());
        }
    }
}
