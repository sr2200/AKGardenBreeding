package com.akf.garden.item;

import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.FlowerActions;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * 接ぎ木ばさみ（設計書 5.1.1・5.2）：「咲き」の花を右クリックすると、同じ遺伝子（同じ株の番号）の株が1つ増え、
 * もとの花は「芽」に戻る。よい株や、純系でない株をそのまま残すのに使う。
 */
public class GraftShearsItem extends Item {
	public GraftShearsItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		if (!(level.getBlockState(pos).getBlock() instanceof BreedFlowerBlock)) return InteractionResult.PASS;
		if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;
		Player player = context.getPlayer();
		if (!FlowerActions.mayTouch(player, level, pos)) return InteractionResult.FAIL;
		ItemStack plant = FlowerActions.graft(serverLevel, pos);
		if (plant.isEmpty()) {
			if (player != null) {
				player.sendOverlayMessage(Component.translatable("message.ak_garden.not_blooming").withStyle(ChatFormatting.YELLOW));
			}
			return InteractionResult.FAIL;
		}
		level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1.0f, 0.8f);
		if (player != null) {
			FlowerActions.give(player, plant, level, pos);
			player.sendOverlayMessage(Component.translatable("message.ak_garden.grafted"));
			context.getItemInHand().hurtAndBreak(1, player, context.getHand());
		} else {
			net.minecraft.world.level.block.Block.popResource(level, pos, plant);
		}
		return InteractionResult.SUCCESS;
	}
}
