package com.example.srok;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.net.Uri;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import java.io.File;

public class PhotoViewActivity extends AppCompatActivity {

    private ImageView ivFullPhoto;
    private Matrix matrix = new Matrix();
    private float scale = 1f;
    private ScaleGestureDetector scaleDetector;
    
    private float lastX, lastY;
    private static final int NONE = 0, DRAG = 1, ZOOM = 2;
    private int mode = NONE;
    
    private String photoPath;
    private Bitmap currentBitmap;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_photo_view);

        ivFullPhoto = findViewById(R.id.ivFullPhoto);
        Button btnZoomIn = findViewById(R.id.btnZoomIn);
        Button btnZoomOut = findViewById(R.id.btnZoomOut);
        ImageButton btnShare = findViewById(R.id.btnShare);

        photoPath = getIntent().getStringExtra("photoPath");

        // Загружаем фото и центрируем его
        if (photoPath != null) {
            File imgFile = new File(photoPath);
            if (imgFile.exists()) {
                currentBitmap = BitmapFactory.decodeFile(imgFile.getAbsolutePath());
                ivFullPhoto.setImageBitmap(currentBitmap);
                
                // Центрируем при открытии
                ivFullPhoto.post(() -> centerImage());
            }
        }

        // Зум пальцами (Pinch-to-zoom)
        scaleDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                float scaleFactor = detector.getScaleFactor();
                float newScale = scale * scaleFactor;
                if (newScale >= 1f && newScale <= 5f) {
                    scale = newScale;
                    matrix.postScale(scaleFactor, scaleFactor, detector.getFocusX(), detector.getFocusY());
                    ivFullPhoto.setImageMatrix(matrix);
                }
                return true;
            }
        });

        // Перетаскивание (только если увеличено)
        ivFullPhoto.setOnTouchListener((v, event) -> {
            scaleDetector.onTouchEvent(event);
            PointF curr = new PointF(event.getX(), event.getY());

            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = curr.x;
                    lastY = curr.y;
                    mode = DRAG;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (mode == DRAG && scale > 1f) {
                        float dx = curr.x - lastX;
                        float dy = curr.y - lastY;
                        matrix.postTranslate(dx, dy);
                        ivFullPhoto.setImageMatrix(matrix);
                        lastX = curr.x;
                        lastY = curr.y;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_POINTER_UP:
                    mode = NONE;
                    break;
            }
            return true;
        });

        // Кнопка "+"
        btnZoomIn.setOnClickListener(v -> {
            if (scale < 5f) {
                scale += 0.5f;
                matrix.postScale(1.5f, 1.5f, ivFullPhoto.getWidth() / 2f, ivFullPhoto.getHeight() / 2f);
                ivFullPhoto.setImageMatrix(matrix);
            }
        });

        // Кнопка "−"
        btnZoomOut.setOnClickListener(v -> {
            if (scale > 1f) {
                scale -= 0.5f;
                if (scale < 1f) scale = 1f;
                matrix.postScale(0.66f, 0.66f, ivFullPhoto.getWidth() / 2f, ivFullPhoto.getHeight() / 2f);
                ivFullPhoto.setImageMatrix(matrix);
                if (scale == 1f) centerImage(); // Если вернулись к 1х, центрируем
            }
        });

        // Кнопка "Поделиться"
        btnShare.setOnClickListener(v -> {
            if (photoPath == null) return;
            try {
                File file = new File(photoPath);
                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", file);
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("image/jpeg");
                shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(shareIntent, "Поделиться фото"));
            } catch (Exception e) {
                Toast.makeText(this, "Ошибка при отправке", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // Метод для центрирования фото
    private void centerImage() {
        if (currentBitmap == null) return;
        float viewWidth = ivFullPhoto.getWidth();
        float viewHeight = ivFullPhoto.getHeight();
        float imgWidth = currentBitmap.getWidth();
        float imgHeight = currentBitmap.getHeight();

        // Считаем масштаб, чтобы фото вписалось в экран (fitCenter)
        float scaleX = viewWidth / imgWidth;
        float scaleY = viewHeight / imgHeight;
        float initialScale = Math.min(scaleX, scaleY);
        
        scale = 1f; // Сбрасываем базовый масштаб
        matrix.reset();
        // Сдвигаем в центр
        matrix.postTranslate((viewWidth - imgWidth) / 2f, (viewHeight - imgHeight) / 2f);
        // Применяем начальный масштаб
        matrix.postScale(initialScale, initialScale, viewWidth / 2f, viewHeight / 2f);
        
        ivFullPhoto.setImageMatrix(matrix);
    }
}