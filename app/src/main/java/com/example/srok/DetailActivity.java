package com.example.srok;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;

import android.widget.ImageButton;

public class DetailActivity extends AppCompatActivity {

  private Card currentCard;
  private TextView tvDetailDate;
  private LinearLayout llDetailPhotos;
  private TypeManager typeManager;

  private static final int REQUEST_EDIT_CARD = 300;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_detail);
    typeManager = new TypeManager(this);

    long id = getIntent().getLongExtra("id", 0);
    String title = getIntent().getStringExtra("title");
    String typeId = getIntent().getStringExtra("typeId");
    String dateStr = getIntent().getStringExtra("date");
    String note = getIntent().getStringExtra("note");
    ArrayList<String> photoPaths = getIntent().getStringArrayListExtra("photoPaths");
    boolean noReminder = getIntent().getBooleanExtra("noReminder", false); // <-- ПОЛУЧАЕМ ФЛАГ

    if (title == null || dateStr == null) {
      finish();
      return;
    }

    ArrayList<Integer> remindDays = getIntent().getIntegerArrayListExtra("remindDays");
    currentCard = new Card(id, title, typeId, LocalDate.parse(dateStr), note, photoPaths);
    if (remindDays != null) {
      currentCard.remindDays = remindDays;
    }
    currentCard.noReminder = noReminder; // <-- ПРИСВАИВАЕМ ФЛАГ

    tvDetailDate = findViewById(R.id.tvDetailDate);
    llDetailPhotos = findViewById(R.id.llDetailPhotos);
    ImageButton btnEdit = findViewById(R.id.btnEdit);
    ImageButton btnDelete = findViewById(R.id.btnDelete);
    Button btnExtend = findViewById(R.id.btnExtend);

    updateUI();

    btnExtend.setOnClickListener(v -> {
      Calendar cal = Calendar.getInstance();
      new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
        currentCard.expiryDate = LocalDate.of(year, month + 1, dayOfMonth);
        updateUI();
        returnResult(false);
      }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    });

    btnDelete.setOnClickListener(v -> {
      new AlertDialog.Builder(this).setTitle("Удалить карточку?")
          .setPositiveButton("Удалить", (dialog, which) -> returnResult(true))
          .setNegativeButton("Отмена", null).show();
    });

    btnEdit.setOnClickListener(v -> {
      Intent intent = new Intent(this, AddCardActivity.class);
      intent.putExtra("isEdit", true);
      intent.putExtra("id", currentCard.id);
      intent.putExtra("title", currentCard.title);
      intent.putExtra("typeId", currentCard.typeId);
      intent.putExtra("date", currentCard.expiryDate.toString());
      intent.putExtra("note", currentCard.note);
      intent.putStringArrayListExtra("photoPaths", new ArrayList<>(currentCard.photoPaths));
      intent.putIntegerArrayListExtra("remindDays", new ArrayList<>(currentCard.remindDays));
      intent.putExtra("noReminder", currentCard.noReminder); // <-- ПЕРЕДАЕМ ФЛАГ
      startActivityForResult(intent, REQUEST_EDIT_CARD);
    });
  }

  private void updateUI() {
    TextView tvTitle = findViewById(R.id.tvDetailTitle);
    TextView tvType = findViewById(R.id.tvDetailType);
    TextView tvNote = findViewById(R.id.tvDetailNote);

    android.widget.FrameLayout llBanner = findViewById(R.id.llBanner);

    CardTypeConfig config = typeManager.getTypeById(currentCard.typeId);

    if (llBanner != null && config != null) {
      try {
        llBanner.setBackgroundColor(android.graphics.Color.parseColor(config.colorHex));
      } catch (Exception e) {
        llBanner.setBackgroundColor(android.graphics.Color.GRAY);
      }
    }

    tvTitle.setText(currentCard.title);
    tvType.setText(config.displayName);
    tvDetailDate.setText("Срок: " + currentCard.expiryDate.toString() + " ("
        + StatusUtils.getHumanDate(currentCard.expiryDate) + ")");
    tvNote.setText(
        currentCard.note == null || currentCard.note.isEmpty() ? "Нет заметки" : currentCard.note);

    // БЛОК: Вывод напоминаний
    TextView tvReminders = findViewById(R.id.tvDetailReminders);
    if (currentCard.noReminder) {
      tvReminders.setText("Напоминания отключены");
    } else if (currentCard.remindDays == null || currentCard.remindDays.isEmpty()) {
      tvReminders.setText("Напоминание в день истечения");
    } else {
      android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
      for (int days : currentCard.remindDays) {
        LocalDate reminderDate = currentCard.expiryDate.minusDays(days);
        boolean isDismissed = currentCard.dismissedEvents != null
            && currentCard.dismissedEvents.contains(reminderDate);

        String line = "• За " + days + " дн. до истечения\n";
        int start = sb.length();
        sb.append(line);

        if (isDismissed) {
          // Зачеркиваем и делаем серым
          sb.setSpan(new android.text.style.StrikethroughSpan(), start, start + line.length(),
              android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
          sb.setSpan(
              new android.text.style.ForegroundColorSpan(
                  android.graphics.Color.parseColor("#9E9E9E")),
              start, start + line.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
      }
      tvReminders.setText(sb.toString().trim());
    }

    llDetailPhotos.removeAllViews();
    if (currentCard.photoPaths != null) {
      for (String path : currentCard.photoPaths) {
        ImageView iv = new ImageView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(300, 300);
        lp.setMargins(8, 0, 8, 0);
        iv.setLayoutParams(lp);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        File imgFile = new File(path);
        if (imgFile.exists())
          iv.setImageBitmap(BitmapFactory.decodeFile(path));
        iv.setOnClickListener(v -> {
          Intent intent = new Intent(this, PhotoViewActivity.class);
          intent.putExtra("photoPath", path);
          startActivity(intent);
        });
        llDetailPhotos.addView(iv);
      }
    }
    if (currentCard.note == null || currentCard.note.isEmpty()) {
      tvNote.setVisibility(android.view.View.GONE);
    } else {
      tvNote.setVisibility(android.view.View.VISIBLE);
      tvNote.setText(currentCard.note);
    }
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (requestCode == REQUEST_EDIT_CARD && resultCode == RESULT_OK && data != null) {
      currentCard.title = data.getStringExtra("title");
      currentCard.typeId = data.getStringExtra("typeId");
      currentCard.expiryDate = LocalDate.parse(data.getStringExtra("date"));
      currentCard.note = data.getStringExtra("note");
      currentCard.noReminder = data.getBooleanExtra("noReminder", false); // <-- ПОЛУЧАЕМ ФЛАГ

      String newTypeName = data.getStringExtra("typeName");
      String newTypeColor = data.getStringExtra("typeColor");

      ArrayList<String> newPhotos = data.getStringArrayListExtra("photoPaths");
      if (newPhotos != null)
        currentCard.photoPaths = newPhotos;

      ArrayList<Integer> newReminders = data.getIntegerArrayListExtra("remindDays");
      if (newReminders != null)
        currentCard.remindDays = newReminders;

      updateUI();
      returnResultWithType(false, newTypeName, newTypeColor);
    }
  }

  private void returnResultWithType(boolean isDeleted, String typeName, String typeColor) {
    Intent resultIntent = new Intent();
    resultIntent.putExtra("id", currentCard.id);
    resultIntent.putExtra("title", currentCard.title);
    resultIntent.putExtra("typeId", currentCard.typeId);
    resultIntent.putExtra("typeName", typeName);
    resultIntent.putExtra("typeColor", typeColor);
    resultIntent.putExtra("date", currentCard.expiryDate.toString());
    resultIntent.putExtra("note", currentCard.note);
    resultIntent.putStringArrayListExtra("photoPaths", new ArrayList<>(currentCard.photoPaths));
    resultIntent.putIntegerArrayListExtra("remindDays", new ArrayList<>(currentCard.remindDays));
    resultIntent.putExtra("noReminder", currentCard.noReminder); // <-- ПЕРЕДАЕМ ФЛАГ
    resultIntent.putExtra("isDeleted", isDeleted);
    setResult(RESULT_OK, resultIntent);
    finish();
  }

  private void returnResult(boolean isDeleted) {
    returnResultWithType(isDeleted, null, null);
  }
}