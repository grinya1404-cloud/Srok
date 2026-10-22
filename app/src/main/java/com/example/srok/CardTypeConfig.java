package com.example.srok;

public class CardTypeConfig {
  public String id; // "warranty", "credit" и т.д.
  public String displayName; // "Гарантия", "Кредит"
  public String colorHex; // "#E53935"
  public boolean isSystem; // true для встроенных (Гарантия, Документ, Страховка)

  public CardTypeConfig() {
  }

  public CardTypeConfig(String id, String displayName, String colorHex, boolean isSystem) {
    this.id = id;
    this.displayName = displayName;
    this.colorHex = colorHex;
    this.isSystem = isSystem;
  }
}