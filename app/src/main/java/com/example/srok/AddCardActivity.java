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
import java.util.List;

public class AddCardActivity extends AppCompatActivity {

  private EditText etTitle, etNote;
  private Spinner spinnerType;
  private Button btnPickDate, btnSave;
  private LinearLayout llPhotosContainer;

  private LocalDate selectedDate = null;
  private ArrayList<String> savedPhotoPaths = new ArrayList<>();

  private TypeManager typeManager;
  private List<CardTypeConfig> allSpinnerTypes = new ArrayList<>(); // Все типы для выпадающего списка
  private List<CardTypeConfig> tempTypes = new ArrayList<>(); // Только созданные в этой сессии

  private static final int REQUEST_IMAGE_CAPTURE = 1;
  private static final int REQUEST_IMAGE_PICK = 2;

  private boolean isEditMode = false;
  private long editCardId = 0;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_add_card);

    typeManager = new TypeManager(this);

    etTitle = findViewById(R.id.etTitle);
    etNote = findViewById(R.id.etNote);
    spinnerType = findViewById(R.id.spinnerType);
    btnPickDate = findViewById(R.id.btnPickDate);
    btnSave = findViewById(R.id.btnSave);
    llPhotosContainer = findViewById(R.id.llPhotosContainer);
    Button btnPickPhoto = findViewById(R.id.btnPickPhoto);
    Button btnAddNewType = findViewById(R.id.btnAddNewType);

    // 1. Инициализация выпадающего списка (загружаем постоянные + пустые временные)
    refreshSpinner(null);

    // 2. Добавление нового типа (только в память, пока не сохраним карточку)
    btnAddNewType.setOnClickListener(v -> {
      AlertDialog.Builder builder = new AlertDialog.Builder(this);
      builder.setTitle("Новый тип");
      final EditText input = new EditText(this);
      input.setHint("Например: Кредит");
      builder.setView(input);

      builder.setPositiveButton("Добавить", (dialog, which) -> {
        String name = input.getText().toString().trim();
        if (!name.isEmpty()) {
          // Создаем временный тип
          CardTypeConfig tempType = typeManager.createTemporaryType(name);
          tempTypes.add(tempType);

          // Обновляем Spinner и сразу выбираем новый тип
          refreshSpinner(tempType.id);
        }
      });
      builder.setNegativeButton("Отмена", null);
      builder.show();
    });

    // 3. Если это режим редактирования — заполняем поля
    Intent intent = getIntent();
    if (intent != null && intent.getBooleanExtra("isEdit", false)) {
      isEditMode = true;
      editCardId = intent.getLongExtra("id", 0);

      etTitle.setText(intent.getStringExtra("title"));
      etNote.setText(intent.getStringExtra("note"));

      String dateStr = intent.getStringExtra("date");
      if (dateStr != null) {
        selectedDate = LocalDate.parse(dateStr);
        btnPickDate.setText("Дата: " + selectedDate.toString());
      }

      String typeId = intent.getStringExtra("typeId");
      if (typeId != null) {
        // Ищем индекс этого типа в нашем общем списке
        for (int i = 0; i < allSpinnerTypes.size(); i++) {
          if (allSpinnerTypes.get(i).id.equals(typeId)) {
            spinnerType.setSelection(i);
            break;
          }
        }
      }

      ArrayList<String> paths = intent.getStringArrayListExtra("photoPaths");
      if (paths != null) {
        savedPhotoPaths = paths;
      }
      updatePhotoPreviews();
    }

    btnPickDate.setOnClickListener(v -> {
      Calendar cal = Calendar.getInstance();
      if (selectedDate != null)
        cal.set(selectedDate.getYear(), selectedDate.getMonthValue() - 1,
            selectedDate.getDayOfMonth());
      new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
        selectedDate = LocalDate.of(year, month + 1, dayOfMonth);
        btnPickDate.setText("Дата: " + selectedDate.toString());
      }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    });

    btnPickPhoto.setOnClickListener(v -> {
      String[] options = { "Сделать фото", "Выбрать из галереи" };
      new AlertDialog.Builder(this).setTitle("Добавить фото").setItems(options, (dialog, which) -> {
        if (which == 0) {
          startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE),
              REQUEST_IMAGE_CAPTURE);
        } else {
          startActivityForResult(
              new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI),
              REQUEST_IMAGE_PICK);
        }
      }).show();
    });

    // 4. Сохранение карточки
    btnSave.setOnClickListener(v -> {
      String title = etTitle.getText().toString().trim();
      String note = etNote.getText().toString().trim();

      if (title.isEmpty() || selectedDate == null) {
        Toast.makeText(this, "Заполните название и дату", Toast.LENGTH_SHORT).show();
        return;
      }

      // Получаем выбранный тип
      CardTypeConfig selectedType = allSpinnerTypes.get(spinnerType.getSelectedItemPosition());

      Intent resultIntent = new Intent();
      resultIntent.putExtra("isEdit", isEditMode);
      if (isEditMode)
        resultIntent.putExtra("id", editCardId);

      resultIntent.putExtra("title", title);
      resultIntent.putExtra("typeId", selectedType.id);
      resultIntent.putExtra("typeName", selectedType.displayName); // <-- Передаем ИМЯ
      resultIntent.putExtra("typeColor", selectedType.colorHex); // <-- Передаем ЦВЕТ
      resultIntent.putExtra("date", selectedDate.toString());
      resultIntent.putExtra("note", note);
      resultIntent.putStringArrayListExtra("photoPaths", savedPhotoPaths);

      setResult(RESULT_OK, resultIntent);
      finish();
    });
  }

  // Метод для пересборки Spinner (постоянные + временные типы)
  private void refreshSpinner(String selectId) {
    allSpinnerTypes.clear();

    // 1. Загружаем постоянные типы
    allSpinnerTypes.addAll(typeManager.getTypes());

    // 2. Добавляем временные
    allSpinnerTypes.addAll(tempTypes);

    List<String> names = new ArrayList<>();
    for (CardTypeConfig c : allSpinnerTypes)
      names.add(c.displayName);

    ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
        names);
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    spinnerType.setAdapter(adapter);

    // Если нужно выбрать только что созданный тип
    if (selectId != null) {
      for (int i = 0; i < allSpinnerTypes.size(); i++) {
        if (allSpinnerTypes.get(i).id.equals(selectId)) {
          spinnerType.setSelection(i);
          break;
        }
      }
    }
  }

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
      if (imgFile.exists())
        iv.setImageBitmap(BitmapFactory.decodeFile(path));
      iv.setOnLongClickListener(v -> {
        new AlertDialog.Builder(this).setTitle("Удалить фото?").setPositiveButton("Да", (d, w) -> {
          // МУСОРЩИК: Удаляем файл
          File fileToDelete = new File(savedPhotoPaths.get(index));
          if (fileToDelete.exists())
            fileToDelete.delete();

          savedPhotoPaths.remove(index);
          updatePhotoPreviews();
        }).setNegativeButton("Нет", null).show();
        return true;
      });
      llPhotosContainer.addView(iv);
    }
  }
}