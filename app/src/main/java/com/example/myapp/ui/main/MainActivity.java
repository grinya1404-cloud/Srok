package com.example.srok.ui.main;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.srok.R;
import com.example.srok.data.model.Card;
import com.example.srok.data.model.CardType;
import com.example.srok.databinding.ActivityMainBinding;
import com.example.srok.utils.StatusUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding b;
    private CardAdapter adapter;
    private List<Card> allCards = new ArrayList<>();
    private CardType filter = null; // null = показать всё

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        setSupportActionBar(b.toolbar);
        b.toolbar.setNavigationOnClickListener(v ->
                b.drawerLayout.openDrawer(GravityCompat.START));

        adapter = new CardAdapter(card ->
                Toast.makeText(this, card.title + " → карточка (позже)",
                        Toast.LENGTH_SHORT).show());

        b.recyclerView.setLayoutManager(new LinearLayoutManager(this));
        b.recyclerView.setAdapter(adapter);

        b.fabAdd.setOnClickListener(v ->
                Toast.makeText(this, "Экран добавления (позже)",
                        Toast.LENGTH_SHORT).show());

        setupDrawer();
        loadMockData();
        applyFilter();
    }

    private void setupDrawer() {
        b.navAll.setOnClickListener(v -> { filter = null; applyFilter(); closeDrawer(); });
        b.navWarranty.setOnClickListener(v -> { filter = CardType.WARRANTY; applyFilter(); closeDrawer(); });
        b.navDocument.setOnClickListener(v -> { filter = CardType.DOCUMENT; applyFilter(); closeDrawer(); });
        b.navInsurance.setOnClickListener(v -> { filter = CardType.INSURANCE; applyFilter(); closeDrawer(); });
        b.navSettings.setOnClickListener(v -> {
            Toast.makeText(this, "Настройки (позже)", Toast.LENGTH_SHORT).show();
            closeDrawer();
        });
    }

    private void closeDrawer() {
        b.drawerLayout.closeDrawer(GravityCompat.START);
    }

    private void applyFilter() {
        List<Card> filtered = new ArrayList<>();
        for (Card c : allCards) {
            if (filter == null || c.type == filter) filtered.add(c);
        }
        // Сортировка по близости срока
        filtered.sort((a, b) -> a.expiryDate.compareTo(b.expiryDate));
        adapter.submit(filtered);

        int attention = 0;
        for (Card c : filtered) {
            if (StatusUtils.getStatus(c.expiryDate) != StatusUtils.Status.GREEN) attention++;
        }
        b.tvSummary.setText(attention == 0
                ? "Все сроки в порядке"
                : attention + " требуют внимания");

        b.toolbar.setTitle(filter == null ? "Срок" : titleFor(filter));
    }

    private String titleFor(CardType t) {
        switch (t) {
            case WARRANTY:  return "Гарантии";
            case DOCUMENT:  return "Документы";
            default:        return "Страховки";
        }
    }

    private void loadMockData() {
        LocalDate today = LocalDate.now();
        allCards.add(new Card(1, "ОСАГО", CardType.INSURANCE, today.plusDays(4), ""));
        allCards.add(new Card(2, "Xiaomi 14", CardType.WARRANTY, today.plusDays(21), "аккумулятор 6 мес"));
        allCards.add(new Card(3, "Паспорт РФ", CardType.DOCUMENT, today.plusDays(60), ""));
        allCards.add(new Card(4, "Холодильник Bosch", CardType.WARRANTY, today.plusMonths(11), ""));
        allCards.add(new Card(5, "Загранпаспорт", CardType.DOCUMENT, today.plusYears(2), ""));
        allCards.add(new Card(6, "Страховка квартиры", CardType.INSURANCE, today.plusDays(-2), "просрочена"));
    }

    @Override
    public void onBackPressed() {
        if (b.drawerLayout.isDrawerOpen(GravityCompat.START)) {
            b.drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }
}