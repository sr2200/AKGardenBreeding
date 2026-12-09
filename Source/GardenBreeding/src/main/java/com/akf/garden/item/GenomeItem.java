package com.akf.garden.item;

import com.akf.garden.block.BreedCropBlock;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.data.GardenColors;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.network.SyncedRegistry;
import com.akf.garden.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * 株・種（設計書 5.2）：遺伝子（{@code ak_garden:genome}）を持ち、花壇の土に植えると品種の花になる。
 * 株は「つぼみ」から、種は「芽」から育つ。株の説明には見た目を出す。種は咲くまで何が出るか分からない（見た目を出さない）。
 */
public class GenomeItem extends Item {
	private final BreedFlowerBlock block;
	private final boolean seed;

	public GenomeItem(BreedFlowerBlock block, boolean seed, Properties properties) {
		super(properties);
		this.block = block;
		this.seed = seed;
	}

	public BreedFlowerBlock block() {
		return block;
	}

	public boolean isSeed() {
		return seed;
	}

	/**
	 * 育種の苗床に親として入れられるか（設計書 5.1.3）：株。品種の作物は株が無いので、種を親にする（設計書 5.8）。
	 */
	public boolean isParent() {
		return !seed || block instanceof BreedCropBlock;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		ItemStack stack = context.getItemInHand();
		Player player = context.getPlayer();
		BlockPos target = context.getClickedPos().above();
		if (!FlowerActions.canPlant(level, target, block)) return InteractionResult.PASS;
		GenomeData genome = stack.get(ModDataComponents.GENOME);
		if (genome == null) {
			if (player != null && !level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.ak_garden.no_genome").withStyle(ChatFormatting.RED));
			}
			return InteractionResult.FAIL;
		}
		if (level instanceof ServerLevel serverLevel) {
			FlowerStage stage = seed ? FlowerStage.SPROUT : FlowerStage.BUD;
			// 名前の付いた株・種を植えると、お気に入りの株になる（設計書 5.1.7）
			if (!FlowerActions.plant(serverLevel, target, block, genome, stage, player == null ? null : player.getUUID(),
					stack.get(DataComponents.CUSTOM_NAME))) {
				return InteractionResult.FAIL;
			}
			level.playSound(null, target, SoundEvents.CROP_PLANTED.value(), SoundSource.BLOCKS, 1.0f, 1.0f);
			if (player == null || !player.hasInfiniteMaterials()) stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		GenomeData genome = stack.get(ModDataComponents.GENOME);
		if (genome == null) {
			tooltip.accept(Component.translatable("tooltip.ak_garden.no_genome").withStyle(ChatFormatting.DARK_GRAY));
			return;
		}
		if (!seed) {
			tooltip.accept(FlowerText.describe(VarietyKey.of(block.strainId(), Phenotype.of(genome.genome()), GardenColors.get())));
			if (Phenotype.isSport(genome.genome())) {
				tooltip.accept(Component.translatable("tooltip.ak_garden.sport").withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			VarietyKey key = VarietyKey.of(block.strainId(), Phenotype.of(genome.genome()), GardenColors.get());
			NamedVarieties.Named named = NamedVarieties.nameFor(key);
			if (named != null) tooltip.accept(named.name().copy().withStyle(ChatFormatting.GOLD));
			if (genome.lastBloom() != null && genome.lastBloom().isLandVariety(GardenRules.LAND)) {
				tooltip.accept(FlowerText.landVariety(genome.lastBloom().biome()));
			}
		}
		MutableComponent registered = SyncedRegistry.label(genome.registered());
		if (registered != null) tooltip.accept(registered);
		if (genome.visibleGeneration() > 0) {
			tooltip.accept(Component.translatable("tooltip.ak_garden.generation", genome.visibleGeneration()).withStyle(ChatFormatting.DARK_GRAY));
		}
		if (genome.hiddenGenerations() > 0) {
			tooltip.accept(Component.translatable("tooltip.ak_garden.hidden", genome.hiddenGenerations()).withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
