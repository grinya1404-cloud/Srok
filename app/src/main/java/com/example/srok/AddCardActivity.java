package com.example.srok;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

import java.time.LocalDate;
import java.util.Calendar;

public class AddCardActivity extends AppCompatActivity {

  private EditText etTitle, etNote;
  private Spinner spinnerType;
  private Button btnPickDate, btnSave;
  private LocalDate selectedDate = null;
  private ImageView ivPhotoPreview;
  private String savedPhotoPath = null;
  private static final int REQUEST_IMAGE_CAPTURE = 1;
  private static final int REQUEST_IMAGE_PICK = 2;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_add_card);

    etTitle = findViewById(R.id.etTitle);
    etNote = findViewById(R.id.etNote);
    spinnerType = findViewById(R.id.spinnerType);
    btnPickDate = findViewById(R.id.btnPickDate);
    btnSave = findViewById(R.id.btnSave);

    // Настраиваем Spinner (выпадающий список типов)
    String[] types = { "Гарантия", "Документ", "Страховка" };
    ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
        types);
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    spinnerType.setAdapter(adapter);

    // Выбор даты
    btnPickDate.setOnClickListener(v -> {
      Calendar cal = Calendar.getInstance();
      new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
        // month в Calendar начинается с 0, поэтому +1
        selectedDate = LocalDate.of(year, month + 1, dayOfMonth);
        btnPickDate.setText("Дата: " + selectedDate.toString());
      }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    });

    ivPhotoPreview = findViewById(R.id.ivPhotoPreview);
    Button btnPickPhoto = findViewById(R.id.btnPickPhoto);

    btnPickPhoto.setOnClickListener(v -> {
      // Простое диалоговое окно: Камера или Галерея
      String[] options = { "Сделать фото", "Выбрать из галереи" };
      new android.app.AlertDialog.Builder(this).setTitle("Добавить фото")
          .setItems(options, (dialog, which) -> {
            if (which == 0) {
              Intent takePicture = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
              startActivityForResult(takePicture, REQUEST_IMAGE_CAPTURE);
            } else {
              Intent pickPhoto = new Intent(Intent.ACTION_PICK,
                  android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
              startActivityForResult(pickPhoto, REQUEST_IMAGE_PICK);
            }
          }).show();
    });

    // Сохранение
    btnSave.setOnClickListener(v -> {
      String title = etTitle.getText().toString().trim();
      String note = etNote.getText().toString().trim();

      if (title.isEmpty()) {
        Toast.makeText(this, "Введите название", Toast.LENGTH_SHORT).show();
        return;
      }
      if (selectedDate == null) {
        Toast.makeText(this, "Выберите дату", Toast.LENGTH_SHORT).show();
        return;
      }

      // Определяем тип на основе выбора в Spinner
      CardType type;
      switch (spinnerType.getSelectedItemPosition()) {
        case 1:
          type = CardType.DOCUMENT;
          break;
        case 2:
          type = CardType.INSURANCE;
          break;
        default:
          type = CardType.WARRANTY;
      }

      // Передаем данные назад в MainActivity
      Intent resultIntent = new Intent();
      resultIntent.putExtra("title", title);
      resultIntent.putExtra("type", type.name());
      resultIntent.putExtra("date", selectedDate.toString());
      resultIntent.putExtra("note", note);
      resultIntent.putExtra("photoPath", savedPhotoPath);

      setResult(RESULT_OK, resultIntent);
      finish();
    });
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (resultCode == RESULT_OK && data != null) {
      android.graphics.Bitmap bitmap = null;

      try {
        if (requestCode == REQUEST_IMAGE_CAPTURE) {
          // Фото с камеры (обычно приходит как миниатюра в extras)
          bitmap = (android.graphics.Bitmap) data.getExtras().get("data");
        } else if (requestCode == REQUEST_IMAGE_PICK) {
          // Фото из галереи (нужно декодировать через InputStream)
          android.net.Uri imageUri = data.getData();
          java.io.InputStream inputStream = getContentResolver().openInputStream(imageUri);
          bitmap = android.graphics.BitmapFactory.decodeStream(inputStream);
        }

        if (bitmap != null) {
          // Показываем превью
          ivPhotoPreview.setImageBitmap(bitmap);

          // Сохраняем файл во внутреннюю память
          java.io.File photoFile = new java.io.File(getFilesDir(),
              "photo_" + System.currentTimeMillis() + ".jpg");
          java.io.FileOutputStream fos = new java.io.FileOutputStream(photoFile);
          bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, fos);
          fos.close();

          savedPhotoPath = photoFile.getAbsolutePath();
        }
      } catch (Exception e) {
        Toast.makeText(this, "Ошибка при обработке фото", Toast.LENGTH_SHORT).show();
      }
    }
  }
}