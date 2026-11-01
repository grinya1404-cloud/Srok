package com.example.srok;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.util.List;

public class LogActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_log);

        LogManager logManager = new LogManager(this);
        TextView tvLogs = findViewById(R.id.tvLogs);
        Button btnClear = findViewById(R.id.btnClearLogs);

        loadLogs(logManager, tvLogs);

        btnClear.setOnClickListener(v -> {
            logManager.clearLogs();
            loadLogs(logManager, tvLogs);
        });
    }

    private void loadLogs(LogManager logManager, TextView tvLogs) {
        List<String> logs = logManager.getLogs();
        if (logs.isEmpty()) {
            tvLogs.setText("Логи пусты");
        } else {
            StringBuilder sb = new StringBuilder();
            for (String log : logs) {
                sb.append(log).append("\n\n");
            }
            tvLogs.setText(sb.toString());
        }
    }
}