package com.sourcevolt.anticheatvolt.universal.detections.keys;

import java.nio.file.Path;
import java.util.Locale;

import com.sourcevolt.anticheatvolt.api.IKey;
import com.sourcevolt.anticheatvolt.universal.Version;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.detections.Special;

public interface IDetectionKey<T extends IDetectionKey<T>> extends IKey<T> {

	public Path getFolder();
	
	public String getPathBundle();
	
	public String getKey();
	
	public Version getMinVersion();
	
	public default String getLowerKey() {
		return getKey().toLowerCase(Locale.ROOT);
	}
	
	public default String getName() {
		if(this instanceof CheatKeys)
			return Cheat.forKey((CheatKeys) this).getName();
		if(this instanceof SpecialKeys)
			return Special.forKey((SpecialKeys) this).getName();
		return getLowerKey();
	}
}
