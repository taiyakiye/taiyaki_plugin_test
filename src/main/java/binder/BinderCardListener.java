package binder;

import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;

import binder.BinderLayout.BinderSession;

public class BinderCardListener implements Listener{
	private final BinderManager binderManager;
	
	public BinderCardListener(BinderManager binderManager) {
		this.binderManager = binderManager;
	}
	
	@EventHandler
	public void onClickBinder(PlayerInteractEntityEvent event) {
		if(event.getHand() != EquipmentSlot.HAND) return;
		if(!(event.getRightClicked() instanceof Interaction clicked)) return;
		
		// 持ち主のUUIDを取得(バインダーの当たり判定でなければ null)
		UUID ownerUuid = getInteractionOwner(clicked);
		if(ownerUuid == null) return;
		
		event.setCancelled(true);
		
		// クリックした本人と持ち主が一致するか判定
		Player player = event.getPlayer();
		if(!player.getUniqueId().equals(ownerUuid)) return;
		
		// 本人ならカードの張り付け・剥がしを実行
		toggleCard(player, player.getInventory().getItemInMainHand());
		
		onInteractBinder(event);
	}
	
	// カードの張り付け / 剥がしを切り替える
		public void toggleCard(Player player, ItemStack handItem) {
			UUID uuid = player.getUniqueId();
			BinderSession session = sessions.get(uuid);
			if(session == null) return;
			
			// すでにカードが貼ってあれば剥がす
			if(session.cardDisplay != null && session.cardDisplay.isValid()) {
				session.cardDisplay.remove();
				session.cardDisplay = null;
				player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 1.2f);
				return;
			}
			
			// 手に何も持っていなければ何もしない
			if(handItem == null || handItem.getType().isAir()) return;
			
			// カードを張り付ける
			ItemStack displayItem = handItem.clone();
			displayItem.setAmount(1);
			
			// カードのtransformationは後で書く必要がある。
			Transformation cardTrans = this.cache.CardTrans;
			
			session.cardDisplay = player.getWorld().spawn(getBinderTargetLocation(player,hitHeight), ItemDisplay.class, entity -> {
				entity.setItemStack(displayItem);
				entity.setBillboard(Billboard.FIXED);
				entity.setTransformation(cardTrans);
			});
			player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 0.9f);
		}
	
	// クリックした座標を返すやつ
		@EventHandler
		public void onInteractBinder(PlayerInteractEntityEvent event) {
			// 手以外でクリックされたらキャンセル
			if(event.getHand() != EquipmentSlot.HAND) return;
			// クリックされた対象がInteractionでなければキャンセル
			if(!(event.getRightClicked() instanceof Interaction interaction)) return;
			
			Player player = event.getPlayer();
			
			// ★ここで自分のバインダーの Interaction かどうかのチェックを入れる
			// プレイヤーのUUID から session を取得する
			BinderSession session = sessions.get(player.getUniqueId());
			
			// バインダーを開いていなければ無視
			if(session == null || session.bookDisplay == null || !session.bookDisplay.isValid())
				return;
			
			// 他人のバインダーのクリックを禁止するやつ
			if(session.interaction == null || !session.interaction.getUniqueId().equals(interaction.getUniqueId()))
				return;
			
			// バインダーの中心座標と向き(Yaw / Pitch)を取得
			Location center = session.bookDisplay.getLocation();
			
			// バインダーの裏表の法線ベクトル
			Vector normal = center.getDirection().normalize();
			
			// バインダーから見た「右方向」と「上方向」のベクトル
			Vector right = new Vector(-normal.getZ(), 0, normal.getX()).normalize();
			Vector up = right.clone().crossProduct(normal).normalize();
			
			// プレイヤーの視線(直線)とバインダーの平面がぶつかる距離 t を計算
			Location eye = player.getEyeLocation();
			Vector dir = eye.getDirection().normalize();
			double denom = normal.dot(dir);
			
			// 視線がバインダーの面とほぼ平面な場合は計算不能なのではじく
			if(Math.abs(denom) < 1e-6) return;
			
			double t = center.toVector().subtract(eye.toVector()).dot(normal) / denom;
			if(t<0) return; // 視線の後ろ側にある場合は無視
			
			// 視線とバインダー表面が交叉したワールド座標
			Vector hitPoint = eye.toVector().add(dir.multiply(t));
			
			// バインダー中心からのズレ(localX, localY) に変換
			Vector offset = hitPoint.subtract(center.toVector());
			double localX = offset.dot(right);
			double localY = offset.dot(up);
			
			player.sendMessage(String.format("§eクリック位置: X=%.3f, Y=%.3f（px換算: X=%.1f, Y=%.1f）",
					localX, localY, localX * 16.0, localY * 16.0)
			);
		}

		// クリックされた Interaction の持ち主UUIDを返す(バインダー以外のものなら null)
		public UUID getInteractionOwner(Interaction interaction) {
			String str = interaction.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
			return (str != null) ? UUID.fromString(str) : null;
		}
	
	@EventHandler
	public void onQuid(PlayerQuitEvent event) {
		// ログアウト時に出しっぱなしのエンティティを掃除
		binderManager.closeBinder(event.getPlayer());
	}
}