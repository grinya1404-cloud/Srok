package com.example.srok;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.srok.databinding.ActivityMainBinding;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

  private ActivityMainBinding b;
  private CardAdapter adapter;
  private List<Card> allCards = new ArrayList<>();
  private CardType filter = null;

  // Наше хранилище
  private CardStorage storage;

  private static final int REQUEST_DETAIL_CARD = 200;

  private static final int REQUEST_ADD_CARD = 100;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    b = ActivityMainBinding.inflate(getLayoutInflater());
    setContentView(b.getRoot());

    // Убрали setSupportActionBar, так как тулбар теперь сам по себе
    b.toolbar.setNavigationOnClickListener(v -> b.drawerLayout.openDrawer(GravityCompat.START));

    adapter = new CardAdapter(card -> {
      Intent intent = new Intent(MainActivity.this, DetailActivity.class);
      intent.putExtra("id", card.id);
      intent.putExtra("title", card.title);
      intent.putExtra("type", card.type.name());
      intent.putExtra("date", card.expiryDate.toString());
      intent.putExtra("note", card.note);
      intent.putExtra("photoPath", card.photoPath); // <-- ДОБАВИТЬ СЮДА
      startActivityForResult(intent, REQUEST_DETAIL_CARD);
    });

    b.recyclerView.setLayoutManager(new LinearLayoutManager(this));
    b.recyclerView.setAdapter(adapter);

    // Открытие экрана добавления
    b.fabAdd.setOnClickListener(v -> {
      Intent intent = new Intent(MainActivity.this, AddCardActivity.class);
      startActivityForResult(intent, REQUEST_ADD_CARD);
    });

    setupDrawer();

    // Инициализация хранилища и загрузка данных
    storage = new CardStorage(this);
    allCards = storage.loadCards();

    // Если список пуст (первый запуск), добавляем тестовые данные
    if (allCards.isEmpty()) {
      loadMockData();
      storage.saveCards(allCards); // Сохраняем их сразу, чтобы не добавлялись каждый раз
    }

    applyFilter();
  }

  private void setupDrawer() {
    b.navAll.setOnClickListener(v -> {
      filter = null;
      applyFilter();
      closeDrawer();
    });
    b.navWarranty.setOnClickListener(v -> {
      filter = CardType.WARRANTY;
      applyFilter();
      closeDrawer();
    });
    b.navDocument.setOnClickListener(v -> {
      filter = CardType.DOCUMENT;
      applyFilter();
      closeDrawer();
    });
    b.navInsurance.setOnClickListener(v -> {
      filter = CardType.INSURANCE;
      applyFilter();
      closeDrawer();
    });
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
      if (filter == null || c.type == filter)
        filtered.add(c);
    }
    // Сортировка по близости срока
    filtered.sort((a, b) -> a.expiryDate.compareTo(b.expiryDate));
    adapter.submit(filtered);

    int attention = 0;
    for (Card c : filtered) {
      if (StatusUtils.getStatus(c.expiryDate) != StatusUtils.Status.GREEN)
        attention++;
    }
    b.tvSummary.setText(attention == 0 ? "Все сроки в порядке" : attention + " требуют внимания");

    // Показываем заголовок только для конкретных фильтров
    if (filter != null) {
      b.toolbar.setTitle(titleFor(filter));
    } else {
      b.toolbar.setTitle("Срок"); // Или "" если хотите совсем убрать
    }
  }

  private String titleFor(CardType t) {
    switch (t) {
      case WARRANTY:
        return "Гарантии";
      case DOCUMENT:
        return "Документы";
      default:
        return "Страховки";
    }
  }

  private void loadMockData() {
    LocalDate today = LocalDate.now();
    allCards.add(new Card(1, "ОСАГО", CardType.INSURANCE, today.plusDays(4), "", null));
    allCards.add(new Card(2, "Xiaomi 14", CardType.WARRANTY, today.plusDays(21), "аккумулятор 6 мес", null));
    allCards.add(new Card(3, "Паспорт РФ", CardType.DOCUMENT, today.plusDays(60), "", null));
    allCards.add(new Card(4, "Холодильник Bosch", CardType.WARRANTY, today.plusMonths(11), "", null));
    allCards.add(new Card(5, "Загранпаспорт", CardType.DOCUMENT, today.plusYears(2), "", null));
    allCards.add(new Card(6, "Страховка квартиры", CardType.INSURANCE, today.plusDays(-2), "просрочена", null));
}

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);

    // 1. Обработка добавления НОВОЙ карточки (у вас уже есть)
    if (requestCode == REQUEST_ADD_CARD && resultCode == RESULT_OK && data != null) {
      String title = data.getStringExtra("title");
      String typeStr = data.getStringExtra("type");
      String dateStr = data.getStringExtra("date");
      String note = data.getStringExtra("note");
      String photoPath = data.getStringExtra("photoPath");
      CardType type = CardType.valueOf(typeStr);
      LocalDate date = LocalDate.parse(dateStr);

      // Добавляем карточку
      // allCards.add(new Card(System.currentTimeMillis(), title, type, date, note));
      allCards.add(new Card(System.currentTimeMillis(), title, type, date, note, photoPath));
      // СОХРАНЯЕМ В ПАМЯТЬ
      storage.saveCards(allCards);

      // Обновляем экран
      applyFilter();
    }

    // 2. Обработка возврата с экрана ДЕТАЛИ (удаление или продление)
    if (requestCode == REQUEST_DETAIL_CARD && resultCode == RESULT_OK && data != null) {
      long id = data.getLongExtra("id", 0);
      boolean isDeleted = data.getBooleanExtra("isDeleted", false);

      if (isDeleted) {
        // Если нажали "Удалить" — удаляем из списка
        for (int i = 0; i < allCards.size(); i++) {
          if (allCards.get(i).id == id) {
            allCards.remove(i);
            break;
          }
        }
      } else {
        // Если нажали "Продлить" — обновляем дату
        String newDateStr = data.getStringExtra("date");
        String updatedPhoto = data.getStringExtra("photoPath"); // <-- ДОБАВИТЬ
        LocalDate newDate = LocalDate.parse(newDateStr);
        for (Card c : allCards) {
          if (c.id == id) {
            c.expiryDate = newDate;
            c.photoPath = updatedPhoto; // <-- ДОБАВИТЬ
            break;
          }
        }
      }

      // Сохраняем изменения (удаление или новую дату) в память
      storage.saveCards(allCards);

      // Обновляем экран
      applyFilter();
    }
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