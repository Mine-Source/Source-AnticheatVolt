package com.sourcevolt.anticheatvolt.api.commands;

import java.util.HashMap;
import java.util.Locale;

import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.EventManager;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.others.CommandExecutionEvent;
import com.sourcevolt.anticheatvolt.api.events.others.TabExecutionEvent;
import com.sourcevolt.anticheatvolt.api.yaml.Configuration;
import com.sourcevolt.anticheatvolt.common.commands.KickCommand;
import com.sourcevolt.anticheatvolt.common.commands.LangCommand;
import com.sourcevolt.anticheatvolt.common.commands.ModCommand;
import com.sourcevolt.anticheatvolt.common.commands.NegativityCommand;
import com.sourcevolt.anticheatvolt.common.commands.NegativityTpCommand;
import com.sourcevolt.anticheatvolt.common.commands.ReportCommand;
import com.sourcevolt.anticheatvolt.common.commands.WarnCommand;
import com.sourcevolt.anticheatvolt.common.commands.ban.BanCommand;
import com.sourcevolt.anticheatvolt.common.commands.ban.UnbanCommand;
import com.sourcevolt.anticheatvolt.common.commands.chat.ClearChatCommand;
import com.sourcevolt.anticheatvolt.common.commands.chat.LockChatCommand;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.ban.BanManager;
import com.sourcevolt.anticheatvolt.universal.warn.WarnManager;

public class CommandManager implements Listeners {

	private final HashMap<String, CommandListeners> commands = new HashMap<>();
	private final HashMap<String, TabListeners> tabs = new HashMap<>();
	
	public CommandManager() {
		NegativityCommand negativity = new NegativityCommand();
		commands.put("negativity", negativity);
		commands.put("volt", negativity);
		tabs.put("negativity", negativity);
		tabs.put("volt", negativity);

		EventManager.registerEvent(new NegativityTpCommand());
		
		Configuration conf = Adapter.getAdapter().getConfig();
		if(conf.getBoolean("commands.kick", true)) {
			KickCommand kick = new KickCommand();
			commands.put("nkick", kick);
			tabs.put("nkick", kick);
		}
		if(conf.getBoolean("commands.lang", true)) {
			LangCommand lang = new LangCommand();
			commands.put("nlang", lang);
			tabs.put("nlang", lang);
		}
		if(conf.getBoolean("commands.mod", true)) {
			commands.put("nmod", new ModCommand());
		}
		if(conf.getBoolean("commands.report", true)) {
			ReportCommand report = new ReportCommand();
			commands.put("nreport", report);
			tabs.put("nreport", report);
		}
		if(conf.getBoolean("commands.chat.clear", true)) {
			ClearChatCommand clearchat = new ClearChatCommand();
			commands.put("nclearchat", clearchat);
		}
		if(conf.getBoolean("commands.chat.lock", true)) {
			LockChatCommand lockchat = new LockChatCommand();
			commands.put("nlockchat", lockchat);
			EventManager.registerEvent(lockchat);
		}
		
		conf = BanManager.getBanConfig();
		if(conf.getBoolean("commands.ban", false)) {
			BanCommand ban = new BanCommand();
			commands.put("nban", ban);
			tabs.put("nban", ban);
		}
		if(conf.getBoolean("commands.unban", false)) {
			UnbanCommand unban = new UnbanCommand();
			commands.put("nunban", unban);
			tabs.put("nunban", unban);
		}
		
		conf = WarnManager.getWarnConfig();
		if(conf.getBoolean("commands.warn", false)) {
			WarnCommand unban = new WarnCommand();
			commands.put("nwarn", unban);
			tabs.put("nwarn", unban);
		}
	}
	
	@EventListener
	public void onCommand(CommandExecutionEvent e) {
		CommandListeners cmd = commands.get(e.getCommand().toLowerCase(Locale.ROOT));
		if(cmd != null) {
			e.setManagedByNegativity(true);
			e.setGoodResult(cmd.onCommand(e.getSender(), e.getArgument(), e.getPrefix()));
		}
	}
	
	@EventListener
	public void onTab(TabExecutionEvent e) {
		TabListeners cmd = tabs.get(e.getCommand().toLowerCase(Locale.ROOT));
		if(cmd != null)
			e.setTabContent(cmd.onTabComplete(e.getSender(), e.getArgument(), e.getPrefix()));
	}
	
}
