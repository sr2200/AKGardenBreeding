package com.akf.garden.test.server;

import com.akf.garden.AkGarden;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.BreedingBedBlockEntity;
import com.akf.garden.block.SeedShelfBlockEntity;
import com.akf.garden.block.StuckFlowerBlock;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.block.FlowerSize;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.block.FlowerbedSoilBlock;
import com.akf.garden.breeding.NaturalCrossing;
import com.akf.garden.breeding.Randoms;
import com.akf.garden.breeding.WildFlowers;
import com.akf.garden.component.GenomeData;
import com.akf.garden.component.GoalData;
import com.akf.garden.component.PollenData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.env.EnvironmentReader;
import com.akf.garden.item.TrowelItem;
import com.akf.garden.registry.ModBlocks;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.mojang.serialization.JsonOps;
import com.akf.garden.breeding.Pollination;
import com.akf.garden.core.kinship.Lineage;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.network.RegisterVarietyC2S;
import com.akf.garden.state.AlmanacState;
import com.akf.garden.state.PlayerAlmanac;
import com.akf.garden.state.RegistryState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import com.akf.garden.core.appearance.VarietyCondition;
import com.akf.garden.registry.ModStrains;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import com.akf.garden.block.DisplayStandBlock;
import com.akf.garden.block.DisplayStandBlockEntity;
import com.akf.garden.block.ShowSignBlockEntity;
import com.akf.garden.data.ShowThemes;
import com.akf.garden.show.GardenShow;
import com.akf.garden.show.ShowJudge;
import com.akf.garden.state.ShowState;
import com.akf.garden.core.appearance.VarietyKey;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;
import java.util.List;
import java.util.Objects;
import java.util.ArrayList;
import java.util.Set;
import java.util.TreeSet;
import com.akf.garden.breeding.BreedingBedRun;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.core.appearance.BreedingCondition;
import com.akf.garden.core.appearance.Traits;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.core.fitness.LandStreak;
import com.akf.garden.core.fitness.LastBloom;
import com.akf.garden.item.FlowerText;
import com.akf.garden.state.ClockState;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** Every server case, in the order they run. Later stages add their cases here. */
public final class ServerCases {
	private ServerCases() {
	}

	public static List<ServerCase> all() {
		return List.of(
				new ServerCase("startup", helper -> {
					if (!FabricLoader.getInstance().isModLoaded(AkGarden.MOD_ID)) throw new AssertionError("ak_garden is not loaded");
				}),
				new ServerCase("genome-codec", helper -> {
					Ancestors ancestors = Ancestors.ofChild(new Ancestor(7L, "tulip/red/deep/single/medium/plain/none", false), Ancestors.NONE,
							new Ancestor(-3L, "tulip/white/deep/single/small/plain/none", true), Ancestors.NONE);
					GenomeData data = new GenomeData(1, GenomeNotation.parseGenome("R*YbD-sLLpn-123012/rybd-SLlPG-000000"), 3, 9, 42L, ancestors);
					var json = GenomeData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
					check(data.equals(GenomeData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()), "genome does not survive saving: " + json);
				}),
				new ServerCase("flower-plant-grow-cut-dig", ServerCases::plantGrowCutDig),
				new ServerCase("pollinate-ripen-harvest", ServerCases::pollinateRipenHarvest),
				new ServerCase("graft-keeps-plant", ServerCases::graftKeepsPlant),
				new ServerCase("flower-needs-soil", helper -> {
					BlockPos soil = helper.absolutePos(new BlockPos(3, 1, 1));
					helper.getLevel().setBlockAndUpdate(soil, Blocks.DIRT.defaultBlockState());
					check(!FlowerActions.canPlant(helper.getLevel(), soil.above()), "a flower could be planted on dirt");
				}),
				new ServerCase("trowel-wild-tulip", helper -> {
					ServerLevel level = helper.getLevel();
					BlockPos ground = helper.absolutePos(new BlockPos(5, 1, 1));
					level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
					level.setBlockAndUpdate(ground.above(), Blocks.ORANGE_TULIP.defaultBlockState());
					ItemStack plant = TrowelItem.digWild(level, ground.above(), WildFlowers.of(Blocks.ORANGE_TULIP));
					check(plant.is(ModItems.TULIP_PLANT), "trowel gave " + plant);
					GenomeData genome = Objects.requireNonNull(plant.get(ModDataComponents.GENOME), "no genome");
					Phenotype p = Phenotype.of(genome.genome());
					check(p.hasRed() && p.hasYellow() && !p.hasBlue(), "wild orange tulip is not orange: " + genome.genome());
					check(level.getBlockState(ground.above()).isAir(), "the wild tulip is still there");
					check(!genome.lineage().isEmpty(), "a wild plant has no lineage");
					Environment env = EnvironmentReader.read(level, ground.above());
					for (Adaptation a : Adaptation.values()) {
						check(Math.abs(genome.genome().sum(a.locus()) - env.need(a)) <= 1, a + " does not fit where it grew: " + genome.genome());
					}
				}),
				new ServerCase("crop-farmland-harvest", ServerCases::cropFarmlandHarvest),
				new ServerCase("trowel-wild-wheat", helper -> {
					ServerLevel level = helper.getLevel();
					BlockPos ground = helper.absolutePos(new BlockPos(5, 1, 3));
					level.setBlockAndUpdate(ground, Blocks.FARMLAND.defaultBlockState());
					level.setBlockAndUpdate(ground.above(), Blocks.WHEAT.defaultBlockState());
					ItemStack seeds = TrowelItem.digWild(level, ground.above(), WildFlowers.of(Blocks.WHEAT));
					check(seeds.is(ModItems.WHEAT_SEEDS), "trowel on wheat gave " + seeds);
					check(seeds.get(ModDataComponents.GENOME) != null, "the wheat seeds have no genome");
				}),
				new ServerCase("soil-changes-moisture", ServerCases::soilChangesMoisture),
				new ServerCase("self-pollination-inbreeding", ServerCases::selfPollinationInbreeding),
				new ServerCase("aging-withers-to-mulch", ServerCases::agingWithers),
				new ServerCase("withered-flower-regrows", ServerCases::witheredRegrows),
				new ServerCase("flower-withers-at-lifespan", ServerCases::lifespanWithers),
				new ServerCase("lifespan-shift-rolled-at-bloom", ServerCases::lifespanShiftRolled),
				new ServerCase("almanac-on-lectern", helper -> {
					ServerLevel level = helper.getLevel();
					ItemStack almanac = new ItemStack(ModItems.ALMANAC);
					check(almanac.is(net.minecraft.tags.ItemTags.LECTERN_BOOKS), "the almanac is not a lectern book");
					BlockPos pos = helper.absolutePos(new BlockPos(7, 3, 1));
					level.setBlockAndUpdate(pos, Blocks.LECTERN.defaultBlockState());
					check(net.minecraft.world.level.block.LecternBlock.tryPlaceBook(null, level, pos, level.getBlockState(pos), almanac), "could not put the almanac");
					check(level.getBlockState(pos).getValue(net.minecraft.world.level.block.LecternBlock.HAS_BOOK), "the lectern has no book");
					check(blockEntity(helper, pos, net.minecraft.world.level.block.entity.LecternBlockEntity.class).getBook().is(ModItems.ALMANAC),
							"the lectern does not hold the almanac");
				}),
				new ServerCase("mulch-wears-off", ServerCases::mulchWearsOff),
				new ServerCase("natural-crossing-plants-sprout", ServerCases::naturalCrossing),
				new ServerCase("bloom-records-last-bloom", helper -> {
					BlockPos pos = bloomingFlower(helper, new BlockPos(7, 1, 5), "RybD-SLlPn-000001");
					GenomeData genome = blockEntity(helper, pos, BreedFlowerBlockEntity.class).genome();
					check(genome.lastBloom() != null, "no last bloom");
					check(genome.lastBloom().biome().equals(EnvironmentReader.biomeId(helper.getLevel(), pos)), "wrong biome " + genome.lastBloom());
					check(genome.lastBloom().streak().visible() == 1, "streak " + genome.lastBloom().streak());
					check(blockEntity(helper, pos, BreedFlowerBlockEntity.class).fitness() >= 0, "fitness was not worked out");
				}),
				new ServerCase("goal-codec", helper -> {
					Goal goal = Goal.ANY.withColor("red").withForm(Form.DOUBLE).withStrengthen(Adaptation.COLD, true);
					var json = GoalData.CODEC.encodeStart(JsonOps.INSTANCE, goal).getOrThrow();
					check(goal.equals(GoalData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()), "goal does not survive saving: " + json);
				}),
				new ServerCase("breeding-bed-run", ServerCases::breedingBedRun),
				new ServerCase("seed-shelf-sorts", ServerCases::seedShelfSorts),
				new ServerCase("named-varieties-loaded", helper -> {
					check(NamedVarieties.byId(AkGarden.id("sunset_double")) != null, "sunset_double is not loaded: " + NamedVarieties.all().size());
				}),
				new ServerCase("bloom-goes-into-almanac", ServerCases::bloomGoesIntoAlmanac),
				new ServerCase("register-variety", ServerCases::registerVariety),
				new ServerCase("four-strains-wild", ServerCases::fourStrainsWild),
				new ServerCase("tall-flower-digs-whole", ServerCases::tallFlowerDigsWhole),
				new ServerCase("fertilizer-wears-off", ServerCases::fertilizerWearsOff),
				new ServerCase("glow-flower-lights", helper -> {
					BlockPos pos = bloomingFlowerOf(helper, ModBlocks.ROSE, new BlockPos(6, 3, 6), "RybD-SLlPLu-000001");
					check(helper.getLevel().getBlockState(pos).getValue(BreedFlowerBlock.GLOW), "the glow property is not set");
					check(BreedFlowerBlock.lightOf(helper.getLevel().getBlockState(pos)) == BreedFlowerBlock.GLOW_LIGHT, "a glowing bloom gives no light");
				}),
				new ServerCase("conditional-variety-needs-condition", helper -> {
					NamedVarieties.Named moon = NamedVarieties.byId(AkGarden.id("moon_white"));
					check(moon != null && !moon.condition().isEmpty(), "moon_white has no condition");
					check(!moon.condition().test(new VarietyCondition.Facts(false, false, false, false, false, "minecraft:plains")),
							"moon_white matched by day");
				}),
				new ServerCase("themes-loaded", helper -> check(!ShowThemes.all().isEmpty(), "no show themes")),
				new ServerCase("display-stand-shows-plant", ServerCases::displayStandShowsPlant),
				new ServerCase("show-entry-and-ribbon", ServerCases::showEntryAndRibbon),
				new ServerCase("trade-data-parses", ServerCases::tradeDataParses),
				new ServerCase("config-applies", ServerCases::configApplies),
				new ServerCase("protect-others-flowers", ServerCases::protectOthersFlowers),
				new ServerCase("recipe-unlocks-load", ServerCases::recipeUnlocksLoad),
				new ServerCase("cut-flower-to-dye", ServerCases::cutFlowerToDye),
				new ServerCase("strain-rules-override", ServerCases::strainRulesOverride),
				new ServerCase("plants-are-compostable", helper -> {
					check(new ItemStack(com.akf.garden.registry.ModItems.TULIP_PLANT).has(net.minecraft.core.component.DataComponents.COMPOSTABLE), "plants");
					check(new ItemStack(com.akf.garden.registry.ModItems.ROSE_SEEDS).has(net.minecraft.core.component.DataComponents.COMPOSTABLE), "seeds");
					check(new ItemStack(com.akf.garden.registry.ModItems.CUT_FLOWER).has(net.minecraft.core.component.DataComponents.COMPOSTABLE), "cut flowers");
				}),
				new ServerCase("stuck-cut-flower-returns-same", ServerCases::stuckCutFlower),
				new ServerCase("first-gold-trophy-once", ServerCases::firstGoldTrophy),
				new ServerCase("theme-ribbon-emblems", helper -> {
					for (ShowThemes.Theme t : ShowThemes.all()) {
						check(com.akf.garden.core.show.ThemeEmblem.isKnown(t.ribbonEmblem()), t.id() + " emblem " + t.ribbonEmblem());
					}
				}),
				new ServerCase("color-map-sync-roundtrip", helper -> {
					com.akf.garden.core.appearance.ColorMap before = com.akf.garden.data.GardenColors.get();
					com.akf.garden.network.ColorMapS2C.current().applyOnClient();
					com.akf.garden.core.appearance.ColorMap after = com.akf.garden.data.GardenColors.get();
					for (int i = 0; i < 8; i++) {
						check(before.colorOf(i).equals(after.colorOf(i)), "name " + i);
						check(java.util.Arrays.equals(before.rgbOf(before.colorOf(i)), after.rgbOf(after.colorOf(i))), "rgb " + i);
					}
				}),
				new ServerCase("favorite-does-not-age", ServerCases::favoriteDoesNotAge),
				new ServerCase("catch-up-grows-while-away", ServerCases::catchUpGrows),
				new ServerCase("no-cross-tag-stops-natural-crossing", ServerCases::noCrossTag),
				new ServerCase("wandering-trader-gets-wild-seeds", ServerCases::traderOffers),
				new ServerCase("next-goal-and-diary", ServerCases::nextGoalAndDiary),
				new ServerCase("almanac-rewards-at-lectern", ServerCases::almanacRewardsAtLectern),
				new ServerCase("every-vanilla-flower-is-wild", ServerCases::everyVanillaFlower),
				new ServerCase("new-strains-varieties-and-night-rose", ServerCases::newStrainVarieties),
				new ServerCase("almanac-rewards-new-strains", ServerCases::almanacRewardsNewStrains),
				new ServerCase("relaxed-mode", ServerCases::relaxedMode),
				new ServerCase("sneak-harvests-3x3", ServerCases::sneakHarvests),
				new ServerCase("garden-commands", ServerCases::gardenCommands),
				new ServerCase("sleep-growth-plant", ServerCases::sleepGrowthPlant),
				new ServerCase("sleep-growth", ServerCases::sleepGrowth),
				new ServerCase("crop-pollen-near-or-self", ServerCases::cropPollen),
				new ServerCase("crop-early-grows-faster", ServerCases::cropEarly),
				new ServerCase("crop-keeps-farmland", ServerCases::cropKeepsFarmland),
				new ServerCase("crop-seeds-in-breeding-bed", ServerCases::cropInBreedingBed),
				new ServerCase("show-closed-does-nothing", helper -> {
					showClosed(helper);
				}),
				new ServerCase("brush-in-hand", ServerCases::brushInHand),
				new ServerCase("magnifier-in-hand", ServerCases::magnifierInHand),
				new ServerCase("seed-pouch-takes-only-seeds", ServerCases::seedPouch),
				new ServerCase("goal-tag-write", ServerCases::goalTagWrite),
				new ServerCase("biome-downfall-is-read", ServerCases::biomeDownfall),
				new ServerCase("greenhouse-needs-roof-and-walls", ServerCases::greenhouse),
				new ServerCase("garden-is-not-raided", ServerCases::gardenNotRaided),
				new ServerCase("magnifier-follows-client-prefs", ServerCases::magnifierPrefs),
				new ServerCase("garden-events-give-advancements", ServerCases::gardenAdvancements),
				new ServerCase("genome-codec-all-fields-and-old-format", ServerCases::genomeCodecAllFields),
				new ServerCase("saved-data-codecs", ServerCases::savedDataCodecs),
				new ServerCase("registry-name-rules", ServerCases::registryNameRules),
				new ServerCase("breeding-bed-catches-up", ServerCases::breedingBedCatchesUp),
				new ServerCase("flower-text-keys-exist", ServerCases::flowerTextKeys),
				new ServerCase("bee-pollination", ServerCases::beePollination),
				new ServerCase("bee-no-cross-tag", ServerCases::beeNoCrossTag),
				new ServerCase("crown-calms-bees", ServerCases::crownCalmsBees),
				new ServerCase("bouquet-and-crown-recipes", ServerCases::bouquetRecipes),
				new ServerCase("flower-vase", ServerCases::flowerVase),
				new ServerCase("village-show", ServerCases::villageShow));
	}

	/** 道具を手に持って、ブロックの上の面を右クリックした時と同じに使う。 */
	private static net.minecraft.world.InteractionResult useOn(ServerPlayer player, BlockPos pos) {
		ItemStack stack = player.getMainHandItem();
		var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
		return stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
	}

