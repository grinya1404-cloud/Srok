package com.example.srok.data.model;

import java.time.LocalDate;

public class Card {
    public long id;
    public String title;
    public CardType type;
    public LocalDate expiryDate;
    public String note;

    public Card(long id, String title, CardType type, LocalDate expiryDate, String note) {
        this.id = id;
        this.title = title;
        this.type = type;
        this.expiryDate = expiryDate;
        this.note = note;
    }
}