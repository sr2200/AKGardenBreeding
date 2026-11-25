package com.akf.garden.item;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.breeding.Pollination;
import com.akf.garden.component.GenomeData;
import com.akf.garden.component.PollenData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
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
 * 受粉の筆（設計書 5.5）。
 *
 * <ul>
 *   <li>花粉が無い時に「咲き」の花を右クリック：花粉を取る</li>
 *   <li>花粉がある時に「咲き」の花を右クリック：受粉させる（自分の花粉でもよい）。花粉は筆に残るので、続けて何株にも付けられる</li>
 *   <li>しゃがんで「咲き」の花を右クリック：花粉を取り直す</li>
 *   <li>しゃがんで空に向けて右クリック：花粉を捨てる</li>
 * </ul>
 * 受粉させるたびに耐久が1減る。
 */
public class PollinatorBrushItem extends Item {
	public PollinatorBrushItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		if (!(level.getBlockState(pos).getBlock() instanceof BreedFlowerBlock)) return InteractionResult.PASS;
		if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;
		ItemStack stack = context.getItemInHand();
		Player player = context.getPlayer();
		PollenData held = stack.get(ModDataComponents.POLLEN);
		boolean retake = player != null && player.isSecondaryUseActive();
		if (held == null || retake) {
			PollenData pollen = FlowerActions.takePollen(serverLevel, pos);
			if (pollen == null) {
				tell(player, Component.translatable("message.ak_garden.not_blooming").withStyle(ChatFormatting.YELLOW));
				return InteractionResult.FAIL;
			}
			stack.set(ModDataComponents.POLLEN, pollen);
			level.playSound(null, pos, SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 1.0f, 1.4f);
			tell(player, Component.translatable("message.ak_garden.pollen_taken", describe(pollen)));
			return InteractionResult.SUCCESS;
		}
		if (!FlowerActions.mayTouch(player, level, pos)) return InteractionResult.FAIL;
		GenomeData motherBefore = level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower ? flower.genome() : null;
		FlowerActions.PollinateResult result = FlowerActions.pollinate(serverLevel, pos, held);
		switch (result) {
			case OK -> {
				level.playSound(null, pos, SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 1.0f, 1.0f);
				int kinship = motherBefore == null ? 0 : Pollination.kinship(held.father(), motherBefore);
				tell(player, Component.translatable("message.ak_garden.pollinated", FlowerText.kinship(kinship)));
				if (player != null) stack.hurtAndBreak(1, player, context.getHand());
				if (player instanceof ServerPlayer sp) GardenAlmanac.onPollinate(sp);
				return InteractionResult.SUCCESS;
			}
			case OTHER_STRAIN -> tell(player, Component.translatable("message.ak_garden.other_strain").withStyle(ChatFormatting.YELLOW));
			case ALREADY_POLLINATED -> tell(player, Component.translatable("message.ak_garden.already_pollinated").withStyle(ChatFormatting.YELLOW));
			case NOT_BLOOMING -> tell(player, Component.translatable("message.ak_garden.not_blooming").withStyle(ChatFormatting.YELLOW));
		}
		return InteractionResult.FAIL;
	}

	/** しゃがんで空に向けて使うと、花粉を捨てる。 */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!player.isSecondaryUseActive() || stack.get(ModDataComponents.POLLEN) == null) return InteractionResult.PASS;
		if (!level.isClientSide()) {
			stack.remove(ModDataComponents.POLLEN);
			tell(player, Component.translatable("message.ak_garden.pollen_cleared"));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		PollenData pollen = stack.get(ModDataComponents.POLLEN);
		if (pollen == null) {
			tooltip.accept(Component.translatable("tooltip.ak_garden.no_pollen").withStyle(ChatFormatting.DARK_GRAY));
		} else {
			tooltip.accept(Component.translatable("tooltip.ak_garden.pollen", describe(pollen)).withStyle(ChatFormatting.GRAY));
			tooltip.accept(Component.translatable("tooltip.ak_garden.brush_help").withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	private static Component describe(PollenData pollen) {
		return FlowerText.describe(VarietyKey.of(pollen.strain(), Phenotype.of(pollen.father().genome()), ColorMap.DEFAULT));
	}

	private static void tell(Player player, Component message) {
		if (player != null) player.sendOverlayMessage(message);
	}
}
