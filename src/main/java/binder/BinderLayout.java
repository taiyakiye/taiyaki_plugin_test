package binder;

import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;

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
	
	public static class BinderSession{
		public ItemDisplay bookDisplay;
		public Interaction interaction;
		// 単体ではなく、18スロット分の配列にする
		public ItemDisplay[] cardDisplays = new ItemDisplay[18];
	}
}
