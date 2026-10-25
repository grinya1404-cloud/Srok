package com.example.srok;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.srok.databinding.ActivityMainBinding;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.io.File;

public class MainActivity extends AppCompatActivity {

  private ActivityMainBinding b;
  private CardAdapter adapter;
  private List<Card> allCards = new ArrayList<>();
  private String currentFilterId = null; // null = показываем всё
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

    typeManager = new TypeManager(this);
    storage = new CardStorage(this);

    b.toolbar.setNavigationOnClickListener(v -> b.drawerLayout.openDrawer(GravityCompat.START));

    adapter = new CardAdapter(card -> {
      Intent intent = new Intent(MainActivity.this, DetailActivity.class);
      intent.putExtra("id", card.id);
      intent.putExtra("title", card.title);
      intent.putExtra("typeId", card.typeId);
      intent.putExtra("date", card.expiryDate.toString());
      intent.putExtra("note", card.note);
      intent.putStringArrayListExtra("photoPaths", new ArrayList<>(card.photoPaths));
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

      // Берем цвет из темы (AppCompat)
      android.util.TypedValue typedValue = new android.util.TypedValue();
      getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, typedValue, true);
      // Вместо colorPrimary лучше взять textColorPrimary, но через AppCompat
      getTheme().resolveAttribute(android.R.attr.textColorPrimary, typedValue, true);

      // Если вдруг вернулся 0 (ресурс не найден) - ставим дефолтный
      if (typedValue.resourceId != 0) {
        tv.setTextColor(
            androidx.core.content.ContextCompat.getColorStateList(this, typedValue.resourceId));
      } else {
        tv.setTextColor(typedValue.data);
      }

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

  private void applyFilter() {
    List<Card> filtered = new ArrayList<>();
    for (Card c : allCards) {
      // 1. Проверка на соответствие выбранному типу
      boolean matchesType = (currentFilterId == null || c.typeId.equals(currentFilterId));

      // 2. Проверка на поиск (по названию или заметке)
      boolean matchesSearch = true;
      if (!currentSearchQuery.isEmpty()) {
        String title = c.title != null ? c.title.toLowerCase() : "";
        String note = c.note != null ? c.note.toLowerCase() : "";
        matchesSearch = title.contains(currentSearchQuery) || note.contains(currentSearchQuery);
      }

      // Если оба условия выполнены — добавляем
      if (matchesType && matchesSearch) {
        filtered.add(c);
      }
    }

    // Сортировка
    filtered.sort((a, b) -> a.expiryDate.compareTo(b.expiryDate));
    adapter.submit(filtered);

    // Сводка (теперь считаем по отфильтрованным)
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

    b.tvSummary.setText(attention == 0 ? "Все сроки в порядке" : attention + " требуют внимания");
  }

  // НОВЫЙ МЕТОД: Предложение удалить пустой тип
  private void checkEmptyType() {
    if (currentFilterId == null)
      return;

    CardTypeConfig config = typeManager.getTypeById(currentFilterId);
    if (config.isSystem)
      return; // Системные не удаляем

    // Считаем, сколько карточек этого типа
    int count = 0;
    for (Card c : allCards) {
      if (c.typeId.equals(currentFilterId)) {
        count++;
      }
    }

    // Если пусто — предлагаем удалить
    if (count == 0) {
      new AlertDialog.Builder(this).setTitle("Пустой тип")
          .setMessage(
              "В разделе \"" + config.displayName + "\" пока нет карточек. Удалить этот тип?")
          .setPositiveButton("Удалить", (dialog, which) -> {
            typeManager.deleteType(currentFilterId);
            currentFilterId = null; // Сбрасываем фильтр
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
    // Перезагружаем данные, если они были изменены (например, восстановлены из бэкапа)
    allCards = storage.loadCards();
    if (allCards.isEmpty()) {
      // Если карточек нет, загружаем демо-данные только при самом первом запуске
      // (можно убрать эту проверку, если демо-данные больше не нужны)
    }
    rebuildDrawer();
    applyFilter();
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);

    if (requestCode == REQUEST_ADD_CARD && resultCode == RESULT_OK && data != null) {
      String title = data.getStringExtra("title");
      String typeId = data.getStringExtra("typeId");
      String typeName = data.getStringExtra("typeName");
      String typeColor = data.getStringExtra("typeColor");
      String dateStr = data.getStringExtra("date");
      String note = data.getStringExtra("note");
      ArrayList<String> photoPaths = data.getStringArrayListExtra("photoPaths");

      // ПРОВЕРКА: Если такого типа еще нет в постоянной базе — сохраняем его
      List<CardTypeConfig> existingTypes = typeManager.getTypes();
      boolean typeExists = false;
      for (CardTypeConfig t : existingTypes) {
        if (t.id.equals(typeId)) {
          typeExists = true;
          break;
        }
      }

      if (!typeExists && typeName != null) {
        // Создаем новый тип в базе
        // typeManager.addCustomType(typeName);
        typeManager.saveSpecificType(typeId, typeName, typeColor);
        // Внимание: addCustomType генерирует свой ID, но нам нужен именно тот ID,
        // который пользователь выбрал. Поэтому лучше добавить метод:
        // typeManager.addCustomTypeWithId(typeId, typeName, typeColor);
      }

      allCards.add(new Card(System.currentTimeMillis(), title, typeId, LocalDate.parse(dateStr),
          note, photoPaths));
      storage.saveCards(allCards);
      rebuildDrawer();
      applyFilter();
    }

    if (requestCode == REQUEST_DETAIL_CARD && resultCode == RESULT_OK && data != null) {
      long id = data.getLongExtra("id", 0);
      boolean isDeleted = data.getBooleanExtra("isDeleted", false);

      if (isDeleted) {
        String deletedTypeId = null;
        for (int i = 0; i < allCards.size(); i++) {
          if (allCards.get(i).id == id) {
            deletedTypeId = allCards.get(i).typeId;
            // МУСОРЩИК: Удаляем все фото этой карточки с диска
            List<String> photosToDelete = allCards.get(i).photoPaths;
            if (photosToDelete != null) {
              for (String path : photosToDelete) {
                File f = new File(path);
                if (f.exists())
                  f.delete();
              }
            }

            allCards.remove(i);
            break;
          }
        }
        storage.saveCards(allCards);
        // ... проверка на пустой тип ...
      } else {
        String newDateStr = data.getStringExtra("date");
        LocalDate newDate = LocalDate.parse(newDateStr);
        ArrayList<String> updatedPhotoPaths = data.getStringArrayListExtra("photoPaths");
        String newTitle = data.getStringExtra("title");
        String newNote = data.getStringExtra("note");
        String newTypeId = data.getStringExtra("typeId");
        String newTypeName = data.getStringExtra("typeName"); // <-- Получаем
        String newTypeColor = data.getStringExtra("typeColor"); // <-- Получаем

        // Проверяем, существует ли тип в базе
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
            rebuildDrawer(); // Обновляем меню
          }
        }

        for (Card c : allCards) {
          if (c.id == id) {
            c.title = newTitle;
            c.note = newNote;
            c.typeId = newTypeId;
            c.expiryDate = newDate;
            if (updatedPhotoPaths != null)
              c.photoPaths = updatedPhotoPaths;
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