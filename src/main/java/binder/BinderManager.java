package binder;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import com.github.taiyaki.stealpingplugin.StealPingPlugin;
import com.github.taiyaki.stealpingplugin.entities.Binder;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public class BinderManager{
	private float hitHeight = 0.3f;
	private float hitWidth = 0.3f;
	
	private final StealPingPlugin plugin;
	private final NamespacedKey ownerKey;
	private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
	
	// Binderのcache作成
	private BinderCache cache;
	
	// 事前に読み込んだJSON設定を保存する
	public record BinderCache(
		double scale,
		long delay,
		
		Binder.playSound soundConfig,
		Binder.spawnParticle particleConfig,
		Binder.Translation translation,
		Transformation BookTrans,
		Transformation CardTrans,
		ItemStack[] models
	) {}
	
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
			Binder binderConfig = null;
			
			// ファイルがなければ初期化(new Binder()) で自動作成する
			if(!jsonFile.exists()) {
				binderConfig = Binder.createDefault(jsonFile);
			}
			// binderConfigに値がなければ作る
			if(binderConfig == null) binderConfig = new Binder();
			
			// JSONファイルを読み込んでBinderクラスに変換する
			try(FileReader reader = new FileReader(jsonFile, StandardCharsets.UTF_8)){
				binderConfig = gson.fromJson(reader, Binder.class);
			}
			
			binderConfig.translation.x /= 16f;
			binderConfig.translation.y /= 16f;
			binderConfig.translation.z /= 16f;
		
			float scale = (float)binderConfig.scale;
			long delay = (long)binderConfig.delay;

			plugin.getLogger().info(String.format(
					"[Debug:BinderConfig] scaled=(%.3f, %.3f, %.3f), scale=%.2f, delay=%d",
					binderConfig.translation.x, binderConfig.translation.y, binderConfig.translation.z, scale, delay
			));
			
			// Binderのtransformを作成
			Transformation bookTransform = new Transformation(
					new Vector3f(0f,0f,0f),
					new AxisAngle4f(),
					new Vector3f(scale,scale,scale),
					new AxisAngle4f()
			);
			
			// カードのtransformを作成
			float cardScale = (float)scale*0.25f;
			
			Transformation cardTransform = new Transformation(
					new Vector3f(0f,0f,0f),
					new AxisAngle4f(),
					new Vector3f(cardScale, cardScale, cardScale),
					new AxisAngle4f()
			);
			
			ItemStack[] models = { createBinderItem(1000),createBinderItem(1001) };
			
			// 最後にすべてまとめて BinderCache へ格納
			this.cache = new BinderCache(
					binderConfig.scale,
					binderConfig.delay,
					
					binderConfig.playsound,
					binderConfig.spawnParticle,
					binderConfig.translation,
					bookTransform,
					cardTransform,
					models
			);
			
		} catch(IOException e) {
			plugin.getLogger().severe("binder.json の読み込みに失敗しました: "+ e.getMessage());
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
		
		BinderSession session = new BinderSession();
		 
		// 当たり判定(interaction)のサイズ指定
		this.hitHeight = 0.3f;
		this.hitWidth = 1.1f;
		
		// 当たり判定(Interaction)の召喚
		// Interaction をバインダーの位置に召喚
		session.interaction = player.getWorld().spawn(getBinderTargetLocation(player, hitHeight), Interaction.class, entity -> {
			entity.setInteractionHeight(hitHeight);
			entity.setInteractionWidth(hitWidth);
			
			entity.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, uuid.toString());
		});
		
		// ItemDisplay を同じ位置に召喚(translation は0)
		session.bookDisplay = player.getWorld().spawn(getBinderTargetLocation(player,hitHeight), ItemDisplay.class, entity ->{
			entity.setItemStack(cache.models()[0]);
			entity.setBillboard(Billboard.FIXED);
		});
		
		// 所有者UUIDの書き込み
		sessions.put(uuid, session);
		
		// 効果音とパーティクルを出す
		// 座標の設定
		Location effectLoc = player.getEyeLocation().add(player.getLocation().getDirection().multiply(0.9));
		
		// playsound
		player.getWorld().playSound(
				effectLoc,                   		// 音を鳴らす座標 (Location)
				this.cache.soundConfig.sound, 		// 音の種類 (Sound enum)
				this.cache.soundConfig.volume,		// 音量 (1.0f = 標準)
				this.cache.soundConfig.pitch		// ピッチ (0.5f〜2.0f / 低いほど重低音)
		);
					
		// パーティクルの発生
		player.getWorld().spawnParticle(
				Particle.valueOf(this.cache.particleConfig.particle),	// パーティクルの種類 (Particle enum)
				effectLoc,												// 発生させる座標 (Location)
				this.cache.particleConfig.count,						// 粒の数
				this.cache.particleConfig.delta.x,						// X, Y, Z の散らばり範囲（ブロック単位）
				this.cache.particleConfig.delta.y,
				this.cache.particleConfig.delta.z,
				this.cache.particleConfig.speed							// 粒が飛び散るスピード  				
		);
		
		// 時間経過でモデルの変更
		Bukkit.getScheduler().runTaskLater(plugin, () -> {
		    if (session.bookDisplay.isValid()) {
		    	session.bookDisplay.setItemStack(this.cache.models[1]);
		    } else {
		    	player.sendMessage("§c[Debug] エンティティが既に消滅しています！");
		    }
		}, this.cache.delay);
		
		// 追従ループ(本、当たり判定、)
		new BukkitRunnable() {
			@Override
			public void run() {
				// 終了判定(	エンティティ消滅、ログアウト)
				if(!session.bookDisplay.isValid() || !player.isOnline() || !sessions.containsKey(uuid)) {
					closeBinder(player);
					this.cancel();
					return;
				}
				
				ItemStack mainHand = player.getInventory().getItemInMainHand();
				if(isCard(mainHand)) return;
				
				Location loc = getBinderTargetLocation(player,hitHeight);
				
				// 同じbinderLoc にテレポートさせる
				session.interaction.teleport(loc);
				session.bookDisplay.teleport(loc);
				
				if(session.cardDisplay != null && session.cardDisplay.isValid())
					session.cardDisplay.teleport(loc);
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
	
	/**
	 * BinderCardListener から呼ばれる処理
	 * @param interaction
	 * @return
	 */
	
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
		Transformation cardTrans = this.cache.CardTrans;
		
		session.cardDisplay = player.getWorld().spawn(getBinderTargetLocation(player,hitHeight), ItemDisplay.class, entity -> {
			entity.setItemStack(displayItem);
			entity.setBillboard(Billboard.FIXED);
			entity.setTransformation(cardTrans);
		});
		player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 0.9f);
	}
	
	// クリックした座標を返すやつ
	public void onInteractBinder(PlayerInteractEntityEvent event) {
		// 手以外でクリックされたらキャンセル
		if(event.getHand() != EquipmentSlot.HAND) return;
		// クリックされた対象がInteractionでなければキャンセル
		if(!(event.getRightClicked() instanceof Interaction interaction)) return;
		
		Player player = event.getPlayer();
		// ここで自分のバインダーの Interaction かどうかのチェックを入れる
		
		// バインダーの中心座標と向き(Yaw / Pitch)を取得
		Location center = getBinderTargetLocation(player, hitHeight);
		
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
	
	// 指定した CustomModelData を持つアイテムを生成するヘルパー
	private ItemStack createBinderItem(int modelData) {
		ItemStack item = new ItemStack(Material.FEATHER);
		ItemMeta meta = item.getItemMeta();
		if(meta != null) {
			meta.setCustomModelData(modelData);
			item.setItemMeta(meta);
		}
		return item;
	}
	
	// カードを持っているか判定する
	private boolean isCard(ItemStack item) {
		// null または空気(素手)なら false、それ以外なら true
		return item != null && !item.getType().isAir();
	}
	
	// 座標計算ヘルパー
	public Location getInteractionLocation(Player player, Location binderLoc) {
		Location eye = player.getEyeLocation();
		Vector forward = eye.getDirection().normalize();
		return eye.clone()
				.add(forward.multiply(0.5))
				.subtract(0, 0.3, 0);
	}
	
	public Location getBinderTargetLocation(Player player, float hitHeight) {
	    Binder.Translation trans = cache.translation();

	    // 1. 基準を「目の位置」ではなく「足元（player.getLocation()）」にする
	    Location base = player.getLocation();

	    // 2. 上下の向き（Pitch）を完全に無視した「水平な前方向（forward）」を作る
	    Location horizontalLoc = base.clone();
	    horizontalLoc.setPitch(0.0f);

	    Vector forward = horizontalLoc.getDirection().normalize();
	    Vector right = new Vector(-forward.getZ(), 0, forward.getX()).normalize();

	    // 3. 足元の Y 座標を基準に、水平方向（前後・左右）と固定の高さ（trans.y）を足す
	    Location targetLoc = base.clone()
	            .add(right.multiply(trans.x))
	            .add(0, 1.4-trans.y, 0) // 目線(1.62から計算)
	            .add(forward.multiply(Math.abs(trans.z)));

	    // 4. Interaction 用の高さ調整
	    targetLoc.subtract(0, 0.3, 0);

	    // 5. 固定の傾き(30度)
	    targetLoc.setPitch(30.0f);

	    return targetLoc;
	}
}