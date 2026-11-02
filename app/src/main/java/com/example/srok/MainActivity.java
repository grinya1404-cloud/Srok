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

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import android.graphics.Canvas;
import android.view.View;
import android.widget.Toast;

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

  private boolean showPastMode = false; // Флаг: показываем ли мы "Прошлое"
  // private TextView navPast; // Ссылка на пункт меню "Прошлое" (добавим позже)
  private SettingsManager settingsManager;
  private int redDays = 7;
  private int yellowDays = 90;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);

    SettingsManager settings = new SettingsManager(this);
    int redDays = settings.getRedDays();
    int yellowDays = settings.getYellowDays();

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

      // Безопасная передача dismissedEvents
      ArrayList<String> dismissedStrings = new ArrayList<>();
      if (card.dismissedEvents != null) {
        for (LocalDate d : card.dismissedEvents) {
          dismissedStrings.add(d.toString());
        }
      }
      intent.putStringArrayListExtra("dismissedEvents", dismissedStrings);

      // Передача remindDays
      if (card.remindDays != null) {
        intent.putIntegerArrayListExtra("remindDays", new ArrayList<>(card.remindDays));
      } else {
        intent.putIntegerArrayListExtra("remindDays", new ArrayList<>());
      }

      startActivityForResult(intent, REQUEST_DETAIL_CARD);
    }, typeManager);

    b.recyclerView.setLayoutManager(new LinearLayoutManager(this));
    b.recyclerView.setAdapter(adapter);

    b.swipeRefresh.setOnRefreshListener(() -> {
      showPastMode = !showPastMode; // Переключаем режим
      applyFilter();
      b.swipeRefresh.setRefreshing(false); // Убираем индикатор загрузки
    });

    ItemTouchHelper.SimpleCallback swipeCallback = new ItemTouchHelper.SimpleCallback(0,
        ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {

      @Override
      public boolean onMove(@NonNull RecyclerView recyclerView,
          @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
        return false;
      }

      @Override
      public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
        int position = viewHolder.getAdapterPosition();
        if (position == RecyclerView.NO_POSITION)
          return;

        Card card = adapter.getCardAt(position);
        if (card == null)
          return;

        // === ЕСЛИ МЫ В РЕЖИМЕ "ПРОШЛОЕ" ===
        if (showPastMode) {
          // В любом случае сбрасываем отработанные события
          if (card.dismissedEvents != null) {
            card.dismissedEvents.clear();
          }

          if (direction == ItemTouchHelper.RIGHT) {
            // Свайп вправо = "Вернуть из архива" (без отложки)
            card.postponedUntil = null;
            ReminderScheduler.scheduleAll(MainActivity.this, card);
            Toast.makeText(MainActivity.this, "Карточка возвращена в работу", Toast.LENGTH_SHORT)
                .show();
          } else if (direction == ItemTouchHelper.LEFT) {
            // Свайп влево = "Вернуть + Напомнить завтра"
            EventManager.postponeEvent(card); // Ставит postponedUntil = завтра
            ReminderScheduler.scheduleAll(MainActivity.this, card);
            Toast.makeText(MainActivity.this, "Возвращено. Напомним завтра", Toast.LENGTH_SHORT)
                .show();
          }

          storage.saveCards(allCards);
          applyFilter();
          return; // Выходим, чтобы не выполнять логику "Будущего"
        }

        // === ЕСЛИ МЫ В РЕЖИМЕ "БУДУЩЕЕ" ===
        EventManager.CardEvent mainEvent = EventManager.getMainEvent(card);
        if (mainEvent == null) {
          // Если событий нет, просто возвращаем карточку на место
          adapter.notifyItemChanged(position);
          return;
        }

        if (direction == ItemTouchHelper.RIGHT) {
          // Свайп вправо = "ОК" (отработать)
          EventManager.dismissEvent(card, mainEvent.date);
          ReminderScheduler.cancelAll(MainActivity.this, card); // Отменяем будильники для этого события
          Toast.makeText(MainActivity.this, "Событие отработано", Toast.LENGTH_SHORT).show();
        } else if (direction == ItemTouchHelper.LEFT) {
          // Свайп влево = "На завтра"
          EventManager.postponeEvent(card); // Устанавливает postponedUntil = завтра
          // Ставим будильник на завтра в 10:00 (используем ReminderScheduler)
          ReminderScheduler.scheduleAll(MainActivity.this, card);
          Toast.makeText(MainActivity.this, "Напомним завтра", Toast.LENGTH_SHORT).show();
        }

        // Сохраняем изменения в базу и обновляем список
        storage.saveCards(allCards);
        applyFilter();
        // adapter.notifyItemChanged(position);
      }

      @Override
      public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView,
          @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY, int actionState,
          boolean isCurrentlyActive) {
        View itemView = viewHolder.itemView;
        android.graphics.Paint p = new android.graphics.Paint();

        if (dX > 0) {
          // Свайп вправо - зеленый фон
          p.setColor(android.graphics.Color.parseColor("#43A047"));
          c.drawRect((float) itemView.getLeft(), (float) itemView.getTop(), dX,
              (float) itemView.getBottom(), p);
          p.setColor(android.graphics.Color.WHITE);
          p.setTextSize(50);
          // Если архив — "Вернуть", иначе "ОК"
          String text = showPastMode ? "Вернуть" : "ОК";
          c.drawText(text, itemView.getLeft() + 50,
              itemView.getTop() + itemView.getHeight() / 2f + 20, p);
        } else {
          // Свайп влево - синий фон
          p.setColor(android.graphics.Color.parseColor("#2196F3"));
          c.drawRect((float) itemView.getRight() + dX, (float) itemView.getTop(),
              (float) itemView.getRight(), (float) itemView.getBottom(), p);
          p.setColor(android.graphics.Color.WHITE);
          p.setTextSize(50);
          // Если архив — "Завтра", иначе тоже "Завтра"
          String text = "Завтра";
          c.drawText(text, itemView.getRight() - 250,
              itemView.getTop() + itemView.getHeight() / 2f + 20, p);
        }

        super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
      }
    };

    ItemTouchHelper itemTouchHelper = new ItemTouchHelper(swipeCallback);
    itemTouchHelper.attachToRecyclerView(b.recyclerView);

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
    EventManager.CardEvent mainEvent = EventManager.getMainEvent(card);
    if (mainEvent != null) {
      return mainEvent.date;
    }
    // Если все события отработаны, сортируем по дате истечения
    return card.expiryDate;
  }

  private void applyFilter() {
    List<Card> filtered = new ArrayList<>();

    // уже есть в onCreate
    // SettingsManager settings = new SettingsManager(this);
    // int redDays = settings.getRedDays();
    // int yellowDays = settings.getYellowDays();

    for (Card c : allCards) {
      // 1. Фильтр по типу
      boolean matchesType = (currentFilterId == null || c.typeId.equals(currentFilterId));

      // 2. Фильтр по поиску
      boolean matchesSearch = true;
      if (!currentSearchQuery.isEmpty()) {
        String title = c.title != null ? c.title.toLowerCase() : "";
        String note = c.note != null ? c.note.toLowerCase() : "";
        matchesSearch = title.contains(currentSearchQuery) || note.contains(currentSearchQuery);
      }

      // 3. ФИЛЬТР "БУДУЩЕЕ / ПРОШЛОЕ"
      boolean isPast = EventManager.isInPast(c);
      boolean matchesMode = (showPastMode == isPast); // Если showPastMode = true, показываем только isPast = true

      if (matchesType && matchesSearch && matchesMode) {
        filtered.add(c);
      }
    }

    // Сортировка
    filtered.sort((a, b) -> {
      LocalDate dateA = getEffectiveDate(a);
      LocalDate dateB = getEffectiveDate(b);
      return dateA.compareTo(dateB);
    });

    adapter.updateData(filtered);

    // Сводка (считаем только активные)
    int attention = 0;
    for (Card c : filtered) {
      if (!EventManager.isInPast(c)
          && StatusUtils.getStatus(c.expiryDate, redDays, yellowDays) != StatusUtils.Status.GREEN) {
        attention++;
      }
    }

    // Заголовок
    if (currentFilterId == null) {
      b.toolbar.setTitle(showPastMode ? "Прошлое" : "Срок");
    } else {
      CardTypeConfig cfg = typeManager.getTypeById(currentFilterId);
      b.toolbar.setTitle(cfg.displayName + (showPastMode ? " (Прошлое)" : ""));
    }

    // Сводка в тулбаре
    if (showPastMode) {
      b.tvSummary.setText("Архив"); // Или можно скрыть
    } else if (attention == 0) {
      b.tvSummary.setText("Всё ок");
    } else {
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
    if (settingsManager != null) {
      redDays = settingsManager.getRedDays();
      yellowDays = settingsManager.getYellowDays();
    }
    // Запускаем вечернюю проверку (если еще не запущена)
    ReminderScheduler.scheduleEveningCheck(this);
    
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
        boolean updatedNoReminder = data.getBooleanExtra("noReminder", false);

        // ПОЛУЧАЕМ ОТРАБОТАННЫЕ СОБЫТИЯ
        ArrayList<String> updatedDismissed = data.getStringArrayListExtra("dismissedEvents");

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
            c.noReminder = updatedNoReminder;

            // ПРИСВАИВАЕМ ОТРАБОТАННЫЕ СОБЫТИЯ
            if (updatedDismissed != null) {
              c.dismissedEvents.clear();
              for (String s : updatedDismissed) {
                c.dismissedEvents.add(LocalDate.parse(s));
              }
            }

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