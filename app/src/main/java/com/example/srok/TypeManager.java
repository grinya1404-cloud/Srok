package com.example.srok;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class TypeManager {
  private static final String PREF_NAME = "srok_types";
  private static final String KEY_TYPES = "types_list";
  private final SharedPreferences prefs;
  private final Gson gson = new Gson();

  // Палитра для автоцветов
  private static final String[] COLORS = { "#FF5252", // Ярко-красный
      "#FF4081", // Розовый
      "#E040FB", // Пурпурный
      "#7C4DFF", // Глубокий фиолетовый
      "#536DFE", // Индиго
      "#448AFF", // Синий
      "#40C4FF", // Голубой
      "#18FFFF", // Циан
      "#64FFDA", // Бирюзовый
      "#69F0AE", // Зелёный
      "#FFD740", // Янтарный
      "#FFAB40" // Оранжевый
  };

  public TypeManager(Context context) {
    prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
  }

  public List<CardTypeConfig> getTypes() {
    String json = prefs.getString(KEY_TYPES, null);
    if (json == null) {
      // Первый запуск: создаем базовые типы
      List<CardTypeConfig> defaultTypes = new ArrayList<>();
      defaultTypes.add(new CardTypeConfig("warranty", "Гарантии", "#F9A825", true));
      defaultTypes.add(new CardTypeConfig("document", "Документы", "#43A047", true));
      // defaultTypes.add(new CardTypeConfig("insurance", "Страховки", "#E53935", true));
      defaultTypes.add(new CardTypeConfig("credit", "Кредиты", "#E53935", true));
      saveTypes(defaultTypes);
      return defaultTypes;
    }
    Type type = new TypeToken<List<CardTypeConfig>>() {
    }.getType();
    return gson.fromJson(json, type);
  }

  public void saveTypes(List<CardTypeConfig> types) {
    prefs.edit().putString(KEY_TYPES, gson.toJson(types)).apply();
  }

  public void addCustomType(String displayName) {
    List<CardTypeConfig> types = getTypes();

    // Генерируем ID (например, "custom_1716200000")
    String newId = "custom_" + System.currentTimeMillis();

    // Берем цвет по кругу
    String color = COLORS[types.size() % COLORS.length];

    types.add(new CardTypeConfig(newId, displayName, color, false));
    saveTypes(types);
  }

  // Создает тип "на лету", но не сохраняет его в память
  public CardTypeConfig createTemporaryType(String displayName) {
    String newId = "custom_" + System.currentTimeMillis();

    // Берем цвет по кругу (используем текущее количество сохраненных типов)
    int size = getTypes().size();
    String color = COLORS[size % COLORS.length];

    return new CardTypeConfig(newId, displayName, color, false);
  }

  // Сохраняет тип с конкретным ID (для новых типов, созданных в AddCardActivity)
  public void saveSpecificType(String id, String name, String color) {
    List<CardTypeConfig> types = getTypes();
    // Проверяем, нет ли уже такого
    for (CardTypeConfig t : types) {
      if (t.id.equals(id))
        return;
    }
    types.add(new CardTypeConfig(id, name, color, false));
    saveTypes(types);
  }

  public void deleteType(String id) {
    List<CardTypeConfig> types = getTypes();
    for (int i = 0; i < types.size(); i++) {
      if (types.get(i).id.equals(id) && !types.get(i).isSystem) {
        types.remove(i);
        break;
      }
    }
    saveTypes(types);
  }

  // Вспомогательный метод: получить тип по ID
  public CardTypeConfig getTypeById(String id) {
    for (CardTypeConfig t : getTypes()) {
      if (t.id.equals(id))
        return t;
    }
    // Если тип не найден (например, удалили), возвращаем дефолтный
    return new CardTypeConfig(id, "Неизвестно", "#9E9E9E", true);
  }
}