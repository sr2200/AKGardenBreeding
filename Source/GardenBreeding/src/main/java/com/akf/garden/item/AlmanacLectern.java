package com.akf.garden.item;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.registry.ModItems;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 書見台に乗せた図鑑（設計書 6.4）。乗せるのはバニラのまま（図鑑を {@code #minecraft:lectern_books} に入れてある）。
 * 図鑑の乗った書見台を右クリックすると、本の画面の代わりに、開いた人の図鑑の画面を開く（図鑑のごほうびを受け取れる、6.5）。しゃがんで素手で右クリックすると、図鑑を取る。
 * <p>
 * 書見台の本はクライアントに送られないので、クライアントでは何もしない（バニラのまま腕を振り、サーバーに知らせる）。
 */
public final class AlmanacLectern {
	private AlmanacLectern() {
	}

	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
			BlockPos pos = hit.getBlockPos();
			BlockState state = level.getBlockState(pos);
			if (!state.is(Blocks.LECTERN) || !state.getValue(LecternBlock.HAS_BOOK)) return InteractionResult.PASS;
			if (!(level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) || !lectern.getBook().is(ModItems.ALMANAC)) {
				return InteractionResult.PASS;
			}
			if (player.isSecondaryUseActive()) {
				if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
				takeAlmanac(player, level, pos, state, lectern);
			} else if (player instanceof ServerPlayer serverPlayer) {
				GardenAlmanac.open(serverPlayer, pos);
				level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN.value(), SoundSource.BLOCKS, 1.0f, 1.0f);
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** 書見台から図鑑を取って、手に持たせる（持てなければ書見台の上に落とす）。 */
	private static void takeAlmanac(Player player, Level level, BlockPos pos, BlockState state, LecternBlockEntity lectern) {
		ItemStack book = lectern.getBook().copy();
		lectern.setBook(ItemStack.EMPTY);
		LecternBlock.resetBookState(player, level, pos, state, false);
		level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1.0f, 1.0f);
		if (!player.getInventory().add(book) && !book.isEmpty()) Block.popResource(level, pos.above(), book);
	}
}
