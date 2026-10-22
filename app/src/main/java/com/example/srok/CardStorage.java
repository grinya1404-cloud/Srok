package com.example.srok;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.lang.reflect.Type;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class CardStorage {
    private static final String PREF_NAME = "srok_prefs";
    private static final String KEY_CARDS = "cards_list";
    private final SharedPreferences prefs;
    private final Gson gson;

    public CardStorage(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        
        // Создаем Gson с адаптером для LocalDate
        gson = new GsonBuilder()
                .registerTypeAdapter(LocalDate.class, new TypeAdapter<LocalDate>() {
                    @Override
                    public void write(JsonWriter out, LocalDate value) throws IOException {
                        if (value == null) {
                            out.nullValue();
                        } else {
                            out.value(value.toString()); // Сохраняем как "2026-10-22"
                        }
                    }

                    @Override
                    public LocalDate read(JsonReader in) throws IOException {
                        if (in.peek() == com.google.gson.stream.JsonToken.NULL) {
                            in.nextNull();
                            return null;
                        }
                        String dateStr = in.nextString();
                        return LocalDate.parse(dateStr); // Читаем обратно
                    }
                })
                .create();
    }

    // Сохранить список
    public void saveCards(List<Card> cards) {
        String json = gson.toJson(cards);
        prefs.edit().putString(KEY_CARDS, json).apply();
    }

    // Загрузить список
    public List<Card> loadCards() {
        String json = prefs.getString(KEY_CARDS, null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<Card>>(){}.getType();
        return gson.fromJson(json, type);
    }
}