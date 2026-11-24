package com.akf.garden.core.kinship;

/**
 * 先祖1株の記録（設計書 5.2.2 の {@code ancestors}）。家系図（6章）と血の近さ（4.7）に使う。
 *
 * @param plantId 株の番号（植えた時に付く。株分けした株は同じ番号）。0 は番号なし
 * @param variety 見た目のキー（5.2.3）
 * @param sport   変わり咲きだったか（その株で変異が見た目に出ていたか）
 */
public record Ancestor(long plantId, String variety, boolean sport) {
	public Ancestor {
		if (variety == null) throw new IllegalArgumentException("variety is required");
	}
}
