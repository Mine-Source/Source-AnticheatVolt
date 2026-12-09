package com.sourcevolt.anticheatvolt.universal.setBack.processor;

import java.util.Locale;

import com.sourcevolt.anticheatvolt.api.GameMode;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.location.Vector;
import com.sourcevolt.anticheatvolt.universal.setBack.SetBackEntry;
import com.sourcevolt.anticheatvolt.universal.setBack.SetBackProcessor;

public class ValueEditorProcessor implements SetBackProcessor {

	private ValueEditorAction valueEditor;
	private Object obj;
	
	public ValueEditorProcessor(SetBackEntry entry) {
		valueEditor = ValueEditorAction.valueOf(entry.getKey().toUpperCase(Locale.ROOT));
		switch (valueEditor) {
		case DAMAGE:
			obj = Double.parseDouble(entry.getValue());
			break;
		case GAMEMODE:
			obj = GameMode.get(entry.getValue());
			break;
		case VELOCITY:
			String[] data = entry.getValue().split(",");
			obj = new Vector(Double.parseDouble(data[0]), Double.parseDouble(data[1]), Double.parseDouble(data[2]));
			break;
		}
	}
	
	@Override
	public String getName() {
		return "value_editor";
	}
	
	@Override
	public void perform(Player p) {
		switch (valueEditor) {
		case DAMAGE:
			p.damage((double) obj);
			break;
		case GAMEMODE:
			p.setGameMode((GameMode) obj);
			break;
		case VELOCITY:
			p.setVelocity((Vector) obj);
			break;
		}
	}
	
	public enum ValueEditorAction {
		
		DAMAGE,
		GAMEMODE,
		VELOCITY
	
	}
}
