package com.example.srok;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.srok.databinding.ActivityMainBinding;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

  private ActivityMainBinding b;
  private CardAdapter adapter;
  private List<Card> allCards = new ArrayList<>();
  private String currentFilterId = null;
  private String currentSearchQuery = "";

  private CardStorage storage;
  private TypeManager typeManager;

  private static final int REQUEST_ADD_CARD = 100;
  private static final int REQUEST_DETAIL_CARD = 200;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    b = ActivityMainBinding.inflate(getLayoutInflater());
    setContentView(b.getRoot());
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (checkSelfPermission(
          android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        requestPermissions(new String[] { android.Manifest.permission.POST_NOTIFICATIONS }, 101);
      }
    }
    typeManager = new TypeManager(this);
    storage = new CardStorage(this);

    b.toolbar.setNavigationOnClickListener(v -> b.drawerLayout.openDrawer(GravityCompat.START));

    // ПЕРЕДАЕМ remindDays В DetailActivity
    adapter = new CardAdapter(card -> {
      Intent intent = new Intent(MainActivity.this, DetailActivity.class);
      intent.putExtra("id", card.id);
      intent.putExtra("title", card.title);
      intent.putExtra("typeId", card.typeId);
      intent.putExtra("date", card.expiryDate.toString());
      intent.putExtra("note", card.note);
      intent.putStringArrayListExtra("photoPaths", new ArrayList<>(card.photoPaths));
      intent.putExtra("noReminder", card.noReminder);
      // intent.putIntegerArrayListExtra("remindDays", new ArrayList<>(card.remindDays)); // <-- ДОБАВЛЕНО
      // Безопасная передача remindDays
      if (card.remindDays != null) {
        intent.putIntegerArrayListExtra("remindDays", new ArrayList<>(card.remindDays));
      } else {
        intent.putIntegerArrayListExtra("remindDays", new ArrayList<>());
      }
      startActivityForResult(intent, REQUEST_DETAIL_CARD);
    }, typeManager);

    b.recyclerView.setLayoutManager(new LinearLayoutManager(this));
    b.recyclerView.setAdapter(adapter);

    b.etSearch.addTextChangedListener(new android.text.TextWatcher() {
      @Override
      public void beforeTextChanged(CharSequence s, int start, int count, int after) {
      }

      @Override
      public void onTextChanged(CharSequence s, int start, int before, int count) {
        currentSearchQuery = s.toString().trim().toLowerCase();
        applyFilter();
      }

      @Override
      public void afterTextChanged(android.text.Editable s) {
      }
    });

    b.fabAdd.setOnClickListener(v -> {
      Intent intent = new Intent(MainActivity.this, AddCardActivity.class);
      startActivityForResult(intent, REQUEST_ADD_CARD);
    });

    b.navAll.setOnClickListener(v -> {
      currentFilterId = null;
      applyFilter();
      closeDrawer();
    });
    b.navSettings.setOnClickListener(v -> {
      startActivity(new Intent(MainActivity.this, SettingsActivity.class));
      closeDrawer();
    });

    allCards = storage.loadCards();
    if (allCards.isEmpty()) {
      loadMockData();
    }

    rebuildDrawer();
    applyFilter();
  }

  private void rebuildDrawer() {
    LinearLayout container = findViewById(R.id.llDynamicTypes);
    container.removeAllViews();

    List<CardTypeConfig> types = typeManager.getTypes();
    for (CardTypeConfig type : types) {
      TextView tv = new TextView(this);
      tv.setText(type.displayName);
      tv.setTextSize(16f);
      tv.setPadding(48, 40, 48, 40);

      // Используем наш новый утилитный класс
      ThemeUtils.applyThemeTextColor(this, tv);

      tv.setOnClickListener(v -> {
        currentFilterId = type.id;
        applyFilter();
        closeDrawer();
        checkEmptyType();
      });

      container.addView(tv);
    }
  }

  private void closeDrawer() {
    b.drawerLayout.closeDrawer(GravityCompat.START);
  }

  // Возвращает самую раннюю дату из всех напоминаний и срока истечения
  private LocalDate getEffectiveDate(Card card) {
    LocalDate earliest = card.expiryDate;

    // Если стоит галочка "Не напоминать", напоминания не учитываем
    if (card.noReminder) {
      return earliest;
    }

    if (card.remindDays != null && !card.remindDays.isEmpty()) {
      for (int days : card.remindDays) {
        LocalDate reminderDate = card.expiryDate.minusDays(days);
        // Если дата напоминания раньше, чем текущая "самая ранняя", обновляем
        if (reminderDate.isBefore(earliest)) {
          earliest = reminderDate;
        }
      }
    }
    return earliest;
  }

  private void applyFilter() {
    List<Card> filtered = new ArrayList<>();
    for (Card c : allCards) {
      boolean matchesType = (currentFilterId == null || c.typeId.equals(currentFilterId));
      boolean matchesSearch = true;
      if (!currentSearchQuery.isEmpty()) {
        String title = c.title != null ? c.title.toLowerCase() : "";
        String note = c.note != null ? c.note.toLowerCase() : "";
        matchesSearch = title.contains(currentSearchQuery) || note.contains(currentSearchQuery);
      }
      if (matchesType && matchesSearch) {
        filtered.add(c);
      }
    }

    // filtered.sort((a, b) -> a.expiryDate.compareTo(b.expiryDate));
    // Сортировка по ближайшему событию (напоминание или срок)
    filtered.sort((a, b) -> {
      LocalDate dateA = getEffectiveDate(a);
      LocalDate dateB = getEffectiveDate(b);
      return dateA.compareTo(dateB);
    });
    // adapter.submit(filtered);
    adapter.updateData(filtered);

    int attention = 0;
    for (Card c : filtered) {
      if (StatusUtils.getStatus(c.expiryDate) != StatusUtils.Status.GREEN)
        attention++;
    }

    if (currentFilterId == null) {
      b.toolbar.setTitle("Срок");
    } else {
      CardTypeConfig cfg = typeManager.getTypeById(currentFilterId);
      b.toolbar.setTitle(cfg.displayName);
    }

    // Упрощенный текст для тулбара
    if (attention == 0) {
      b.tvSummary.setText("Всё ок");
    } else {
      // b.tvSummary.setText("⚠️ " + attention);
      b.tvSummary.setText(attention + " требуют внимания");
    }
  }

  private void checkEmptyType() {
    if (currentFilterId == null)
      return;
    CardTypeConfig config = typeManager.getTypeById(currentFilterId);
    if (config.isSystem)
      return;

    int count = 0;
    for (Card c : allCards) {
      if (c.typeId.equals(currentFilterId))
        count++;
    }

    if (count == 0) {
      new AlertDialog.Builder(this).setTitle("Пустой тип")
          .setMessage(
              "В разделе \"" + config.displayName + "\" пока нет карточек. Удалить этот тип?")
          .setPositiveButton("Удалить", (dialog, which) -> {
            typeManager.deleteType(currentFilterId);
            currentFilterId = null;
            rebuildDrawer();
            applyFilter();
          }).setNegativeButton("Оставить", null).show();
    }
  }

  private void loadMockData() {
    LocalDate today = LocalDate.now();
    allCards.add(new Card(1, "ОСАГО", "insurance", today.plusDays(4), "", new ArrayList<>()));
    allCards.add(new Card(2, "Xiaomi 14", "warranty", today.plusDays(21), "аккумулятор 6 мес",
        new ArrayList<>()));
    allCards.add(new Card(3, "Паспорт РФ", "document", today.plusDays(60), "", new ArrayList<>()));
    storage.saveCards(allCards);
  }

  @Override
  protected void onResume() {
    super.onResume();
    allCards = storage.loadCards();
    rebuildDrawer();
    applyFilter();
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);

    // === ДОБАВЛЕНИЕ КАРТОЧКИ ===
    if (requestCode == REQUEST_ADD_CARD && resultCode == RESULT_OK && data != null) {
      String title = data.getStringExtra("title");
      String typeId = data.getStringExtra("typeId");
      String typeName = data.getStringExtra("typeName");
      String typeColor = data.getStringExtra("typeColor");
      String dateStr = data.getStringExtra("date");
      String note = data.getStringExtra("note");
      ArrayList<String> photoPaths = data.getStringArrayListExtra("photoPaths");
      ArrayList<Integer> remindDays = data.getIntegerArrayListExtra("remindDays");
      boolean noReminder = data.getBooleanExtra("noReminder", false); // <-- ПОЛУЧАЕМ ФЛАГ

      List<CardTypeConfig> existingTypes = typeManager.getTypes();
      boolean typeExists = false;
      for (CardTypeConfig t : existingTypes) {
        if (t.id.equals(typeId)) {
          typeExists = true;
          break;
        }
      }
      if (!typeExists && typeName != null) {
        typeManager.saveSpecificType(typeId, typeName, typeColor);
      }

      Card newCard = new Card(System.currentTimeMillis(), title, typeId, LocalDate.parse(dateStr),
          note, photoPaths);
      if (remindDays != null) {
        newCard.remindDays = remindDays;
      }
      newCard.noReminder = noReminder; // <-- ПРИСВАИВАЕМ ФЛАГ

      allCards.add(newCard);
      storage.saveCards(allCards);

      // Ставим будильники ТОЛЬКО если не стоит галочка "Не напоминать"
      if (!newCard.noReminder) {
        ReminderScheduler.scheduleAll(this, newCard);
      }

      rebuildDrawer();
      applyFilter();
    }

    // === РЕДАКТИРОВАНИЕ ИЛИ УДАЛЕНИЕ ===
    if (requestCode == REQUEST_DETAIL_CARD && resultCode == RESULT_OK && data != null) {
      long id = data.getLongExtra("id", 0);
      boolean isDeleted = data.getBooleanExtra("isDeleted", false);

      if (isDeleted) {
        String deletedTypeId = null;
        for (int i = 0; i < allCards.size(); i++) {
          if (allCards.get(i).id == id) {
            deletedTypeId = allCards.get(i).typeId;

            // 1. ОТМЕНЯЕМ БУДИЛЬНИКИ
            ReminderScheduler.cancelAll(this, allCards.get(i));

            // 2. Удаляем фото
            List<String> photosToDelete = allCards.get(i).photoPaths;
            if (photosToDelete != null) {
              for (String path : photosToDelete) {
                File f = new File(path);
                if (f.exists())
                  f.delete();
              }
            }

            // 3. Удаляем карточку из списка
            allCards.remove(i);
            break;
          }
        }
        storage.saveCards(allCards);
      } else {
        String newDateStr = data.getStringExtra("date");
        LocalDate newDate = LocalDate.parse(newDateStr);
        ArrayList<String> updatedPhotoPaths = data.getStringArrayListExtra("photoPaths");
        String newTitle = data.getStringExtra("title");
        String newNote = data.getStringExtra("note");
        String newTypeId = data.getStringExtra("typeId");
        String newTypeName = data.getStringExtra("typeName");
        String newTypeColor = data.getStringExtra("typeColor");
        ArrayList<Integer> updatedRemindDays = data.getIntegerArrayListExtra("remindDays");
        boolean updatedNoReminder = data.getBooleanExtra("noReminder", false); // <-- ПОЛУЧАЕМ ФЛАГ

        if (newTypeName != null) {
          List<CardTypeConfig> existingTypes = typeManager.getTypes();
          boolean typeExists = false;
          for (CardTypeConfig t : existingTypes) {
            if (t.id.equals(newTypeId)) {
              typeExists = true;
              break;
            }
          }
          if (!typeExists) {
            typeManager.saveSpecificType(newTypeId, newTypeName, newTypeColor);
            rebuildDrawer();
          }
        }

        for (Card c : allCards) {
          if (c.id == id) {
            // 1. ОТМЕНЯЕМ СТАРЫЕ БУДИЛЬНИКИ
            ReminderScheduler.cancelAll(this, c);

            // 2. ОБНОВЛЯЕМ ДАННЫЕ
            c.title = newTitle;
            c.note = newNote;
            c.typeId = newTypeId;
            c.expiryDate = newDate;
            if (updatedPhotoPaths != null)
              c.photoPaths = updatedPhotoPaths;
            if (updatedRemindDays != null)
              c.remindDays = updatedRemindDays;
            c.noReminder = updatedNoReminder; // <-- ПРИСВАИВАЕМ ФЛАГ

            // 3. СТАВИМ НОВЫЕ БУДИЛЬНИКИ ТОЛЬКО ЕСЛИ НЕ ОТКЛЮЧЕНО
            if (!c.noReminder) {
              ReminderScheduler.scheduleAll(this, c);
            }
            break;
          }
        }
        storage.saveCards(allCards);
      }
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