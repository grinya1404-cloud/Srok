package com.example.srok;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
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

        gson = new GsonBuilder()
                .registerTypeAdapter(LocalDate.class, new TypeAdapter<LocalDate>() {
                    @Override
                    public void write(JsonWriter out, LocalDate value) throws IOException {
                        if (value == null) out.nullValue();
                        else out.value(value.toString());
                    }
                    @Override
                    public LocalDate read(JsonReader in) throws IOException {
                        if (in.peek() == JsonToken.NULL) {
                            in.nextNull();
                            return null;
                        }
                        return LocalDate.parse(in.nextString());
                    }
                })
                .create();
    }

    public void saveCards(List<Card> cards) {
        String json = gson.toJson(cards);
        prefs.edit().putString(KEY_CARDS, json).apply(); // или commit()
    }

    public List<Card> loadCards() {
        String json = prefs.getString(KEY_CARDS, null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<Card>>(){}.getType();
        List<Card> cards = gson.fromJson(json, type);
        
        // Безопасная проверка: если dismissedEvents == null, создаем пустой список
        if (cards != null) {
            for (Card c : cards) {
                if (c.dismissedEvents == null) c.dismissedEvents = new ArrayList<>();
                if (c.remindDays == null) c.remindDays = new ArrayList<>();
                if (c.photoPaths == null) c.photoPaths = new ArrayList<>();
            }
        }
        return cards != null ? cards : new ArrayList<>();
    }
}