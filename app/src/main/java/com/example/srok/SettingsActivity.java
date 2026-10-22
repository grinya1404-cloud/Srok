package com.example.srok;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.List;

public class SettingsActivity extends AppCompatActivity {

    private static final int REQUEST_BACKUP = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        Button btnBackup = findViewById(R.id.btnBackup);
        Button btnCleanup = findViewById(R.id.btnCleanup);

        // Бэкап
        btnBackup.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, "srok_backup.json");
            startActivityForResult(intent, REQUEST_BACKUP);
        });

        // Очистка мусора
        btnCleanup.setOnClickListener(v -> cleanupOrphanedPhotos());
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_BACKUP && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            saveBackupToUri(uri);
        }
    }

    private void saveBackupToUri(Uri uri) {
        try {
            // Получаем JSON со всеми карточками
            CardStorage storage = new CardStorage(this);
            TypeManager typeManager = new TypeManager(this);
            
            // Создаем "снимок" данных
            List<Card> cards = storage.loadCards();
            String cardsJson = new com.google.gson.GsonBuilder()
                    .registerTypeAdapter(java.time.LocalDate.class, new com.google.gson.TypeAdapter<java.time.LocalDate>() {
                        @Override
                        public void write(com.google.gson.stream.JsonWriter out, java.time.LocalDate value) throws java.io.IOException {
                            out.value(value != null ? value.toString() : null);
                        }
                        @Override
                        public java.time.LocalDate read(com.google.gson.stream.JsonReader in) throws java.io.IOException {
                            if (in.peek() == com.google.gson.stream.JsonToken.NULL) { in.nextNull(); return null; }
                            return java.time.LocalDate.parse(in.nextString());
                        }
                    }).create().toJson(cards);
                    
            String typesJson = new com.google.gson.Gson().toJson(typeManager.getTypes());
            
            String fullBackup = "{\"cards\":" + cardsJson + ", \"types\":" + typesJson + "}";

            // Записываем в выбранный файл
            OutputStream os = getContentResolver().openOutputStream(uri);
            os.write(fullBackup.getBytes());
            os.close();

            Toast.makeText(this, "Резервная копия сохранена!", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Ошибка бэкапа: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void cleanupOrphanedPhotos() {
        CardStorage storage = new CardStorage(this);
        List<Card> allCards = storage.loadCards();
        
        // Собираем все пути, которые используются
        java.util.Set<String> usedPaths = new java.util.HashSet<>();
        for (Card c : allCards) {
            if (c.photoPaths != null) usedPaths.addAll(c.photoPaths);
        }

        // Смотрим все файлы в папке и удаляем те, которых нет в списке
        File dir = getFilesDir();
        File[] files = dir.listFiles();
        int deletedCount = 0;
        if (files != null) {
            for (File f : files) {
                if (f.getName().startsWith("photo_") && !usedPaths.contains(f.getAbsolutePath())) {
                    if (f.delete()) deletedCount++;
                }
            }
        }
        
        Toast.makeText(this, "Удалено файлов: " + deletedCount, Toast.LENGTH_SHORT).show();
    }
}