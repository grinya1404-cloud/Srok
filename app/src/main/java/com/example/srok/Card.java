package com.example.srok;

import java.time.LocalDate;

public class Card {
    public long id;
    public String title;
    public CardType type;
    public LocalDate expiryDate;
    public String note;
    public String photoPath; // <-- НОВОЕ ПОЛЕ

    public Card(long id, String title, CardType type, LocalDate expiryDate, String note, String photoPath) {
        this.id = id;
        this.title = title;
        this.type = type;
        this.expiryDate = expiryDate;
        this.note = note;
        this.photoPath = photoPath;
    }
}