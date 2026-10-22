package com.example.srok;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;

public class AddCardActivity extends AppCompatActivity {

    private EditText etTitle, etNote;
    private Spinner spinnerType;
    private Button btnPickDate, btnSave;
    private LinearLayout llPhotosContainer;
    
    private LocalDate selectedDate = null;
    private ArrayList<String> savedPhotoPaths = new ArrayList<>();

    private static final int REQUEST_IMAGE_CAPTURE = 1;
    private static final int REQUEST_IMAGE_PICK = 2;

    // Флаги для редактирования
    private boolean isEditMode = false;
    private long editCardId = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_card);

        // 1. Инициализация элементов
        etTitle = findViewById(R.id.etTitle);
        etNote = findViewById(R.id.etNote);
        spinnerType = findViewById(R.id.spinnerType);
        btnPickDate = findViewById(R.id.btnPickDate);
        btnSave = findViewById(R.id.btnSave);
        llPhotosContainer = findViewById(R.id.llPhotosContainer);
        Button btnPickPhoto = findViewById(R.id.btnPickPhoto);

        // 2. Настройка Spinner (выпадающий список)
        String[] types = {"Гарантия", "Документ", "Страховка"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, types);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerType.setAdapter(adapter);

        // 3. ПРОВЕРКА: Редактирование или Создание?
        Intent intent = getIntent();
        if (intent != null && intent.getBooleanExtra("isEdit", false)) {
            isEditMode = true;
            editCardId = intent.getLongExtra("id", 0);

            // Заполняем текстовые поля
            etTitle.setText(intent.getStringExtra("title"));
            etNote.setText(intent.getStringExtra("note"));

            // Восстанавливаем тип
            String typeStr = intent.getStringExtra("type");
            if (typeStr != null) {
                switch (typeStr) {
                    case "DOCUMENT": spinnerType.setSelection(1); break;
                    case "INSURANCE": spinnerType.setSelection(2); break;
                    default: spinnerType.setSelection(0); break;
                }
            }

            // Восстанавливаем дату
            String dateStr = intent.getStringExtra("date");
            if (dateStr != null) {
                selectedDate = LocalDate.parse(dateStr);
                btnPickDate.setText("Дата: " + selectedDate.toString());
            }

            // Восстанавливаем фото
            ArrayList<String> paths = intent.getStringArrayListExtra("photoPaths");
            if (paths != null) {
                savedPhotoPaths = paths;
            }
            updatePhotoPreviews();
        }

        // 4. Обработчик выбора даты
        btnPickDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            if (selectedDate != null) {
                cal.set(selectedDate.getYear(), selectedDate.getMonthValue() - 1, selectedDate.getDayOfMonth());
            }
            new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                selectedDate = LocalDate.of(year, month + 1, dayOfMonth);
                btnPickDate.setText("Дата: " + selectedDate.toString());
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        // 5. Обработчик добавления фото
        btnPickPhoto.setOnClickListener(v -> {
            String[] options = {"Сделать фото", "Выбрать из галереи"};
            new AlertDialog.Builder(this)
                    .setTitle("Добавить фото")
                    .setItems(options, (dialog, which) -> {
                        if (which == 0) {
                            Intent takePicture = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                            startActivityForResult(takePicture, REQUEST_IMAGE_CAPTURE);
                        } else {
                            Intent pickPhoto = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                            startActivityForResult(pickPhoto, REQUEST_IMAGE_PICK);
                        }
                    }).show();
        });

        // 6. Обработчик сохранения
        btnSave.setOnClickListener(v -> {
            String title = etTitle.getText().toString().trim();
            String note = etNote.getText().toString().trim();

            if (title.isEmpty() || selectedDate == null) {
                Toast.makeText(this, "Заполните название и дату", Toast.LENGTH_SHORT).show();
                return;
            }

            CardType type;
            switch (spinnerType.getSelectedItemPosition()) {
                case 1: type = CardType.DOCUMENT; break;
                case 2: type = CardType.INSURANCE; break;
                default: type = CardType.WARRANTY;
            }

            // Возвращаем данные в DetailActivity или MainActivity
            Intent resultIntent = new Intent();
            resultIntent.putExtra("isEdit", isEditMode); // Передаем флаг обратно
            if (isEditMode) {
                resultIntent.putExtra("id", editCardId);
            }
            resultIntent.putExtra("title", title);
            resultIntent.putExtra("type", type.name());
            resultIntent.putExtra("date", selectedDate.toString());
            resultIntent.putExtra("note", note);
            resultIntent.putStringArrayListExtra("photoPaths", savedPhotoPaths);
            
            setResult(RESULT_OK, resultIntent);
            finish();
        });
    }

    // Получение результата от камеры/галереи
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK && data != null) {
            Bitmap bitmap = null;
            try {
                if (requestCode == REQUEST_IMAGE_CAPTURE) {
                    bitmap = (Bitmap) data.getExtras().get("data");
                } else if (requestCode == REQUEST_IMAGE_PICK) {
                    Uri imageUri = data.getData();
                    InputStream inputStream = getContentResolver().openInputStream(imageUri);
                    bitmap = BitmapFactory.decodeStream(inputStream);
                }

                if (bitmap != null) {
                    File photoFile = new File(getFilesDir(), "photo_" + System.currentTimeMillis() + ".jpg");
                    FileOutputStream fos = new FileOutputStream(photoFile);
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos);
                    fos.close();
                    savedPhotoPaths.add(photoFile.getAbsolutePath());
                    updatePhotoPreviews();
                }
            } catch (Exception e) {
                Toast.makeText(this, "Ошибка фото", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void updatePhotoPreviews() {
        llPhotosContainer.removeAllViews();
        for (int i = 0; i < savedPhotoPaths.size(); i++) {
            final int index = i;
            String path = savedPhotoPaths.get(i);
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(300, 300);
            lp.setMargins(8, 0, 8, 0);
            iv.setLayoutParams(lp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            File imgFile = new File(path);
            if (imgFile.exists()) iv.setImageBitmap(BitmapFactory.decodeFile(path));

            iv.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle("Удалить фото?")
                        .setPositiveButton("Да", (d, w) -> {
                            savedPhotoPaths.remove(index);
                            updatePhotoPreviews();
                        })
                        .setNegativeButton("Нет", null)
                        .show();
                return true;
            });
            llPhotosContainer.addView(iv);
        }
    }
}