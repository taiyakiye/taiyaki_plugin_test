package binder;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import com.github.taiyaki.stealpingplugin.StealPingPlugin;

public class BinderManager{
	private final StealPingPlugin plugin;
	private final NamespacedKey ownerKey;
	
	// 一人分の召喚中エンティティをひとまとめにする内部クラス
	private static class BinderSession{
		ItemDisplay bookDisplay;
		Interaction interaction;
		ItemDisplay cardDisplay;
	}
	
	// Mapはこの一つのみ
	private final Map<UUID, BinderSession> sessions = new HashMap<>();
	
	public BinderManager(StealPingPlugin plugin) {
		this.plugin = plugin;
		this.ownerKey = new NamespacedKey(plugin, "binder_owner");
		
		// 起動時に1度だけ読み込む
		loadConfig();
	}
	
	public void loadConfig() {
		File jsonFile = new File(plugin.getDataFolder(), "entities/binder.json");
		
		try {
			// ファイルがなければ初期化(new Binder()) で自動作成する
			if(!jsonFile.exists()) {
				this.data = Binder.createDefault(jsonFile);
			}
			
			// JSONファイルを読み込んでBinderクラスに変換する
			
		} catch(IOException e) {
			
		}
	}
	
	// BinderCommand から呼ばれる処理
	public void toggleBinder(Player player) {
		if(sessions.containsKey(player.getUniqueId())) {
			closeBinder(player);
		} else {
			openBinder(player);
		}
	}
	
	public void openBinder(Player player) {
		closeBinder(player);
		UUID uuid = player.getUniqueId();
		Location baseLoc = getBinderTargetLocation(player);
		
		BinderSession session = new BinderSession();
		
		// 本(ItemDisplay)の召喚
		session.bookDisplay = player.getWorld().spawn(baseLoc, ItemDisplay.class, entity -> {
			// ここにモデルやTransformationの設定を入れる
			entity.setBillboard(Billboard.FIXED);
			entity.setTeleportDuration(2);
		});
		
		// 当たり判定(Interaction)の召喚+所有者UUIDの書き込み
		session.interaction = player.getWorld().spawn(getSlotLocation(baseLoc), Interaction.class, entity ->{
			entity.setInteractionWidth(0.25f);
			entity.setInteractionHeight(0.30f);
			entity.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, uuid.toString());
		});
		
		sessions.put(uuid, session);
		
		// 追従ループ(本、当たり判定、)
		new BukkitRunnable() {
			@Override
			public void run() {
				if(!session.bookDisplay.isValid() || !player.isOnline() || !sessions.containsKey(uuid)) {
					closeBinder(player);
					this.cancel();
					return;
				}
				
				Location targetLoc = getBinderTargetLocation(player);
				session.bookDisplay.teleport(targetLoc);
				
				if(session.interaction != null && session.interaction.isValid()) {
					session.interaction.teleport(getSlotLocation(targetLoc));
				}
				if(session.cardDisplay != null && session.cardDisplay.isValid()) {
					session.cardDisplay.teleport(targetLoc);
				}
			}
		}.runTaskTimer(plugin, 1L, 2L);
	}
	
	public void closeBinder(Player player) {
		BinderSession session = sessions.remove(player.getUniqueId());
		if(session == null) return;
		
		if(session.bookDisplay != null && session.bookDisplay.isValid()) session.bookDisplay.remove();
		if(session.interaction != null && session.interaction.isValid()) session.interaction.remove();
		if(session.cardDisplay != null && session.cardDisplay.isValid()) session.cardDisplay.remove();
	}
	
	// BinderCardListener から呼ばれる処理
	
	// クリックされた Interaction の持ち主UUIDを返す(バインダー以外のものなら null)
	public UUID getInteractionOwner(Interaction interaction) {
		String str = interaction.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
		return (str != null) ? UUID.fromString(str) : null;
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
		Transformation cardTrans = new Transformation(
				new Vector3f((float)translation.x,(float)translation.y,(float)translation.z),
				new AxisAngle4f(),
				new Vector3f(cardScale, cardScale, cardScale),
				new AxisAngle4f()
				);
		
		session.cardDisplay = player.getWorld().spawn(getBinderTargetLocation(player), ItemDisplay.class, entity -> {
			entity.setItemStack(displayItem);
			entity.setBillboard(Billboard.FIXED);
			entity.setTransformation(cardTrans);
			entity.setTeleportDuration(2);
		});
		player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 0.9f);
	}
	
	// 座標計算ヘルパー
	// ここも後で書く必要がある。
	public Location getBinderTargetLocation(Player player) {
		Location loc = player.getEyeLocation();
		loc.setYaw(player.getLocation().getYaw());
	}
	
	private Location getSlotLocation(Location baseLoc) {
		Vector forward = baseLoc.getDirection().normalize();
		Vector right = new Vector(-forward.getZ(), 0, forward.getX()).normalize();
		Vector up = right.clone().crossProduct(forward).normalize();
		
		return baseLoc.clone()
				.add(right.multiply(3.5 / 16.0))
				.add(up.multiply((1.0 / 16.0) - 0.15))
				.add(forward.multiply(-15.0 / 16.0));
	}
}