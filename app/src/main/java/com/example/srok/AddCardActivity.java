package com.example.srok;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.time.LocalDate;
import java.util.Calendar;

public class AddCardActivity extends AppCompatActivity {

    private EditText etTitle, etNote;
    private Spinner spinnerType;
    private Button btnPickDate, btnSave;
    private LocalDate selectedDate = null;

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
        String[] types = {"Гарантия", "Документ", "Страховка"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, types);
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
                case 1: type = CardType.DOCUMENT; break;
                case 2: type = CardType.INSURANCE; break;
                default: type = CardType.WARRANTY;
            }

            // Передаем данные назад в MainActivity
            Intent resultIntent = new Intent();
            resultIntent.putExtra("title", title);
            resultIntent.putExtra("type", type.name());
            resultIntent.putExtra("date", selectedDate.toString());
            resultIntent.putExtra("note", note);
            
            setResult(RESULT_OK, resultIntent);
            finish();
        });
    }
}