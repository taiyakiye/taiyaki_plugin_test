package com.github.taiyaki.stealpingplugin.entities;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public class Card{
	public double scale = 1.0;
	
	// ファイルが存在しない場合に、初期化の card.json　を作成するメソッド
	public static Binder createDefault(File file) throws IOException{
		File parent = file.getParentFile();
		if(parent != null && !parent.exists()) {
			parent.mkdirs();
		}
		
		Binder defaultBinder = new Binder();
		Gson gson = new GsonBuilder().setPrettyPrinting().create();
		
		try(FileWriter writer = new FileWriter(file, StandardCharsets.UTF_8)){
			gson.toJson(defaultBinder, writer);
		}
		
		return defaultBinder;
	}
}