	/** 仮のプレイヤー（つながりあり）。いつもクリエイティブなので、道具の耐久が減るように「材料が尽きない」を外す。 */
	private static ServerPlayer handPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getAbilities().instabuild = false;
		player.getInventory().clearContent();
		return player;
	}

	/**
	 * 受粉の筆を手に持って使う（設計書 5.5）：咲きの花から花粉を取り、続けて何株にも付けられ、付けるたびに耐久が1減る。
	 * 付けた株には2度付けられず、系統の違う花には付かない。しゃがんで使うと取り直し、しゃがんで空に向けると捨てる。
	 */
	private static void brushInHand(GameTestHelper helper) {
		ServerPlayer player = handPlayer(helper);
		BlockPos father = bloomingFlower(helper, new BlockPos(1, 14, 1), "RybD-SLlPn-000001");
		BlockPos mother1 = bloomingFlower(helper, new BlockPos(3, 14, 1), "rybD-SLlPn-000001");
		BlockPos mother2 = bloomingFlower(helper, new BlockPos(5, 14, 1), "rybD-SLlPn-000001");
		BlockPos rose = bloomingFlowerOf(helper, ModBlocks.ROSE, new BlockPos(7, 14, 1), "RybD-SLlPn-000001");
		AlmanacState.get(helper.getLevel().getServer()).of(player.getUUID()).clear();
		ItemStack brush = new ItemStack(ModItems.POLLINATOR_BRUSH);
		player.setItemInHand(InteractionHand.MAIN_HAND, brush);

		check(useOn(player, father).consumesAction(), "could not take pollen");
		PollenData pollen = brush.get(ModDataComponents.POLLEN);
		check(pollen != null && pollen.strain().equals("tulip"), "pollen " + pollen);
		long fatherId = blockEntity(helper, father, BreedFlowerBlockEntity.class).genome().plantId();
		check(pollen.father().plantId() == fatherId, "the pollen is not from the father");
		check(brush.getDamageValue() == 0, "taking pollen wore the brush");

		check(useOn(player, mother1).consumesAction(), "could not pollinate the first mother");
		check(blockEntity(helper, mother1, BreedFlowerBlockEntity.class).pollen() != null, "the first mother has no pollen");
		check(brush.get(ModDataComponents.POLLEN) != null, "the pollen did not stay on the brush");
		check(useOn(player, mother2).consumesAction(), "could not pollinate the second mother");
		check(blockEntity(helper, mother2, BreedFlowerBlockEntity.class).pollen() != null, "the second mother has no pollen");
		check(brush.getDamageValue() == 2, "damage after two flowers: " + brush.getDamageValue());
		check(AlmanacState.get(helper.getLevel().getServer()).of(player.getUUID()).progress().contains(com.akf.garden.almanac.GardenAlmanac.POLLINATE),
				"pollinating is not in the almanac");

		check(!useOn(player, mother1).consumesAction(), "pollinated the same flower twice");
		check(!useOn(player, rose).consumesAction(), "tulip pollen went on a rose");
		check(blockEntity(helper, rose, BreedFlowerBlockEntity.class).pollen() == null, "the rose got tulip pollen");
		check(brush.getDamageValue() == 2, "a failed try wore the brush: " + brush.getDamageValue());

		player.setShiftKeyDown(true);
		try {
			check(useOn(player, rose).consumesAction(), "could not take pollen again while sneaking");
			PollenData again = brush.get(ModDataComponents.POLLEN);
			check(again != null && again.strain().equals("rose"), "the pollen was not taken again: " + again);
			check(brush.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction(), "could not clear the pollen");
			check(brush.get(ModDataComponents.POLLEN) == null, "the pollen is still on the brush");
		} finally {
			player.setShiftKeyDown(false);
		}
		check(!brush.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction(), "an empty brush did something in the air");
	}

	/**
	 * 虫めがねを手に持って使う（設計書 6.3）：品種の花なら家系図の欄に記録され、同じ株は1つにまとまる。
	 * 挿した切り花・ほかのブロックでも止まらない。
	 */
	private static void magnifierInHand(GameTestHelper helper) {
		ServerPlayer player = handPlayer(helper);
		PlayerAlmanac almanac = AlmanacState.get(helper.getLevel().getServer()).of(player.getUUID());
		almanac.clear();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MAGNIFIER));
		BlockPos flower = bloomingFlower(helper, new BlockPos(1, 14, 3), "RybD-SLlPn-000001");
		long id = blockEntity(helper, flower, BreedFlowerBlockEntity.class).genome().plantId();
		check(useOn(player, flower).consumesAction(), "the magnifier did nothing on a flower");
		check(useOn(player, flower).consumesAction(), "the magnifier did nothing the second time");
		check(almanac.inspected().stream().filter(r -> r.plantId() == id).count() == 1, "inspected " + almanac.inspected());
		check(almanac.inspected().getFirst().strain().equals("tulip"), "strain " + almanac.inspected().getFirst().strain());

		ServerLevel level = helper.getLevel();
		BlockPos ground = helper.absolutePos(new BlockPos(3, 14, 3));
		level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
		ItemStack cut = new ItemStack(ModItems.CUT_FLOWER);
		cut.set(ModDataComponents.VARIETY, "tulip/red/normal/single/medium/plain/none");
		check(ModBlocks.STUCK_TULIP.stick(level, ground.above(), cut), "could not stick a cut flower");
		check(useOn(player, ground.above()).consumesAction(), "the magnifier did nothing on a stuck cut flower");
		check(useOn(player, ground).consumesAction(), "the magnifier did nothing on the ground");
		check(almanac.inspected().size() == 1, "a cut flower or the ground went into the family tree: " + almanac.inspected().size());
		almanac.clear();
	}

	/** 種袋（設計書 5.2）には種だけが入り、株・切り花は入らない。 */
	private static void seedPouch(GameTestHelper helper) {
		ServerPlayer player = handPlayer(helper);
		check(com.akf.garden.item.SeedPouchItem.accepts(seeds("RybD-SLlPn-000001")), "seeds are not accepted");
		check(!com.akf.garden.item.SeedPouchItem.accepts(plant("RybD-SLlPn-000001")), "a plant is accepted");
		check(!com.akf.garden.item.SeedPouchItem.accepts(new ItemStack(ModItems.CUT_FLOWER)), "a cut flower is accepted");
		check(!com.akf.garden.item.SeedPouchItem.accepts(new ItemStack(net.minecraft.world.item.Items.WHEAT_SEEDS)), "vanilla seeds are accepted");

		ItemStack pouch = new ItemStack(ModItems.SEED_POUCH);
		var container = new net.minecraft.world.SimpleContainer(1);
		var slot = new net.minecraft.world.inventory.Slot(container, 0, 0, 0, net.minecraft.world.inventory.Slot.Section.CONTAINER);
		container.setItem(0, plant("RybD-SLlPn-000001"));
		check(!pouch.overrideStackedOnOther(slot, net.minecraft.world.inventory.ClickAction.PRIMARY, player), "the pouch took a plant");
		check(!container.getItem(0).isEmpty(), "the plant left the slot");
		ItemStack seed = seeds("RybD-SLlPn-000001");
		container.setItem(0, seed.copy());
		check(pouch.overrideStackedOnOther(slot, net.minecraft.world.inventory.ClickAction.PRIMARY, player), "the pouch did not take seeds");
		check(container.getItem(0).isEmpty(), "the seeds are still in the slot");
		var contents = pouch.get(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS);
		check(contents != null && contents.size() == 1 && ItemStack.isSameItemSameComponents(contents.itemCopies().findFirst().orElse(ItemStack.EMPTY), seed),
				"pouch contents " + contents);
	}

	/** 目標の札は、手に持った札にだけ書かれ、空の目標を送ると消える（設計書 4.9）。 */
	private static void goalTagWrite(GameTestHelper helper) {
		ServerPlayer player = handPlayer(helper);
		Goal goal = Goal.ANY.withColor("red").withForm(Form.DOUBLE);
		ItemStack tag = new ItemStack(ModItems.GOAL_TAG);
		player.setItemInHand(InteractionHand.OFF_HAND, tag);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MAGNIFIER));
		new com.akf.garden.network.GoalWriteC2S(false, goal).handle(player);
		check(player.getMainHandItem().get(ModDataComponents.GOAL) == null, "a goal was written on something that is not a tag");
		check(tag.get(ModDataComponents.GOAL) == null, "the off hand tag was written for the main hand");
		new com.akf.garden.network.GoalWriteC2S(true, goal).handle(player);
		check(goal.equals(com.akf.garden.item.GoalTagItem.goalOf(tag)), "goal " + com.akf.garden.item.GoalTagItem.goalOf(tag));
		new com.akf.garden.network.GoalWriteC2S(true, Goal.ANY).handle(player);
		check(tag.get(ModDataComponents.GOAL) == null, "an empty goal did not clear the tag");
		check(com.akf.garden.item.GoalTagItem.goalOf(tag) == Goal.ANY || com.akf.garden.item.GoalTagItem.goalOf(tag).isEmpty(), "goalOf an empty tag");
	}

	/**
	 * バイオームの雨の多さ（設計書 4.5.1・13.2）：バニラで公開されていない値を名前で読めている。読めない時の代わり
	 * （雨が降れば 0.5）ではなく、平原 0.4・ジャングル 0.9・砂漠 0 になる。
	 */
	private static void biomeDownfall(GameTestHelper helper) {
		var biomes = helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
		Object[][] cases = {{net.minecraft.world.level.biome.Biomes.PLAINS, 0.4}, {net.minecraft.world.level.biome.Biomes.JUNGLE, 0.9},
				{net.minecraft.world.level.biome.Biomes.DESERT, 0.0}};
		for (Object[] c : cases) {
			@SuppressWarnings("unchecked") var key = (net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>) c[0];
			double read = EnvironmentReader.downfall(biomes.getOrThrow(key).value());
			check(Math.abs(read - (double) c[1]) < 1e-4, key.identifier() + " downfall " + read + " (expected " + c[1] + "; 0.5 means the name could not be read)");
		}
	}

	/**
	 * 温室（設計書 4.5.1）：上で最初に当たるのがガラス、東西南北に壁がある時だけ。花のように当たり判定の無いものは見通す。
	 * 屋根が石・壁が1つ欠ける・屋根が無い、では温室にならない。
	 */
	private static void greenhouse(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos flower = helper.absolutePos(new BlockPos(14, 17, 4));
		int range = com.akf.garden.breeding.GardenRules.GREENHOUSE_RANGE;
		BlockPos roof = flower.above(3);
		java.util.Map<net.minecraft.core.Direction, BlockPos> walls = new java.util.EnumMap<>(net.minecraft.core.Direction.class);
		for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) walls.put(side, flower.relative(side, 2));
		try {
			check(!EnvironmentReader.isGreenhouse(level, flower, range), "open air is a greenhouse");
			level.setBlockAndUpdate(roof, Blocks.GLASS.defaultBlockState());
			check(!EnvironmentReader.isGreenhouse(level, flower, range), "a glass roof without walls is a greenhouse");
			for (BlockPos w : walls.values()) level.setBlockAndUpdate(w, Blocks.OAK_PLANKS.defaultBlockState());
			check(EnvironmentReader.isGreenhouse(level, flower, range), "a glass roof with four walls is not a greenhouse");
			level.setBlockAndUpdate(flower.above(), Blocks.POPPY.defaultBlockState());
			check(EnvironmentReader.isGreenhouse(level, flower, range), "a flower between the roof and the plant hides the glass");
			level.setBlockAndUpdate(roof, Blocks.GLASS_PANE.defaultBlockState());
			check(EnvironmentReader.isGreenhouse(level, flower, range), "a glass pane roof is not a greenhouse");
			level.setBlockAndUpdate(walls.get(net.minecraft.core.Direction.EAST), Blocks.AIR.defaultBlockState());
			check(!EnvironmentReader.isGreenhouse(level, flower, range), "three walls make a greenhouse");
			level.setBlockAndUpdate(walls.get(net.minecraft.core.Direction.EAST), Blocks.OAK_PLANKS.defaultBlockState());
			level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
			check(!EnvironmentReader.isGreenhouse(level, flower, range), "a stone roof is a greenhouse");
			level.setBlockAndUpdate(roof, Blocks.GLASS.defaultBlockState());
			check(EnvironmentReader.factors(level, flower).greenhouse(), "the environment does not see the greenhouse");
		} finally {
			level.setBlockAndUpdate(roof, Blocks.AIR.defaultBlockState());
			level.setBlockAndUpdate(flower.above(), Blocks.AIR.defaultBlockState());
			for (BlockPos w : walls.values()) level.setBlockAndUpdate(w, Blocks.AIR.defaultBlockState());
		}
	}

	/**
	 * 庭は荒らされない（設計書 5.1.8）：Mod のブロックはどれもエンダーマンが持てるタグに入っていない。花壇の土の仲間は
	 * 高い所から落ちて踏んでも土に戻らず、上の花も残る。
	 */
	private static void gardenNotRaided(GameTestHelper helper) {
		for (Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
			var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
			if (!id.getNamespace().equals(AkGarden.MOD_ID)) continue;
			check(!block.defaultBlockState().is(net.minecraft.tags.BlockTags.ENDERMAN_HOLDABLE), id + " can be taken by an enderman");
		}
		ServerLevel level = helper.getLevel();
		ServerPlayer player = handPlayer(helper);
		int x = 1;
		for (FlowerbedSoilBlock soilBlock : List.of(ModBlocks.FLOWERBED_SOIL, ModBlocks.MOIST_FLOWERBED_SOIL, ModBlocks.SANDY_FLOWERBED_SOIL)) {
			BlockPos soil = helper.absolutePos(new BlockPos(x, 17, 8));
			x += 2;
			level.setBlockAndUpdate(soil, soilBlock.defaultBlockState());
			check(FlowerActions.plant(level, soil.above(), ModBlocks.TULIP, GenomeData.of(GenomeNotation.parseGenome("RybD-SLlPn-000001")), FlowerStage.BUD, null),
					"could not plant on " + soilBlock);
			player.snapTo(soil.getX() + 0.5, soil.getY() + 1, soil.getZ() + 0.5);
			BlockState before = level.getBlockState(soil);
			for (int i = 0; i < 20; i++) before.getBlock().fallOn(level, level.getBlockState(soil), soil, player, 6.0);
			check(level.getBlockState(soil).getBlock() == soilBlock, soilBlock + " turned into " + level.getBlockState(soil));
			check(level.getBlockState(soil.above()).getBlock() == ModBlocks.TULIP, "the flower on " + soilBlock + " was trampled");
		}
	}

	/**
	 * 虫めがねの出し方は、クライアントだけの設定に従う（設計書 6.3・8.4）：既定は会話の欄に全部の行・遺伝子は記号。
	 * 「画面の下に短く」なら上の帯に1行だけ、「言葉」なら遺伝子を言葉で（記号の並びを出さない）。どれでも家系図の欄に残る。
	 */
	private static void magnifierPrefs(GameTestHelper helper) throws ReflectiveOperationException {
		ServerPlayer player = handPlayer(helper);
		PlayerAlmanac almanac = AlmanacState.get(helper.getLevel().getServer()).of(player.getUUID());
		almanac.clear();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MAGNIFIER));
		BlockPos flower = bloomingFlower(helper, new BlockPos(9, 17, 8), "RybD-SLlPn-000001");
		String symbols = GenomeNotation.format(blockEntity(helper, flower, BreedFlowerBlockEntity.class).genome().genome());
		var handle = com.akf.garden.network.ClientPrefsC2S.class.getDeclaredMethod("handle", ServerPlayer.class);
		handle.setAccessible(true);
		int marksBefore = com.akf.garden.breeding.GardenRules.MAGNIFIER_MARKS_AT, genesBefore = com.akf.garden.breeding.GardenRules.MAGNIFIER_GENES_AT;
		com.akf.garden.breeding.GardenRules.MAGNIFIER_MARKS_AT = 0;
		com.akf.garden.breeding.GardenRules.MAGNIFIER_GENES_AT = 0;
		try {
			sentMessages(player);
			check(useOn(player, flower).consumesAction(), "the magnifier did nothing");
			List<net.minecraft.network.protocol.game.ClientboundSystemChatPacket> chat = sentMessages(player);
			check(!chat.isEmpty() && chat.stream().noneMatch(p -> p.overlay()), "default: chat " + chat.size() + " overlay " + chat.stream().filter(p -> p.overlay()).count());
			check(chat.size() >= 4, "default: only " + chat.size() + " lines in the chat");
			check(chat.stream().anyMatch(p -> p.content().getString().contains(symbols)), "default: the genes are not shown as symbols " + symbols);

			handle.invoke(new com.akf.garden.network.ClientPrefsC2S(false, true), player);
			check(useOn(player, flower).consumesAction(), "the magnifier did nothing (words)");
			chat = sentMessages(player);
			check(chat.stream().noneMatch(p -> p.content().getString().contains(symbols)), "words: the symbols are still shown");
			check(chat.stream().anyMatch(p -> hasKey(p.content(), "gene.ak_garden.locus.")), "words: no gene names in the message");

			handle.invoke(new com.akf.garden.network.ClientPrefsC2S(true, false), player);
			check(useOn(player, flower).consumesAction(), "the magnifier did nothing (overlay)");
			chat = sentMessages(player);
			check(chat.size() == 1 && chat.getFirst().overlay(), "overlay: " + chat.size() + " messages, overlay " + (!chat.isEmpty() && chat.getFirst().overlay()));
			check(almanac.inspected().size() == 1, "inspected " + almanac.inspected().size());
		} finally {
			com.akf.garden.breeding.GardenRules.MAGNIFIER_MARKS_AT = marksBefore;
			com.akf.garden.breeding.GardenRules.MAGNIFIER_GENES_AT = genesBefore;
			handle.invoke(com.akf.garden.network.ClientPrefsC2S.DEFAULT, player);
			almanac.clear();
		}
	}

	/** 文の中に、{@code prefix} で始まる翻訳のキーがあるか。 */
	private static boolean hasKey(net.minecraft.network.chat.Component component, String prefix) {
		if (component.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t) {
			if (t.getKey().startsWith(prefix)) return true;
			for (Object arg : t.getArgs()) if (arg instanceof net.minecraft.network.chat.Component c && hasKey(c, prefix)) return true;
		}
		for (var sibling : component.getSiblings()) if (hasKey(sibling, prefix)) return true;
		return false;
	}

	/** 仮のプレイヤーに送られた会話の欄・上の帯の文（前に読んでから後の分）。仮のつながりの出口から読む。 */
	private static List<net.minecraft.network.protocol.game.ClientboundSystemChatPacket> sentMessages(ServerPlayer player) throws ReflectiveOperationException {
		var connectionField = net.minecraft.server.network.ServerCommonPacketListenerImpl.class.getDeclaredField("connection");
		connectionField.setAccessible(true);
		var connection = (net.minecraft.network.Connection) connectionField.get(player.connection);
		var channelField = net.minecraft.network.Connection.class.getDeclaredField("channel");
		channelField.setAccessible(true);
		var channel = (io.netty.channel.embedded.EmbeddedChannel) channelField.get(connection);
		channel.runPendingTasks();
		List<net.minecraft.network.protocol.game.ClientboundSystemChatPacket> out = new java.util.ArrayList<>();
		for (Object o; (o = channel.readOutbound()) != null; ) {
			if (o instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket p) out.add(p);
			else if (o instanceof net.minecraft.network.protocol.game.ClientboundBundlePacket bundle) {
				for (var sub : bundle.subPackets()) if (sub instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket p) out.add(p);
			}
		}
		return out;
	}

	/** 庭の出来事が進捗になる（設計書 6.2）：初めて受粉させると「初めての掛け合わせ」、出来事の印で「砂漠から雪原へ」。 */
	private static void gardenAdvancements(GameTestHelper helper) {
		ServerPlayer player = handPlayer(helper);
		var server = helper.getLevel().getServer();
		AlmanacState.get(server).of(player.getUUID()).clear();
		var firstCross = server.getAdvancements().get(AkGarden.id("first_cross"));
		var desertToSnow = server.getAdvancements().get(AkGarden.id("desert_to_snow"));
		check(firstCross != null && desertToSnow != null, "the advancements are not loaded");
		check(!player.getAdvancements().getOrStartProgress(firstCross).isDone(), "first_cross is done before pollinating");
		com.akf.garden.almanac.GardenAlmanac.onPollinate(player);
		check(player.getAdvancements().getOrStartProgress(firstCross).isDone(), "pollinating did not give first_cross");
		check(!player.getAdvancements().getOrStartProgress(desertToSnow).isDone(), "desert_to_snow is done too early");
		com.akf.garden.almanac.GardenAlmanac.event(server, player.getUUID(), "desert_to_snow");
		check(player.getAdvancements().getOrStartProgress(desertToSnow).isDone(), "the desert_to_snow event did not give the advancement");
		AlmanacState.get(server).of(player.getUUID()).clear();
	}

	/** 掛け合わせない札の周りの花は、自然な掛け合わせの母にも父にもならない（設計書 5.6）。 */
	private static void noCrossTag(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos mother = bloomingFlower(helper, new BlockPos(1, 7, 1), "RybD-SLlPn-000001");
		bloomingFlower(helper, new BlockPos(2, 7, 1), "rybD-SLlPn-000001");
		BlockPos empty = helper.absolutePos(new BlockPos(3, 7, 1));
		level.setBlockAndUpdate(empty, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		BlockPos tag = helper.absolutePos(new BlockPos(1, 8, 3));
		level.setBlockAndUpdate(tag, ModBlocks.NO_CROSS_TAG.defaultBlockState());
		for (int i = 0; i < 20; i++) check(!NaturalCrossing.cross(level, mother, Randoms.of(level.getRandom())), "crossed next to a no-cross tag");
		level.removeBlock(tag, false);
		boolean crossed = false;
		for (int i = 0; i < 20 && !crossed; i++) crossed = NaturalCrossing.cross(level, mother, Randoms.of(level.getRandom()));
		check(crossed, "did not cross after the tag was taken away");
	}

	/** 行商人に野生の種（遺伝子つき・もとのバイオームはここと違う）が2つ足され、2度は足されない（設計書 5.7）。 */
	private static void traderOffers(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		var trader = net.minecraft.world.entity.EntityTypes.WANDERING_TRADER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		check(trader != null, "no trader");
		BlockPos pos = helper.absolutePos(new BlockPos(5, 2, 5));
		trader.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		int before = trader.getOffers().size();
		com.akf.garden.breeding.TraderOffers.add(trader, level);
		int seeds = 0;
		for (var offer : trader.getOffers()) {
			GenomeData g = offer.getResult().get(ModDataComponents.GENOME);
			if (g == null) continue;
			seeds++;
			check(!g.lineage().isEmpty(), "the wild seed has no lineage");
		}
		check(seeds == 2, "wild seed offers: " + seeds);
		check(trader.entityTags().contains(com.akf.garden.breeding.TraderOffers.TAG), "no mark tag");
		check(trader.getOffers().size() >= before + 2, "offers were not added");
		trader.discard();
	}

	/** 次のめあては見つけた系統のまだの名前付き品種を選び、初めて咲いた系統が日記に載る（設計書 6.6・6.7）。 */
	private static void nextGoalAndDiary(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerAlmanac almanac = new PlayerAlmanac();
		check(com.akf.garden.almanac.GardenAlmanac.nextGoal(almanac).kind() == com.akf.garden.network.AlmanacS2C.NextGoalView.START, "not START");
		almanac.recordBloom("tulip/red/normal/single/medium/plain/none", 1, 0);
		var goal = com.akf.garden.almanac.GardenAlmanac.nextGoal(almanac);
		check(goal.kind() == com.akf.garden.network.AlmanacS2C.NextGoalView.GOAL, "no goal");
		check(NamedVarieties.byId(net.minecraft.resources.Identifier.parse(goal.named())).pattern().strain().equals("tulip"),
				"the goal is not a tulip: " + goal.named());
		AlmanacState state = AlmanacState.get(helper.getLevel().getServer());
		state.of(player.getUUID()).clear();
		BlockPos pos = bloomingFlowerOwned(helper, new BlockPos(7, 7, 7), "RybD-SLlPn-000001", player.getUUID());
		check(pos != null, "no flower");
		var diary = state.of(player.getUUID()).diary();
		check(diary.stream().anyMatch(e -> e.kind().equals("first_bloom") && e.args().equals(List.of("tulip"))), "no first bloom in the diary: " + diary);
	}

	/** 図鑑のごほうびは、そろった時は届くだけで、書見台の図鑑から受け取った時に渡す（設計書 6.5）。 */
	private static void almanacRewardsAtLectern(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		AlmanacState state = AlmanacState.get(helper.getLevel().getServer());
		PlayerAlmanac almanac = state.of(player.getUUID());
		almanac.clear();
		for (int i = 0; i < 5; i++) almanac.recordBloom("tulip/red/normal/single/medium/plain/v" + i, 1, 0);
		player.getInventory().clearContent();
		com.akf.garden.almanac.AlmanacRewards.check(player);
		check(almanac.progress().contains("reward_ready:fertilizer_recipe"), "the reward did not arrive");
		check(player.getInventory().countItem(com.akf.garden.registry.ModItems.SPORT_FERTILIZER) == 0, "the reward was given before collecting");
		check(com.akf.garden.almanac.AlmanacRewards.claim(player, false) == com.akf.garden.almanac.AlmanacRewards.ClaimResult.NOT_AT_LECTERN,
				"collected away from a lectern");
		check(com.akf.garden.almanac.AlmanacRewards.claim(player, true) == com.akf.garden.almanac.AlmanacRewards.ClaimResult.OK, "could not collect");
		check(player.getInventory().countItem(com.akf.garden.registry.ModItems.SPORT_FERTILIZER) == 2, "no fertilizer");
		check(almanac.progress().contains("reward:fertilizer_recipe"), "no collected mark");
		check(com.akf.garden.almanac.AlmanacRewards.claim(player, true) == com.akf.garden.almanac.AlmanacRewards.ClaimResult.NOTHING, "collected twice");
		almanac.clear();
	}

	private static BlockPos bloomingFlowerOwned(GameTestHelper helper, BlockPos relative, String genome, UUID owner) {
		ServerLevel level = helper.getLevel();
		BlockPos soil = helper.absolutePos(relative);
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		check(FlowerActions.plant(level, soil.above(), ModBlocks.TULIP, GenomeData.of(GenomeNotation.parseGenome(genome)), FlowerStage.BUD, owner),
				"could not plant " + genome);
		check(FlowerActions.grow(level, soil.above()), "did not bloom");
		return soil.above();
	}

	/** 品評会を切っている間は、回が変わっても結果を出さず、新しい回も始めない（設計書 7.4）。 */
	private static void showClosed(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ShowState state = ShowState.get(server);
		boolean before = com.akf.garden.breeding.GardenRules.SHOW_ENABLED;
		try {
			// 前のケース（judgeNow）で回が今日より先に進んでいることがあるので、今日の回を基にする
			int show = GardenShow.showOf(com.akf.garden.almanac.GardenAlmanac.day(server));
			com.akf.garden.breeding.GardenRules.SHOW_ENABLED = false;
			state.start(show - 1, state.theme());
			GardenShow.tick(server);
			check(state.show() == show - 1, "the show moved on while closed: " + state.show());
			com.akf.garden.breeding.GardenRules.SHOW_ENABLED = true;
			GardenShow.tick(server);
			check(state.show() == show, "the show did not start again: " + state.show());
		} finally {
			com.akf.garden.breeding.GardenRules.SHOW_ENABLED = before;
		}
	}

	/** お気に入りの株は老いず、掘ると名前の付いた株になり、植え直すとまたお気に入りになる（設計書 5.1.7）。 */
	private static void favoriteDoesNotAge(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = bloomingFlower(helper, new BlockPos(1, 1, 9), "RybD-SLlPn-000001");
		BreedFlowerBlockEntity flower = blockEntity(helper, pos, BreedFlowerBlockEntity.class);
		net.minecraft.network.chat.Component name = net.minecraft.network.chat.Component.literal("Hana");
		flower.setFavorite(name);
		for (int i = 0; i < com.akf.garden.breeding.GardenRules.SEED_ROUNDS + 2; i++) {
			check(FlowerActions.pollinate(level, pos, FlowerActions.takePollen(level, pos)) == FlowerActions.PollinateResult.OK, "could not pollinate " + i);
			check(FlowerActions.ripen(level, pos), "did not ripen " + i);
			FlowerActions.harvestSeeds(level, pos);
			check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM, "the favorite aged at round " + i);
		}
		check(flower.seedRounds() == 0, "seed rounds were counted: " + flower.seedRounds());
		ItemStack dug = FlowerActions.dig(level, pos);
		check(name.equals(dug.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME)), "the dug plant has no name: " + dug);
		check(FlowerActions.plant(level, pos, ModBlocks.TULIP, dug.get(ModDataComponents.GENOME), FlowerStage.BUD, null,
				dug.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME)), "could not plant again");
		check(blockEntity(helper, pos, BreedFlowerBlockEntity.class).isFavorite(), "not a favorite after planting again");
	}

	/** 離れていた分だけ、芽が育つ。離れている間に育つ設定を切ると育たない（設計書 5.1.6）。 */
	private static void catchUpGrows(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		atLeastGameTime(level, 240001);
		BlockPos soil = helper.absolutePos(new BlockPos(3, 1, 9));
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		check(FlowerActions.plant(level, soil.above(), ModBlocks.TULIP, GenomeData.of(GenomeNotation.parseGenome("RybD-SLlPn-000001")), FlowerStage.SPROUT, null),
				"could not plant");
		BreedFlowerBlockEntity flower = blockEntity(helper, soil.above(), BreedFlowerBlockEntity.class);
		long now = com.akf.garden.breeding.FlowerClock.now(level);
		check(flower.grownAt() == now, "grown_at was not set when planted: " + flower.grownAt() + " / " + now);
		boolean before = com.akf.garden.breeding.GardenRules.CATCH_UP;
		// テストの世界はランダムティックが 0 で、離れていた分の育つ回数も 0 になるので、ふだんの 3 にする
		var rules = level.getGameRules();
		int speed = rules.get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED);
		rules.set(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED, 3, level.getServer());
		try {
			com.akf.garden.breeding.GardenRules.CATCH_UP = false;
			flower.setGrownAt(now - 240000);
			com.akf.garden.breeding.FlowerClock.catchUp(level, flower, Long.MAX_VALUE, false);
			check(level.getBlockState(soil.above()).getValue(BreedFlowerBlock.STAGE) == FlowerStage.SPROUT, "grew with catch_up off");
			check(flower.grownAt() == now, "grown_at was not moved on");
			com.akf.garden.breeding.GardenRules.CATCH_UP = true;
			flower.setGrownAt(now - 240000);
			com.akf.garden.breeding.FlowerClock.catchUp(level, flower, Long.MAX_VALUE, false);
			FlowerStage stage = level.getBlockState(soil.above()).getValue(BreedFlowerBlock.STAGE);
			check(stage == FlowerStage.BLOOM || stage == FlowerStage.BUD, "did not grow while away: " + stage);
		} finally {
			com.akf.garden.breeding.GardenRules.CATCH_UP = before;
			rules.set(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED, speed, level.getServer());
		}
	}

	/** 切り花を土・花壇の土に挿せて、石には挿せない。抜くと同じ付加情報のまま1つ戻る（設計書 5.1.5）。 */
	private static void stuckCutFlower(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ItemStack cut = new ItemStack(ModItems.CUT_FLOWER);
		cut.set(ModDataComponents.VARIETY, "rose/red/deep/double/large/picotee/glow");
		cut.set(ModDataComponents.REGISTERED, 7);
		BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 1));
		level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
		check(ModBlocks.STUCK_ROSE.stick(level, ground.above(), cut), "could not stick on grass");
		BlockState state = level.getBlockState(ground.above());
		check(state.is(ModBlocks.STUCK_ROSE), "not a stuck rose: " + state);
		check(state.getValue(StuckFlowerBlock.SIZE) == FlowerSize.LARGE && state.getValue(StuckFlowerBlock.DOUBLE)
				&& state.getValue(StuckFlowerBlock.PICOTEE) && state.getValue(StuckFlowerBlock.GLOW), "look " + state);
		List<ItemStack> drops = Block.getDrops(state, level, ground.above(), level.getBlockEntity(ground.above()), null, ItemStack.EMPTY);
		check(drops.size() == 1 && ItemStack.isSameItemSameComponents(drops.get(0), cut) && drops.get(0).getCount() == 1, "drops " + drops);
		check(!ModBlocks.STUCK_TULIP.stick(level, ground.above(), cut), "a rose was stuck as a tulip");

		BlockPos soil = helper.absolutePos(new BlockPos(3, 1, 1));
		level.setBlockAndUpdate(soil, ModBlocks.SANDY_FLOWERBED_SOIL.defaultBlockState());
		check(ModBlocks.STUCK_ROSE.stick(level, soil.above(), cut), "could not stick on flowerbed soil");
		BlockPos stone = helper.absolutePos(new BlockPos(5, 1, 1));
		level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
		check(!ModBlocks.STUCK_ROSE.stick(level, stone.above(), cut), "stuck on stone");
	}

	/** トロフィーは部門ごとに1人1回だけ（設計書 7.5）。 */
	private static void firstGoldTrophy(GameTestHelper helper) {
		ShowState state = ShowState.get(helper.getLevel().getServer());
		UUID player = UUID.randomUUID();
		check(state.awardTrophy(player, "single"), "no first trophy");
		check(!state.awardTrophy(player, "single"), "a second trophy for the same division");
		check(state.awardTrophy(player, "theme"), "no trophy for another division");
		for (String d : new String[] {"single", "garden", "theme", "bouquet"}) check(ModBlocks.trophyFor(d) != null, "no trophy block for " + d);
	}

	private static void plantGrowCutDig(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos soil = helper.absolutePos(new BlockPos(1, 1, 1));
		BlockPos pos = soil.above();
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		GenomeData genome = GenomeData.of(GenomeNotation.parseGenome("RYbD-sLLpn-111111/RYbD-sLLpn-111111"));
		check(FlowerActions.plant(level, pos, ModBlocks.TULIP, genome, FlowerStage.SPROUT, null), "could not plant");
		BlockState state = level.getBlockState(pos);
		check(state.getValue(BreedFlowerBlock.SIZE) == FlowerSize.LARGE, "size " + state.getValue(BreedFlowerBlock.SIZE));
		check(state.getValue(BreedFlowerBlock.DOUBLE), "not double");
		check(state.getValue(BreedFlowerBlock.PICOTEE), "not picotee");
		GenomeData planted = blockEntity(helper, pos, BreedFlowerBlockEntity.class).genome();
		check(planted.hasPlantId(), "planting did not give a plant id");
		check(genome.equals(planted.withPlantId(0L).withLastBloom(null)), "block entity lost the genome");

		FlowerActions.grow(level, pos);
		FlowerActions.grow(level, pos);
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM, "not in bloom after growing twice");

		ItemStack cut = FlowerActions.cut(level, pos);
		check(cut.is(ModItems.CUT_FLOWER), "cut gave " + cut);
		check("tulip/orange/deep/double/large/picotee/none".equals(cut.get(ModDataComponents.VARIETY)), "variety " + cut.get(ModDataComponents.VARIETY));
		check(cut.get(ModDataComponents.GENOME) == null, "the cut flower carries the genome");
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BUD, "not back to bud after cutting");

		ItemStack dug = FlowerActions.dig(level, pos);
		check(dug.is(ModItems.TULIP_PLANT), "dig gave " + dug);
		GenomeData dugGenome = dug.get(ModDataComponents.GENOME);
		// 咲いた時に咲いた所の記録（last_bloom）が足されるので、それは外して比べる
		check(dugGenome != null && planted.withLastBloom(null).equals(dugGenome.withLastBloom(null)), "the dug plant has another genome or plant id");
		check(level.getBlockState(pos).isAir(), "the flower is still there");
	}

	/** 純系の赤と純系の白を掛けると、種はどれも Rr（赤）で、先祖に両親が入る（設計書 5.5）。 */
	private static void pollinateRipenHarvest(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos father = bloomingFlower(helper, new BlockPos(1, 1, 3), "RybD-SLlPn-111111");
		BlockPos mother = bloomingFlower(helper, new BlockPos(3, 1, 3), "rybD-SLlPn-111111");
		GenomeData fatherGenome = blockEntity(helper, father, BreedFlowerBlockEntity.class).genome();
		GenomeData motherGenome = blockEntity(helper, mother, BreedFlowerBlockEntity.class).genome();
		check(fatherGenome.hasPlantId() && motherGenome.hasPlantId(), "planted flowers have no plant id");

		PollenData pollen = Objects.requireNonNull(FlowerActions.takePollen(level, father), "no pollen");
		check(FlowerActions.pollinate(level, mother, pollen) == FlowerActions.PollinateResult.OK, "could not pollinate");
		check(FlowerActions.pollinate(level, mother, pollen) == FlowerActions.PollinateResult.ALREADY_POLLINATED, "pollinated twice");
		check(FlowerActions.harvestSeeds(level, mother).isEmpty(), "seeds before ripening");
		check(FlowerActions.ripen(level, mother), "did not ripen");
		check(level.getBlockState(mother).getValue(BreedFlowerBlock.STAGE) == FlowerStage.SEED, "not in the seed stage");

		List<ItemStack> seeds = FlowerActions.harvestSeeds(level, mother);
		check(!seeds.isEmpty(), "no seeds");
		check(level.getBlockState(mother).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM, "not back to bloom");
		check(blockEntity(helper, mother, BreedFlowerBlockEntity.class).pollen() == null, "pollen is still there");
		for (ItemStack stack : seeds) {
			check(stack.is(ModItems.TULIP_SEEDS), "harvest gave " + stack);
			GenomeData seed = Objects.requireNonNull(stack.get(ModDataComponents.GENOME), "seed without genome");
			check(!seed.hasPlantId(), "a seed has a plant id");
			check(seed.visibleGeneration() == 1, "generation " + seed.visibleGeneration());
			check(seed.ancestors().father().plantId() == fatherGenome.plantId(), "father is not recorded");
			check(seed.ancestors().mother().plantId() == motherGenome.plantId(), "mother is not recorded");
			check(Phenotype.of(seed.genome().beforeMutation()).hasRed(), "Rr x rr child is not red: " + seed.genome());
		}
	}

	/** 株分けすると同じ遺伝子・同じ株の番号の株が出て、もとの花は芽に戻る（設計書 5.1.1）。 */
	private static void graftKeepsPlant(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = bloomingFlower(helper, new BlockPos(5, 1, 3), "RYbD-SLlPn-111111");
		GenomeData genome = blockEntity(helper, pos, BreedFlowerBlockEntity.class).genome();
		ItemStack plant = FlowerActions.graft(level, pos);
		check(plant.is(ModItems.TULIP_PLANT), "graft gave " + plant);
		check(genome.equals(plant.get(ModDataComponents.GENOME)), "the cutting has another genome or plant id");
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.SPROUT, "not back to sprout");
		check(FlowerActions.graft(level, pos).isEmpty(), "a sprout could be grafted");
	}

	/** 湿った土は湿りを、砂の混じった土は乾きを上げる（設計書 4.5.1）。 */
	private static void soilChangesMoisture(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos normal = helper.absolutePos(new BlockPos(1, 1, 5));
		BlockPos moist = helper.absolutePos(new BlockPos(3, 1, 5));
		BlockPos sandy = helper.absolutePos(new BlockPos(5, 1, 5));
		level.setBlockAndUpdate(normal, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		level.setBlockAndUpdate(moist, ModBlocks.MOIST_FLOWERBED_SOIL.defaultBlockState());
		level.setBlockAndUpdate(sandy, ModBlocks.SANDY_FLOWERBED_SOIL.defaultBlockState());
		Environment n = EnvironmentReader.read(level, normal.above());
		Environment m = EnvironmentReader.read(level, moist.above());
		Environment s = EnvironmentReader.read(level, sandy.above());
		check(m.wet() - m.dry() > n.wet() - n.dry(), "moist soil is not wetter: " + m + " vs " + n);
		check(s.dry() - s.wet() > n.dry() - n.wet(), "sandy soil is not drier: " + s + " vs " + n);
	}

	/** 自家受粉の種は近交 50 で、家系は親と同じ（設計書 4.7）。 */
	private static void selfPollinationInbreeding(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = bloomingFlower(helper, new BlockPos(7, 1, 1), "RybD-SLlPn-111111");
		PollenData pollen = Objects.requireNonNull(FlowerActions.takePollen(level, pos), "no pollen");
		check(FlowerActions.pollinate(level, pos, pollen) == FlowerActions.PollinateResult.OK, "could not self-pollinate");
		check(FlowerActions.ripen(level, pos), "did not ripen");
		List<ItemStack> seeds = FlowerActions.harvestSeeds(level, pos);
		check(!seeds.isEmpty(), "no seeds");
		for (ItemStack stack : seeds) {
			GenomeData seed = Objects.requireNonNull(stack.get(ModDataComponents.GENOME), "seed without genome");
			check(seed.inbreeding() == 50, "self-pollinated seed has inbreeding " + seed.inbreeding());
			check(seed.lastBloom() == null, "a seed has a last bloom");
			check(seed.landStreak() != null && seed.landStreak().visible() == 1, "land streak " + seed.landStreak());
		}
	}

	/** 種を3回付けると枯れ、枯れた花を掘ると腐葉土になる（設計書 5.1.1）。 */
	private static void agingWithers(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = bloomingFlower(helper, new BlockPos(1, 1, 7), "RybD-SLlPn-111111");
		for (int round = 1; round <= 3; round++) {
			PollenData pollen = Objects.requireNonNull(FlowerActions.takePollen(level, pos), "no pollen in round " + round);
			check(FlowerActions.pollinate(level, pos, pollen) == FlowerActions.PollinateResult.OK, "could not pollinate in round " + round);
			check(FlowerActions.ripen(level, pos), "did not ripen in round " + round);
			FlowerActions.harvestSeeds(level, pos);
		}
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.WITHERED, "not withered after 3 rounds");
		check(FlowerActions.takePollen(level, pos) == null, "a withered flower gave pollen");
		ItemStack dug = FlowerActions.dig(level, pos);
		check(dug.is(ModItems.MULCH), "a withered flower gave " + dug);
	}

	/** 枯れた花は、日数が過ぎるまでは枯れたまま。過ぎると落ちた種から同じ場所に芽が出る（持ち主はそのまま。設計書 5.1.1）。 */
	private static void witheredRegrows(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = bloomingFlower(helper, new BlockPos(5, 3, 7), "RybD-SLlPn-111111");
		java.util.UUID owner = java.util.UUID.randomUUID();
		BreedFlowerBlockEntity flower = blockEntity(helper, pos, BreedFlowerBlockEntity.class);
		flower.setData(flower.genome(), owner);
		FlowerActions.wither(level, pos);
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.WITHERED, "not withered");
		check(flower.witheredAt() == level.getGameTime(), "withered_at " + flower.witheredAt());
		check(!NaturalCrossing.onWitheredTick(level, pos, level.getRandom()), "regrew too early");
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.WITHERED, "changed too early");
		long wait = (long) com.akf.garden.breeding.GardenRules.REGROW_DAYS * 24000L;
		atLeastGameTime(level, wait + 1);
		flower.setWitheredAt(level.getGameTime() - wait);
		check(NaturalCrossing.onWitheredTick(level, pos, level.getRandom()), "did not regrow after the days");
		BlockState sprout = level.getBlockState(pos);
		check(sprout.getBlock() == ModBlocks.TULIP && sprout.getValue(BreedFlowerBlock.STAGE) == FlowerStage.SPROUT, "not a sprout: " + sprout);
		BreedFlowerBlockEntity grown = blockEntity(helper, pos, BreedFlowerBlockEntity.class);
		check(grown.genome() != null && grown.seedRounds() == 0 && grown.witheredAt() < 0, "the sprout is not new");
		check(owner.equals(grown.owner()), "owner " + grown.owner());
	}

	/** 咲いた花は、受けたランダムティックが寿命に届くと枯れる。お気に入りの株は枯れない（設計書 5.1.1・5.1.7）。 */
	private static void lifespanWithers(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		int limit = com.akf.garden.core.fitness.Lifespan.rolls(com.akf.garden.breeding.GardenRules.LIFESPAN_DAYS,
				level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED));
		check(limit > 0, "no lifespan by default");
		BlockPos pos = bloomingFlower(helper, new BlockPos(5, 3, 9), "RybD-SLlPn-111111");
		BreedFlowerBlockEntity flower = blockEntity(helper, pos, BreedFlowerBlockEntity.class);
		// ずれ 0（既定の日数ちょうど）に決めておく
		flower.setLifespanShift(0);
		flower.setBloomAge(limit - 2);
		level.getBlockState(pos).randomTick(level, pos, level.getRandom());
		check(flower.bloomAge() == limit - 1, "bloom age was not counted: " + flower.bloomAge());
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE).isAlive(), "withered before the lifespan");
		level.getBlockState(pos).randomTick(level, pos, level.getRandom());
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.WITHERED, "did not wither at the lifespan");

		BlockPos favoritePos = bloomingFlower(helper, new BlockPos(7, 3, 7), "RybD-SLlPn-111111");
		BreedFlowerBlockEntity favorite = blockEntity(helper, favoritePos, BreedFlowerBlockEntity.class);
		favorite.setFavorite(net.minecraft.network.chat.Component.literal("Keep"));
		favorite.setBloomAge(limit + 10);
		level.getBlockState(favoritePos).randomTick(level, favoritePos, level.getRandom());
		check(level.getBlockState(favoritePos).getValue(BreedFlowerBlock.STAGE) != FlowerStage.WITHERED, "the favorite withered by age");
	}

	/** 寿命のずれは、咲いて数え始めた時に ±1.5日の中で決まり、その花の寿命に足される（設計書 5.1.1）。 */
	private static void lifespanShiftRolled(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		int speed = level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED);
		BlockPos pos = bloomingFlower(helper, new BlockPos(9, 3, 7), "RybD-SLlPn-111111");
		BreedFlowerBlockEntity flower = blockEntity(helper, pos, BreedFlowerBlockEntity.class);
		check(flower.lifespanShift() == BreedFlowerBlockEntity.NO_SHIFT, "shift decided before blooming was counted");
		level.getBlockState(pos).randomTick(level, pos, level.getRandom());
		int shift = flower.lifespanShift();
		check(shift >= -com.akf.garden.core.fitness.Lifespan.SHIFT_RANGE && shift <= com.akf.garden.core.fitness.Lifespan.SHIFT_RANGE, "shift out of range: " + shift);
		check(BreedFlowerBlock.lifespanRolls(level, flower) == com.akf.garden.core.fitness.Lifespan.rolls(com.akf.garden.breeding.GardenRules.LIFESPAN_DAYS, shift, speed), "shift not used");
	}

	/** 腐葉土をまくと、上の花が咲くたびに 1 減る。 */
	private static void mulchWearsOff(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos soil = helper.absolutePos(new BlockPos(3, 1, 7));
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		check(FlowerbedSoilBlock.spreadMulch(level, soil, null, new ItemStack(ModItems.MULCH)), "could not spread mulch");
		check(level.getBlockState(soil).getValue(FlowerbedSoilBlock.MULCH) == 3, "mulch " + level.getBlockState(soil).getValue(FlowerbedSoilBlock.MULCH));
		check(FlowerActions.plant(level, soil.above(), ModBlocks.TULIP, GenomeData.of(GenomeNotation.parseGenome("RybD-SLlPn-000001")), FlowerStage.BUD, null),
				"could not plant");
		check(FlowerActions.grow(level, soil.above()), "did not bloom");
		check(level.getBlockState(soil).getValue(FlowerbedSoilBlock.MULCH) == 2, "mulch was not used");
	}

	/** 咲いた花が2つと空いた花壇の土があると、自然な掛け合わせで芽が植わる（設計書 5.6）。ほかのケースの花と混ざらないよう、高い所に置く。 */
	private static void naturalCrossing(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos mother = bloomingFlower(helper, new BlockPos(1, 5, 1), "RybD-SLlPn-000001");
		bloomingFlower(helper, new BlockPos(2, 5, 1), "rybD-SLlPn-000001");
		BlockPos empty = helper.absolutePos(new BlockPos(3, 5, 1));
		level.setBlockAndUpdate(empty, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		boolean crossed = false;
		for (int i = 0; i < 20 && !crossed; i++) crossed = NaturalCrossing.cross(level, mother, Randoms.of(level.getRandom()));
		check(crossed, "natural crossing never planted a seed");
		BlockState sprout = level.getBlockState(empty.above());
		check(sprout.getBlock() == ModBlocks.TULIP && sprout.getValue(BreedFlowerBlock.STAGE) == FlowerStage.SPROUT, "no sprout: " + sprout);
		GenomeData child = blockEntity(helper, empty.above(), BreedFlowerBlockEntity.class).genome();
		check(child.visibleGeneration() == 1 && child.ancestors().mother() != null, "the sprout is not a child: " + child);
		check(blockEntity(helper, mother, BreedFlowerBlockEntity.class).seedRounds() == 1, "the mother did not count a seed round");
		check(child.hiddenGenerations() == 3 && child.totalGeneration() == 4, "natural crossing did not run hidden generations: " + child);
	}

	/** 育種の苗床：親2株と腐葉土3つで始めると7世代回り、終わると種が出る（設計書 5.1.3）。 */
	private static void breedingBedRun(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(5, 5, 5));
		level.setBlockAndUpdate(pos, ModBlocks.BREEDING_BED.defaultBlockState());
		BreedingBedBlockEntity bed = blockEntity(helper, pos, BreedingBedBlockEntity.class);
		check(bed.status() == BreedingBedBlockEntity.Status.NEED_PARENTS, "empty bed status " + bed.status());
		bed.setItem(0, plant("RybD-SLlPn-000001/RybD-sLlPn-000001"));
		bed.setItem(1, plant("RybD-sLlPn-000001/RybD-SLlPn-000001"));
		check(bed.status() == BreedingBedBlockEntity.Status.NEED_MULCH, "bed without mulch status " + bed.status());
		bed.setItem(BreedingBedBlockEntity.MULCH_SLOT, new ItemStack(ModItems.MULCH, 3));
		ItemStack goal = new ItemStack(ModItems.GOAL_TAG);
		goal.set(ModDataComponents.GOAL, Goal.ANY.withForm(Form.DOUBLE));
		bed.setItem(BreedingBedBlockEntity.GOAL_SLOT, goal);
		check(bed.status() == BreedingBedBlockEntity.Status.READY, "bed status " + bed.status());
		check(bed.tryStart(), "the bed did not start");
		check(bed.getItem(BreedingBedBlockEntity.MULCH_SLOT).isEmpty(), "mulch was not used");
		check(bed.run() != null && bed.run().target() == 7, "target " + (bed.run() == null ? "-" : bed.run().target()));
		check(bed.status() == BreedingBedBlockEntity.Status.RUNNING, "bed status " + bed.status());
		check(bed.finishNow(), "could not finish");
		check(bed.status() == BreedingBedBlockEntity.Status.DONE, "finished bed status " + bed.status());
		ItemStack seed = bed.getItem(BreedingBedBlockEntity.OUTPUT_START);
		check(seed.is(ModItems.TULIP_SEEDS), "the bed gave " + seed);
		GenomeData genome = Objects.requireNonNull(seed.get(ModDataComponents.GENOME), "seed without genome");
		check(genome.visibleGeneration() == 1 && genome.hiddenGenerations() == 7 && genome.totalGeneration() == 8, "generations " + genome);
		check(genome.ancestors().father() != null && genome.ancestors().mother() != null, "the seed has no parents");
		check(Phenotype.of(genome.genome()).form() == Form.DOUBLE, "the best seed is not double: " + genome.genome());
	}

	/** 種の棚：札を挿すと目標に近い順に並び、同じ種は1つにまとまる（設計書 5.1.4）。 */
	private static void seedShelfSorts(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(7, 5, 7));
		level.setBlockAndUpdate(pos, ModBlocks.SEED_SHELF.defaultBlockState());
		SeedShelfBlockEntity shelf = blockEntity(helper, pos, SeedShelfBlockEntity.class);
		shelf.setItem(0, seeds("RybD-SLlPn-000001"));
		shelf.setItem(3, seeds("RybD-sLlPn-000001"));
		shelf.setItem(5, seeds("RybD-SLlPn-000001"));
		ItemStack goal = new ItemStack(ModItems.GOAL_TAG);
		goal.set(ModDataComponents.GOAL, Goal.ANY.withForm(Form.DOUBLE));
		shelf.setItem(SeedShelfBlockEntity.GOAL_SLOT, goal);
		check(Phenotype.of(shelf.getItem(0).get(ModDataComponents.GENOME).genome()).form() == Form.DOUBLE, "the double seed is not first");
		check(shelf.getItem(1).getCount() == 2, "the same seeds were not put together: " + shelf.getItem(1));
		check(shelf.getItem(2).isEmpty(), "the seeds were not packed to the front");
		check(!SeedShelfBlockEntity.accepts(0, new ItemStack(ModItems.TULIP_PLANT)), "a plant can go on the seed shelf");
	}

	/** 持ち主のいる花が咲くと、持ち主の図鑑に見た目と名前付き品種が載る（設計書 6.1）。 */
	private static void bloomGoesIntoAlmanac(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		UUID owner = UUID.randomUUID();
		BlockPos soil = helper.absolutePos(new BlockPos(1, 5, 5));
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		// 橙・濃い・八重・大輪（夕焼け八重）。丈夫さ 0 で、咲いた時に大きさが下がらないようにする
		GenomeData genome = GenomeData.of(GenomeNotation.parseGenome("RYbD-sLLPn-000000"));
		check(FlowerActions.plant(level, soil.above(), ModBlocks.TULIP, genome, FlowerStage.BUD, owner), "could not plant");
		check(FlowerActions.grow(level, soil.above()), "did not bloom");
		PlayerAlmanac almanac = AlmanacState.get(level.getServer()).of(owner);
		check(almanac.varieties().size() == 1, "almanac varieties " + almanac.varieties().keySet());
		String key = almanac.varieties().keySet().iterator().next();
		check(key.startsWith("tulip/orange/deep/double/"), "recorded " + key);
		// 0 世代・家系なし：見た目が合っても、育ての条件（2種類の花の血・3世代目から）が足りないので載らない（設計書 4.4.3）
		check(!almanac.named().containsKey("ak_garden:sunset_double"), "sunset_double was found without the breeding conditions");
		check(almanac.longestGeneration() == 0, "longest generation " + almanac.longestGeneration());
		// 2種類の花の血で 3 世代目なら載る
		GenomeData bred = new GenomeData(GenomeData.FORMAT, genome.genome(), 3, 3, 0L, Ancestors.NONE, 0,
				Lineage.child(Lineage.wild(1, "minecraft:plains", "ak_garden:orange_tulip"), Lineage.wild(2, "minecraft:plains", "ak_garden:red_tulip")),
				null, null, 0, 0);
		BlockPos soil2 = soil.east(2);
		level.setBlockAndUpdate(soil2, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		check(FlowerActions.plant(level, soil2.above(), ModBlocks.TULIP, bred, FlowerStage.BUD, owner), "could not plant the bred one");
		check(FlowerActions.grow(level, soil2.above()), "the bred one did not bloom");
		if (key.equals("tulip/orange/deep/double/large/plain/none")) {
			check(almanac.named().containsKey("ak_garden:sunset_double"), "sunset_double was not found: " + almanac.named());
			// 咲いた株の見た目と咲いた所も残す（設計書 6.1）
			PlayerAlmanac.NamedRecord found = almanac.named().get("ak_garden:sunset_double");
			check(found.variety().startsWith("tulip/orange/deep/double/"), "named variety " + found);
			check(found.where().isPresent() && found.where().get().pos().equals(soil2.above())
					&& found.where().get().dimension().equals(level.dimension()), "named place " + found);
		}
	}

	/**
	 * 品種の作物（設計書 5.8）：耕地に植わり、咲いたあと自家受粉で実り、取り入れると収量の数のバニラの作物と、
	 * 種が多い株なら 2 粒以上の種が出て、作物は無くなる。土には植わらない。
	 */
	private static void cropFarmlandHarvest(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		BlockPos dirt = helper.absolutePos(new BlockPos(1, 1, 5));
		level.setBlockAndUpdate(dirt, Blocks.DIRT.defaultBlockState());
		check(!FlowerActions.canPlant(level, dirt.above(), ModBlocks.WHEAT), "wheat could be planted on dirt");
		BlockPos farmland = helper.absolutePos(new BlockPos(3, 1, 5));
		level.setBlockAndUpdate(farmland, Blocks.FARMLAND.defaultBlockState());
		BlockPos pos = farmland.above();
		GenomeData genome = GenomeData.of(GenomeNotation.parseGenome("rYbD-SLLpn-000001"));
		check(FlowerActions.plant(level, pos, ModBlocks.WHEAT, genome, FlowerStage.BUD, player.getUUID()), "wheat was not planted on farmland");
		for (int i = 0; i < 20 && level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM; i++) FlowerActions.grow(level, pos);
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM, "the wheat did not flower");
		var crop = (BreedFlowerBlockEntity) Objects.requireNonNull(level.getBlockEntity(pos), "no block entity");
		crop.setPollen(new com.akf.garden.component.PollenData("wheat", crop.genome()));
		check(FlowerActions.ripen(level, pos), "the wheat did not ripen");
		java.util.List<ItemStack> got = new java.util.ArrayList<>();
		check(com.akf.garden.block.BreedCropBlock.harvest(player, level, pos, got, true), "could not harvest");
		int wheat = got.stream().filter(s -> s.is(net.minecraft.world.item.Items.WHEAT)).mapToInt(ItemStack::getCount).sum();
		int seeds = got.stream().filter(s -> s.is(ModItems.WHEAT_SEEDS)).mapToInt(ItemStack::getCount).sum();
		check(wheat >= 2, "a high-yield wheat gave " + wheat + " wheat");
		check(seeds >= 2, "a many-seeds wheat gave " + seeds + " seeds");
		check(level.getBlockState(pos).isAir(), "the wheat is still there after the harvest");
	}

	/** 品種登録：純系の株なら登録でき、同じ名前は使えず、自家受粉の純系の子は登録番号を受け継ぐ（設計書 4.8.1）。 */
	private static void registerVariety(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setItemInHand(InteractionHand.MAIN_HAND, plant("RybD-SLlPn-000001/RybD-sLlPn-000001"));
		check(RegisterVarietyC2S.register(player, "テスト品種") == RegisterVarietyC2S.Result.NOT_FIXED, "an unfixed plant was registered");
		String name = "テスト" + (level.getGameTime() % 100000);
		player.setItemInHand(InteractionHand.MAIN_HAND, plant("RybD-SLlPn-000001"));
		check(RegisterVarietyC2S.register(player, "") == RegisterVarietyC2S.Result.BAD_NAME, "an empty name was accepted");
		check(RegisterVarietyC2S.register(player, name) == RegisterVarietyC2S.Result.OK, "could not register");
		GenomeData registered = Objects.requireNonNull(player.getMainHandItem().get(ModDataComponents.GENOME), "no genome");
		check(registered.isRegistered(), "the plant got no registered id");
		check(RegisterVarietyC2S.register(player, "別の名前") == RegisterVarietyC2S.Result.ALREADY, "registered twice");
		player.setItemInHand(InteractionHand.MAIN_HAND, plant("RYbD-SLlPn-000001"));
		check(RegisterVarietyC2S.register(player, name) == RegisterVarietyC2S.Result.NAME_TAKEN, "the same name was accepted");
		RegistryState.Entry entry = RegistryState.get(level.getServer()).byId(registered.registered());
		check(entry != null && entry.variety().equals("tulip/red/deep/single/medium/plain/none"), "registry entry " + entry);

		List<GenomeData> seeds = Pollination.seeds("tulip", registered, registered, 90, "minecraft:plains", Randoms.of(level.getRandom()));
		check(!seeds.isEmpty(), "no seeds");
		for (GenomeData seed : seeds) {
			boolean same = seed.genome().isAppearancePure() && Phenotype.of(seed.genome()).equals(Phenotype.of(registered.genome()));
			check(seed.isRegistered() == same, "registered id inheritance is wrong for " + seed.genome());
		}
		RegistryState.get(level.getServer()).remove(registered.registered());
	}

	/** 8系統の野生の花が株にでき、それぞれの系統の株になる（設計書 4.2.3。すべてのバニラの花）。 */
	private static void fourStrainsWild(GameTestHelper helper) {
		check(ModStrains.flowers().size() == 8, "flower strains " + ModStrains.flowers().size());
		Object[][] flowers = {{Blocks.OXEYE_DAISY, ModItems.DAISY_PLANT}, {Blocks.CORNFLOWER, ModItems.DAISY_PLANT},
				{Blocks.LILY_OF_THE_VALLEY, ModItems.BELL_PLANT}, {Blocks.ALLIUM, ModItems.BELL_PLANT}, {Blocks.POPPY, ModItems.ROSE_PLANT},
				{Blocks.PINK_PETALS, ModItems.DAISY_PLANT}, {Blocks.WILDFLOWERS, ModItems.DAISY_PLANT}, {Blocks.WITHER_ROSE, ModItems.ROSE_PLANT},
				{Blocks.TORCHFLOWER, ModItems.TORCHFLOWER_PLANT}, {Blocks.OPEN_EYEBLOSSOM, ModItems.EYEBLOSSOM_PLANT},
				{Blocks.CLOSED_EYEBLOSSOM, ModItems.EYEBLOSSOM_PLANT}, {Blocks.CACTUS_FLOWER, ModItems.CACTUS_PLANT}};
		ServerLevel level = helper.getLevel();
		int i = 0;
		for (Object[] f : flowers) {
			Block block = (Block) f[0];
			// 1列目（z = 7）に5つ、2列目（z = 5）に残り
			BlockPos ground = helper.absolutePos(i < 5 ? new BlockPos(1 + i, 1, 7) : new BlockPos(i - 4, 1, 5));
			i++;
			level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
			level.setBlockAndUpdate(ground.above(), block.defaultBlockState());
			WildFlowers.Wild wild = WildFlowers.of(block);
			check(wild != null, block + " is not a wild flower");
			ItemStack plant = TrowelItem.digWild(level, ground.above(), wild);
			check(plant.is((net.minecraft.world.item.Item) f[1]), block + " gave " + plant);
		}
		ItemStack blue = TrowelItem.digWild(level, plantWild(helper, Blocks.CORNFLOWER, new BlockPos(7, 1, 3)), WildFlowers.of(Blocks.CORNFLOWER));
		check(Phenotype.of(blue.get(ModDataComponents.GENOME).genome()).hasBlue(), "a cornflower is not blue");
	}

	private static BlockPos plantWild(GameTestHelper helper, Block block, BlockPos relative) {
		BlockPos ground = helper.absolutePos(relative);
		helper.getLevel().setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
		helper.getLevel().setBlockAndUpdate(ground.above(), block.defaultBlockState());
		return ground.above();
	}

	/** 背の高い花は、上を掘っても両方が消えて株が1つ取れる（設計書 4.2.3）。 */
	private static void tallFlowerDigsWhole(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 3));
		level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
		DoublePlantBlock.placeAt(level, Blocks.ROSE_BUSH.defaultBlockState(), ground.above(), Block.UPDATE_ALL);
		check(level.getBlockState(ground.above(2)).is(Blocks.ROSE_BUSH), "no upper half");
		ItemStack plant = TrowelItem.digWild(level, ground.above(2), WildFlowers.of(Blocks.ROSE_BUSH));
		check(plant.is(ModItems.ROSE_PLANT), "rose bush gave " + plant);
		check(level.getBlockState(ground.above()).isAir() && level.getBlockState(ground.above(2)).isAir(), "a half of the rose bush is left");
		check(Phenotype.of(plant.get(ModDataComponents.GENOME).genome()).form() == Form.DOUBLE, "a wild rose bush is not double");
		// ウツボカズラ（背の高い花）も1つの株になる
		BlockPos ground2 = helper.absolutePos(new BlockPos(3, 1, 3));
		level.setBlockAndUpdate(ground2, Blocks.GRASS_BLOCK.defaultBlockState());
		DoublePlantBlock.placeAt(level, Blocks.PITCHER_PLANT.defaultBlockState(), ground2.above(), Block.UPDATE_ALL);
		ItemStack pitcher = TrowelItem.digWild(level, ground2.above(2), WildFlowers.of(Blocks.PITCHER_PLANT));
		check(pitcher.is(ModItems.PITCHER_PLANT), "pitcher plant gave " + pitcher);
		check(level.getBlockState(ground2.above()).isAir() && level.getBlockState(ground2.above(2)).isAir(), "a half of the pitcher plant is left");
	}

	/** 変わり咲きの肥料は、上の花で種ができるたびに 1 減る（設計書 4.4.2）。 */
	private static void fertilizerWearsOff(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = bloomingFlowerOf(helper, ModBlocks.DAISY, new BlockPos(3, 3, 6), "rYbD-SLlPn-111111");
		BlockPos soil = pos.below();
		check(FlowerbedSoilBlock.spreadFertilizer(level, soil, null, new ItemStack(ModItems.SPORT_FERTILIZER)), "could not spread fertilizer");
		check(level.getBlockState(soil).getValue(FlowerbedSoilBlock.FERTILIZER) == 3, "fertilizer " + level.getBlockState(soil).getValue(FlowerbedSoilBlock.FERTILIZER));
		PollenData pollen = Objects.requireNonNull(FlowerActions.takePollen(level, pos), "no pollen");
		check(FlowerActions.pollinate(level, pos, pollen) == FlowerActions.PollinateResult.OK, "could not pollinate");
		check(FlowerActions.ripen(level, pos), "did not ripen");
		FlowerActions.harvestSeeds(level, pos);
		check(level.getBlockState(soil).getValue(FlowerbedSoilBlock.FERTILIZER) == 2, "fertilizer was not used");
	}

	private static BlockPos bloomingFlowerOf(GameTestHelper helper, BreedFlowerBlock block, BlockPos relative, String genome) {
		ServerLevel level = helper.getLevel();
		BlockPos soil = helper.absolutePos(relative);
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		check(FlowerActions.plant(level, soil.above(), block, GenomeData.of(GenomeNotation.parseGenome(genome)), FlowerStage.BUD, null),
				"could not plant " + genome);
		FlowerActions.grow(level, soil.above());
		check(level.getBlockState(soil.above()).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM, "not in bloom");
		return soil.above();
	}

	/** 鉢植え台に株を置くと見た目がブロックステートに出て、取り出すと空に戻る（設計書 7.5）。 */
	private static void displayStandShowsPlant(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(2, 6, 2));
		level.setBlockAndUpdate(pos, ModBlocks.DISPLAY_STAND.defaultBlockState());
		DisplayStandBlock.place(level, pos, plant("RybD-sLlpn-000001"));
		BlockState state = level.getBlockState(pos);
		check(state.getValue(DisplayStandBlock.SHOWN) == DisplayStandBlock.Shown.TULIP, "shown " + state.getValue(DisplayStandBlock.SHOWN));
		check(state.getValue(DisplayStandBlock.DOUBLE) && state.getValue(DisplayStandBlock.PICOTEE), "the stand does not show the look");
		DisplayStandBlockEntity stand = blockEntity(helper, pos, DisplayStandBlockEntity.class);
		check(stand.genome() != null, "the stand lost the plant");
		check(ShowJudge.single(stand) > 0, "the single plant has no score");
		DisplayStandBlock.place(level, pos, ItemStack.EMPTY);
		check(level.getBlockState(pos).getValue(DisplayStandBlock.SHOWN) == DisplayStandBlock.Shown.NONE, "the stand is not empty");
	}

	/** 看板の持ち主が一株の部に申し込み、結果を出すとリボンをもらう（設計書 7.2・7.4）。 */
	private static void showEntryAndRibbon(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		BlockPos sign = helper.absolutePos(new BlockPos(4, 6, 4));
		level.setBlockAndUpdate(sign, ModBlocks.SHOW_SIGN.defaultBlockState());
		blockEntity(helper, sign, ShowSignBlockEntity.class).setOwner(player.getUUID());
		GardenShow.registerSign(player, sign);
		check(GardenShow.isActive(level, sign, player.getUUID()), "the sign is not active");
		BlockPos standPos = helper.absolutePos(new BlockPos(5, 6, 4));
		level.setBlockAndUpdate(standPos, ModBlocks.DISPLAY_STAND.defaultBlockState());
		DisplayStandBlock.place(level, standPos, plant("RyBD-sLLpn-000001"));
		player.teleportTo(sign.getX() + 0.5, sign.getY(), sign.getZ() + 1.5);
		GardenShow.tick(level.getServer());
		GardenShow.action(player, sign, "single", standPos);
		ShowState state = ShowState.get(level.getServer());
		ShowState.Entry entry = state.entry(player.getUUID(), "single");
		check(entry != null && entry.score() > 0, "no single entry: " + state.entries());
		int show = state.show();
		GardenShow.judgeNow(level.getServer());
		check(state.show() > show, "the show did not move on");
		check(state.entry(player.getUUID(), "single") == null, "the entry is still there");
		boolean ribbon = false;
		for (ItemStack stack : player.getInventory()) ribbon |= stack.get(ModDataComponents.RIBBON) != null;
		check(ribbon, "no ribbon was given");
		check(!state.lastResults(player.getUUID()).isEmpty(), "no last results");
	}

	/**
	 * 連携のデータ（設計書 11.1）が Garden の決まりで読める：切り花の見た目のキーと、種の遺伝の情報。Trade Expansion が入っていなくても
	 * 確かめられるように、jar の中のファイルを直接読む。
	 */
	private static void tradeDataParses(GameTestHelper helper) {
		var manager = helper.getLevel().getServer().getResourceManager();
		var found = manager.listResources("ak_trade_expansion/goods", id -> id.getNamespace().equals(AkGarden.MOD_ID) && id.getPath().endsWith(".json"));
		check(found.size() >= 40, "trade goods " + found.size());
		int seeds = 0;
		for (var e : found.entrySet()) {
			try (var reader = e.getValue().openAsReader()) {
				var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
				var components = json.getAsJsonObject("components");
				if (components.has("ak_garden:variety")) {
					String key = components.get("ak_garden:variety").getAsString();
					check(VarietyKey.parse(key) != null, e.getKey() + ": bad variety key " + key);
				}
				if (components.has("ak_garden:genome")) {
					GenomeData.CODEC.parse(JsonOps.INSTANCE, components.get("ak_garden:genome")).getOrThrow();
					seeds++;
				}
			} catch (java.io.IOException ex) {
				throw new AssertionError(e.getKey() + ": " + ex);
			}
		}
		check(seeds > 0, "no seed goods");
	}

	/** 設定を変えると遊びの決まりが変わり、送る値にも出る（設計書 8.2・8.3）。最後に既定に戻す。 */
	private static void configApplies(GameTestHelper helper) {
		com.akf.garden.config.GardenConfig config = com.akf.garden.config.GardenConfig.defaults();
		config.life.seedRounds = 0;
		config.fitness.landVisible = 7;
		config.fitness.landTotal = 7;
		config.almanac.marksAt = 4;
		config.almanac.genesAt = 9;
		try {
			com.akf.garden.config.ConfigManager.apply(config);
			check(com.akf.garden.breeding.GardenRules.SEED_ROUNDS == 0, "seed rounds were not applied");
			check(com.akf.garden.network.ConfigSyncS2C.current().landVisible() == 7, "the sync does not carry the land setting");
			check(com.akf.garden.network.ConfigSyncS2C.current().magnifierMarksAt() == 4 && com.akf.garden.network.ConfigSyncS2C.current().magnifierGenesAt() == 9,
					"the sync does not carry the magnifier settings");
		} finally {
			com.akf.garden.config.ConfigManager.apply(com.akf.garden.config.GardenConfig.defaults());
		}
	}

	/** ほかの人の花を守る設定：持ち主でない人は掘れない・持ち主は掘れる（設計書 5.1.2）。最後に既定に戻す。 */
	private static void protectOthersFlowers(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		// makeMockServerPlayerInLevel の仮のプレイヤーはいつもクリエイティブで、守りを飛ばすので使わない
		net.minecraft.world.entity.player.Player player = helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		BlockPos soil = helper.absolutePos(new BlockPos(5, 1, 5));
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		check(FlowerActions.plant(level, soil.above(), ModBlocks.TULIP, GenomeData.of(GenomeNotation.parseGenome("RybD-SLlPn-000001")),
				FlowerStage.BLOOM, java.util.UUID.randomUUID()), "could not plant");
		boolean before = com.akf.garden.breeding.GardenRules.PROTECT_OTHERS;
		try {
			com.akf.garden.breeding.GardenRules.PROTECT_OTHERS = false;
			check(FlowerActions.mayTouch(player, level, soil.above()), "protection is on while the setting is off");
			com.akf.garden.breeding.GardenRules.PROTECT_OTHERS = true;
			// 仮のプレイヤーにはつながりが無く、知らせを送れないので、知らせない形で確かめる
			check(!FlowerActions.mayTouch(player, level, soil.above(), false), "someone else's flower could be touched");
			if (!(level.getBlockEntity(soil.above()) instanceof com.akf.garden.block.BreedFlowerBlockEntity flower)) throw new AssertionError("no flower");
			flower.setData(flower.genome(), player.getUUID());
			check(FlowerActions.mayTouch(player, level, soil.above()), "the owner could not touch the flower");
		} finally {
			com.akf.garden.breeding.GardenRules.PROTECT_OTHERS = before;
		}
	}

	/** レシピ解禁（tools/data/recipes.js）が読めている（設計書 5.3）。 */
	private static void recipeUnlocksLoad(GameTestHelper helper) {
		var advancements = helper.getLevel().getServer().getAdvancements();
		for (String path : List.of("recipes/tools/trowel", "recipes/misc/almanac", "recipes/building_blocks/flowerbed_soil",
				"recipes/decorations/breeding_bed", "recipes/decorations/show_sign")) {
			check(advancements.get(com.akf.garden.AkGarden.id(path)) != null, "advancement " + path + " is not loaded");
		}
	}

	/** 切り花 1 → いちばん近い色の染料 1（設計書 5.3.1）。 */
	private static void cutFlowerToDye(GameTestHelper helper) {
		Object[][] cases = {{"tulip/red/normal/single/medium/plain/none", "minecraft:red_dye"},
				{"daisy/yellow/normal/single/medium/plain/none", "minecraft:yellow_dye"},
				{"bell/white/normal/single/medium/plain/none", "minecraft:white_dye"},
				{"rose/blue/normal/single/medium/plain/none", "minecraft:blue_dye"}};
		var recipe = com.akf.garden.recipe.CutFlowerDyeRecipe.INSTANCE;
		for (Object[] c : cases) {
			ItemStack flower = new ItemStack(com.akf.garden.registry.ModItems.CUT_FLOWER);
			flower.set(ModDataComponents.VARIETY, (String) c[0]);
			var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 2, List.of(ItemStack.EMPTY, flower, ItemStack.EMPTY, ItemStack.EMPTY));
			check(recipe.matches(input, helper.getLevel()), "does not match " + c[0]);
			ItemStack dye = recipe.assemble(input);
			check(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(dye.getItem()).toString().equals(c[1]), c[0] + " gave " + dye);
		}
		var two = net.minecraft.world.item.crafting.CraftingInput.of(1, 2, List.of(new ItemStack(com.akf.garden.registry.ModItems.CUT_FLOWER),
				new ItemStack(com.akf.garden.registry.ModItems.CUT_FLOWER)));
		check(!recipe.matches(two, helper.getLevel()), "two flowers matched");
	}

	/** データパック strain の上書きが、その系統にだけ効く（設計書 9.4）。最後に戻す。 */
	private static void strainRulesOverride(GameTestHelper helper) {
		var def = new com.akf.garden.data.StrainRules.Definition(java.util.Optional.of(0.4),
				java.util.Optional.of(new com.akf.garden.data.StrainRules.WeightsOverride(java.util.Optional.of(70), java.util.Optional.empty(),
						java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.empty())));
		try {
			com.akf.garden.data.StrainRules.replace(java.util.Map.of("rose", def));
			check(com.akf.garden.breeding.GardenRules.crossover("rose").gapRate() == 0.4, "rose crossover");
			check(com.akf.garden.breeding.GardenRules.crossover("tulip").gapRate() == com.akf.garden.breeding.GardenRules.CROSSOVER.gapRate(), "tulip changed");
			check(com.akf.garden.breeding.GardenRules.fitnessWeights("rose").base() == 70, "rose weights");
			check(com.akf.garden.breeding.GardenRules.fitnessWeights("rose").lack() == com.akf.garden.breeding.GardenRules.FITNESS_WEIGHTS.lack(),
					"unset weights are not the configured ones");
		} finally {
			com.akf.garden.data.StrainRules.replace(java.util.Map.of());
		}
	}

	/** 試す場所を空にする（前のケースの花が掛け合わせに入らないように）。 */
	private static void clearArea(GameTestHelper helper, BlockPos from, BlockPos to) {
		ServerLevel level = helper.getLevel();
		for (BlockPos p : BlockPos.betweenClosed(helper.absolutePos(from), helper.absolutePos(to))) {
			if (!level.getBlockState(p).isAir()) level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
		}
	}

	private static net.minecraft.world.entity.animal.bee.Bee bee(GameTestHelper helper) {
		var bee = net.minecraft.world.entity.EntityTypes.BEE.create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		check(bee != null, "no bee");
		return bee;
	}

	/**
	 * ミツバチの受粉（設計書 5.9）：咲いている品種の花だけがミツバチを呼ぶ。ミツバチは寄った花の花粉を持ち、
	 * 同じ系統の別の花に寄ると掛け合わせて、空いた花壇の土に種を植える。
	 */
	private static void beePollination(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		clearArea(helper, new BlockPos(0, 15, 8), new BlockPos(12, 17, 16));
		BlockPos father = bloomingFlower(helper, new BlockPos(3, 15, 12), "RybD-SLlPn-000001");
		BlockPos mother = bloomingFlower(helper, new BlockPos(5, 15, 12), "rybD-SLlPn-000001");
		BlockPos empty = helper.absolutePos(new BlockPos(6, 15, 12));
		level.setBlockAndUpdate(empty, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		check(com.akf.garden.breeding.BeePollination.attracts(level.getBlockState(father)) == Boolean.TRUE, "a blooming flower does not attract bees");
		check(com.akf.garden.breeding.BeePollination.attracts(Blocks.STONE.defaultBlockState()) == null, "stone is judged by the mod");
		check(net.minecraft.world.entity.animal.bee.Bee.attractsBees(level.getBlockState(father)), "the bee mixin does not see the flower");

		var bee = bee(helper);
		var pollen = com.akf.garden.breeding.BeePollination.POLLEN;
		check(!com.akf.garden.breeding.BeePollination.visit(level, bee, father, 1.0, Randoms.of(level.getRandom())), "crossed with no pollen");
		check(bee.getAttached(pollen) != null && bee.getAttached(pollen).from().equals(father), "the bee did not take pollen");
		check(!com.akf.garden.breeding.BeePollination.visit(level, bee, father, 1.0, Randoms.of(level.getRandom())), "crossed with its own pollen");
		boolean crossed = false;
		for (int i = 0; i < 20 && !crossed; i++) {
			// mother の花粉を持ったまま father に寄ると father が母になり、1つだけの空いた土が先に埋まる
			bee.removeAttached(pollen);
			com.akf.garden.breeding.BeePollination.visit(level, bee, father, 1.0, Randoms.of(level.getRandom()));
			crossed = com.akf.garden.breeding.BeePollination.visit(level, bee, mother, 1.0, Randoms.of(level.getRandom()));
		}
		check(crossed, "the bee never crossed");
		BlockState sprout = level.getBlockState(empty.above());
		check(sprout.getBlock() == ModBlocks.TULIP && sprout.getValue(BreedFlowerBlock.STAGE) == FlowerStage.SPROUT, "no sprout: " + sprout);
		check(blockEntity(helper, empty.above(), BreedFlowerBlockEntity.class).genome().ancestors().mother() != null, "the sprout is not a child");

		// 古い花粉では掛け合わせない
		level.removeBlock(empty.above(), false);
		var old = new com.akf.garden.breeding.BeePollination.BeePollen("tulip", blockEntity(helper, father, BreedFlowerBlockEntity.class).genome(),
				level.getGameTime() - com.akf.garden.breeding.BeePollination.POLLEN_TICKS - 1, father);
		BlockPos mother2 = bloomingFlower(helper, new BlockPos(9, 15, 12), "rybD-SLlPn-000001");
		level.setBlockAndUpdate(helper.absolutePos(new BlockPos(10, 15, 12)), ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		for (int i = 0; i < 10; i++) {
			bee.setAttached(pollen, old);
			check(!com.akf.garden.breeding.BeePollination.visit(level, bee, mother2, 1.0, Randoms.of(level.getRandom())), "crossed with stale pollen");
		}
		// 咲いていない花は呼ばない
		level.setBlockAndUpdate(mother2, level.getBlockState(mother2).setValue(BreedFlowerBlock.STAGE, FlowerStage.BUD));
		check(com.akf.garden.breeding.BeePollination.attracts(level.getBlockState(mother2)) == Boolean.FALSE, "a bud attracts bees");
		bee.discard();
	}

	/** 掛け合わせない札の周りでは、ミツバチは掛け合わせず花粉も取らない（設計書 5.9）。 */
	private static void beeNoCrossTag(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		clearArea(helper, new BlockPos(0, 15, 8), new BlockPos(12, 17, 16));
		BlockPos father = bloomingFlower(helper, new BlockPos(3, 15, 12), "RybD-SLlPn-000001");
		BlockPos mother = bloomingFlower(helper, new BlockPos(5, 15, 12), "rybD-SLlPn-000001");
		level.setBlockAndUpdate(helper.absolutePos(new BlockPos(6, 15, 12)), ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		var bee = bee(helper);
		var pollen = com.akf.garden.breeding.BeePollination.POLLEN;
		com.akf.garden.breeding.BeePollination.visit(level, bee, father, 1.0, Randoms.of(level.getRandom()));
		check(bee.getAttached(pollen) != null, "the bee did not take pollen");
		BlockPos tag = helper.absolutePos(new BlockPos(5, 16, 14));
		level.setBlockAndUpdate(tag, ModBlocks.NO_CROSS_TAG.defaultBlockState());
		for (int i = 0; i < 10; i++) {
			check(!com.akf.garden.breeding.BeePollination.visit(level, bee, mother, 1.0, Randoms.of(level.getRandom())), "crossed next to a no-cross tag");
			check(bee.getAttached(pollen).from().equals(father), "took pollen next to a no-cross tag");
		}
		level.removeBlock(tag, false);
		bee.discard();
	}

	/** 花冠をかぶっていると、ミツバチに狙われない（設計書 5.10）。 */
	private static void crownCalmsBees(GameTestHelper helper) {
		// handPlayer はクリエイティブなので、花冠が無くてもミツバチに狙われない
		var player = helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		var bee = bee(helper);
		bee.setTarget(player);
		check(bee.getTarget() == player, "the bee did not target a bare head");
		bee.setTarget(null);
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(ModItems.FLOWER_CROWN));
		check(com.akf.garden.item.FlowerCrownItem.wears(player), "the crown is not worn");
		bee.setTarget(player);
		check(bee.getTarget() == null, "the bee targets a crowned player");
		bee.discard();
	}

	private static ItemStack cutFlower(String variety) {
		ItemStack flower = new ItemStack(ModItems.CUT_FLOWER);
		flower.set(ModDataComponents.VARIETY, variety);
		return flower;
	}

	private static net.minecraft.world.item.crafting.CraftingInput grid(ItemStack... items) {
		List<ItemStack> list = new java.util.ArrayList<>(List.of(items));
		while (list.size() < 9) list.add(ItemStack.EMPTY);
		return net.minecraft.world.item.crafting.CraftingInput.of(3, 3, list);
	}

	/** 花束（切り花3〜5本と紙）と花冠（切り花4本と糸）のレシピ（設計書 5.3・5.10）。 */
	private static void bouquetRecipes(GameTestHelper helper) {
		var level = helper.getLevel();
		var bouquet = com.akf.garden.recipe.BouquetRecipe.BOUQUET;
		var crown = com.akf.garden.recipe.BouquetRecipe.CROWN;
		ItemStack red = cutFlower("tulip/red/normal/single/medium/plain/none");
		ItemStack paper = new ItemStack(net.minecraft.world.item.Items.PAPER);
		ItemStack string = new ItemStack(net.minecraft.world.item.Items.STRING);
		var three = grid(red, red, red, paper);
		check(bouquet.matches(three, level), "3 flowers and paper do not make a bouquet");
		ItemStack made = bouquet.assemble(three);
		check(made.is(ModItems.BOUQUET), "the bouquet recipe gave " + made);
		var data = made.get(ModDataComponents.BOUQUET);
		check(data != null && data.flowers().size() == 3, "the bouquet does not keep 3 flowers: " + data);
		check(com.akf.garden.item.Bouquets.style(data) == com.akf.garden.core.show.BouquetScoring.Style.UNIFORM, "3 same flowers are not uniform");
		check(com.akf.garden.item.Bouquets.score(data) > 0, "the bouquet has no score");
		check(bouquet.matches(grid(red, red, red, red, red, paper), level), "5 flowers do not make a bouquet");
		check(!bouquet.matches(grid(red, red, paper), level), "2 flowers made a bouquet");
		check(!bouquet.matches(grid(red, red, red, red, red, red, paper), level), "6 flowers made a bouquet");
		check(!bouquet.matches(grid(red, red, red, paper, paper), level), "2 papers made a bouquet");
		check(!bouquet.matches(grid(red, red, red, red, string), level), "string made a bouquet");
		var four = grid(red, red, red, red, string);
		check(crown.matches(four, level), "4 flowers and string do not make a crown");
		ItemStack wreath = crown.assemble(four);
		check(wreath.is(ModItems.FLOWER_CROWN) && wreath.get(ModDataComponents.BOUQUET) != null, "the crown recipe gave " + wreath);
		check(!crown.matches(grid(red, red, red, string), level), "3 flowers made a crown");
		check(!crown.matches(grid(red, red, red, red, paper), level), "paper made a crown");
	}

	/**
	 * 花瓶（設計書 5.10）：切り花を5本まで挿せて、見た目の本数が変わる。素手で最後の1本を取り出す。花束は空の花瓶にだけ挿せる。
	 * 花束の部の点数は3本から。壊すと中身が落ちる。
	 */
	private static void flowerVase(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		clearArea(helper, new BlockPos(0, 15, 8), new BlockPos(12, 17, 16));
		BlockPos pos = helper.absolutePos(new BlockPos(2, 15, 10));
		level.setBlockAndUpdate(pos, ModBlocks.FLOWER_VASE.defaultBlockState());
		var vase = blockEntity(helper, pos, com.akf.garden.block.FlowerVaseBlockEntity.class);
		ServerPlayer player = handPlayer(helper);
		var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
		String[] colors = {"red", "orange", "yellow", "white", "pink", "blue"};
		for (int i = 0; i < colors.length; i++) {
			ItemStack flower = cutFlower("tulip/" + colors[i] + "/normal/single/medium/plain/none");
			player.setItemInHand(InteractionHand.MAIN_HAND, flower);
			var result = level.getBlockState(pos).useItemOn(flower, level, player, InteractionHand.MAIN_HAND, hit);
			if (i < 5) {
				check(result.consumesAction(), "could not add flower " + (i + 1));
				check(level.getBlockState(pos).getValue(com.akf.garden.block.FlowerVaseBlock.FLOWERS) == i + 1, "vase state after " + (i + 1));
				check(flower.isEmpty(), "the flower was not used up");
				if (i == 1) check(com.akf.garden.show.ShowJudge.bouquet(vase) == -1, "2 flowers have a bouquet score");
			} else {
				check(!result.consumesAction(), "a 6th flower went in");
			}
		}
		check(com.akf.garden.show.ShowJudge.bouquet(vase) >= 0, "5 flowers have no bouquet score");
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		check(level.getBlockState(pos).useWithoutItem(level, player, hit).consumesAction(), "could not take a flower out");
		check(vase.flowerCount() == 4 && level.getBlockState(pos).getValue(com.akf.garden.block.FlowerVaseBlock.FLOWERS) == 4, "taking out left " + vase.flowerCount());
		check("tulip/pink/normal/single/medium/plain/none".equals(player.getInventory().getItem(player.getInventory().getSelectedSlot()).get(ModDataComponents.VARIETY))
				|| player.getInventory().contains(s -> "tulip/pink/normal/single/medium/plain/none".equals(s.get(ModDataComponents.VARIETY))),
				"the last flower did not come back");

		// 花束は空の花瓶にだけ
		ItemStack bouquet = com.akf.garden.recipe.BouquetRecipe.BOUQUET.assemble(grid(cutFlower("tulip/red/normal/single/medium/plain/none"),
				cutFlower("tulip/red/normal/single/medium/plain/none"), cutFlower("tulip/red/normal/single/medium/plain/none"),
				new ItemStack(net.minecraft.world.item.Items.PAPER)));
		check(!vase.canAdd(bouquet), "a bouquet goes into a vase with flowers");
		vase.takeAll();
		check(vase.canAdd(bouquet), "a bouquet does not go into an empty vase");
		vase.add(bouquet);
		com.akf.garden.block.FlowerVaseBlock.sync(level, pos, vase);
		check(vase.hasBouquet() && vase.flowerCount() == 3, "the bouquet in the vase has " + vase.flowerCount());
		check(!vase.canAdd(cutFlower("tulip/red/normal/single/medium/plain/none")), "a flower goes into a vase with a bouquet");

		// 壊すと花束が落ちる
		level.destroyBlock(pos, true);
		var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(2));
		check(drops.stream().anyMatch(e -> e.getItem().is(ModItems.BOUQUET)), "the bouquet did not drop");
		check(drops.stream().anyMatch(e -> e.getItem().is(ModBlocks.FLOWER_VASE.asItem())), "the vase did not drop");
		drops.forEach(net.minecraft.world.entity.Entity::discard);
	}

	/** 村の品評会（設計書 7.4.2）：賞金は倍率をかけて切り捨て。鐘の近くの看板だけが村の看板。 */
	private static void villageShow(GameTestHelper helper) {
		var gold = com.akf.garden.core.show.Ribbon.GOLD;
		long base = com.akf.garden.breeding.GardenRules.prizeOf(gold);
		check(com.akf.garden.breeding.GardenRules.prizeOf(gold, false) == base, "a plain show changed the prize");
		check(com.akf.garden.breeding.GardenRules.prizeOf(gold, true) == (long) Math.floor(base * com.akf.garden.breeding.GardenRules.SHOW_VILLAGE_PRIZE),
				"the village prize is not multiplied");
		ServerLevel level = helper.getLevel();
		BlockPos sign = helper.absolutePos(new BlockPos(2, 15, 14));
		check(!com.akf.garden.show.VillageShow.isVillageSign(level, sign), "a sign with no bell is a village sign");
		var entry = new ShowState.Entry(UUID.randomUUID(), "", "bouquet", 40, true);
		var json = ShowState.Entry.CODEC.encodeStart(JsonOps.INSTANCE, entry).getOrThrow();
		check(ShowState.Entry.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().village(), "the entry lost the village flag");
		json.getAsJsonObject().remove("village");
		check(!ShowState.Entry.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().village(), "an old entry is a village entry");
	}

	private static ItemStack plant(String genome) {
		ItemStack stack = new ItemStack(ModItems.TULIP_PLANT);
		stack.set(ModDataComponents.GENOME, GenomeData.of(GenomeNotation.parseGenome(genome)));
		return stack;
	}

	private static ItemStack seeds(String genome) {
		ItemStack stack = new ItemStack(ModItems.TULIP_SEEDS);
		stack.set(ModDataComponents.GENOME, GenomeData.of(GenomeNotation.parseGenome(genome)));
		return stack;
	}

	private static BlockPos bloomingFlower(GameTestHelper helper, BlockPos relative, String genome) {
		ServerLevel level = helper.getLevel();
		BlockPos soil = helper.absolutePos(relative);
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		check(FlowerActions.plant(level, soil.above(), ModBlocks.TULIP, GenomeData.of(GenomeNotation.parseGenome(genome)), FlowerStage.BUD, null),
				"could not plant " + genome);
		FlowerActions.grow(level, soil.above());
		check(level.getBlockState(soil.above()).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM, "not in bloom");
		return soil.above();
	}

	/**
	 * 花のタグのバニラの花は、花らしくないもの（設計書 4.2.3）を除いてどれも株にできる。ヒマワリ・ライラック（背の高い花）と
	 * 胞子の花（天井から下がる）も掘ると1つの株になる（0.0.30）。
	 */
	private static void everyVanillaFlower(GameTestHelper helper) {
		java.util.Set<Block> notFlowerLike = java.util.Set.of(Blocks.FLOWERING_AZALEA, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.CHERRY_LEAVES,
				Blocks.MANGROVE_PROPAGULE, Blocks.CHORUS_FLOWER);
		List<String> missing = new java.util.ArrayList<>();
		for (Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
			if (!block.defaultBlockState().is(net.minecraft.tags.BlockTags.FLOWERS) || notFlowerLike.contains(block)) continue;
			if (WildFlowers.of(block) == null) missing.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString());
		}
		check(missing.isEmpty(), "not wild flowers: " + missing);

		ServerLevel level = helper.getLevel();
		Object[][] tall = {{Blocks.SUNFLOWER, ModItems.DAISY_PLANT, new BlockPos(5, 9, 1)}, {Blocks.LILAC, ModItems.BELL_PLANT, new BlockPos(7, 9, 1)}};
		for (Object[] t : tall) {
			Block block = (Block) t[0];
			BlockPos ground = helper.absolutePos((BlockPos) t[2]);
			level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
			DoublePlantBlock.placeAt(level, block.defaultBlockState(), ground.above(), Block.UPDATE_ALL);
			check(level.getBlockState(ground.above(2)).is(block), block + " has no upper half");
			ItemStack plant = TrowelItem.digWild(level, ground.above(), WildFlowers.of(block));
			check(plant.is((net.minecraft.world.item.Item) t[1]), block + " gave " + plant);
			check(level.getBlockState(ground.above()).isAir() && level.getBlockState(ground.above(2)).isAir(), "a half of " + block + " is left");
		}
		BlockPos ceiling = helper.absolutePos(new BlockPos(5, 11, 5));
		level.setBlockAndUpdate(ceiling, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(ceiling.below(), Blocks.SPORE_BLOSSOM.defaultBlockState());
		check(level.getBlockState(ceiling.below()).is(Blocks.SPORE_BLOSSOM), "the spore blossom did not stay");
		ItemStack spore = TrowelItem.digWild(level, ceiling.below(), WildFlowers.of(Blocks.SPORE_BLOSSOM));
		check(spore.is(ModItems.BELL_PLANT), "spore blossom gave " + spore);
		check(level.getBlockState(ceiling.below()).isAir(), "the spore blossom is still there");
	}

	/** 新しい4系統にも名前付き品種があり（合わせて12種）、黒薔薇は夜に咲いた時だけ（0.0.30。設計書 4.4.3）。 */
	private static void newStrainVarieties(GameTestHelper helper) {
		java.util.Map<String, Integer> count = new java.util.HashMap<>();
		for (NamedVarieties.Named n : NamedVarieties.all()) count.merge(n.pattern().strain(), 1, Integer::sum);
		int total = 0;
		for (String strain : List.of("torchflower", "pitcher", "eyeblossom", "cactus")) {
			int c = count.getOrDefault(strain, 0);
			check(c > 0, "no named variety for " + strain);
			total += c;
		}
		check(total == 12, "named varieties of the new strains: " + total + " " + count);
		NamedVarieties.Named black = NamedVarieties.byId(AkGarden.id("black_rose"));
		check(black != null, "black_rose is not loaded");
		check(black.condition().test(new VarietyCondition.Facts(true, false, false, false, false, "minecraft:plains")), "black_rose did not match at night");
		check(!black.condition().test(new VarietyCondition.Facts(false, false, false, false, false, "minecraft:plains")), "black_rose matched by day");
	}

	/** 図鑑のごほうび：56 品種でトーチフラワー、72 品種でウツボカズラの種が届き、書見台で受け取れる（0.0.30・0.0.31。設計書 6.5）。 */
	private static void almanacRewardsNewStrains(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerAlmanac almanac = AlmanacState.get(helper.getLevel().getServer()).of(player.getUUID());
		almanac.clear();
		try {
			for (int i = 0; i < 55; i++) almanac.recordBloom("tulip/red/normal/single/medium/plain/v" + i, 1, 0);
			com.akf.garden.almanac.AlmanacRewards.check(player);
			check(!almanac.progress().contains("reward_ready:torchflower"), "torchflower arrived at 55");
			almanac.recordBloom("tulip/red/normal/single/medium/plain/v55", 1, 0);
			com.akf.garden.almanac.AlmanacRewards.check(player);
			check(almanac.progress().contains("reward_ready:torchflower"), "torchflower did not arrive at 56");
			check(!almanac.progress().contains("reward_ready:pitcher"), "pitcher arrived at 56");
			for (int i = 56; i < 72; i++) almanac.recordBloom("tulip/red/normal/single/medium/plain/v" + i, 1, 0);
			com.akf.garden.almanac.AlmanacRewards.check(player);
			check(almanac.progress().contains("reward_ready:pitcher"), "pitcher did not arrive at 72");
			player.getInventory().clearContent();
			check(com.akf.garden.almanac.AlmanacRewards.claim(player, true) == com.akf.garden.almanac.AlmanacRewards.ClaimResult.OK, "could not collect");
			check(player.getInventory().countItem(ModItems.TORCHFLOWER_SEEDS) == com.akf.garden.almanac.AlmanacRewards.SEEDS,
					"torchflower seeds " + player.getInventory().countItem(ModItems.TORCHFLOWER_SEEDS));
			check(player.getInventory().countItem(ModItems.PITCHER_SEEDS) == com.akf.garden.almanac.AlmanacRewards.SEEDS,
					"pitcher seeds " + player.getInventory().countItem(ModItems.PITCHER_SEEDS));
		} finally {
			almanac.clear();
			player.getInventory().clearContent();
		}
	}

	/** のんびり：枯れない・老いない・近交で弱らない・賞の基準点が 15 下がる。切ると元に戻る（0.0.23。設計書 8.2・8.3）。 */
	private static void relaxedMode(GameTestHelper helper) {
		com.akf.garden.config.GardenConfig defaults = com.akf.garden.config.GardenConfig.defaults();
		com.akf.garden.config.GardenConfig config = com.akf.garden.config.GardenConfig.defaults();
		config.relaxed = true;
		try {
			com.akf.garden.config.ConfigManager.apply(config);
			check(!com.akf.garden.breeding.GardenRules.WITHER, "flowers still wither");
			check(com.akf.garden.breeding.GardenRules.SEED_ROUNDS == 0, "flowers still age: " + com.akf.garden.breeding.GardenRules.SEED_ROUNDS);
			check(com.akf.garden.breeding.GardenRules.INBREEDING.hardinessPenalty(100) == 0, "inbreeding still weakens");
			check(com.akf.garden.breeding.GardenRules.RIBBONS.gold() == defaults.show.gold - com.akf.garden.breeding.GardenRules.RELAXED_RIBBON_DROP,
					"gold threshold " + com.akf.garden.breeding.GardenRules.RIBBONS.gold());
			ServerLevel level = helper.getLevel();
			BlockPos pos = bloomingFlower(helper, new BlockPos(1, 9, 1), "RybD-SLlPn-111111");
			for (int round = 1; round <= defaults.life.seedRounds + 1; round++) {
				check(FlowerActions.pollinate(level, pos, FlowerActions.takePollen(level, pos)) == FlowerActions.PollinateResult.OK, "could not pollinate " + round);
				check(FlowerActions.ripen(level, pos), "did not ripen " + round);
				FlowerActions.harvestSeeds(level, pos);
				check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM, "aged at round " + round);
			}
		} finally {
			com.akf.garden.config.ConfigManager.apply(defaults);
		}
		check(com.akf.garden.breeding.GardenRules.SEED_ROUNDS == defaults.life.seedRounds && com.akf.garden.breeding.GardenRules.INBREEDING.hardinessPenalty(100) > 0,
				"turning relaxed off did not bring the rules back");
	}

	/** しゃがんで素手で「種」の花を右クリックすると、周り 3×3 の「種」の花からまとめて取る（0.0.23。設計書 5.1.1）。 */
	private static void sneakHarvests(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		List<BlockPos> flowers = new java.util.ArrayList<>();
		for (int x = 1; x <= 4; x++) {
			BlockPos pos = bloomingFlower(helper, new BlockPos(x, 9, 7), "RybD-SLlPn-111111");
			check(FlowerActions.pollinate(level, pos, FlowerActions.takePollen(level, pos)) == FlowerActions.PollinateResult.OK, "could not pollinate " + x);
			check(FlowerActions.ripen(level, pos), "did not ripen " + x);
			flowers.add(pos);
		}
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.setShiftKeyDown(true);
		try {
			BlockPos center = flowers.get(1);
			var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(center), net.minecraft.core.Direction.UP, center, false);
			var result = level.getBlockState(center).useWithoutItem(level, player, hit);
			check(result.consumesAction(), "the sneak click did nothing: " + result);
			for (int i = 0; i < 3; i++) {
				check(level.getBlockState(flowers.get(i)).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM, "flower " + i + " was not picked");
			}
			check(level.getBlockState(flowers.get(3)).getValue(BreedFlowerBlock.STAGE) == FlowerStage.SEED, "a flower outside 3x3 was picked");
			check(player.getInventory().countItem(ModItems.TULIP_SEEDS) > 0, "no seeds were given");
		} finally {
			player.setShiftKeyDown(false);
			player.getInventory().clearContent();
		}
	}

	/**
	 * 管理者のコマンド {@code /akgarden}（設計書 12.1）：reload・show info・registry list・give・almanac fill/clear と、
	 * 見ている花に効く grow・inspect。
	 */
	private static void gardenCommands(GameTestHelper helper) throws Exception {
		ServerLevel level = helper.getLevel();
		var server = level.getServer();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		var source = server.createCommandSourceStack().withEntity(player).withLevel(level);
		for (String command : List.of("akgarden reload", "akgarden show info")) {
			check(runCommand(source, command) > 0, "/" + command + " failed");
		}
		// registry list は登録品種の数を返す（空なら 0）
		int listed = runCommand(source, "akgarden registry list");
		check(listed == RegistryState.get(server).all().size(), "/akgarden registry list returned " + listed);
		check(runCommand(source, "akgarden give tulip plant RybD-SLlPn-000001") > 0, "/akgarden give failed");
		check(player.getInventory().countItem(ModItems.TULIP_PLANT) == 1, "/akgarden give gave " + player.getInventory().countItem(ModItems.TULIP_PLANT));
		check(runCommand(source, "akgarden give nothing plant RybD-SLlPn-000001") == 0, "/akgarden give took an unknown strain");

		PlayerAlmanac almanac = AlmanacState.get(server).of(player.getUUID());
		check(runCommand(source, "akgarden almanac fill") > 0, "/akgarden almanac fill failed");
		check(!almanac.varieties().isEmpty(), "the almanac was not filled");
		check(runCommand(source, "akgarden almanac clear") > 0, "/akgarden almanac clear failed");
		check(almanac.varieties().isEmpty(), "the almanac was not cleared: " + almanac.varieties().size());

		BlockPos soil = helper.absolutePos(new BlockPos(7, 9, 5));
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		BlockPos flower = soil.above();
		check(FlowerActions.plant(level, flower, ModBlocks.TULIP, GenomeData.of(GenomeNotation.parseGenome("RybD-SLlPn-000001")), FlowerStage.SPROUT, null),
				"could not plant");
		// 花の真上に立って、真下を見る
		player.snapTo(flower.getX() + 0.5, flower.getY() + 1, flower.getZ() + 0.5, 0, 90);
		source = server.createCommandSourceStack().withEntity(player).withLevel(level).withPosition(player.position());
		check(runCommand(source, "akgarden inspect") > 0, "/akgarden inspect failed");
		check(runCommand(source, "akgarden grow") > 0, "/akgarden grow failed");
		check(level.getBlockState(flower).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BUD,
				"/akgarden grow did not grow the flower: " + level.getBlockState(flower).getValue(BreedFlowerBlock.STAGE));
		player.getInventory().clearContent();
	}

	/** {@link #sleepGrowth} の花。植えた次のティックからでないと、読み込まれた花の列に入らないので、ケースを分ける。 */
	private static BlockPos sleepFlower;

	private static void sleepGrowthPlant(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos soil = helper.absolutePos(new BlockPos(5, 9, 3));
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		sleepFlower = soil.above();
		check(FlowerActions.plant(level, sleepFlower, ModBlocks.TULIP, GenomeData.of(GenomeNotation.parseGenome("RybD-SLlPn-000001")), FlowerStage.SPROUT, null),
				"could not plant");
	}

	/** ベッドで夜を飛ばすと、読み込まれている花が飛ばした分だけ育つ。寝ている間に育つ設定を切ると育たない（0.0.23。設計書 5.1.6）。 */
	private static void sleepGrowth(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		var server = level.getServer();
		check(sleepFlower != null, "the flower was not planted");
		boolean before = com.akf.garden.breeding.GardenRules.SLEEP_GROWTH;
		var rules = level.getGameRules();
		int speed = rules.get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED);
		rules.set(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED, 3, server);
		try {
			com.akf.garden.breeding.GardenRules.SLEEP_GROWTH = false;
			com.akf.garden.breeding.FlowerClock.slept(server, 240000);
			check(level.getBlockState(sleepFlower).getValue(BreedFlowerBlock.STAGE) == FlowerStage.SPROUT, "grew with sleep_growth off");
			com.akf.garden.breeding.GardenRules.SLEEP_GROWTH = true;
			com.akf.garden.breeding.FlowerClock.slept(server, 240000);
			FlowerStage stage = level.getBlockState(sleepFlower).getValue(BreedFlowerBlock.STAGE);
			check(stage == FlowerStage.BUD || stage == FlowerStage.BLOOM, "did not grow while sleeping: " + stage);
		} finally {
			com.akf.garden.breeding.GardenRules.SLEEP_GROWTH = before;
			rules.set(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED, speed, server);
		}
	}

	/** 耕地に咲いた品種の作物（遊ぶ人が植えたもの）。 */
	private static BlockPos bloomingCrop(GameTestHelper helper, Block crop, BlockPos relative, String genome) {
		ServerLevel level = helper.getLevel();
		BlockPos farmland = helper.absolutePos(relative);
		level.setBlockAndUpdate(farmland, Blocks.FARMLAND.defaultBlockState());
		check(FlowerActions.plant(level, farmland.above(), (BreedFlowerBlock) crop, GenomeData.of(GenomeNotation.parseGenome(genome)), FlowerStage.BUD, null),
				"could not plant " + crop);
		check(FlowerActions.grow(level, farmland.above()), "the crop did not flower");
		return farmland.above();
	}

	/**
	 * 咲いた作物は、ランダムティックで近くの咲いた同じ作物の花粉を受ける。近くに無ければ自家受粉（0.0.26。設計書 5.8）。
	 * 父の選び方は自然な掛け合わせと同じなので、自然な掛け合わせを切ると近くに作物があっても自家受粉で実る。
	 * 待つ間に枯れないように、枯れは切っておく。
	 */
	private static void cropPollen(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		boolean wither = com.akf.garden.breeding.GardenRules.WITHER, natural = com.akf.garden.breeding.GardenRules.NATURAL_CROSSING;
		try {
			com.akf.garden.breeding.GardenRules.WITHER = false;
			com.akf.garden.breeding.GardenRules.NATURAL_CROSSING = true;
			BlockPos mother = bloomingCrop(helper, ModBlocks.WHEAT, new BlockPos(1, 12, 1), "rYbD-SLlPn-000001");
			BlockPos father = bloomingCrop(helper, ModBlocks.WHEAT, new BlockPos(2, 12, 1), "rYBD-SLlPn-111111");
			BlockPos alone = bloomingCrop(helper, ModBlocks.WHEAT, new BlockPos(7, 12, 1), "rYbD-SLlPn-000001");
			PollenData near = waitForPollen(level, mother);
			check(near.father().equals(blockEntity(helper, father, BreedFlowerBlockEntity.class).genome()), "the pollen is not from the crop nearby");
			PollenData self = waitForPollen(level, alone);
			check(self.father().equals(blockEntity(helper, alone, BreedFlowerBlockEntity.class).genome()), "a crop alone was not self-pollinated");
			com.akf.garden.breeding.GardenRules.NATURAL_CROSSING = false;
			BlockPos off = bloomingCrop(helper, ModBlocks.WHEAT, new BlockPos(1, 12, 2), "rYbD-SLlPn-000001");
			PollenData offPollen = waitForPollen(level, off);
			check(offPollen.father().equals(blockEntity(helper, off, BreedFlowerBlockEntity.class).genome()),
					"with natural crossing off, a crop was not self-pollinated");
		} finally {
			com.akf.garden.breeding.GardenRules.WITHER = wither;
			com.akf.garden.breeding.GardenRules.NATURAL_CROSSING = natural;
		}
	}

	private static PollenData waitForPollen(ServerLevel level, BlockPos pos) {
		BreedFlowerBlockEntity crop = (BreedFlowerBlockEntity) Objects.requireNonNull(level.getBlockEntity(pos), "no crop");
		for (int i = 0; i < 5000 && crop.pollen() == null; i++) level.getBlockState(pos).randomTick(level, pos, level.getRandom());
		return Objects.requireNonNull(crop.pollen(), "the crop got no pollen in 5000 random ticks");
	}

	/** 早生（形の「八重」の読み替え）の作物は、ふつうの作物の 1.5 倍の確率で育つ（0.0.26。設計書 5.8）。 */
	private static void cropEarly(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos early = bloomingCrop(helper, ModBlocks.CARROT, new BlockPos(1, 12, 4), "RYbD-sLlPn-000001");
		BlockPos normal = bloomingCrop(helper, ModBlocks.CARROT, new BlockPos(3, 12, 4), "RYbD-SLlPn-000001");
		check(level.getBlockState(early).getValue(BreedFlowerBlock.DOUBLE), "the early carrot is not early");
		check(!level.getBlockState(normal).getValue(BreedFlowerBlock.DOUBLE), "the normal carrot is early");
		// 同じ遺伝子の適応・同じ土なので、適合度は同じ。違いは早生の倍率だけ
		var fitness = com.akf.garden.breeding.FlowerFitness.of(level, normal, blockEntity(helper, normal, BreedFlowerBlockEntity.class));
		double ratio = BreedFlowerBlock.growthChance(level, early, fitness) / BreedFlowerBlock.growthChance(level, normal, fitness);
		check(Math.abs(ratio - com.akf.garden.core.appearance.CropYield.EARLY_GROWTH) < 1e-9, "early growth ratio " + ratio);
	}

	/** 作物の植わった耕地は、水が無くて乾いても土に戻らない（タグ minecraft:maintains_farmland。0.0.26）。 */
	private static void cropKeepsFarmland(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos farmland = helper.absolutePos(new BlockPos(6, 12, 6));
		level.setBlockAndUpdate(farmland, Blocks.FARMLAND.defaultBlockState());
		check(FlowerActions.plant(level, farmland.above(), ModBlocks.POTATO, GenomeData.of(GenomeNotation.parseGenome("rYbd-SLlPn-000001")), FlowerStage.SPROUT, null),
				"could not plant");
		BlockPos bare = helper.absolutePos(new BlockPos(4, 12, 6));
		level.setBlockAndUpdate(bare, Blocks.FARMLAND.defaultBlockState());
		for (int i = 0; i < 200; i++) {
			for (BlockPos p : List.of(farmland, bare)) {
				BlockState state = level.getBlockState(p);
				if (state.is(Blocks.FARMLAND)) state.randomTick(level, p, level.getRandom());
			}
		}
		check(!level.getBlockState(bare).is(Blocks.FARMLAND), "the bare farmland did not dry out (the check does not work)");
		check(level.getBlockState(farmland).is(Blocks.FARMLAND), "the farmland under the crop became " + level.getBlockState(farmland));
		check(level.getBlockState(farmland.above()).is(ModBlocks.POTATO), "the crop is gone");
	}

	/** 苗床に作物の種を親として入れると、同じ作物の種ができる（0.0.26。設計書 5.8）。 */
	private static void cropInBreedingBed(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(3, 13, 7));
		level.setBlockAndUpdate(pos, ModBlocks.BREEDING_BED.defaultBlockState());
		BreedingBedBlockEntity bed = blockEntity(helper, pos, BreedingBedBlockEntity.class);
		for (int slot = 0; slot < 2; slot++) {
			ItemStack seeds = new ItemStack(ModItems.WHEAT_SEEDS);
			seeds.set(ModDataComponents.GENOME, GenomeData.of(GenomeNotation.parseGenome(slot == 0 ? "rYbD-SLlPn-000001" : "rYbD-sLlPn-000001")));
			bed.setItem(slot, seeds);
		}
		bed.setItem(BreedingBedBlockEntity.MULCH_SLOT, new ItemStack(ModItems.MULCH, 3));
		check(bed.status() == BreedingBedBlockEntity.Status.READY, "bed status " + bed.status());
		check(bed.tryStart(), "the bed did not start");
		check(bed.finishNow(), "could not finish");
		ItemStack out = bed.getItem(BreedingBedBlockEntity.OUTPUT_START);
		check(out.is(ModItems.WHEAT_SEEDS), "the bed gave " + out);
		check(out.get(ModDataComponents.GENOME) != null, "the crop seed has no genome");
	}

	/** genome の全部の項目が保存と読み直しで残り、後から足した項目の無い古い版も既定の値で読める（設計書 10章）。 */
	private static void genomeCodecAllFields(GameTestHelper helper) {
		Ancestors ancestors = Ancestors.ofChild(new Ancestor(7L, "tulip/red/deep/single/medium/plain/none", false), Ancestors.NONE,
				new Ancestor(-3L, "tulip/white/deep/single/small/plain/none", true), Ancestors.NONE);
		LandStreak streak = new LandStreak("minecraft:plains", 3, 9);
		Lineage lineage = new Lineage(List.of(new Lineage.Entry(5L, "minecraft:plains", 0.5, ""), new Lineage.Entry(6L, "minecraft:desert", 0.5, "tulip")));
		GenomeData full = new GenomeData(GenomeData.FORMAT, GenomeNotation.parseGenome("R*YbD-sLLpn-123012/rybd-SLlPG-000000"), 3, 12, 42L, ancestors,
				75, lineage, streak, new LastBloom("minecraft:plains", 88, streak), 7, 4);
		JsonElement json = GenomeData.CODEC.encodeStart(JsonOps.INSTANCE, full).getOrThrow();
		for (String field : List.of("format", "chromosomes", "visible_generation", "total_generation", "plant_id", "ancestors", "inbreeding",
				"lineage", "land_streak", "last_bloom", "hidden_generations", "registered")) {
			check(json.getAsJsonObject().has(field), "the field " + field + " is not saved: " + json);
		}
		check(full.equals(GenomeData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()), "genome does not survive saving: " + json);

		// 段階4より前の形（遺伝子だけ）
		GenomeData bare = read(GenomeData.CODEC, "{\"chromosomes\": \"RybD-SLlPn-000001\"}");
		check(bare.format() == GenomeData.FORMAT_WITHOUT_FIELD && bare.visibleGeneration() == 0 && bare.totalGeneration() == 0 && bare.plantId() == 0L
				&& bare.ancestors().equals(Ancestors.NONE) && bare.inbreeding() == 0 && bare.lineage().isEmpty() && bare.landStreak() == null
				&& bare.lastBloom() == null && bare.hiddenGenerations() == 0 && bare.registered() == 0, "old genome read as " + bare);
		// 古い版番号と一部の項目
		GenomeData older = read(GenomeData.CODEC,
				"{\"format\": 0, \"chromosomes\": \"RybD-SLlPn-000001\", \"visible_generation\": 2, \"total_generation\": 5, \"plant_id\": 9}");
		check(older.format() == 0 && older.visibleGeneration() == 2 && older.totalGeneration() == 5 && older.plantId() == 9L
				&& older.inbreeding() == 0 && older.lineage().isEmpty(), "format 0 genome read as " + older);
		// 範囲の外の値は直して読む
		GenomeData clamped = read(GenomeData.CODEC,
				"{\"chromosomes\": \"RybD-SLlPn-000001\", \"visible_generation\": 6, \"total_generation\": 2, \"inbreeding\": 250, \"registered\": -3}");
		check(clamped.totalGeneration() == 6 && clamped.inbreeding() == 100 && clamped.registered() == 0, "out of range genome read as " + clamped);
		// 壊れた遺伝子・遺伝子の無いものは読まない
		check(GenomeData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"chromosomes\": \"xyz\"}")).isError(), "a broken genome was read");
		check(GenomeData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"visible_generation\": 1}")).isError(),
				"a genome without chromosomes was read");
	}

	/** SavedData 4つ（図鑑・登録品種の名簿・品評会・花の時刻）が保存と読み直しで残る（設計書 10章）。 */
	private static void savedDataCodecs(GameTestHelper helper) {
		UUID a = UUID.fromString("00000000-0000-0000-0000-00000000000a"), b = UUID.fromString("00000000-0000-0000-0000-00000000000b");
		String red = "tulip/red/deep/single/medium/plain/none", white = "tulip/white/deep/single/small/plain/none";

		// 図鑑
		AlmanacState almanac = read(AlmanacState.CODEC, "{\"players\": {}}");
		PlayerAlmanac pa = almanac.of(a);
		pa.recordBloom(red, 3, 2);
		pa.recordBloom(red, 5, 4);
		pa.addNamed("ak_garden:night_rose", 4);
		net.minecraft.core.GlobalPos bloomedAt = net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.NETHER, new BlockPos(1, 2, -3));
		pa.addNamed("ak_garden:sunset_double", 5, red, bloomedAt);
		pa.addLand("minecraft:plains", 6);
		pa.addSport(white, 7);
		pa.addRare("glow");
		pa.addGrown(3);
		pa.flag("first_bloom");
		pa.addDiary(2, "start", "tulip");
		GenomeData inspected = GenomeData.of(GenomeNotation.parseGenome("RybD-SLlPn-000001")).withPlantId(42L);
		pa.addInspected(new PlayerAlmanac.Inspected(42L, "tulip", inspected, 8));
		almanac.of(b).addNamed("ak_garden:other", 1);
		AlmanacState almanacBack = roundTrip(AlmanacState.CODEC, almanac, "almanac");
		PlayerAlmanac pb = almanacBack.of(a);
		check(new PlayerAlmanac.VarietyRecord(3, 2, 4).equals(pb.varieties().get(red)), "variety record " + pb.varieties());
		check(pb.longestGeneration() == 4, "longest generation " + pb.longestGeneration());
		check(pb.named().get("ak_garden:night_rose") != null && pb.named().get("ak_garden:night_rose").day() == 4 && Integer.valueOf(6).equals(pb.land().get("minecraft:plains")),
				"named / land " + pb.named() + " " + pb.land());
		check(new PlayerAlmanac.NamedRecord(5, red, java.util.Optional.of(bloomedAt)).equals(pb.named().get("ak_garden:sunset_double")),
				"named with the bloom and the place " + pb.named());
		check(pb.sports().equals(List.of(new PlayerAlmanac.Dated(white, 7))), "sports " + pb.sports());
		check(pb.rare().contains("glow") && pb.grownRegistered().contains(3) && pb.progress().contains("first_bloom"), "marks were lost");
		check(pb.diary().size() == 1 && pb.diary().getFirst().args().equals(List.of("tulip")), "diary " + pb.diary());
		check(pb.inspected().size() == 1 && pb.inspected().getFirst().genome().equals(inspected), "inspected " + pb.inspected());
		check(almanacBack.of(b).named().containsKey("ak_garden:other"), "the second player's almanac was lost");
		PlayerAlmanac emptyOld = read(AlmanacState.CODEC, "{\"players\": {\"" + a + "\": {}}}").of(a);
		check(emptyOld.varieties().isEmpty() && emptyOld.longestGeneration() == 0 && emptyOld.diary().isEmpty(), "an empty almanac was read with data");

		// 登録品種の名簿：消した番号を使い回さない
		RegistryState registry = read(RegistryState.CODEC, "{}");
		RegistryState.Entry first = registry.register(" 赤い星 ", a, "Alex", 1000L, 5, red);
		RegistryState.Entry second = registry.register("Blue", b, "Bo", 2000L, 3, white);
		check(first.id() == 1 && second.id() == 2 && first.name().equals("赤い星"), "registered " + first + " " + second);
		registry.remove(first.id());
		RegistryState registryBack = roundTrip(RegistryState.CODEC, registry, "registry");
		check(registryBack.byId(1) == null && second.equals(registryBack.byId(2)), "registry entries " + registryBack.list());
		check(registryBack.register("Green", a, "Alex", 3000L, 1, red).id() == 3, "a removed registered id was used again");
		// next_id の無い名簿は、いちばん大きい番号の次から
		JsonArray entries = new JsonArray();
		entries.add(RegistryState.Entry.CODEC.encodeStart(JsonOps.INSTANCE, new RegistryState.Entry(5, "Old", a, "", 0L, 0, red)).getOrThrow());
		JsonObject oldRegistry = new JsonObject();
		oldRegistry.add("entries", entries);
		check(RegistryState.CODEC.parse(JsonOps.INSTANCE, oldRegistry).getOrThrow().register("New", b, "Bo", 0L, 0, white).id() == 6,
				"the next registered id does not follow the largest one");

		// 品評会
		ShowState show = read(ShowState.CODEC, "{}");
		check(show.show() == -1 && show.theme().isEmpty(), "an empty show state is not before the first show");
		show.start(1, "ak_garden:spring");
		show.start(2, "ak_garden:summer");
		GlobalPos sign = GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, new BlockPos(1, 2, 3));
		show.setSign(a, sign);
		ShowState.Entry entry = new ShowState.Entry(a, "Alex", "single", 80);
		show.enter(entry);
		ShowState.Result pending = new ShowState.Result(b, 1, "garden", 70, "silver", 2, 5, "");
		show.addPending(pending);
		List<ShowState.Result> last = List.of(new ShowState.Result(a, 1, "theme", 90, "gold", 1, 3, "ak_garden:spring"));
		show.setLastResults(a, last);
		show.awardTrophy(a, "single");
		ShowState showBack = roundTrip(ShowState.CODEC, show, "show");
		check(showBack.show() == 2 && showBack.theme().equals("ak_garden:summer") && showBack.lastTheme().equals("ak_garden:spring"),
				"show round " + showBack.show() + " " + showBack.theme() + " " + showBack.lastTheme());
		check(sign.equals(showBack.signs().get(a)), "show sign " + showBack.signs());
		check(entry.equals(showBack.entry(a, "single")), "show entry " + showBack.entries());
		check(showBack.pending().equals(List.of(pending)), "pending results " + showBack.pending());
		check(showBack.lastResults(a).equals(last), "last results " + showBack.lastResults(a));
		check(!showBack.awardTrophy(a, "single"), "a trophy was given again after reading");
		check(showBack.awardTrophy(a, "garden"), "a trophy of another division was refused");
		check(!showBack.enter(new ShowState.Entry(a, "Alex", "single", 60)), "a lower score replaced the read entry");

		// 花の時刻
		check(read(ClockState.CODEC, "{}").skipped() == 0, "an empty clock is not 0");
		check(read(ClockState.CODEC, "{\"skipped\": -5}").skipped() == 0, "a negative clock was read");
		ClockState clock = read(ClockState.CODEC, "{\"skipped\": 5}");
		clock.addSkipped(10);
		clock.addSkipped(-3);
		check(roundTrip(ClockState.CODEC, clock, "clock").skipped() == 15, "clock " + clock.skipped());
	}

	/** 品種名の決まり：1〜16文字（コードポイントで数える）・前後の空白は除く・制御文字は使えない・大文字と小文字は同じ名前（設計書 4.8.1）。 */
	private static void registryNameRules(GameTestHelper helper) {
		check(RegistryState.validName("a".repeat(RegistryState.MAX_NAME)), "a name of the longest length was refused");
		check(!RegistryState.validName("a".repeat(RegistryState.MAX_NAME + 1)), "a too long name was accepted");
		check(RegistryState.validName("  " + "a".repeat(RegistryState.MAX_NAME) + "  "), "spaces around the name were counted");
		check(!RegistryState.validName("   ") && !RegistryState.validName(null), "a blank name was accepted");
		check(!RegistryState.validName("a\nb") && !RegistryState.validName("a\tb") && !RegistryState.validName("a\u0007b"),
				"a name with a control character was accepted");
		check(!RegistryState.validName("§c赤い星"), "a name with a formatting code was accepted");
		String emoji = new String(Character.toChars(0x1F337)); // 1文字で char 2つ
		check(RegistryState.validName(emoji.repeat(RegistryState.MAX_NAME)), "emoji were counted as two letters");
		check(!RegistryState.validName(emoji.repeat(RegistryState.MAX_NAME + 1)), "too many emoji were accepted");
		check(RegistryState.validName("赤い星".repeat(5)), "a Japanese name of 15 letters was refused");

		RegistryState registry = read(RegistryState.CODEC, "{}");
		registry.register("Rose Queen", UUID.randomUUID(), "Alex", 0L, 1, "rose/red/deep/single/medium/plain/none");
		check(registry.nameTaken("rose queen") && registry.nameTaken("ROSE QUEEN") && registry.nameTaken("  Rose Queen "),
				"the same name in other letters was not taken");
		check(!registry.nameTaken("Rose Queen 2"), "a different name was taken");
	}

	/** 育種の苗床は遅れて計算する：時間がたった分の世代だけ進み、保存して読み直しても同じ所から進む（設計書 5.1.3）。 */
	private static void breedingBedCatchesUp(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(8, 5, 2));
		level.setBlockAndUpdate(pos, ModBlocks.BREEDING_BED.defaultBlockState());
		BreedingBedBlockEntity bed = blockEntity(helper, pos, BreedingBedBlockEntity.class);
		bed.setItem(0, plant("RybD-SLlPn-000001/RybD-sLlPn-000001"));
		bed.setItem(1, plant("RybD-sLlPn-000001/RybD-SLlPn-000001"));
		bed.setItem(BreedingBedBlockEntity.MULCH_SLOT, new ItemStack(ModItems.MULCH, 1));
		check(bed.tryStart(), "the bed did not start");
		BreedingBedRun run = Objects.requireNonNull(bed.run(), "no run");
		int perGeneration = GardenRules.BED_TICKS_PER_GENERATION;
		check(run.target() == GardenRules.BED_BASE_GENERATIONS + 1, "target with 1 mulch " + run.target());
		long started = run.started();
		check(run.due(started - 100) == 0 && run.due(started) == 0 && run.due(started + perGeneration - 1) == 0, "generations came too early");
		check(run.due(started + perGeneration) == 1 && run.due(started + 3L * perGeneration + perGeneration / 2) == 3, "due generations are wrong");
		check(run.due(Long.MAX_VALUE) == run.target(), "due goes past the target");
		check(run.progress(started + perGeneration / 2) == 50, "progress " + run.progress(started + perGeneration / 2));

		// 3世代と半分たつ
		setGameTime(level, started + 3L * perGeneration + perGeneration / 2);
		bed.catchUp();
		BreedingBedRun mid = Objects.requireNonNull(bed.run(), "the bed finished too early");
		check(mid.done() == 3, "generations done after 3.5 generations of time: " + mid.done());
		check(bed.status() == BreedingBedBlockEntity.Status.RUNNING, "bed status " + bed.status());
		check(bed.getItem(BreedingBedBlockEntity.OUTPUT_START).isEmpty(), "seeds came out before the end");
		bed.catchUp();
		check(Objects.requireNonNull(bed.run()).done() == 3, "catching up twice went further");

		// 保存して読み直した run も同じ
		BreedingBedRun read = BreedingBedRun.CODEC.parse(JsonOps.INSTANCE, BreedingBedRun.CODEC.encodeStart(JsonOps.INSTANCE, mid).getOrThrow()).getOrThrow();
		check(read.equals(mid), "the bed run does not survive saving");

		// 最後より先まで時間がたっても、種は1回だけ出る
		setGameTime(level, started + (long) (run.target() + 2) * perGeneration);
		bed.catchUp();
		check(bed.run() == null && bed.status() == BreedingBedBlockEntity.Status.DONE, "the bed did not finish: " + bed.status());
		ItemStack seed = bed.getItem(BreedingBedBlockEntity.OUTPUT_START);
		check(seed.is(ModItems.TULIP_SEEDS), "the bed gave " + seed);
		GenomeData genome = Objects.requireNonNull(seed.get(ModDataComponents.GENOME), "seed without genome");
		check(genome.hiddenGenerations() == run.target(), "hidden generations " + genome.hiddenGenerations());
	}

	/** 説明の文字（{@code FlowerText}）が使う言語ファイルのキーが、ja_jp と en_us の両方にある。 */
	private static void flowerTextKeys(GameTestHelper helper) throws Exception {
		List<Component> texts = new ArrayList<>();
		for (String strain : List.of("tulip", "wheat")) {
			for (Traits.Depth depth : Traits.Depth.values()) for (Traits.Form form : Traits.Form.values()) for (Traits.Size size : Traits.Size.values())
				for (Traits.Pattern pattern : Traits.Pattern.values()) for (Traits.Special special : Traits.Special.values())
					texts.add(FlowerText.describe(new VarietyKey(strain, "red", depth, form, size, pattern, special)));
		}
		for (int k = 0; k <= 100; k += 5) texts.add(FlowerText.kinship(k));
		for (int f = 0; f <= 100; f++) texts.add(FlowerText.fitness(f));
		List<Fitness.Misfit> misfits = new ArrayList<>();
		for (Adaptation adaptation : Adaptation.values()) {
			misfits.add(new Fitness.Misfit(adaptation, true, 1));
			misfits.add(new Fitness.Misfit(adaptation, false, 1));
		}
		texts.add(FlowerText.misfits(new Fitness(10, misfits)));
		texts.add(FlowerText.misfits(new Fitness(100, List.of())));
		texts.add(FlowerText.growth(new BreedingCondition(2, 5, true)));
		texts.add(FlowerText.lineage(new Lineage(List.of(new Lineage.Entry(1L, "minecraft:plains", 1.0, "")))));
		texts.add(FlowerText.landVariety("minecraft:plains"));
		for (String g : List.of("R*YbD-sLLpn-123012/rybd-SLlPG-000000", "RybD-SLlPLu-000001")) {
			texts.add(FlowerText.genesInWords(GenomeNotation.parseGenome(g), false));
			texts.add(FlowerText.genesInWords(GenomeNotation.parseGenome(g), true));
		}
		Set<String> keys = new TreeSet<>();
		for (Component c : texts) collectKeys(c, keys);
		check(!keys.isEmpty(), "no translation keys were found");
		for (String lang : List.of("en_us", "ja_jp")) {
			var path = FabricLoader.getInstance().getModContainer(AkGarden.MOD_ID).orElseThrow()
					.findPath("assets/ak_garden/lang/" + lang + ".json").orElseThrow();
			JsonObject json = JsonParser.parseString(java.nio.file.Files.readString(path)).getAsJsonObject();
			List<String> missing = keys.stream().filter(k -> !k.startsWith("biome.") && !json.has(k)).toList();
			check(missing.isEmpty(), lang + " lacks " + missing);
		}
	}

	/** 文字の部品から言語ファイルのキーを集める（代わりの文字のあるキーは除く）。 */
	private static void collectKeys(Component component, Set<String> out) {
		if (component.getContents() instanceof TranslatableContents t) {
			if (t.getFallback() == null) out.add(t.getKey());
			for (Object arg : t.getArgs()) if (arg instanceof Component c) collectKeys(c, out);
		}
		for (Component sibling : component.getSiblings()) collectKeys(sibling, out);
	}

	private static <T> T read(Codec<T> codec, String json) {
		return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
	}

	/** 保存して読み直し、読み直したものをもう一度保存しても同じになるか確かめて、読み直したものを返す。 */
	private static <T> T roundTrip(Codec<T> codec, T value, String what) {
		JsonElement first = codec.encodeStart(JsonOps.INSTANCE, value).getOrThrow();
		T back = codec.parse(JsonOps.INSTANCE, first).getOrThrow();
		JsonElement second = codec.encodeStart(JsonOps.INSTANCE, back).getOrThrow();
		check(first.equals(second), what + " changes when saved and read: " + first + " / " + second);
		return back;
	}

	private static void setGameTime(ServerLevel level, long ticks) {
		((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(ticks);
	}

	/**
	 * テストの世界の時刻は 0 に近く、そこから引いた時刻が負（まだ記録が無い印）になるので、足りない時だけ時刻を進める。
	 */
	private static void atLeastGameTime(ServerLevel level, long ticks) {
		if (level.getGameTime() < ticks) ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(ticks);
	}

	/** 絶対座標のブロックエンティティ（{@code helper.getBlockEntity} は相対座標を取るので使わない）。 */
	private static <T extends net.minecraft.world.level.block.entity.BlockEntity> T blockEntity(GameTestHelper helper, BlockPos absolute, Class<T> type) {
		var be = helper.getLevel().getBlockEntity(absolute);
		if (!type.isInstance(be)) throw new AssertionError("Missing block entity " + type.getSimpleName() + " at " + absolute.toShortString());
		return type.cast(be);
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}

	/**
	 * コマンドを実行し、その結果の数を返す（失敗した時は 0）。26.4 からサーバーのコマンドはディスパッチャーを
	 * 外に出さないので、結果はソースのコールバックで受け取る。
	 */
	private static int runCommand(net.minecraft.commands.CommandSourceStack source, String command) {
		int[] result = {0};
		source.getServer().getCommands().performPrefixedCommand(source.withCallback((ok, value) -> result[0] = ok ? value : 0), command);
		return result[0];
	}
}
