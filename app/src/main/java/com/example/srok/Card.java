package com.example.srok;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Card {
    public long id;
    public String title;
    public CardType type;
    public LocalDate expiryDate;
    public String note;
    public List<String> photoPaths;

    public Card(long id, String title, CardType type, LocalDate expiryDate, String note, List<String> photoPaths) {
        this.id = id;
        this.title = title;
        this.type = type;
        this.expiryDate = expiryDate;
        this.note = note;
        this.photoPaths = photoPaths != null ? photoPaths : new ArrayList<>();
    }
}