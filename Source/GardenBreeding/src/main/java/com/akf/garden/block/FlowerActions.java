package com.akf.garden.block;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.breeding.FlowerClock;
import com.akf.garden.breeding.FlowerFitness;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.breeding.Pollination;
import com.akf.garden.breeding.Randoms;
import com.akf.garden.component.GenomeData;
import com.akf.garden.component.PollenData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.core.fitness.FitnessEffect;
import com.akf.garden.core.fitness.LandStreak;
import com.akf.garden.core.fitness.LastBloom;
import com.akf.garden.core.genome.Locus;
import com.akf.garden.data.GardenColors;
import com.akf.garden.env.EnvironmentReader;
import com.akf.garden.item.FlowerText;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.akf.garden.strain.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * 品種の花への操作（植える・育つ・切る・掘る・受粉・種を取る・株分け）。ブロック・アイテム・コマンド・自動テストから同じ処理を呼ぶ。
 * サーバーでだけ呼ぶ。
 */
public final class FlowerActions {
	/** 変わり咲きが咲いた時に知らせる範囲（ブロック）。 */
	private static final double SPORT_NOTICE_RANGE = 16;

	private FlowerActions() {
	}

	/** 受粉の結果。 */
	public enum PollinateResult {
		/** 受粉した。 */
		OK,
		/** 「咲き」の段でない。 */
		NOT_BLOOMING,
		/** 系統が違う。 */
		OTHER_STRAIN,
		/** もう受粉している。 */
		ALREADY_POLLINATED
	}

	/** その場所に植えられるか（下が花壇の土で、その場所が空いている）。 */
	public static boolean canPlant(Level level, BlockPos pos) {
		BlockState here = level.getBlockState(pos);
		return (here.isAir() || here.canBeReplaced()) && level.getBlockState(pos.below()).getBlock() instanceof FlowerbedSoilBlock;
	}

	/**
	 * その場所に {@code block} を植えられるか（その場所が空いていて、下がそのブロックの植わる土。品種の花は花壇の土の仲間、
	 * 品種の作物は耕地も、設計書 5.8）。
	 */
	public static boolean canPlant(Level level, BlockPos pos, BreedFlowerBlock block) {
		BlockState here = level.getBlockState(pos);
		return (here.isAir() || here.canBeReplaced()) && block.defaultBlockState().canSurvive(level, pos);
	}

	/**
	 * 植える。株は「つぼみ」、種は「芽」から。植えられない時は {@code false}。
	 * 株の番号が無ければ（種・野生の花から取った株）、ここで付ける（設計書 5.2.2）。
	 */
	public static boolean plant(ServerLevel level, BlockPos pos, BreedFlowerBlock block, GenomeData genome, FlowerStage stage, UUID owner) {
		return plant(level, pos, block, genome, stage, owner, null);
	}

	/** 植える。{@code favorite} があれば、お気に入りの株にする（名前の付いた株を植えた時、設計書 5.1.7）。 */
	public static boolean plant(ServerLevel level, BlockPos pos, BreedFlowerBlock block, GenomeData genome, FlowerStage stage, UUID owner,
								Component favorite) {
		if (!canPlant(level, pos, block)) return false;
		if (!genome.hasPlantId()) genome = genome.withPlantId(newPlantId(level));
		level.setBlock(pos, block.stateFor(genome, stage), Block.UPDATE_ALL);
		if (level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) {
			flower.setData(genome, owner);
			flower.setGrownAt(FlowerClock.now(level));
			if (favorite != null) flower.setFavorite(favorite);
			return true;
		}
		return false;
	}

