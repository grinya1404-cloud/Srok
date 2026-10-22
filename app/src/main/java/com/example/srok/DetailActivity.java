package com.example.srok;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.time.LocalDate;
import java.util.Calendar;

public class DetailActivity extends AppCompatActivity {

    private Card currentCard;
    private TextView tvDetailDate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        // Получаем данные из Intent
        long id = getIntent().getLongExtra("id", 0);
        String title = getIntent().getStringExtra("title");
        String typeStr = getIntent().getStringExtra("type");
        String dateStr = getIntent().getStringExtra("date");
        String note = getIntent().getStringExtra("note");

        if (title == null || dateStr == null) {
            finish(); // Если данных нет, закрываем экран
            return;
        }

        currentCard = new Card(id, title, CardType.valueOf(typeStr), LocalDate.parse(dateStr), note);

        // Находим элементы
        TextView tvTitle = findViewById(R.id.tvDetailTitle);
        TextView tvType = findViewById(R.id.tvDetailType);
        tvDetailDate = findViewById(R.id.tvDetailDate);
        TextView tvNote = findViewById(R.id.tvDetailNote);
        Button btnExtend = findViewById(R.id.btnExtend);
        Button btnDelete = findViewById(R.id.btnDelete);

        // Заполняем данными
        tvTitle.setText(currentCard.title);
        tvType.setText(typeLabel(currentCard.type));
        updateDateText();
        tvNote.setText(currentCard.note.isEmpty() ? "Нет заметки" : currentCard.note);

        // Кнопка "Продлить"
        btnExtend.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                currentCard.expiryDate = LocalDate.of(year, month + 1, dayOfMonth);
                updateDateText();
                Toast.makeText(this, "Дата обновлена. Не забудьте сохранить!", Toast.LENGTH_SHORT).show();
                // Сразу возвращаем результат в MainActivity
                returnResult(false); 
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        // Кнопка "Удалить"
        btnDelete.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Удалить карточку?")
                    .setMessage("Вы уверены, что хотите удалить эту запись?")
                    .setPositiveButton("Удалить", (dialog, which) -> returnResult(true))
                    .setNegativeButton("Отмена", null)
                    .show();
        });
    }

    private void updateDateText() {
        tvDetailDate.setText("Срок: " + currentCard.expiryDate.toString() + 
                " (" + StatusUtils.getHumanDate(currentCard.expiryDate) + ")");
    }

    private String typeLabel(CardType type) {
        switch (type) {
            case WARRANTY:  return "Гарантия";
            case INSURANCE: return "Страховка";
            default:        return "Документ";
        }
    }

    // Метод для возврата данных в MainActivity
    private void returnResult(boolean isDeleted) {
        Intent resultIntent = new Intent();
        resultIntent.putExtra("id", currentCard.id);
        resultIntent.putExtra("title", currentCard.title);
        resultIntent.putExtra("type", currentCard.type.name());
        resultIntent.putExtra("date", currentCard.expiryDate.toString());
        resultIntent.putExtra("note", currentCard.note);
        resultIntent.putExtra("isDeleted", isDeleted);
        
        setResult(RESULT_OK, resultIntent);
        finish();
    }
}