package com.example.srok;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Type;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import android.widget.EditText;

public class SettingsActivity extends AppCompatActivity {

  private static final int REQUEST_BACKUP = 1;
  private static final int REQUEST_RESTORE = 2;

  private Gson gson;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_settings);

    SettingsManager settings = new SettingsManager(this);
    EditText etRed = findViewById(R.id.etRedDays);
    EditText etYellow = findViewById(R.id.etYellowDays);

    etRed.setText(String.valueOf(settings.getRedDays()));
    etYellow.setText(String.valueOf(settings.getYellowDays()));

    // Сохраняем при изменении (или по кнопке)
    Button btnSave = findViewById(R.id.btnSaveSettings);
    btnSave.setOnClickListener(v -> {
      try {
        int red = Integer.parseInt(etRed.getText().toString());
        int yellow = Integer.parseInt(etYellow.getText().toString());

        if (red > 0 && yellow > 0) {
          settings.setRedDays(red);
          settings.setYellowDays(yellow);
          rescheduleAllAlarms();
          Toast.makeText(this, "Настройки сохранены", Toast.LENGTH_SHORT).show();
          finish(); // Закрываем экран и возвращаемся на главный
        } else {
          Toast.makeText(this, "Введите числа больше 0", Toast.LENGTH_SHORT).show();
        }
      } catch (NumberFormatException e) {
        Toast.makeText(this, "Введите корректные числа", Toast.LENGTH_SHORT).show();
      }
    });

    gson = new GsonBuilder().registerTypeAdapter(LocalDate.class, new TypeAdapter<LocalDate>() {
      @Override
      public void write(JsonWriter out, LocalDate value) throws IOException {
        if (value == null)
          out.nullValue();
        else
          out.value(value.toString());
      }

      @Override
      public LocalDate read(JsonReader in) throws IOException {
        if (in.peek() == com.google.gson.stream.JsonToken.NULL) {
          in.nextNull();
          return null;
        }
        return LocalDate.parse(in.nextString());
      }
    }).create();

    Button btnBackup = findViewById(R.id.btnBackup);
    Button btnCleanup = findViewById(R.id.btnCleanup);
    Button btnRestore = findViewById(R.id.btnRestore);
    Button btnPickTime = findViewById(R.id.btnPickTime);
    Button btnPickCheckTime = findViewById(R.id.btnPickCheckTime);

    String checkTime = String.format("%02d:%02d", settings.getCheckHour(),
        settings.getCheckMinute());
    btnPickCheckTime.setText(checkTime);

    btnPickCheckTime.setOnClickListener(v -> {
      new android.app.TimePickerDialog(this, (view, hourOfDay, minute) -> {
        settings.setCheckHour(hourOfDay);
        settings.setCheckMinute(minute);
        btnPickCheckTime.setText(String.format("%02d:%02d", hourOfDay, minute));
      }, settings.getCheckHour(), settings.getCheckMinute(), true).show();
    });
    
    findViewById(R.id.btnViewLogs).setOnClickListener(v -> {
      startActivity(new Intent(this, LogActivity.class));
    });

    // Устанавливаем текст кнопки из сохраненных настроек
    String time = String.format("%02d:%02d", settings.getHour(), settings.getMinute());
    btnPickTime.setText(time);

    btnPickTime.setOnClickListener(v -> {
      // Открываем диалог выбора времени
      new android.app.TimePickerDialog(this, (view, hourOfDay, minute) -> {
        settings.setHour(hourOfDay);
        settings.setMinute(minute);
        btnPickTime.setText(String.format("%02d:%02d", hourOfDay, minute));
        rescheduleAllAlarms();
      }, settings.getHour(), settings.getMinute(), true).show();
    });

    // Экспорт (создание ZIP)
    btnBackup.setOnClickListener(v -> {
      Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
      intent.addCategory(Intent.CATEGORY_OPENABLE);
      intent.setType("application/zip");
      intent.putExtra(Intent.EXTRA_TITLE, "srok_backup.zip");
      startActivityForResult(intent, REQUEST_BACKUP);
    });

    // Импорт (восстановление из ZIP)
    btnRestore.setOnClickListener(v -> {
      Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
      intent.addCategory(Intent.CATEGORY_OPENABLE);
      intent.setType("application/zip");
      startActivityForResult(intent, REQUEST_RESTORE);
    });

    // Очистка мусора
    btnCleanup.setOnClickListener(v -> cleanupOrphanedPhotos());
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (resultCode == Activity.RESULT_OK && data != null) {
      Uri uri = data.getData();
      if (requestCode == REQUEST_BACKUP) {
        createBackupZip(uri);
      } else if (requestCode == REQUEST_RESTORE) {
        restoreBackupZip(uri);
      }
    }
  }

  private void createBackupZip(Uri uri) {
    try {
      CardStorage storage = new CardStorage(this);
      TypeManager typeManager = new TypeManager(this);
      List<Card> cards = storage.loadCards();
      List<CardTypeConfig> types = typeManager.getTypes();

      String cardsJson = gson.toJson(cards);
      String typesJson = gson.toJson(types);

      Set<String> usedPhotos = new HashSet<>();
      for (Card c : cards) {
        if (c.photoPaths != null)
          usedPhotos.addAll(c.photoPaths);
      }

      OutputStream os = getContentResolver().openOutputStream(uri);
      ZipOutputStream zos = new ZipOutputStream(os);

      // 1. JSON
      zos.putNextEntry(new ZipEntry("backup.json"));
      String fullJson = "{\"cards\":" + cardsJson + ",\"types\":" + typesJson + "}";
      zos.write(fullJson.getBytes());
      zos.closeEntry();

      // 2. Фото
      for (String path : usedPhotos) {
        File file = new File(path);
        if (file.exists()) {
          zos.putNextEntry(new ZipEntry("photos/" + file.getName()));
          FileInputStream fis = new FileInputStream(file);
          byte[] buffer = new byte[4096];
          int len;
          while ((len = fis.read(buffer)) > 0)
            zos.write(buffer, 0, len);
          fis.close();
          zos.closeEntry();
        }
      }

      zos.close();
      os.close();
      Toast.makeText(this, "ZIP-бэкап сохранен!", Toast.LENGTH_LONG).show();
    } catch (Exception e) {
      Toast.makeText(this, "Ошибка экспорта: " + e.getMessage(), Toast.LENGTH_LONG).show();
    }
  }

  private void restoreBackupZip(Uri uri) {
    try {
      InputStream is = getContentResolver().openInputStream(uri);
      ZipInputStream zis = new ZipInputStream(is);

      File tempDir = new File(getCacheDir(), "restore_temp");
      if (tempDir.exists())
        deleteDir(tempDir);
      tempDir.mkdirs();

      ZipEntry entry;
      String fullJson = null;

      // 1. Распаковываем ZIP
      while ((entry = zis.getNextEntry()) != null) {
        if (entry.getName().equals("backup.json")) {
          java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
          byte[] buffer = new byte[4096];
          int len;
          while ((len = zis.read(buffer)) > 0)
            baos.write(buffer, 0, len);
          fullJson = baos.toString("UTF-8");
        } else if (entry.getName().startsWith("photos/")) {
          File outFile = new File(tempDir, entry.getName().substring(7));
          FileOutputStream fos = new FileOutputStream(outFile);
          byte[] buffer = new byte[4096];
          int len;
          while ((len = zis.read(buffer)) > 0)
            fos.write(buffer, 0, len);
          fos.close();
        }
        zis.closeEntry();
      }
      zis.close();
      is.close();

      if (fullJson == null) {
        Toast.makeText(this, "Файл backup.json не найден в архиве", Toast.LENGTH_LONG).show();
        return;
      }

      // 2. Парсим JSON
      com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(fullJson)
          .getAsJsonObject();
      Type cardListType = new TypeToken<List<Card>>() {
      }.getType();
      Type typeListType = new TypeToken<List<CardTypeConfig>>() {
      }.getType();

      List<Card> restoredCards = gson.fromJson(root.get("cards"), cardListType);
      List<CardTypeConfig> restoredTypes = gson.fromJson(root.get("types"), typeListType);

      if (restoredCards == null) {
        Toast.makeText(this, "Ошибка: карточки не найдены в бэкапе", Toast.LENGTH_LONG).show();
        return;
      }

      // 3. Обновляем пути к фото
      for (Card c : restoredCards) {
        if (c.photoPaths != null) {
          List<String> newPaths = new ArrayList<>();
          for (String oldPath : c.photoPaths) {
            File oldFile = new File(tempDir, new File(oldPath).getName());
            if (oldFile.exists()) {
              File newFile = new File(getFilesDir(), oldFile.getName());
              copyFile(oldFile, newFile);
              newPaths.add(newFile.getAbsolutePath());
            }
          }
          c.photoPaths = newPaths;
        }
      }

      // 4. Добавляем типы (без дублей)
      CardStorage storage = new CardStorage(this);
      TypeManager typeManager = new TypeManager(this);
      List<CardTypeConfig> currentTypes = typeManager.getTypes();

      if (restoredTypes != null) {
        for (CardTypeConfig rt : restoredTypes) {
          boolean exists = false;
          for (CardTypeConfig ct : currentTypes) {
            if (ct.id.equals(rt.id)) {
              exists = true;
              break;
            }
          }
          if (!exists)
            currentTypes.add(rt);
        }
        typeManager.saveTypes(currentTypes);
      }

      // 5. Добавляем карточки (без дублей по названию, типу и дате)
      List<Card> currentCards = storage.loadCards();
      int addedCount = 0;
      for (Card newCard : restoredCards) {
        boolean isDuplicate = false;
        for (Card existing : currentCards) {
          if (existing.title.equals(newCard.title) && existing.typeId.equals(newCard.typeId)
              && existing.expiryDate.equals(newCard.expiryDate)) {
            isDuplicate = true;
            break;
          }
        }
        if (!isDuplicate) {
          currentCards.add(newCard);
          addedCount++;
        }
      }

      // 6. Сохраняем
      storage.saveCards(currentCards);

      Toast.makeText(this,
          "Добавлено карточек: " + addedCount + " (всего: " + currentCards.size() + ")",
          Toast.LENGTH_LONG).show();

    } catch (Exception e) {
      Toast.makeText(this, "Ошибка импорта: " + e.getMessage(), Toast.LENGTH_LONG).show();
    }
  }

  private void copyFile(File src, File dst) throws IOException {
    FileInputStream fis = new FileInputStream(src);
    FileOutputStream fos = new FileOutputStream(dst);
    byte[] buffer = new byte[4096];
    int len;
    while ((len = fis.read(buffer)) > 0)
      fos.write(buffer, 0, len);
    fis.close();
    fos.close();
  }

  private void deleteDir(File dir) {
    if (dir.isDirectory()) {
      File[] files = dir.listFiles();
      if (files != null)
        for (File f : files)
          deleteDir(f);
    }
    dir.delete();
  }

  private void cleanupOrphanedPhotos() {
    CardStorage storage = new CardStorage(this);
    List<Card> allCards = storage.loadCards();
    Set<String> usedPaths = new HashSet<>();
    for (Card c : allCards)
      if (c.photoPaths != null)
        usedPaths.addAll(c.photoPaths);

    File dir = getFilesDir();
    File[] files = dir.listFiles();
    int deletedCount = 0;
    if (files != null) {
      for (File f : files) {
        if (f.getName().startsWith("photo_") && !usedPaths.contains(f.getAbsolutePath())) {
          if (f.delete())
            deletedCount++;
        }
      }
    }
    Toast.makeText(this, "Удалено файлов: " + deletedCount, Toast.LENGTH_SHORT).show();
  }

  // переустановка будильников при изменении времени в настройках
  private void rescheduleAllAlarms() {
    CardStorage storage = new CardStorage(this);
    List<Card> cards = storage.loadCards();
    for (Card card : cards) {
      ReminderScheduler.cancelAll(this, card);
      if (!card.noReminder && !EventManager.isInPast(card)) {
        ReminderScheduler.scheduleAll(this, card);
      }
    }
  }
}