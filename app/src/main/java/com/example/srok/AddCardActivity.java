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
import android.widget.CheckBox;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import android.widget.TextView;
import android.widget.ImageButton;

public class AddCardActivity extends AppCompatActivity {

  private EditText etTitle, etNote;
  private Spinner spinnerType;
  private Button btnPickDate, btnSave;
  private LinearLayout llPhotosContainer;

  private LocalDate selectedDate = null;
  private ArrayList<String> savedPhotoPaths = new ArrayList<>();
  private ArrayList<String> dismissedEvents = new ArrayList<>(); // <-- ДЛЯ ОТРАБОТАННЫХ СОБЫТИЙ

  private TypeManager typeManager;
  private List<CardTypeConfig> allSpinnerTypes = new ArrayList<>();
  private List<CardTypeConfig> tempTypes = new ArrayList<>();

  private static final int REQUEST_IMAGE_CAPTURE = 1;
  private static final int REQUEST_IMAGE_PICK = 2;

  private boolean isEditMode = false;
  private long editCardId = 0;

  // private LinearLayout llRemindersBlock;
  private LinearLayout llRemindersContainer;
  private List<Integer> tempRemindDays = new ArrayList<>();
  private List<Integer> hiddenRemindDays = new ArrayList<>();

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
    llRemindersContainer = findViewById(R.id.llRemindersContainer);
    Button btnAddReminder = findViewById(R.id.btnAddReminder);
    CheckBox cbNoReminder = findViewById(R.id.cbNoReminder);
    // llRemindersBlock = findViewById(R.id.llRemindersBlock);

    btnAddReminder.setOnClickListener(v -> showAddReminderDialog());

    cbNoReminder.setOnCheckedChangeListener((buttonView, isChecked) -> {
      if (isChecked) {
        hiddenRemindDays.clear();
        hiddenRemindDays.addAll(tempRemindDays);
        tempRemindDays.clear();
        updateRemindersUI();
        llRemindersContainer.setVisibility(android.view.View.GONE);
        btnAddReminder.setVisibility(android.view.View.GONE);
      } else {
        tempRemindDays.clear();
        tempRemindDays.addAll(hiddenRemindDays);
        hiddenRemindDays.clear();
        updateRemindersUI();
        llRemindersContainer.setVisibility(android.view.View.VISIBLE);
        btnAddReminder.setVisibility(android.view.View.VISIBLE);
      }
    });

    refreshSpinner(null);

    btnAddNewType.setOnClickListener(v -> {
      AlertDialog.Builder builder = new AlertDialog.Builder(this);
      builder.setTitle("Новый тип");
      final EditText input = new EditText(this);
      input.setHint("Например: Кредит");
      builder.setView(input);

      builder.setPositiveButton("Добавить", (dialog, which) -> {
        String name = input.getText().toString().trim();
        if (!name.isEmpty()) {
          CardTypeConfig tempType = typeManager.createTemporaryType(name);
          tempTypes.add(tempType);
          refreshSpinner(tempType.id);
        }
      });
      builder.setNegativeButton("Отмена", null);
      builder.show();
    });

    Intent intent = getIntent();
    if (intent != null && intent.getBooleanExtra("isEdit", false)) {
      isEditMode = true;
      editCardId = intent.getLongExtra("id", 0);

      etTitle.setText(intent.getStringExtra("title"));
      etNote.setText(intent.getStringExtra("note"));

      boolean isNoReminder = intent.getBooleanExtra("noReminder", false);
      cbNoReminder.setChecked(isNoReminder);

      String dateStr = intent.getStringExtra("date");
      if (dateStr != null) {
        selectedDate = LocalDate.parse(dateStr);
        btnPickDate.setText("Дата: " + selectedDate.toString());
      }

      String typeId = intent.getStringExtra("typeId");
      if (typeId != null) {
        for (int i = 0; i < allSpinnerTypes.size(); i++) {
          if (allSpinnerTypes.get(i).id.equals(typeId)) {
            spinnerType.setSelection(i);
            break;
          }
        }
      }

      ArrayList<String> paths = intent.getStringArrayListExtra("photoPaths");
      if (paths != null)
        savedPhotoPaths = paths;
      updatePhotoPreviews();

      // ПОЛУЧАЕМ ОТРАБОТАННЫЕ СОБЫТИЯ
      ArrayList<String> dismissed = intent.getStringArrayListExtra("dismissedEvents");
      if (dismissed != null) {
        dismissedEvents = dismissed;
      }

      ArrayList<Integer> savedReminders = intent.getIntegerArrayListExtra("remindDays");
      if (savedReminders != null) {
        if (isNoReminder) {
          hiddenRemindDays.addAll(savedReminders);
        } else {
          tempRemindDays = savedReminders;
        }
        updateRemindersUI();
      }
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

    btnSave.setOnClickListener(v -> {
      String title = etTitle.getText().toString().trim();
      String note = etNote.getText().toString().trim();

      if (title.isEmpty() || selectedDate == null) {
        Toast.makeText(this, "Заполните название и дату", Toast.LENGTH_SHORT).show();
        return;
      }

      CardTypeConfig selectedType = allSpinnerTypes.get(spinnerType.getSelectedItemPosition());
      Intent resultIntent = new Intent();

      resultIntent.putExtra("isEdit", isEditMode);
      if (isEditMode)
        resultIntent.putExtra("id", editCardId);

      resultIntent.putExtra("title", title);
      resultIntent.putExtra("typeId", selectedType.id);
      resultIntent.putExtra("typeName", selectedType.displayName);
      resultIntent.putExtra("typeColor", selectedType.colorHex);
      resultIntent.putExtra("date", selectedDate.toString());
      resultIntent.putExtra("note", note);
      resultIntent.putStringArrayListExtra("photoPaths", savedPhotoPaths);

      List<Integer> remindersToSave = cbNoReminder.isChecked() ? hiddenRemindDays : tempRemindDays;
      resultIntent.putIntegerArrayListExtra("remindDays", new ArrayList<>(remindersToSave));
      resultIntent.putExtra("noReminder", cbNoReminder.isChecked());

      // ПЕРЕДАЕМ ОТРАБОТАННЫЕ СОБЫТИЯ ОБРАТНО
      resultIntent.putStringArrayListExtra("dismissedEvents", dismissedEvents);

      setResult(RESULT_OK, resultIntent);
      finish();
    });
  }

