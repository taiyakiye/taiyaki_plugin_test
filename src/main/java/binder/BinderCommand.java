package binder;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class BinderCommand implements CommandExecutor{
	private final BinderManager binderManager;
	
	public BinderCommand(BinderManager binderManager) {
		this.binderManager = binderManager;
	}
	
	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if(!(sender instanceof Player player)) return true;
	
		// 召喚・消去をManagerに任せる
		binderManager.toggleBinder(player);
		return true;
	}
}