package com.example.srok;

public class CardTypeConfig {
    public String id;
    public String displayName;
    public String colorHex;
    public boolean isSystem;

    // Пустой конструктор (ОБЯЗАТЕЛЕН для Gson, иначе восстановление из бэкапа сломается)
    public CardTypeConfig() {}

    public CardTypeConfig(String id, String displayName, String colorHex, boolean isSystem) {
        this.id = id;
        this.displayName = displayName;
        this.colorHex = colorHex;
        this.isSystem = isSystem;
    }
}