  private void refreshSpinner(String selectId) {
    allSpinnerTypes.clear();
    allSpinnerTypes.addAll(typeManager.getTypes());
    allSpinnerTypes.addAll(tempTypes);

    List<String> names = new ArrayList<>();
    for (CardTypeConfig c : allSpinnerTypes)
      names.add(c.displayName);

    ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
        names);
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    spinnerType.setAdapter(adapter);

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

  private void showAddReminderDialog() {
    LinearLayout layout = new LinearLayout(this);
    layout.setOrientation(LinearLayout.VERTICAL);
    layout.setPadding(50, 20, 50, 20);

    final EditText input = new EditText(this);
    input.setHint("Например: 30");
    input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    layout.addView(input);

    final Spinner spinner = new Spinner(this);
    String[] units = { "Дней", "Недель", "Месяцев" };
    ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
        units);
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    spinner.setAdapter(adapter);
    layout.addView(spinner);

    new AlertDialog.Builder(this).setTitle("За сколько напомнить?").setView(layout)
        .setPositiveButton("Добавить", (dialog, which) -> {
          String valStr = input.getText().toString().trim();
          if (valStr.isEmpty())
            return;
          int val = Integer.parseInt(valStr);
          int unit = spinner.getSelectedItemPosition();
          int days = val;
          if (unit == 1)
            days = val * 7;
          if (unit == 2)
            days = val * 30;
          if (days > 0) {
            tempRemindDays.add(days);
            updateRemindersUI();
          }
        }).setNegativeButton("Отмена", null).show();
  }

  private void updateRemindersUI() {
    llRemindersContainer.removeAllViews();
    java.util.Collections.sort(tempRemindDays, java.util.Collections.reverseOrder());

    for (int i = 0; i < tempRemindDays.size(); i++) {
      final int days = tempRemindDays.get(i);
      final int index = i;

      // Проверяем, отработано ли это напоминание
      LocalDate reminderDate = selectedDate != null ? selectedDate.minusDays(days) : null;
      boolean isDismissed = false;
      if (reminderDate != null && dismissedEvents != null) {
        for (String s : dismissedEvents) {
          if (LocalDate.parse(s).equals(reminderDate)) {
            isDismissed = true;
            break;
          }
        }
      }

      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(android.view.Gravity.CENTER_VERTICAL);
      row.setPadding(0, 8, 0, 8);

      TextView tv = new TextView(this);
      tv.setText("За " + days + " дн. до истечения");
      tv.setTextSize(16f);
      tv.setLayoutParams(
          new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

      if (isDismissed) {
        // Зачеркиваем и делаем серым
        tv.setPaintFlags(tv.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        tv.setTextColor(android.graphics.Color.parseColor("#9E9E9E"));
      } else {
        ThemeUtils.applyThemeTextColor(this, tv);
      }

      ImageButton btnRemove = new ImageButton(this);
      btnRemove.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
      btnRemove.setBackgroundResource(0);
      btnRemove.setOnClickListener(v -> {
        tempRemindDays.remove(index);
        updateRemindersUI();
      });

      row.addView(tv);
      row.addView(btnRemove);
      llRemindersContainer.addView(row);
    }
  }
}