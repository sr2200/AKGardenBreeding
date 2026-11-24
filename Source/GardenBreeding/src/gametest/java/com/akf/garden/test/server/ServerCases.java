package com.akf.garden.test.server;

import com.akf.garden.AkGarden;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.block.FlowerSize;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.breeding.WildFlowers;
import com.akf.garden.component.GenomeData;
import com.akf.garden.component.PollenData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.item.TrowelItem;
import com.akf.garden.registry.ModBlocks;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.mojang.serialization.JsonOps;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Objects;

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
				}));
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
		GenomeData planted = helper.getBlockEntity(pos, BreedFlowerBlockEntity.class).genome();
		check(planted.hasPlantId(), "planting did not give a plant id");
		check(genome.equals(planted.withoutPlantId()), "block entity lost the genome");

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
		check(planted.equals(dug.get(ModDataComponents.GENOME)), "the dug plant has another genome or plant id");
		check(level.getBlockState(pos).isAir(), "the flower is still there");
	}

	/** 純系の赤と純系の白を掛けると、種はどれも Rr（赤）で、先祖に両親が入る（設計書 5.5）。 */
	private static void pollinateRipenHarvest(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos father = bloomingFlower(helper, new BlockPos(1, 1, 3), "RybD-SLlPn-111111");
		BlockPos mother = bloomingFlower(helper, new BlockPos(3, 1, 3), "rybD-SLlPn-111111");
		GenomeData fatherGenome = helper.getBlockEntity(father, BreedFlowerBlockEntity.class).genome();
		GenomeData motherGenome = helper.getBlockEntity(mother, BreedFlowerBlockEntity.class).genome();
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
		check(helper.getBlockEntity(mother, BreedFlowerBlockEntity.class).pollen() == null, "pollen is still there");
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
		GenomeData genome = helper.getBlockEntity(pos, BreedFlowerBlockEntity.class).genome();
		ItemStack plant = FlowerActions.graft(level, pos);
		check(plant.is(ModItems.TULIP_PLANT), "graft gave " + plant);
		check(genome.equals(plant.get(ModDataComponents.GENOME)), "the cutting has another genome or plant id");
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.SPROUT, "not back to sprout");
		check(FlowerActions.graft(level, pos).isEmpty(), "a sprout could be grafted");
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

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
