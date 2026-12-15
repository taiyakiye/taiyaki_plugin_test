package binder;

import java.util.UUID;

import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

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
		UUID ownerUuid = binderManager.getInteractionOwner(clicked);
		if(ownerUuid == null) return;
		
		event.setCancelled(true);
		
		// クリックした本人と持ち主が一致するか判定
		Player player = event.getPlayer();
		if(!player.getUniqueId().equals(ownerUuid)) return;
		
		// 本人ならカードの張り付け・剥がしを実行
		binderManager.toggleCard(player, player.getInventory().getItemInMainHand());
		
		binderManager.onInteractBinder(event);
	}
	
	@EventHandler
	public void onQuid(PlayerQuitEvent event) {
		// ログアウト時に出しっぱなしのエンティティを掃除
		binderManager.closeBinder(event.getPlayer());
	}
}