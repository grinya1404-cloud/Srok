package com.example.srok;

import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;

public class PhotoViewActivity extends AppCompatActivity {

    private ImageView ivFullPhoto;
    private Matrix matrix = new Matrix();
    private float scale = 1f;
    private ScaleGestureDetector scaleDetector;
    private float lastX, lastY;
    private static final int NONE = 0, DRAG = 1, ZOOM = 2;
    private int mode = NONE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_photo_view);

        ivFullPhoto = findViewById(R.id.ivFullPhoto);
        String photoPath = getIntent().getStringExtra("photoPath");

        if (photoPath != null) {
            File imgFile = new File(photoPath);
            if (imgFile.exists()) {
                ivFullPhoto.setImageBitmap(BitmapFactory.decodeFile(imgFile.getAbsolutePath()));
            }
        }

        // Настройка жеста масштабирования (Pinch-to-zoom)
        scaleDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                float scaleFactor = detector.getScaleFactor();
                scale *= scaleFactor;
                scale = Math.max(1f, Math.min(scale, 5f)); // Ограничение от 1х до 5х
                matrix.setScale(scale, scale, detector.getFocusX(), detector.getFocusY());
                ivFullPhoto.setImageMatrix(matrix);
                return true;
            }
        });

        // Перетаскивание фото (если оно увеличено)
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
    }
}