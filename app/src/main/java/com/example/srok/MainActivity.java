package com.example.srok;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.srok.databinding.ActivityMainBinding;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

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

  private boolean showPastMode = false;
  private SettingsManager settingsManager;
  private int redDays = 7;
  private int yellowDays = 90;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    settingsManager = new SettingsManager(this);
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

    // Адаптер: передаем карточку через CardIntentHelper
    adapter = new CardAdapter(card -> {
      Intent intent = new Intent(MainActivity.this, DetailActivity.class);
      CardIntentHelper.putCard(intent, card);
      startActivityForResult(intent, REQUEST_DETAIL_CARD);
    }, typeManager);

    b.recyclerView.setLayoutManager(new LinearLayoutManager(this));
    b.recyclerView.setAdapter(adapter);

    b.swipeRefresh.setOnRefreshListener(() -> {
      showPastMode = !showPastMode;
      applyFilter();
      b.swipeRefresh.setRefreshing(false);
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

        if (showPastMode) {
          if (card.dismissedEvents != null)
            card.dismissedEvents.clear();
          if (direction == ItemTouchHelper.RIGHT) {
            card.postponedUntil = null;
            ReminderScheduler.scheduleAll(MainActivity.this, card);
            Toast.makeText(MainActivity.this, "Карточка возвращена в работу", Toast.LENGTH_SHORT)
                .show();
          } else if (direction == ItemTouchHelper.LEFT) {
            EventManager.postponeEvent(card);
            ReminderScheduler.scheduleAll(MainActivity.this, card);
            Toast.makeText(MainActivity.this, "Возвращено. Напомним завтра", Toast.LENGTH_SHORT)
                .show();
          }
          storage.saveCards(allCards);
          applyFilter();
          return;
        }

        EventManager.CardEvent mainEvent = EventManager.getMainEvent(card);
        if (mainEvent == null) {
          adapter.notifyItemChanged(position);
          return;
        }

        if (direction == ItemTouchHelper.RIGHT) {
          EventManager.dismissEvent(card, mainEvent.date);
          ReminderScheduler.cancelAll(MainActivity.this, card);
          Toast.makeText(MainActivity.this, "Событие отработано", Toast.LENGTH_SHORT).show();
        } else if (direction == ItemTouchHelper.LEFT) {
          EventManager.postponeEvent(card);
          ReminderScheduler.scheduleAll(MainActivity.this, card);
          Toast.makeText(MainActivity.this, "Напомним завтра", Toast.LENGTH_SHORT).show();
        }
        storage.saveCards(allCards);
        applyFilter();
      }

      @Override
      public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView,
          @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY, int actionState,
          boolean isCurrentlyActive) {
        View itemView = viewHolder.itemView;
        android.graphics.Paint p = new android.graphics.Paint();
        if (dX > 0) {
          p.setColor(android.graphics.Color.parseColor("#43A047"));
          c.drawRect((float) itemView.getLeft(), (float) itemView.getTop(), dX,
              (float) itemView.getBottom(), p);
          p.setColor(android.graphics.Color.WHITE);
          p.setTextSize(50);
          String text = showPastMode ? "Вернуть" : "ОК";
          c.drawText(text, itemView.getLeft() + 50,
              itemView.getTop() + itemView.getHeight() / 2f + 20, p);
        } else {
          p.setColor(android.graphics.Color.parseColor("#2196F3"));
          c.drawRect((float) itemView.getRight() + dX, (float) itemView.getTop(),
              (float) itemView.getRight(), (float) itemView.getBottom(), p);
          p.setColor(android.graphics.Color.WHITE);
          p.setTextSize(50);
          c.drawText("Завтра", itemView.getRight() - 250,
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
    if (allCards.isEmpty())
      loadMockData();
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

  private LocalDate getEffectiveDate(Card card) {
    EventManager.CardEvent mainEvent = EventManager.getMainEvent(card);
    if (mainEvent != null) {
      return mainEvent.date;
    }
    return card.expiryDate;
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

      boolean isPast = EventManager.isInPast(c);
      boolean matchesMode = (showPastMode == isPast);

      if (matchesType && matchesSearch && matchesMode) {
        filtered.add(c);
      }
    }

    filtered.sort((a, b) -> {
      LocalDate dateA = getEffectiveDate(a);
      LocalDate dateB = getEffectiveDate(b);
      return dateA.compareTo(dateB);
    });

    adapter.updateData(filtered);

    int attention = 0;
    for (Card c : filtered) {
      if (!EventManager.isInPast(c)
          && StatusUtils.getStatus(c.expiryDate, redDays, yellowDays) != StatusUtils.Status.GREEN) {
        attention++;
      }
    }

    if (currentFilterId == null) {
      b.toolbar.setTitle(showPastMode ? "Прошлое" : "Срок");
    } else {
      CardTypeConfig cfg = typeManager.getTypeById(currentFilterId);
      b.toolbar.setTitle(cfg.displayName + (showPastMode ? " (Прошлое)" : ""));
    }

    if (showPastMode) {
      b.tvSummary.setText("Архив");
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
      Card newCard = CardIntentHelper.getCard(data);
      if (newCard == null)
        return;

      String typeName = data.getStringExtra("typeName");
      String typeColor = data.getStringExtra("typeColor");

      // Проверяем, существует ли тип
      boolean typeExists = false;
      for (CardTypeConfig t : typeManager.getTypes()) {
        if (t.id.equals(newCard.typeId)) {
          typeExists = true;
          break;
        }
      }
      if (!typeExists && typeName != null) {
        typeManager.saveSpecificType(newCard.typeId, typeName, typeColor);
      }

      // Присваиваем ID (для новой карточки)
      newCard.id = System.currentTimeMillis();

      allCards.add(newCard);
      storage.saveCards(allCards);

      // Ставим будильники, если не отключено
      if (!newCard.noReminder) {
        ReminderScheduler.scheduleAll(this, newCard);
      }

      rebuildDrawer();
      applyFilter();
    }

    // === РЕДАКТИРОВАНИЕ ИЛИ УДАЛЕНИЕ ===
    if (requestCode == REQUEST_DETAIL_CARD && resultCode == RESULT_OK && data != null) {
      boolean isDeleted = data.getBooleanExtra("isDeleted", false);
      Card updatedCard = CardIntentHelper.getCard(data);

      if (isDeleted) {
        if (updatedCard != null) {
          for (int i = 0; i < allCards.size(); i++) {
            if (allCards.get(i).id == updatedCard.id) {
              ReminderScheduler.cancelAll(this, allCards.get(i));
              // Удаляем фото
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
        }
      } else if (updatedCard != null) {
        String newTypeName = data.getStringExtra("typeName");
        String newTypeColor = data.getStringExtra("typeColor");

        // Проверяем тип
        boolean typeExists = false;
        for (CardTypeConfig t : typeManager.getTypes()) {
          if (t.id.equals(updatedCard.typeId)) {
            typeExists = true;
            break;
          }
        }
        if (!typeExists && newTypeName != null) {
          typeManager.saveSpecificType(updatedCard.typeId, newTypeName, newTypeColor);
          rebuildDrawer();
        }

        for (int i = 0; i < allCards.size(); i++) {
          if (allCards.get(i).id == updatedCard.id) {
            ReminderScheduler.cancelAll(this, allCards.get(i));
            allCards.set(i, updatedCard);
            if (!updatedCard.noReminder) {
              ReminderScheduler.scheduleAll(this, updatedCard);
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