package com.example.srok;

import android.content.Context;
import android.util.TypedValue;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

public class ThemeUtils {

    /**
     * Устанавливает цвет текста для TextView в зависимости от текущей темы (светлая/тёмная).
     * Использует системный атрибут ?android:attr/textColorPrimary.
     */
    public static void applyThemeTextColor(Context context, TextView textView) {
        TypedValue typedValue = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.textColorPrimary, typedValue, true);

        if (typedValue.resourceId != 0) {
            textView.setTextColor(ContextCompat.getColorStateList(context, typedValue.resourceId));
        } else {
            textView.setTextColor(typedValue.data);
        }
    }
}