package com.example.srok;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;

public class DetailActivity extends AppCompatActivity {

    private Card currentCard;
    private TextView tvDetailDate;
    private LinearLayout llDetailPhotos;

    private static final int REQUEST_EDIT_CARD = 300;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        long id = getIntent().getLongExtra("id", 0);
        String title = getIntent().getStringExtra("title");
        String typeStr = getIntent().getStringExtra("type");
        String dateStr = getIntent().getStringExtra("date");
        String note = getIntent().getStringExtra("note");
        ArrayList<String> photoPaths = getIntent().getStringArrayListExtra("photoPaths");

        if (title == null || dateStr == null) {
            finish();
            return;
        }

        currentCard = new Card(id, title, CardType.valueOf(typeStr), LocalDate.parse(dateStr), note, photoPaths);

        TextView tvTitle = findViewById(R.id.tvDetailTitle);
        TextView tvType = findViewById(R.id.tvDetailType);
        tvDetailDate = findViewById(R.id.tvDetailDate);
        TextView tvNote = findViewById(R.id.tvDetailNote);
        llDetailPhotos = findViewById(R.id.llDetailPhotos);
        Button btnExtend = findViewById(R.id.btnExtend);
        Button btnDelete = findViewById(R.id.btnDelete);
        Button btnEdit = findViewById(R.id.btnEdit); // Новая кнопка

        updateUI();

        // Кнопка "Продлить"
        btnExtend.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                currentCard.expiryDate = LocalDate.of(year, month + 1, dayOfMonth);
                updateUI();
                returnResult(false);
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        // Кнопка "Удалить"
        btnDelete.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Удалить карточку?")
                    .setMessage("Вы уверены?")
                    .setPositiveButton("Удалить", (dialog, which) -> returnResult(true))
                    .setNegativeButton("Отмена", null)
                    .show();
        });

        // Кнопка "Редактировать"
        btnEdit.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddCardActivity.class);
            intent.putExtra("isEdit", true);
            intent.putExtra("id", currentCard.id);
            intent.putExtra("title", currentCard.title);
            intent.putExtra("type", currentCard.type.name());
            intent.putExtra("date", currentCard.expiryDate.toString());
            intent.putExtra("note", currentCard.note);
            intent.putStringArrayListExtra("photoPaths", new ArrayList<>(currentCard.photoPaths));
            startActivityForResult(intent, REQUEST_EDIT_CARD);
        });
    }

    private void updateUI() {
        TextView tvTitle = findViewById(R.id.tvDetailTitle);
        TextView tvType = findViewById(R.id.tvDetailType);
        TextView tvNote = findViewById(R.id.tvDetailNote);

        tvTitle.setText(currentCard.title);
        tvType.setText(typeLabel(currentCard.type));
        tvDetailDate.setText("Срок: " + currentCard.expiryDate.toString() + 
                " (" + StatusUtils.getHumanDate(currentCard.expiryDate) + ")");
        tvNote.setText(currentCard.note == null || currentCard.note.isEmpty() ? "Нет заметки" : currentCard.note);

        // Отображение фото
        llDetailPhotos.removeAllViews();
        if (currentCard.photoPaths != null) {
            for (String path : currentCard.photoPaths) {
                ImageView iv = new ImageView(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(300, 300);
                lp.setMargins(8, 0, 8, 0);
                iv.setLayoutParams(lp);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);

                File imgFile = new File(path);
                if (imgFile.exists()) {
                    iv.setImageBitmap(BitmapFactory.decodeFile(path));
                }

                // Открытие на полный экран
                iv.setOnClickListener(v -> {
                    Intent intent = new Intent(this, PhotoViewActivity.class);
                    intent.putExtra("photoPath", path);
                    startActivity(intent);
                });

                llDetailPhotos.addView(iv);
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_EDIT_CARD && resultCode == RESULT_OK && data != null) {
            // Обновляем данные из отредактированной карточки
            currentCard.title = data.getStringExtra("title");
            currentCard.type = CardType.valueOf(data.getStringExtra("type"));
            currentCard.expiryDate = LocalDate.parse(data.getStringExtra("date"));
            currentCard.note = data.getStringExtra("note");
            ArrayList<String> newPhotos = data.getStringArrayListExtra("photoPaths");
            if (newPhotos != null) {
                currentCard.photoPaths = newPhotos;
            }
            
            updateUI(); // Перерисовываем экран
            returnResult(false); // Отправляем обновления в MainActivity
        }
    }

    private String typeLabel(CardType type) {
        switch (type) {
            case WARRANTY:  return "Гарантия";
            case INSURANCE: return "Страховка";
            default:        return "Документ";
        }
    }

    private void returnResult(boolean isDeleted) {
        Intent resultIntent = new Intent();
        resultIntent.putExtra("id", currentCard.id);
        resultIntent.putExtra("title", currentCard.title);
        resultIntent.putExtra("type", currentCard.type.name());
        resultIntent.putExtra("date", currentCard.expiryDate.toString());
        resultIntent.putExtra("note", currentCard.note);
        resultIntent.putStringArrayListExtra("photoPaths", new ArrayList<>(currentCard.photoPaths));
        resultIntent.putExtra("isDeleted", isDeleted);
        
        setResult(RESULT_OK, resultIntent);
        finish();
    }
}