	/**
	 * 名札でお気に入りの株にする（設計書 5.1.7）。名前の付いた名札で、枯れていない花に使える。付けたら名札を1つ減らして {@code true}。
	 */
	public static boolean nameFavorite(ServerLevel level, BlockPos pos, Player player, ItemStack nameTag) {
		Component name = nameTag.get(DataComponents.CUSTOM_NAME);
		if (name == null) {
			player.sendOverlayMessage(Component.translatable("message.ak_garden.favorite.no_name").withStyle(ChatFormatting.YELLOW));
			return false;
		}
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock) || !state.getValue(BreedFlowerBlock.STAGE).isAlive()) {
			player.sendOverlayMessage(Component.translatable("message.ak_garden.favorite.withered").withStyle(ChatFormatting.YELLOW));
			return false;
		}
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return false;
		if (!mayTouch(player, level, pos)) return false;
		flower.setFavorite(name);
		if (!player.hasInfiniteMaterials()) nameTag.shrink(1);
		player.sendOverlayMessage(Component.translatable("message.ak_garden.favorite.named", name).withStyle(ChatFormatting.GREEN));
		level.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 3, 0.25, 0.2, 0.25, 0.0);
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.5f);
		return true;
	}

	private static long newPlantId(ServerLevel level) {
		long id;
		do {
			id = level.getRandom().nextLong();
		} while (id == 0L);
		return id;
	}

	/**
	 * 育つ段を1つ進める（芽 → つぼみ → 咲き）。進まなかった時は {@code false}。咲く時は（設計書 4.5.3・4.5.4）：
	 * <ul>
	 *   <li>とても合わない所では、咲かずに止まることがある</li>
	 *   <li>大きさが適合度と丈夫さで1段変わることがある（ブロックステートの {@code size}）</li>
	 *   <li>咲いた所の記録（バイオーム・適合度・同じバイオームで続いた世代）を遺伝子の付加情報に残す</li>
	 *   <li>下の花壇の土の腐葉土を1つ使う</li>
	 *   <li>変わり咲きなら、近くの人に知らせる（設計書 4.4.1）</li>
	 *   <li>持ち主の図鑑に載せる（設計書 6.1）</li>
	 * </ul>
	 */
	public static boolean grow(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block)) return false;
		FlowerStage stage = state.getValue(BreedFlowerBlock.STAGE);
		if (!stage.isGrowing()) return false;
		FlowerStage next = stage.next();
		if (next != FlowerStage.BLOOM || !(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) {
			level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, next), Block.UPDATE_CLIENTS);
			return true;
		}
		GenomeData genome = flower.genome();
		Fitness fitness = FlowerFitness.refresh(level, pos, flower);
		RandomGenerator random = Randoms.of(level.getRandom());
		if (FitnessEffect.failsToBloom(fitness.value(), random)) return false;
		Size size = FitnessEffect.bloomSize(Phenotype.of(genome.genome()).size(), fitness.value(), genome.genome().sum(Locus.HARDINESS), random);
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, next).setValue(BreedFlowerBlock.SIZE, FlowerSize.of(size)), Block.UPDATE_CLIENTS);
		String biome = EnvironmentReader.biomeId(level, pos);
		GenomeData bloomed = genome.withLastBloom(new LastBloom(biome, fitness.value(), LandStreak.bloomedIn(genome.landStreak(), biome)));
		flower.setGenome(bloomed);
		GardenAlmanac.onBloom(level, pos, block.strainId(), bloomed, size, fitness.value(), flower.owner());
		FlowerbedSoilBlock.useMulch(level, pos.below());
		if (Phenotype.isSport(genome.genome())) announceSport(level, pos, block, genome);
		return true;
	}

	private static void announceSport(ServerLevel level, BlockPos pos, BreedFlowerBlock block, GenomeData genome) {
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.0);
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.2f);
		Component message = Component.translatable("message.ak_garden.sport_bloomed", FlowerText.describe(variety(block, genome)))
				.withStyle(ChatFormatting.LIGHT_PURPLE);
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(Vec3.atCenterOf(pos)) <= SPORT_NOTICE_RANGE * SPORT_NOTICE_RANGE) player.sendOverlayMessage(message);
		}
	}

	/** 「咲き」の花を切る：切り花（咲いた時の大きさ）を返し、花は「つぼみ」に戻る（受粉していたら花粉も消える）。切れない時は空。 */
	public static ItemStack cut(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) {
			return ItemStack.EMPTY;
		}
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return ItemStack.EMPTY;
		ItemStack cut = cutFlower(block.strainId(), flower.genome(), state.getValue(BreedFlowerBlock.SIZE));
		if (flower.genome().isRegistered()) cut.set(ModDataComponents.REGISTERED, flower.genome().registered());
		flower.setPollen(null);
		level.setBlock(pos, block.stateFor(flower.genome(), FlowerStage.BUD), Block.UPDATE_CLIENTS);
		return cut;
	}

	/** 掘る：その花そのもの（同じ遺伝子）を株として返し（芽なら種、枯れなら腐葉土）、ブロックを消す。掘れない時は空。 */
	public static ItemStack dig(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block)) return ItemStack.EMPTY;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower)) return ItemStack.EMPTY;
		ItemStack item = itemFor(block, state, flower.genome(), flower.favorite());
		level.removeBlock(pos, false);
		return item;
	}

	/** 花粉を取る（設計書 5.5）。「咲き」の花でない時は {@code null}。 */
	public static PollenData takePollen(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) return null;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return null;
		return new PollenData(block.strainId(), flower.genome());
	}

	/** 受粉させる。花はしばらくして「種」の段になる（{@link #ripen}）。自分の花粉でもよい（自家受粉）。 */
	public static PollinateResult pollinate(ServerLevel level, BlockPos pos, PollenData pollen) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) {
			return PollinateResult.NOT_BLOOMING;
		}
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return PollinateResult.NOT_BLOOMING;
		if (!block.strainId().equals(pollen.strain())) return PollinateResult.OTHER_STRAIN;
		if (flower.pollen() != null) return PollinateResult.ALREADY_POLLINATED;
		flower.setPollen(pollen);
		level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.0);
		return PollinateResult.OK;
	}

	/** 受粉した「咲き」の花を「種」の段にする。受粉していなければ何もしない。 */
	public static boolean ripen(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) return false;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.pollen() == null) return false;
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, FlowerStage.SEED), Block.UPDATE_CLIENTS);
		return true;
	}

	/**
	 * 「種」の段の花から種を取る：種のアイテムを返し、花は「咲き」に戻る（花粉は消える）。取れない時は空のリスト。
	 * 種の数は母の適合度で決まり、0 のこともある（設計書 4.5.3）。種を付けた回数が老いの回数に届くと「枯れ」になる（設計書 5.1.1）。
	 */
	public static List<ItemStack> harvestSeeds(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.SEED) return List.of();
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower)) return List.of();
		boolean fertilized = FlowerbedSoilBlock.isFertilized(level.getBlockState(pos.below()));
		List<ItemStack> seeds = seedsOf(block, flower, level, pos);
		if (fertilized && flower.pollen() != null) FlowerbedSoilBlock.useFertilizer(level, pos.below());
		flower.setPollen(null);
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, FlowerStage.BLOOM), Block.UPDATE_CLIENTS);
		addSeedRound(level, pos);
		return seeds;
	}

	/**
	 * 遊ぶ人が「種」の段の花から種を取る：図鑑に知らせ、持ち物に入れる（設計書 5.1.1）。ほかの人の花を守る設定で取れない時は {@code false}
	 * （{@code tell} の時だけ知らせる）。種が 0 の時も取ったことになる。
	 */
	public static boolean pickSeeds(ServerPlayer player, ServerLevel level, BlockPos pos, List<ItemStack> into, boolean tell) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.SEED) return false;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower)) return false;
		if (!mayTouch(player, level, pos, tell)) return false;
		GenomeData mother = flower.genome();
		GenomeData father = flower.pollen() != null ? flower.pollen().father() : null;
		List<ItemStack> seeds = harvestSeeds(level, pos);
		if (mother != null && father != null) {
			List<GenomeData> got = new ArrayList<>();
			for (ItemStack s : seeds) if (s.get(ModDataComponents.GENOME) != null) got.add(s.get(ModDataComponents.GENOME));
			GardenAlmanac.onSeeds(player, mother, father, got);
		}
		into.addAll(seeds);
		return true;
	}

	/** 受粉した花の種（取る・壊した時に落とす）。受粉していなければ空。 */
	static List<ItemStack> seedsOf(BreedFlowerBlock block, BreedFlowerBlockEntity flower, ServerLevel level, BlockPos pos) {
		return seedsOf(block, flower, level, pos, 0);
	}

	/** {@code extra} 粒多く（品種の作物の取り入れ、設計書 5.8）。 */
	static List<ItemStack> seedsOf(BreedFlowerBlock block, BreedFlowerBlockEntity flower, ServerLevel level, BlockPos pos, int extra) {
		Strain strain = block.strain();
		if (strain == null || flower.genome() == null || flower.pollen() == null) return List.of();
		int fitness = FlowerFitness.of(level, pos, flower).value();
		List<ItemStack> out = new ArrayList<>();
		boolean fertilized = FlowerbedSoilBlock.isFertilized(level.getBlockState(pos.below()));
		for (GenomeData seed : Pollination.seeds(block.strainId(), flower.pollen().father(), flower.genome(),
				fitness, EnvironmentReader.biomeId(level, pos), 0, null, fertilized, extra, Randoms.of(level.getRandom()))) {
			ItemStack stack = new ItemStack(strain.seeds());
			stack.set(ModDataComponents.GENOME, seed);
			merge(out, stack);
		}
		return out;
	}

	/**
	 * 種を付けた回数を1つ足す（株の老い、設計書 5.1.1）。お気に入りの株は数えない。{@link GardenRules#SEED_ROUNDS} に届いたら「枯れ」にして {@code true}。
	 */
	public static boolean addSeedRound(ServerLevel level, BlockPos pos) {
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower)) return false;
		// お気に入りの株は老いない（設計書 5.1.7）
		if (flower.isFavorite()) return false;
		flower.setSeedRounds(flower.seedRounds() + 1);
		if (GardenRules.SEED_ROUNDS > 0 && flower.seedRounds() >= GardenRules.SEED_ROUNDS) {
			wither(level, pos);
			return true;
		}
		return false;
	}

	/** 花を「枯れ」にする（老い・とても合わない所。設計書 5.1.1・4.5.3）。受けた花粉は消え、枯れた時刻を覚える。 */
	public static void wither(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock) || !state.getValue(BreedFlowerBlock.STAGE).isAlive()) return;
		if (level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) {
			flower.setPollen(null);
			flower.setWitheredAt(level.getGameTime());
		}
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, FlowerStage.WITHERED), Block.UPDATE_CLIENTS);
		SoundEvents.GRASS.breakSound().ifPresent(s -> level.playSound(null, pos, s.value(), SoundSource.BLOCKS, 0.6f, 0.8f));
	}

	/** 同じ種（付加情報が同じ）は1つの山にまとめる。 */
	static void merge(List<ItemStack> stacks, ItemStack stack) {
		for (ItemStack s : stacks) {
			if (ItemStack.isSameItemSameComponents(s, stack) && s.getCount() < s.getMaxStackSize()) {
				s.grow(stack.getCount());
				return;
			}
		}
		stacks.add(stack);
	}

	/**
	 * 株分け（接ぎ木ばさみ、設計書 5.1.1）：「咲き」の花と同じ遺伝子の株（同じ株の番号）を返し、もとの花は「芽」に戻る。
	 * 受粉していたら花粉は消える。できない時は空。
	 */
	public static ItemStack graft(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BreedFlowerBlock block) || state.getValue(BreedFlowerBlock.STAGE) != FlowerStage.BLOOM) {
			return ItemStack.EMPTY;
		}
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) return ItemStack.EMPTY;
		ItemStack plant = itemFor(block, state, flower.genome());
		if (plant.isEmpty()) return ItemStack.EMPTY;
		flower.setPollen(null);
		level.setBlock(pos, state.setValue(BreedFlowerBlock.STAGE, FlowerStage.SPROUT), Block.UPDATE_CLIENTS);
		return plant;
	}

	/**
	 * その花を株・種のアイテムにしたもの（芽なら種、ほかは株）。種には株の番号と咲いた所の記録を付けない。
	 * 枯れた花は腐葉土になる（遺伝子は残らない）。
	 */
	public static ItemStack itemFor(BreedFlowerBlock block, BlockState state, GenomeData genome) {
		return itemFor(block, state, genome, null);
	}

	/** {@code favorite} があれば、アイテムにその名前を付ける（お気に入りの株を掘る・壊した時、設計書 5.1.7）。 */
	public static ItemStack itemFor(BreedFlowerBlock block, BlockState state, GenomeData genome, Component favorite) {
		ItemStack stack = itemWithoutName(block, state, genome);
		if (favorite != null && !stack.isEmpty() && !stack.is(ModItems.MULCH)) stack.set(DataComponents.CUSTOM_NAME, favorite);
		return stack;
	}

	private static ItemStack itemWithoutName(BreedFlowerBlock block, BlockState state, GenomeData genome) {
		FlowerStage stage = state.getValue(BreedFlowerBlock.STAGE);
		if (stage == FlowerStage.WITHERED) return new ItemStack(ModItems.MULCH);
		Strain strain = block.strain();
		if (strain == null || genome == null) return ItemStack.EMPTY;
		boolean sprout = stage == FlowerStage.SPROUT;
		ItemStack stack = new ItemStack(sprout ? strain.seeds() : strain.plant());
		stack.set(ModDataComponents.GENOME, sprout ? genome.asSeed() : genome);
		return stack;
	}

	/** 切り花：見た目のキーだけを持つ（設計書 5.2）。 */
	public static ItemStack cutFlower(String strainId, GenomeData genome) {
		return cutFlower(strainId, Phenotype.of(genome.genome()));
	}

	/** 咲いた時の大きさ（適合度で1段変わることがある、設計書 4.5.3）の切り花。 */
	public static ItemStack cutFlower(String strainId, GenomeData genome, FlowerSize bloomSize) {
		return cutFlower(strainId, Phenotype.of(genome.genome()).withSize(bloomSize.size()));
	}

	private static ItemStack cutFlower(String strainId, Phenotype phenotype) {
		ItemStack stack = new ItemStack(ModItems.CUT_FLOWER);
		stack.set(ModDataComponents.VARIETY, VarietyKey.of(strainId, phenotype, GardenColors.get()).toString());
		return stack;
	}

	public static VarietyKey variety(BreedFlowerBlock block, GenomeData genome) {
		return VarietyKey.of(block.strainId(), Phenotype.of(genome.genome()), GardenColors.get());
	}

	/** 手に入れる：持ち物に入らなければ足もとに落とす。 */
	/**
	 * ほかの人の花を守る設定（設計書 5.1.2）の時に、{@code player} がその花に手を出せるか。持ち主・持ち主の無い花・
	 * クリエイティブの人は出せる。出せない時は知らせる。持ち主はサーバーでだけ分かるので、サーバーで呼ぶ。
	 */
	public static boolean mayTouch(Player player, Level level, BlockPos pos) {
		return mayTouch(player, level, pos, true);
	}

	/** {@code tell} が {@code false} なら、出せない時も知らせない（まとめて種を取る時）。 */
	public static boolean mayTouch(Player player, Level level, BlockPos pos, boolean tell) {
		if (!GardenRules.PROTECT_OTHERS || player == null || player.isCreative()) return true;
		if (!(level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.owner() == null) return true;
		if (flower.owner().equals(player.getUUID())) return true;
		if (tell) player.sendOverlayMessage(Component.translatable("message.ak_garden.not_your_flower").withStyle(ChatFormatting.YELLOW));
		return false;
	}

	public static void give(Player player, ItemStack stack, Level level, BlockPos pos) {
		if (!player.getInventory().add(stack) && !stack.isEmpty()) Block.popResource(level, pos, stack);
	}

	/** 種を取る音。 */
	public static void playHarvestSound(Level level, BlockPos pos) {
		level.playSound(null, pos, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 1.0f, 1.0f);
	}
}
