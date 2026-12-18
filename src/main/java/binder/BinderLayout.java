package binder;

import org.bukkit.Location;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

public class BinderLayout {
	// 見開き 18スロット(左ページ 3x3、右3x3)のピクセル座標(X,Y)
	private static final double[][] SLOT_COORDS_PX = {
			// --- 左ページ(X<0) 3x3 ---
			{-7.0, 3.8}, {-4.5, 3.8}, {-2.0, 3.8}, // 0, 1, 2(上段)
			{-7.0, 0.0}, {-4.5, 0.0}, {-2.0, 0.0}, // 3, 4, 5(中段)
			{-7.0, -3.8}, {-4.5, -3.8}, {-2.0, -3.8}, // 6, 7, 8(下段)
			
			// --- 右ページ(X>0) 3x3 ---
			{2.0, 3.8}, {4.5, 3.8}, {7.0, 3.8}, // 9, 10, 11(上段)
			{2.0, 0.0}, {4.5, 0.0}, {7.0, 0.0}, // 12, 13. 14(中段)
			{2.0, -3.8},{4.5, -3.8}, {7.0, -3.8} // 15, 16, 17(下段)
	};
	
	// 1スロット分のデータまとめ(座標・表示エンティティ・中身)
	public static class BinderSlot{
		public final int index;
		public final double pxX;
		public final double pxY;
		
		public ItemDisplay display; // 表示中のカード(空ならnull)
		public ItemStack item; // 入っているアイテム(空ならnull)
		
		public BinderSlot(int index, double pxX, double pxY) {
			this.index = index;
			this.pxX = pxX;
			this.pxY = pxY;
		}
	}
	
	/**
	 * SLOT_COORDS_PX から 18スロット分の配列を生成して返す
	 * @return
	 */
	public static BinderSlot[] createDefaultSlots() {
		BinderSlot[] slots = new BinderSlot[SLOT_COORDS_PX.length];
		for(int i=0; i<SLOT_COORDS_PX.length; i++) {
			slots[i] = new BinderSlot(i, SLOT_COORDS_PX[i][0], SLOT_COORDS_PX[i][1]);
		}
		
		return slots;
	}
	
	public static double[][] getSlotCoordsPx() {
		return SLOT_COORDS_PX;
	}

	public static class CardSession{
		public ItemDisplay bookDisplay;
		public Interaction interaction;
		// 単体ではなく、18スロット分の配列にする
		public ItemDisplay[] cardDisplays = new ItemDisplay[18];
	}
	
	/**
	 * ピクセル座標(pxX, pxY) から一番近いスロット番号(0～17)を返す。範囲外なら-1
	 */
	public static int findNearestSlot(double pxX, double pxY) {
		int nearestSlot = -1;
		double minDist = Double.MAX_VALUE;
		
		for(int i=0; i<SLOT_COORDS_PX.length; i++) {
			double dist = Math.hypot(pxX - SLOT_COORDS_PX[i][0], pxY - SLOT_COORDS_PX[i][1]);
			
			if(dist < minDist && dist <= 1.4) {
				minDist = dist;
				nearestSlot = i;
			}
		}
		return nearestSlot;
	}
	
	/**
	 * 指定スロットの 3D ワールド座標を計算する
	 */
	public static Location getSlotLocation(Location center, Vector right, Vector up, Vector normal, int slot) {
		double slotX = SLOT_COORDS_PX[slot][0] / 16.0;
		double slotY = SLOT_COORDS_PX[slot][1] / 16.0;
		
		return center.clone()
				.add(right.clone().multiply(slotX))
				.add(up.clone().multiply(slotY))
				.add(normal.clone().multiply(-0.02));
	}
}
