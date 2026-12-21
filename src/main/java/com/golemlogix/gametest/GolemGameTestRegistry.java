package com.golemlogix.gametest;

import com.golemlogix.GolemLogixMod;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Consumer;

/**
 * The game tests of GolemGameTests, registered the 1.21.5+ way: every test method is a test function in the registry, and a
 * test instance runs it in the empty structure with its time limit. Generated from the old @GameTest annotations; loaded only when
 * game tests are enabled (see GolemLogixMod), as this package is not in the release jar.
 */
public final class GolemGameTestRegistry {
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, GolemLogixMod.MOD_ID);
    /** Test name, function, time limit (ticks), setup ticks. */
    /** A test method (some declare checked exceptions). */
    private interface Body {
        void run(GameTestHelper helper) throws Exception;
    }

    private record Test(String name, Body body, int maxTicks, int setupTicks) {
        Consumer<GameTestHelper> function() {
            return helper -> {
                try {
                    body.run(helper);
                } catch (RuntimeException e) {
                    throw e;
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            };
        }
    }

    private static final List<Test> TESTS = List.of(
            new Test("arraystructure", GolemGameTests::arrayStructure, 100, 0),
            new Test("arraydressesitself", GolemGameTests::arrayDressesItself, 120, 0),
            new Test("saturatorautocraftsplates", GolemGameTests::saturatorAutocraftsPlates, 3400, 0),
            new Test("saturatorplatetree", GolemGameTests::saturatorPlateTree, 2000, 0),
            new Test("saturatorgatewayatwing", GolemGameTests::saturatorGatewayAtWing, 1000, 0),
            new Test("arraycapacity", GolemGameTests::arrayCapacity, 100, 0),
            new Test("baretowerstart", GolemGameTests::bareTowerStart, 100, 0),
            new Test("lonecorelinksdown", GolemGameTests::loneCoreLinksDown, 100, 0),
            new Test("storageneedschannel", GolemGameTests::storageNeedsChannel, 100, 0),
            new Test("pipesandbusesaresteps", GolemGameTests::pipesAndBusesAreSteps, 40, 0),
            new Test("onlydeviceswithchannellookactive", GolemGameTests::onlyDevicesWithChannelLookActive, 100, 0),
            new Test("pipeplugseparateslines", GolemGameTests::pipePlugSeparatesLines, 100, 0),
            new Test("expanderfaceisanexit", GolemGameTests::expanderFaceIsAnExit, 100, 0),
            new Test("conduitsstayinside", GolemGameTests::conduitsStayInside, 100, 0),
            new Test("atlantplacesasdoubleblock", GolemGameTests::atlantPlacesAsDoubleBlock, 100, 0),
            new Test("storageroundtrip", GolemGameTests::storageRoundTrip, 200, 0),
            new Test("linelimit", GolemGameTests::lineLimit, 200, 0),
            new Test("pipelimit", GolemGameTests::pipeLimit, 200, 0),
            new Test("devicescarrylikebasicpipes", GolemGameTests::devicesCarryLikeBasicPipes, 200, 0),
            new Test("countershowsitsnode", GolemGameTests::counterShowsItsNode, 200, 0),
            new Test("coppertankkeepsfluid", GolemGameTests::copperTankKeepsFluid, 100, 0),
            new Test("coppertankjoins", GolemGameTests::copperTankJoins, 100, 0),
            new Test("coppertankbucket", GolemGameTests::copperTankBucket, 100, 0),
            new Test("formationbusplaces", GolemGameTests::formationBusPlaces, 200, 0),
            new Test("annihilationbusmines", GolemGameTests::annihilationBusMines, 400, 0),
            new Test("annihilationbusclicks", GolemGameTests::annihilationBusClicks, 200, 0),
            new Test("formationbusroundrobin", GolemGameTests::formationBusRoundRobin, 240, 0),
            new Test("exportbusroundrobin", GolemGameTests::exportBusRoundRobin, 120, 0),
            new Test("exportbuskeeps", GolemGameTests::exportBusKeeps, 160, 0),
            new Test("exportbusslotwindow", GolemGameTests::exportBusSlotWindow, 60, 0),
            new Test("annihilationbusattacks", GolemGameTests::annihilationBusAttacks, 140, 0),
        new Test("annihilationbuswithtemper", GolemGameTests::annihilationBusWithTemper, 140, 0),
            new Test("annihilationbusrefills", GolemGameTests::annihilationBusRefills, 300, 0),
            new Test("annihilationbustempered", GolemGameTests::annihilationBusTempered, 120, 0),
            new Test("annihilationbuswindow", GolemGameTests::annihilationBusWindow, 100, 0),
            new Test("formationbuswindow", GolemGameTests::formationBusWindow, 100, 0),
            new Test("notransitthroughthearray", GolemGameTests::noTransitThroughTheArray, 200, 0),
            new Test("denserunscomefirst", GolemGameTests::denseRunsComeFirst, 200, 0),
            new Test("onecorerunsthenetwork", GolemGameTests::oneCoreRunsTheNetwork, 200, 0),
            new Test("peripheralsfollowchanges", GolemGameTests::peripheralsFollowChanges, 200, 0),
            new Test("telegraphlinksanoutpost", GolemGameTests::telegraphLinksAnOutpost, 200, 0),
            new Test("telegraphwritesastack", GolemGameTests::telegraphWritesAStack, 100, 0),
            new Test("telegraphreachesanotherdimension", GolemGameTests::telegraphReachesAnotherDimension, 200, 0),
            new Test("networkfollowschanges", GolemGameTests::networkFollowsChanges, 200, 0),
            new Test("busesmoveitems", GolemGameTests::busesMoveItems, 300, 0),
            new Test("copieddiskcountsonce", GolemGameTests::copiedDiskCountsOnce, 60, 0),
            new Test("bussleepsandwakes", GolemGameTests::busSleepsAndWakes, 200, 0),
            new Test("coresendscargosamples", GolemGameTests::coreSendsCargoSamples, 100, 0),
            new Test("interfacekeepsstockandaccepts", GolemGameTests::interfaceKeepsStockAndAccepts, 300, 0),
            new Test("intakeatonce", GolemGameTests::intakeAtOnce, 100, 0),
            new Test("busadaptstoload", GolemGameTests::busAdaptsToLoad, 400, 0),
            new Test("interfacemenuamounts", GolemGameTests::interfaceMenuAmounts, 300, 0),
            new Test("provideroutputside", GolemGameTests::providerOutputSide, 60, 0),
            new Test("drivebaydoorfollowswindow", GolemGameTests::driveBayDoorFollowsWindow, 60, 0),
            new Test("mainframeassemblesandcrafts", GolemGameTests::mainframeAssemblesAndCrafts, 400, 0),
            new Test("catalogstorescraftingcards", GolemGameTests::catalogStoresCraftingCards, 300, 0),
            new Test("concentratorgroupsproviders", GolemGameTests::concentratorGroupsProviders, 100, 0),
            new Test("interfacecraftsmissingstock", GolemGameTests::interfaceCraftsMissingStock, 400, 0),
            new Test("autocrafttree", GolemGameTests::autocraftTree, 400, 0),
            new Test("calculatorforemanafterquickjob", GolemGameTests::calculatorForemanAfterQuickJob, 200, 0),
            new Test("fuzzycraftingtakessubstitutes", GolemGameTests::fuzzyCraftingTakesSubstitutes, 300, 0),
            new Test("fuzzyprocessingbytag", GolemGameTests::fuzzyProcessingByTag, 300, 0),
            new Test("fuzzycardonbuses", GolemGameTests::fuzzyCardOnBuses, 300, 0),
            new Test("fuzzycardoninterface", GolemGameTests::fuzzyCardOnInterface, 300, 0),
            new Test("autocraftprocessing", GolemGameTests::autocraftProcessing, 400, 0),
            new Test("autocraftfluidoutput", GolemGameTests::autocraftFluidOutput, 200, 0),
            new Test("networkneedssource", GolemGameTests::networkNeedsSource, 100, 0),
            new Test("formationorientsatlants", GolemGameTests::formationOrientsAtlants, 100, 0),
            new Test("fluiddisks", GolemGameTests::fluidDisks, 200, 0),
            new Test("interfaceacceptsfluids", GolemGameTests::interfaceAcceptsFluids, 200, 0),
            new Test("interfacestocksfluidperslot", GolemGameTests::interfaceStocksFluidPerSlot, 300, 0),
            new Test("interfacemoddedfluids", GolemGameTests::interfaceModdedFluids, 300, 0),
            new Test("diskstoreroundtrip", GolemGameTests::diskStoreRoundTrip, 100, 0),
            new Test("piperunnermovescontinuously", GolemGameTests::pipeRunnerMovesContinuously, 20, 0),
            new Test("craftplannerrows", GolemGameTests::craftPlannerRows, 40, 0),
            new Test("saturatoranvilforgesbyhand", GolemGameTests::saturatorAnvilForgesByHand, 120, 0),
            new Test("chronometerslotislocked", GolemGameTests::chronometerSlotIsLocked, 40, 0),
            new Test("terminalmenuactions", GolemGameTests::terminalMenuActions, 200, 0),
            new Test("craftingterminalgrid", GolemGameTests::craftingTerminalGrid, 200, 0),
            new Test("patternencoder", GolemGameTests::patternEncoder, 100, 0),
            new Test("jobpersistence", GolemGameTests::jobPersistence, 200, 0),
            new Test("dataiscomplete", GolemGameTests::dataIsComplete, 100, 0),
            new Test("chronometerupgrade", GolemGameTests::chronometerUpgrade, 100, 0),
            new Test("bookdataisvalid", GolemGameTests::bookDataIsValid, 100, 0),
            new Test("bayhastenslots", GolemGameTests::bayHasTenSlots, 100, 0),
            new Test("cabinetistwobytwo", GolemGameTests::cabinetIsTwoByTwo, 100, 0),
            new Test("cabinetbreaksasone", GolemGameTests::cabinetBreaksAsOne, 200, 0),
            new Test("cabinetplacementbyplayer", GolemGameTests::cabinetPlacementByPlayer, 100, 0),
            new Test("cabinetcountsonce", GolemGameTests::cabinetCountsOnce, 200, 0),
            new Test("busfilterkeepsslots", GolemGameTests::busFilterKeepsSlots, 100, 0),
            new Test("everyblockisharvestable", GolemGameTests::everyBlockIsHarvestable, 100, 0),
            new Test("pipelinksbykind", GolemGameTests::pipeLinksByKind, 100, 0),
            new Test("baykeepsslotpositions", GolemGameTests::bayKeepsSlotPositions, 100, 0),
            new Test("bushingreportsload", GolemGameTests::bushingReportsLoad, 200, 0),
            new Test("saturatorfillsfromnetwork", GolemGameTests::saturatorFillsFromNetwork, 300, 0),
            new Test("saturatorformsandrestores", GolemGameTests::saturatorFormsAndRestores, 200, 0),
            new Test("saturatorcrafts", GolemGameTests::saturatorCrafts, 420, 0),
            new Test("arssourcejarpowersnetwork", GolemGameTests::arsSourceJarPowersNetwork, 200, 0),
            new Test("saturatormakessourcegems", GolemGameTests::saturatorMakesSourceGems, 400, 0),
            new Test("saturatorautomation", GolemGameTests::saturatorAutomation, 440, 0),
            new Test("anvilritualirongolem", GolemGameTests::anvilRitualIronGolem, 100, 0),
            new Test("anvilritualsnowgolem", GolemGameTests::anvilRitualSnowGolem, 100, 0),
            new Test("anvilritualcoppergolem", GolemGameTests::anvilRitualCopperGolem, 100, 0),
            new Test("ritualscomefromdata", GolemGameTests::ritualsComeFromData, 20, 0),
            new Test("chronometerfoundanywhere", GolemGameTests::chronometerFoundAnywhere, 20, 0),
            new Test("anvilritualneedswoundedgolem", GolemGameTests::anvilRitualNeedsWoundedGolem, 100, 0),
            new Test("cryosourcefromnetwork", GolemGameTests::cryoSourceFromNetwork, 100, 0),
            new Test("fluidpatterntotals", GolemGameTests::fluidPatternTotals, 20, 0),
            new Test("exportbuspumpscryosource", GolemGameTests::exportBusPumpsCryoSource, 200, 0),
            new Test("interfacestockscryosource", GolemGameTests::interfaceStocksCryoSource, 200, 0),
            new Test("autocraftwithfluid", GolemGameTests::autocraftWithFluid, 400, 0),
            new Test("dispelunbindsgolemmind", GolemGameTests::dispelUnbindsGolemMind, 60, 0),
            new Test("arsdispelevent", GolemGameTests::arsDispelEvent, 40, 0),
            new Test("periscopeseestanks", GolemGameTests::periscopeSeesTanks, 200, 0),
            new Test("periscopefilterandaccess", GolemGameTests::periscopeFilterAndAccess, 200, 0),
            new Test("importdenylist", GolemGameTests::importDenyList, 200, 0),
            new Test("storagepriority", GolemGameTests::storagePriority, 300, 0),
            new Test("buspriorityrank", GolemGameTests::busPriorityRank, 200, 0),
            new Test("autocraftthroughsaturator", GolemGameTests::autocraftThroughSaturator, 700, 0),
            new Test("autocraftmachinethencrafting", GolemGameTests::autocraftMachineThenCrafting, 600, 0),
            new Test("autocraftwithfullstorage", GolemGameTests::autocraftWithFullStorage, 500, 0),
            new Test("blueprintmatchesarray", GolemGameTests::blueprintMatchesArray, 100, 0),
            new Test("saturatorblueprint", GolemGameTests::saturatorBlueprint, 100, 0),
            new Test("busskipsitsowncontainer", GolemGameTests::busSkipsItsOwnContainer, 300, 0),
            new Test("busupgradeslots", GolemGameTests::busUpgradeSlots, 100, 0),
            new Test("calculatorcompressedcoprocessors", GolemGameTests::calculatorCompressedCoprocessors, 100, 0),
            new Test("redstonemodes", GolemGameTests::redstoneModes, 100, 0),
            new Test("providerwaitsforresult", GolemGameTests::providerWaitsForResult, 500, 0),
            new Test("precraftseveraltargets", GolemGameTests::precraftSeveralTargets, 400, 0),
            new Test("saturatorcoolers", GolemGameTests::saturatorCoolers, 200, 0),
            new Test("saturatorredstonemodule", GolemGameTests::saturatorRedstoneModule, 400, 0),
            new Test("resonatoronlyfeedschronometers", GolemGameTests::resonatorOnlyFeedsChronometers, 200, 0),
            new Test("cryojarfeedsnetwork", GolemGameTests::cryoJarFeedsNetwork, 120, 0),
            new Test("distillationtowerfillsjar", GolemGameTests::distillationTowerFillsJar, 200, 0),
            new Test("cryomixersnowandice", GolemGameTests::cryoMixerSnowAndIce, 300, 0),
            new Test("providerreturnslots", GolemGameTests::providerReturnSlots, 100, 0),
            new Test("mixerautooutput", GolemGameTests::mixerAutoOutput, 200, 0),
            new Test("saturatorautooutput", GolemGameTests::saturatorAutoOutput, 700, 0),

            // Extra tests for Annihilation Bus and complex Autocrafting
            new Test("annihilationbusunbreakable", GolemGameTestsExtra::annihilationBusUnbreakable, 200, 0),
            new Test("annihilationbusliquidandair", GolemGameTestsExtra::annihilationBusLiquidAndAir, 180, 0),
            new Test("annihilationbuschestwithcontents", GolemGameTestsExtra::annihilationBusChestWithContents, 200, 0),
            new Test("annihilationbusdoublechest", GolemGameTestsExtra::annihilationBusDoubleChest, 200, 0),
            new Test("annihilationbustwoblockbedordoor", GolemGameTestsExtra::annihilationBusTwoBlockBedOrDoor, 200, 0),
            new Test("annihilationbuscropgrowntoggle", GolemGameTestsExtra::annihilationBusCropGrownToggle, 250, 0),
            new Test("annihilationbusfullnetworkwaits", GolemGameTestsExtra::annihilationBusFullNetworkWaits, 250, 0),
            new Test("annihilationbussilktouch", GolemGameTestsExtra::annihilationBusSilkTouch, 200, 0),
            new Test("annihilationbusfortune", GolemGameTestsExtra::annihilationBusFortune, 350, 0),
            new Test("annihilationbusefficiency", GolemGameTestsExtra::annihilationBusEfficiency, 200, 0),
            new Test("annihilationbuswrongtool", GolemGameTestsExtra::annihilationBusWrongTool, 200, 0),
            new Test("annihilationbusdurabilitywithoutautocraft", GolemGameTestsExtra::annihilationBusDurabilityWithoutAutocraft, 250, 0),
            new Test("annihilationbusnontoolinslot", GolemGameTestsExtra::annihilationBusNonToolInSlot, 250, 0),
            new Test("annihilationbusemptyallowliststopsallmodes", GolemGameTestsExtra::annihilationBusEmptyAllowListStopsAllModes, 250, 0),
            new Test("annihilationbusdenylistfiltersitem", GolemGameTestsExtra::annihilationBusDenyListFiltersItem, 200, 0),
            new Test("annihilationbusrightclickbonemeal", GolemGameTestsExtra::annihilationBusRightClickBoneMeal, 200, 0),
            new Test("annihilationbusrightclickshearsonsheep", GolemGameTestsExtra::annihilationBusRightClickShearsOnSheep, 200, 0),
            new Test("annihilationbusrightclickbucketwater", GolemGameTestsExtra::annihilationBusRightClickBucketWater, 200, 0),
            new Test("annihilationbusrightclicklever", GolemGameTestsExtra::annihilationBusRightClickLever, 200, 0),
            new Test("annihilationbusattackignorespetsandnamedandarmorstands", GolemGameTestsExtra::annihilationBusAttackIgnoresPetsAndNamedAndArmorStands, 250, 0),
            new Test("annihilationbusattackgrownonlysparesbabies", GolemGameTestsExtra::annihilationBusAttackGrownOnlySparesBabies, 250, 0),
            new Test("annihilationbusattackspawneggfilter", GolemGameTestsExtra::annihilationBusAttackSpawnEggFilter, 200, 0),
            new Test("annihilationbusattacknoknockback", GolemGameTestsExtra::annihilationBusAttackNoKnockback, 200, 0),
            new Test("annihilationbusredstonemodes", GolemGameTestsExtra::annihilationBusRedstoneModes, 350, 0),
            new Test("annihilationbusnetworkofflinestops", GolemGameTestsExtra::annihilationBusNetworkOfflineStops, 250, 0),
            new Test("annihilationbusfacingupanddown", GolemGameTestsExtra::annihilationBusFacingUpAndDown, 250, 0),
            new Test("annihilationbusbrokenmidmining", GolemGameTestsExtra::annihilationBusBrokenMidMining, 200, 0),
            new Test("annihilationbustwobusessameblock", GolemGameTestsExtra::annihilationBusTwoBusesSameBlock, 200, 0),
            new Test("annihilationbusrefilldoesnottakedifferentitem", GolemGameTestsExtra::annihilationBusRefillDoesNotTakeDifferentItem, 250, 0),
            new Test("autocraftnestedmultistep", GolemGameTestsExtra::autocraftNestedMultiStep, 400, 0),
            new Test("autocraftcompetingjobs", GolemGameTestsExtra::autocraftCompetingJobs, 400, 0),
            new Test("autocraftjobcancelledmidwayrefunds", GolemGameTestsExtra::autocraftJobCancelledMidwayRefunds, 300, 0),
            new Test("brokencalculatorrefundstonetwork", GolemGameTestsExtra::brokenCalculatorRefundsToNetwork, 300, 0),
            new Test("autocraftfluidinputfromfluidoutput", GolemGameTestsExtra::autocraftFluidInputFromFluidOutput, 400, 0),
            new Test("autocraftcalculatorremovedmidjob", GolemGameTestsExtra::autocraftCalculatorRemovedMidJob, 300, 0),
            // Stock Manometer
            new Test("stockmanometerthresholdabove", GolemGameTestsExtra::stockManometerThresholdAbove, 100, 0),
            new Test("stockmanometerreceivers", GolemGameTestsExtra::stockManometerReceivers, 20, 0),
            new Test("stockmanometerthresholdbelow", GolemGameTestsExtra::stockManometerThresholdBelow, 100, 0),
            new Test("stockmanometerthresholdanalog", GolemGameTestsExtra::stockManometerThresholdAnalog, 100, 0),
            new Test("stockmanometerhysteresislatch", GolemGameTestsExtra::stockManometerHysteresisLatch, 120, 0),
            new Test("stockmanometerfluidghost", GolemGameTestsExtra::stockManometerFluidGhost, 100, 0),
            new Test("stockmanometerautocraftmodulepulse", GolemGameTestsExtra::stockManometerAutocraftModulePulse, 150, 0),
            new Test("stockmanometermenuandpayloadandsaveload", GolemGameTestsExtra::stockManometerMenuAndPayloadAndSaveLoad, 100, 0),
            new Test("stockmanometerredstonelampneighbor", GolemGameTestsExtra::stockManometerRedstoneLampNeighbor, 100, 0),
            // Stock Requester / Copper Order Ledger
            new Test("stockrequesterkeepstargetamount", GolemGameTestsExtra::stockRequesterKeepsTargetAmount, 100, 0),
            new Test("stockrequestersinglejobperitem", GolemGameTestsExtra::stockRequesterSingleJobPerItem, 100, 0),
            new Test("stockrequesterstatusesnopatternandmissing", GolemGameTestsExtra::stockRequesterStatusesNoPatternAndMissing, 100, 0),
            new Test("stockrequesterfluidtarget", GolemGameTestsExtra::stockRequesterFluidTarget, 100, 0),
            new Test("stockrequesterzeroamountemptyandoffline", GolemGameTestsExtra::stockRequesterZeroAmountEmptyAndOffline, 150, 0),
            // Cryo-Diode
            new Test("cryodiodestorageandcraftingisolated", GolemGameTestsExtra::cryoDiodeStorageAndCraftingIsolated, 100, 0),
            new Test("cryodiodeunidirectionalsourceflow", GolemGameTestsExtra::cryoDiodeUnidirectionalSourceFlow, 100, 0),
            new Test("cryodiodebreakleavesbothnetworksworking", GolemGameTestsExtra::cryoDiodeBreakLeavesBothNetworksWorking, 150, 0),
            // Security
            new Test("securityterminalbuildprotection", GolemGameTestsExtra::securityTerminalBuildProtection, 100, 0),
            new Test("securityterminalitempermissions", GolemGameTestsExtra::securityTerminalItemPermissions, 150, 0),
            new Test("securityterminaljeifillprotection", GolemGameTestsExtra::securityTerminalJeiFillProtection, 100, 0),
            new Test("securityterminalbreakblockandcreativebypass", GolemGameTestsExtra::securityTerminalBreakBlockAndCreativeBypass, 100, 0),
            new Test("networkwithoutsecurityterminalallowsall", GolemGameTestsExtra::networkWithoutSecurityTerminalAllowsAll, 100, 0),
            // ASMR
            new Test("asmrtypewriterdingconditions", GolemGameTestsExtra::asmrTypewriterDingConditions, 100, 0),
            new Test("asmrconfigtogglassilenceding", GolemGameTestsExtra::asmrConfigTogglesSilenceDing, 100, 0),
            new Test("asmrrecipemonitorblockedjobstatus", GolemGameTestsExtra::asmrRecipeMonitorBlockedJobStatus, 100, 0),
            new Test("asmrrecipemonitorblockedtickandclientsync", GolemGameTestsExtra::asmrRecipeMonitorBlockedTickAndClientSync, 100, 0),
            // New Autocrafting & Network Tests
            new Test("autocraftcyclicpatternsdonothang", GolemGameTestsExtra::autocraftCyclicPatternsDoNotHang, 100, 0),
            new Test("autocraftselfcycle", GolemGameTestsExtra::autocraftSelfCycle, 60, 0),
            new Test("autocraftthreecycle", GolemGameTestsExtra::autocraftThreeCycle, 60, 0),
            new Test("autocraftfuzzycyclesteps", GolemGameTestsExtra::autocraftFuzzyCycleStepsOver, 60, 0),
            new Test("pipeloopjoinsonce", GolemGameTestsExtra::pipeLoopJoinsOnce, 120, 0),
            new Test("newdevicesindeadnetwork", GolemGameTestsExtra::newDevicesInDeadNetwork, 120, 0),
            new Test("sourcejarputbackisseenatonce", GolemGameTestsExtra::sourceJarPutBackIsSeenAtOnce, 120, 0),
            new Test("networksplitwhentrunkiscut", GolemGameTestsExtra::networkSplitWhenTrunkIsCut, 200, 0),
            new Test("autocrafttwocalculatorsatonce", GolemGameTestsExtra::autocraftTwoCalculatorsAtOnce, 200, 0),
            new Test("autocraftsurvivespowerloss", GolemGameTestsExtra::autocraftSurvivesPowerLoss, 200, 0),
            // Newly added tests (promises & edge cases)
            new Test("autocraftmultistepsurvivesreload", GolemGameTestsExtra::autocraftMultiStepSurvivesReload, 400, 0),
            new Test("autocraftmachinestepsurvivesreload", GolemGameTestsExtra::autocraftMachineStepSurvivesReload, 500, 0),
            new Test("autocrafthugeorder", GolemGameTestsExtra::autocraftHugeOrder, 1500, 0),
            new Test("plannerdeepandhuge", GolemGameTestsExtra::plannerDeepAndHuge, 100, 0),
            new Test("idlecalculatorlendsitssteps", GolemGameTestsExtra::idleCalculatorLendsItsSteps, 800, 0),
            new Test("redstonecalculatorkeepstoitself", GolemGameTestsExtra::redstoneCalculatorKeepsToItself, 200, 0),
            new Test("autocraftmanyportionskeepthesavesmall", GolemGameTestsExtra::autocraftManyPortionsKeepTheSaveSmall, 1800, 0),
            new Test("idlemainframecoreslend", GolemGameTests::idleMainframeCoresLend, 200, 0),
            new Test("cryojarsjoin", GolemGameTests::cryoJarsJoin, 100, 0),
            new Test("fullgigajargrowswithoutloss", GolemGameTests::fullGigaJarGrowsWithoutLoss, 80, 0),
            new Test("temperliftstools", GolemGameTests::temperLiftsTools, 40, 0),
            new Test("towerfillsjarsthroughnetwork", GolemGameTests::towerFillsJarsThroughNetwork, 200, 0),
            new Test("towercountsajaronce", GolemGameTests::towerCountsAJarOnce, 200, 0),
            new Test("gearondisks", GolemGameTestsExtra::gearOnDisks, 40, 0),
            new Test("failedorderswait", GolemGameTestsExtra::failedOrdersWait, 200, 0),
            new Test("terminalsendschanges", GolemGameTestsExtra::terminalSendsChanges, 40, 0),
            new Test("joinedjarfeedsnetwork", GolemGameTests::joinedJarFeedsNetwork, 100, 0),
            new Test("craftingstepcachefollowsthecells", GolemGameTestsExtra::craftingStepCacheFollowsTheCells, 40, 0),
            new Test("securityrevokedwhilewindowopen", GolemGameTestsExtra::securityRevokedWhileWindowOpen, 150, 0),
            new Test("securitypersistsacrossreload", GolemGameTestsExtra::securityPersistsAcrossReload, 100, 0),
            new Test("stockmanometerbelowhysteresis", GolemGameTestsExtra::stockManometerBelowHysteresis, 120, 0),
            new Test("stockmanometersettingssurvivereload", GolemGameTestsExtra::stockManometerSettingsSurviveReload, 100, 0),
            new Test("atlasrejectsbadlayouts", GolemGameTestsExtra::atlasRejectsBadLayouts, 120, 0),
            new Test("redstonemodesonbuses", GolemGameTestsExtra::redstoneModesOnBuses, 300, 0),
            new Test("fuzzyonformationandannihilationbus", GolemGameTestsExtra::fuzzyOnFormationAndAnnihilationBus, 250, 0),
            new Test("providerfeedsanothersidewhenoneisfull", GolemGameTestsExtra::providerFeedsAnotherSideWhenOneIsFull, 400, 0),
            new Test("busthroughputmatchesupgrades", GolemGameTestsExtra::busThroughputMatchesUpgrades, 340, 0),
            new Test("stockrequesterkeepsfluid", GolemGameTestsExtra::stockRequesterKeepsFluid, 320, 0),
            new Test("networkkeepscontentsacrossdiskmove", GolemGameTestsExtra::networkKeepsContentsAcrossDiskMove, 200, 0),
            new Test("manasaturatorunformeddoesnothing", GolemGameTestsExtra::manaSaturatorUnformedDoesNothing, 60, 0),
            new Test("cryomixerwithoutsource", GolemGameTestsExtra::cryoMixerWithoutSourceDoesNothing, 60, 0),
            new Test("distillationtowerwithoutblood", GolemGameTestsExtra::distillationTowerWithoutBloodDoesNothing, 80, 0),
            new Test("manometerandinterfaceedgefixes", GolemGameTestsExtra::manometerAndInterfaceEdgeFixes, 100, 0),
            new Test("autocraftcatalystreusessingleitem", GolemGameTestsExtra::autocraftCatalystReusesSingleItem, 300, 0),
            new Test("autocrafttransitivebyproductnodeadlock", GolemGameTestsExtra::autocraftTransitiveByproductNoDeadlock, 100, 0),
            new Test("crossdimensionnetworkepochshared", GolemGameTestsExtra::crossDimensionNetworkEpochShared, 120, 0),
            new Test("distillationtowerdeliverscarrysource", GolemGameTestsExtra::distillationTowerDeliversCarrySource, 80, 0),
            new Test("olddiskrecountsonbayload", GolemGameTestsExtra::oldDiskRecountsOnBayLoad, 80, 0),
            new Test("noplanwithoutfreecalculator", GolemGameTestsExtra::noPlanWithoutFreeCalculator, 100, 0),
            new Test("channelcountersyncstoclient", GolemGameTestsExtra::channelCounterSyncsToClient, 100, 0),
            new Test("plasmatemperlootingdrops", GolemGameTestsExtra::plasmaTemperLootingDrops, 140, 0),
            // Thaumaturge integration (dual-mode: WITH and WITHOUT Thaumaturge)
            new Test("thaumformationbusfluidtoggle", ThaumaturgeIntegrationTests::formationBusFluidToggle, 140, 0),
            new Test("thaumsoftdepandsourcerequired", ThaumaturgeIntegrationTests::softDepAndSourceRequired, 60, 0),
            new Test("thaumviscondenserdrainjarsfloorsandflux", ThaumaturgeIntegrationTests::visCondenserDrainJarsFloorsAndFlux, 240, 0),
            new Test("thaumcauldronsidedplumbingandphials", ThaumaturgeIntegrationTests::cauldronSidedPlumbingAndPhials, 140, 0),
            new Test("thaumcauldronbrewingicemeltingandcoprocessors", ThaumaturgeIntegrationTests::cauldronBrewingIceMeltingAndCoprocessors, 640, 0),
            new Test("thaumcauldronformationbusautomation", ThaumaturgeIntegrationTests::cauldronFormationBusAutomation, 220, 0),
            new Test("thaumcauldronboiloffgraceandredstone", ThaumaturgeIntegrationTests::cauldronBoilOffGraceAndRedstone, 220, 0),
            new Test("thaumcruciblerecipeanditemaspects", ThaumaturgeIntegrationTests::crucibleRecipeAndItemAspects, 40, 0),
            new Test("thaumhollowheadandsalismundus", ThaumaturgeIntegrationTests::hollowGolemHeadAndSalisMundusRitual, 220, 0),
            new Test("thaumsaturatorrecipes", ThaumaturgeIntegrationTests::thaumaturgeSaturatorRecipes, 380, 0),
            new Test("thauminfusionaltarstabilisers", ThaumaturgeIntegrationTests::infusionAltarStabilisers, 100, 0),
            // Standalone Cryo-Pump & Free Mode removal (dual-mode: WITH and WITHOUT magic mods)
            new Test("cryopumpstandalone", CryoPumpGameTests::cryoPumpStandalone, 300, 0),
            // 2.3.0 Economy & End Rod ritual tests
            new Test("irongolemanvilbonuschance", BalanceAndRitualTests::ironGolemAnvilBonusChance, 40, 0),
            new Test("endrodthreephaseritual", BalanceAndRitualTests::endRodThreePhaseRitual, 400, 0),
            new Test("chronometervstelegraphrange", BalanceAndRitualTests::chronometerVsTelegraphRange, 40, 0),
            // Audit regression tests
            new Test("auditsecuritytakeoverandmenurevocation", AuditRegressionTests::auditSecurityTakeoverAndMenuRevocation, 120, 0),
            new Test("auditinterfacefuzzybucketsnooverstack", AuditRegressionTests::auditInterfaceFuzzyBucketsNoOverstack, 120, 0),
            new Test("auditcryodiodeparalleldedupandsidewaysblocked", AuditRegressionTests::auditCryoDiodeParallelDedupAndSidewaysBlocked, 100, 0),
            new Test("auditterminalfluidsextractonlynovoid", AuditRegressionTests::auditTerminalFluidsExtractOnlyNoVoid, 100, 0),
            new Test("auditterminalshiftclickcapsatonestack", AuditRegressionTests::auditTerminalShiftClickCapsAtOneStack, 100, 0),
            new Test("auditcryojarintegritydetachesorphan", AuditRegressionTests::auditCryoJarIntegrityDetachesOrphan, 100, 0),
            new Test("auditcontainerdata32bitunpacking", AuditRegressionTests::auditContainerData32BitUnpacking, 60, 0),
            new Test("auditdoublechestperiscopesnodoublecount", AuditRegressionTests::auditDoubleChestPeriscopesNoDoubleCount, 100, 0),
            new Test("auditcrossdimensioncraftingkeys", AuditRegressionTests::auditCrossDimensionCraftingKeys, 100, 0),
            new Test("auditproviderreturnsettlesownbatch", AuditRegressionTests::auditProviderReturnSettlesOwnBatch, 140, 0),
            new Test("auditcryomixerandsharedtankdedup", AuditRegressionTests::auditCryoMixerAndSharedTankDedup, 100, 0),
            new Test("auditsharedprovidermulticpureturndoesnotunlockother", AuditRegressionTests::auditSharedProviderMultiCpuReturnDoesNotUnlockOther, 260, 0),
            new Test("auditsidedfluidtankdedup", com.golemlogix.system.NetworkStorageGameTests::auditSidedFluidTankDedup, 40, 0),
            new Test("auditsideditemandinsertonlyfluiddedup", com.golemlogix.system.NetworkStorageGameTests::auditSidedItemAndInsertOnlyFluidDedup, 40, 0),
            // Occultism integration (dual-mode: WITH and WITHOUT Occultism)
            new Test("occultismrecipesandconditions", OccultismGameTests::occultismRecipesAndConditions, 60, 0),
            new Test("occultismperiscopededupandcrossdim", OccultismGameTests::occultismPeriscopeDedupAndCrossDim, 160, 0),
            new Test("occultismouijaslotroutingandrecipes", OccultismGameTests::occultismOuijaSlotRoutingAndRecipes, 100, 0),
            new Test("occultismouijaautooutput", OccultismGameTests::occultismOuijaAutoOutput, 220, 0),
            new Test("occultismouijaunbreakingandpipesourceflow", OccultismGameTests::occultismOuijaUnbreakingAndPipeSourceFlow, 120, 0),
            new Test("occultismprometheusplacementandtiers", OccultismGameTests::occultismPrometheusPlacementAndTiers, 100, 0),
            new Test("occultismprometheusupgradesenchantsandconfig", OccultismGameTests::occultismPrometheusUpgradesEnchantsAndConfig, 100, 0),
            // Botania dormant bridge & Logical Mana Receiver tests
            new Test("botaniadormantgatingandcryopumpauto", BotaniaDormantAndReceiverGameTests::botaniaDormantGatingAndCryoPumpAuto, 60, 0),
            new Test("botaniareceiverconversionremainderandnetworkjars", BotaniaDormantAndReceiverGameTests::botaniaReceiverConversionRemainderAndNetworkJars, 100, 0),
            new Test("botaniareceivercoprocessorcapredstonebackpressureandspark", BotaniaDormantAndReceiverGameTests::botaniaReceiverCoprocessorCapRedstoneBackpressureAndSpark, 120, 0),
            // Wave 2 Server TPS & Client BER Performance stress/soak tests
            new Test("bussleepwakestorm", BusSleepWakeStormGameTest::busSleepWakeStorm, 400, 0),
            new Test("buswakerecovery", BusSleepWakeStormGameTest::busWakeRecovery, 360, 0),
            new Test("networkchunkboundaryandisolation", NetworkChunkBoundaryAndIsolationGameTest::networkChunkBoundaryAndIsolation, 100, 0),
            new Test("chunkborderandcrossdiminvalidation", NetworkChunkBoundaryAndIsolationGameTest::chunkBorderAndCrossDimInvalidation, 100, 0),
            new Test("fuzzynbtfloodperf", PerfStressGameTests::fuzzyNbtFloodPerf, 100, 0),
            new Test("autocraftbackoffsoak", PerfStressGameTests::autocraftBackoffSoak, 280, 0),
            new Test("planningdeferredstatus", PerfStressGameTests::planningDeferredStatus, 160, 0),
            new Test("terminalsyncandcatalogchurn", PerfStressGameTests::terminalSyncAndCatalogChurn, 100, 0),
            new Test("diskstoredirtyautosave", PerfStressGameTests::diskStoreDirtyAutosave, 100, 0),
            new Test("disksavecacheendtoend", PerfStressGameTests::diskSaveCacheEndToEnd, 140, 0),
            new Test("clientbercullingandepoch", PerfStressGameTests::clientBerCullingAndEpoch, 40, 0),
            // Feature 1: Cryo-Void Relief Valve & Cassette Partitioning
            new Test("cryovalveitemandfluidpartition54slots", CryoVoidValveGameTests::itemAndFluidPartition54Slots, 60, 0),
            new Test("cryovalvestrictvoidoverflownospill", CryoVoidValveGameTests::strictVoidOverflowNoSpill, 80, 0),
            new Test("cryovalvedetachstopsvoidingandunmarkednevervoids", CryoVoidValveGameTests::detachStopsVoidingAndUnmarkedNeverVoids, 80, 0),
            new Test("cryovalvemenuactionsandstandalonebench", CryoVoidValveGameTests::valveMenuActionsAndStandaloneBench, 60, 0),
            new Test("cryovalveequalquotasitemandfluid", CryoVoidValveGameTests::equalQuotasItemAndFluid, 80, 0),
            new Test("cryovalveequalfuzzytagquotas", CryoVoidValveGameTests::equalFuzzyTagQuotas, 60, 0),
            new Test("cryovalveblacklistnovoidandsynergy", CryoVoidValveGameTests::blacklistNoVoidAndSynergy, 80, 0),
            // Feature 2 & 3: Copper Reel Rewinder and Brass Setting Caliper
            new Test("rewinderitemandfluidbothdirections", RewinderAndCaliperGameTests::rewinderItemAndFluidBothDirections, 120, 0),
            new Test("rewinderspeedscaling0vs28", RewinderAndCaliperGameTests::rewinderSpeedScaling0Vs28, 60, 0),
            new Test("rewinderpolicyredstoneandcapabilities", RewinderAndCaliperGameTests::rewinderPolicyRedstoneAndCapabilities, 100, 0),
            new Test("caliperinterfaceandsurvivalupgrades", RewinderAndCaliperGameTests::caliperInterfaceAndSurvivalUpgrades, 60, 0),
            new Test("caliperproviderbusesandrewinder", RewinderAndCaliperGameTests::caliperProviderBusesAndRewinder, 60, 0),
            new Test("caliperrotaterewinderpreservesstateandupgrades", RewinderAndCaliperGameTests::caliperRotateRewinderPreservesStateAndUpgrades, 60, 0),
            new Test("caliperrotategolemandvanillablocks", RewinderAndCaliperGameTests::caliperRotateGolemAndVanillaBlocks, 60, 0),
            new Test("caliperrotaterefusesunsafeblocks", RewinderAndCaliperGameTests::caliperRotateRefusesUnsafeBlocks, 60, 0),
            new Test("rewinderrecordsclockworkdiscandtankrotates", RewinderAndCaliperGameTests::rewinderRecordsClockworkDiscAndTankRotates, 60, 0),
            // Cross-feature v2.6.0 integration synergies
            new Test("v260rewinderpartitionhonorandnovoid", CrossFeatureV260GameTests::rewinderPartitionHonorAndNoVoid, 80, 0),
            new Test("v260caliperrewinderandprovidersynergy", CrossFeatureV260GameTests::caliperRewinderAndProviderSynergy, 60, 0),
            // Inline Brass Nameplate Rename & 15s World Ping
            new Test("renameproviderandcassettepersistenceandsearch", RenameAndPingGameTests::renameProviderAndCassettePersistenceAndSearch, 100, 0),
            new Test("concentratorandrecipemonitorpingtargets", RenameAndPingGameTests::concentratorAndRecipeMonitorPingTargets, 120, 0),
            // Diamond-Dusted Punch Card & Per-Input Directional Routing
            new Test("diamondcardupgradeandrecipes", DiamondPunchCardGameTests::diamondCardUpgradeAndRecipes, 100, 0),
            new Test("diamondcardmenuandencoderfaces", DiamondPunchCardGameTests::diamondCardMenuAndEncoderFaces, 100, 0),
            new Test("diamondcardblastfurnacesidedautocraft", DiamondPunchCardGameTests::diamondCardBlastFurnaceSidedAutocraft, 300, 0),
            // Aetherial Aspirator & Phantom Vacuum Copper Golem
            new Test("aspiratorconfigcodecfilterfuzzyandtags", AetherialAspiratorGameTests::aspiratorConfigCodecFilterFuzzyAndTags, 40, 0),
            new Test("aspiratorslottingmenusandgathersuction", AetherialAspiratorGameTests::aspiratorSlottingMenusAndGatherSuction, 80, 0),
            new Test("aspiratoroffhandcuriosfullnetworkzeroloss", AetherialAspiratorGameTests::aspiratorOffhandCuriosFullNetworkZeroLoss, 80, 0),
            new Test("interfacemagnetcapabilitiessuspendflushandrestore", AetherialAspiratorGameTests::interfaceMagnetCapabilitiesSuspendFlushAndRestore, 100, 0),
            new Test("interfacemagnetgatherfiltersredstoneandzeroloss", AetherialAspiratorGameTests::interfaceMagnetGatherFiltersRedstoneAndZeroLoss, 120, 0),
            new Test("interfacemagnetmenuworkflowcaliperanddrop", AetherialAspiratorGameTests::interfaceMagnetMenuWorkflowCaliperAndDrop, 100, 0),
            new Test("aspiratorsimultaneoussmoothglidenomidairteleport", AetherialAspiratorGameTests::aspiratorSimultaneousSmoothGlideNoMidairTeleport, 80, 0),
            // v3.0.1 audit regression & edge-case tests
            new Test("auditcurioselection", AetherialAspiratorGameTests::auditCurioSelection, 70, 0),
            new Test("auditcurioandoffhandbindingedges", AetherialAspiratorGameTests::auditCurioAndOffhandBindingEdges, 70, 0),
            new Test("audittargeteddrop", AetherialAspiratorGameTests::auditTargetedDrop, 80, 0),
            new Test("audittargeteddropownandstationary", AetherialAspiratorGameTests::auditTargetedDropOwnAndStationary, 80, 0),
            new Test("auditfilterstarvation", AetherialAspiratorGameTests::auditFilterStarvation, 120, 0),
            new Test("auditfilterstarvationcontinuousandportable", AetherialAspiratorGameTests::auditFilterStarvationContinuousAndPortable, 120, 0),
            new Test("auditfluidcancel", GolemGameTests::auditFluidCancel, 80, 0),
            new Test("auditterminaldisconnect", GolemGameTests::auditTerminalDisconnect, 70, 0),
            new Test("auditstalemonitor", GolemGameTests::auditStaleMonitor, 70, 0),
            new Test("auditterminalorderlimit", GolemGameTestsExtra::auditTerminalOrderLimit, 70, 0),
            new Test("fluidcanceledgecases", GolemGameTests::fluidCancelEdgeCases, 140, 0),
            new Test("fluiddemolitionandrollbackpersistence", GolemGameTests::fluidDemolitionAndRollbackPersistence, 140, 0),
            new Test("stalecancelcalculatormenuguard", GolemGameTests::staleCancelCalculatorMenuGuard, 70, 0),
            new Test("terminalorderlimitboundaries", GolemGameTestsExtra::terminalOrderLimitBoundaries, 80, 0),
            new Test("terminalsyncreconnectandtelegraph", GolemGameTests::terminalSyncReconnectAndTelegraph, 90, 0),
            // v3.0.1 round 2 probes & regression tests
            new Test("probestalemonitor", GolemGameTests::probeStaleMonitor, 120, 0),
            new Test("probelatemonitor", GolemGameTests::probeLateMonitor, 120, 0),
            new Test("probelatecalculator", GolemGameTests::probeLateCalculator, 120, 0),
            new Test("probeforeignrefund", GolemGameTests::probeForeignRefund, 120, 0),
            new Test("foreignrefunddismantledcoreblocked", GolemGameTests::foreignRefundDismantledCoreBlocked, 120, 0),
            new Test("corereplacementinheritanceandreloadnodupe", GolemGameTests::coreReplacementInheritanceAndReloadNoDupe, 120, 0),
            new Test("cancelcraftingjobpayloadvalidation", GolemGameTests::cancelCraftingJobPayloadValidation, 120, 0),
            new Test("largeofflinecancelanddemolitioncompactconservation", GolemGameTestsExtra::largeOfflineCancelAndDemolitionCompactConservation, 140, 0),
            // v3.0.1 round 3 owner-lineage & succession tests
            new Test("reviewrefundreconnectedcpu", GolemGameTests::reviewRefundReconnectedCpu, 140, 0),
            new Test("reviewdelayedsecondrefund", GolemGameTests::reviewDelayedSecondRefund, 140, 0),
            new Test("reviewpipeatretiredcore", GolemGameTests::reviewPipeAtRetiredCore, 140, 0),
            new Test("reconnectedcpucanceldeliverandchainsuccession", GolemGameTests::reconnectedCpuCancelDeliverAndChainSuccession, 200, 0),
            // Post-3.0.1 six-item code review regression tests
            new Test("review302diskstorepreservesunknownentries", Review302GameTests::diskStorePreservesUnknownEntries, 40, 0),
            new Test("review302mainframecorelimitdroprefunds", Review302GameTests::mainframeCoreLimitDropRefunds, 80, 0),
            new Test("review302craftingjobunknowntargetrefundsvanilla", Review302GameTests::craftingJobUnknownTargetRefundsVanilla, 80, 0),
            new Test("review302aspiratormenunocrosscurioswitch", Review302GameTests::aspiratorMenuNoCrossChronometerSwitch, 40, 0),
            new Test("review302corelineageexceeds16replacements", Review302GameTests::coreLineageExceeds16Replacements, 80, 0),
            new Test("review302cryopumpoddratesexactpersecond", Review302GameTests::cryoPumpOddRatesExactPerSecond, 120, 0),
            new Test("review302followupdiskunknownlocks", Review302GameTests::followupDiskUnknownLocksWritesAndRewinder, 60, 0),
            new Test("review302followupmainframeorphanzerodrops", Review302GameTests::followupMainframeOrphanOfflineZeroDrops, 80, 0),
            new Test("review302followupcorelineage600", Review302GameTests::followupCoreLineageExceeds512Replacements, 60, 0),
            new Test("review302followupvoidvalverefundandpretickbreak", Review302GameTests::followupVoidValveRefundAndPreTickDemolition, 100, 0),
            // Blueprint Arbiter (native recipe conflict resolution across Crafting, Smithing, Cooking, JEI, Fuzzy & CPUs)
            new Test("arbiterterminalcraftingconflictsrefillandjei", BlueprintArbiterGameTests::terminalCraftingConflictsRefillAndJei, 60, 0),
            new Test("arbiterencoderandcpuconflictsallmodes", BlueprintArbiterGameTests::encoderAndCpuConflictsAllModes, 80, 0),
            new Test("audit303counteddynamicremaindersandstalepatterns", BlueprintArbiterGameTests::audit303CountedDynamicRemaindersAndStalePatterns, 100, 0),
            new Test("openterminalrecipereload", BlueprintArbiterGameTests::openTerminalRecipeReload, 60, 0),
            // Export Bus Stock Limit QoL & Bucket [Fluid / Item] mode
            new Test("exportbusbucketitemmodestockandghostux", RewinderAndCaliperGameTests::exportBusBucketItemModeStockAndGhostUx, 200, 0)
    );

    private GolemGameTestRegistry() {
    }

    public static void register(IEventBus modBus) {
        for (Test t : TESTS) {
            FUNCTIONS.register(t.name(), () -> t.function());
        }
        FUNCTIONS.register(modBus);
        modBus.addListener(GolemGameTestRegistry::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(id("default"), new TestEnvironmentDefinition.AllOf(List.of()));
        // Flux-polluting, Infusion-survey, and global-budget-sensitive tests run in separate batches so adjacent test boxes never interfere
        Holder<TestEnvironmentDefinition<?>> fluxCondenserEnv = event.registerEnvironment(id("thaum_flux_condenser"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> fluxBoilEnv = event.registerEnvironment(id("thaum_flux_boiloff"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> infusionStabEnv = event.registerEnvironment(id("thaum_infusion_stabilisers"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> perfFuzzyEnv = event.registerEnvironment(id("perf_fuzzy_isolated"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> perfBackoffEnv = event.registerEnvironment(id("perf_backoff_isolated"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> craftBudgetEnv = event.registerEnvironment(id("craft_budget_isolated"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> aspiratorIface1Env = event.registerEnvironment(id("aspirator_iface_1"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> aspiratorIface2Env = event.registerEnvironment(id("aspirator_iface_2"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> aspiratorIface3Env = event.registerEnvironment(id("aspirator_iface_3"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> aspiratorGlideEnv = event.registerEnvironment(id("aspirator_glide_isolated"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> reviewMainframeCfgEnv = event.registerEnvironment(id("review302_mainframe_cfg"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> reviewPumpCfgEnv = event.registerEnvironment(id("review302_pump_cfg"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> arbiterEnv1 = event.registerEnvironment(id("arbiter_isolated_1"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> arbiterEnv2 = event.registerEnvironment(id("arbiter_isolated_2"), new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> audit303Env = event.registerEnvironment(id("audit303_isolated"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (Test t : TESTS) {
            Holder<TestEnvironmentDefinition<?>> targetEnv = switch (t.name()) {
                case "thaumviscondenserdrainjarsfloorsandflux" -> fluxCondenserEnv;
                case "thaumcauldronboiloffgraceandredstone" -> fluxBoilEnv;
                case "thauminfusionaltarstabilisers" -> infusionStabEnv;
                case "fuzzynbtfloodperf" -> perfFuzzyEnv;
                case "autocraftbackoffsoak" -> perfBackoffEnv;
                case "failedorderswait", "planningdeferredstatus" -> craftBudgetEnv;
                case "interfacemagnetcapabilitiessuspendflushandrestore" -> aspiratorIface1Env;
                case "interfacemagnetgatherfiltersredstoneandzeroloss" -> aspiratorIface2Env;
                case "interfacemagnetmenuworkflowcaliperanddrop" -> aspiratorIface3Env;
                case "aspiratorsimultaneoussmoothglidenomidairteleport" -> aspiratorGlideEnv;
                case "review302mainframecorelimitdroprefunds",
                     "review302followupmainframeorphanzerodrops",
                     "review302followupvoidvalverefundandpretickbreak" -> reviewMainframeCfgEnv;
                case "review302cryopumpoddratesexactpersecond" -> reviewPumpCfgEnv;
                case "arbiterterminalcraftingconflictsrefillandjei" -> arbiterEnv1;
                case "arbiterencoderandcpuconflictsallmodes" -> arbiterEnv2;
                case "audit303counteddynamicremaindersandstalepatterns", "openterminalrecipereload" -> audit303Env;
                default -> env;
            };
            ResourceKey<Consumer<GameTestHelper>> fn = ResourceKey.create(Registries.TEST_FUNCTION, id(t.name()));
            event.registerTest(id(t.name()), new FunctionGameTestInstance(fn, new TestData<>(targetEnv, id("empty"), t.maxTicks(), t.setupTicks(), true)));
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, path);
    }
}
