package old;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import com.comphenix.net.bytebuddy.implementation.bind.annotation.DefaultCall.Binder;

public class BinderCardListener implements Listener{
	private final Map<UUID, Binder> binderConfigs = new HashMap<>();
	
	// BinderCommand側から当たり判定(Interaction)を登録する
	public void registerInteraction(UUID uuid, Interaction interaction, Binder config) {
		removeAll(uuid);
		interactions.put(uuid, interaction);
		binderConfigs.put(uuid, config);
	}
	
	// BinderCommandのBukkitRunnableから呼び出して cardDisplay をreturnで受け取るメソッド
	public ItemDisplay getCardDisplay(UUID uuid) {
		return cardDisplays.get(uuid);
	}
	
	// バインダーを閉じたときの掃除用
	public void removeAll(UUID uuid) {
		Interaction inter = interactions.remove(uuid);
		if(inter!=null && inter.isValid()) inter.remove();
		
		ItemDisplay card = cardDisplays.remove(uuid);
		if(card != null && card.isValid()) card.remove();
		
		binderConfigs.remove(uuid);
	}
	
	@EventHandler
	public void onTestClickCardSlot(PlayerInteractEntityEvent event) {
		if(event.getHand() != EquipmentSlot.HAND) return;
		if(!(event.getRightClicked() instanceof Interaction clicked)) return;
		
		Player player = event.getPlayer();
		UUID uuid = player.getUniqueId();
		Interaction myInter = testInteractions.get(uuid);
		
		// 自分のバインダーの当たり判定でなければ無視
		if(myInter == null || !myInter.getUniqueId().equals(clicked.getUniqueId())) return;
		event.setCancelled(true);
		
		// すでにカードが貼ってある場合 -> はがして消す(テスト用)
		ItemDisplay existingCard = testCardDisplays.remove(uuid);
		if(existingCard != null && existingCard.isValid()) {
			existingCard.remove();
			player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 1.2f);
			return;
		}
		
		// 手に持っているアイテム(ってスト用に紙)をバインダー表面に張り付ける
		ItemStack hand = player.getInventory().getItemInMainHand();
		if(hand.getType() == Material.AIR) return;
		
		ItemStack displayCard = hand.clone();
		displayCard.setAmount(1);
		
		// カード保存用のItemDisplayを召喚
		ItemDisplay cardDisplay = player.getWorld().spawn(BinderCommand.getBinderTargetLocation(player), ItemDisplay.class, entity ->{
			entity.setItemStack(displayCard);
			entity.setBillboard(Billboard.FIXED);
			entity.setTransformation(cardTrans);
		});
		
		testCardDisplays.put(uuid, cardDisplay);
		player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 0.9f);
	}
	
}