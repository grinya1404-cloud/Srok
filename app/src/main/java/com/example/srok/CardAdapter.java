package com.example.srok;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.srok.databinding.ItemCardBinding;

import java.util.ArrayList;
import java.util.List;

public class CardAdapter extends RecyclerView.Adapter<CardAdapter.VH> {

    public interface OnCardClick {
        void onClick(Card card);
    }

    private final List<Card> items = new ArrayList<>();
    private final OnCardClick listener;
    private final TypeManager typeManager;

    public CardAdapter(OnCardClick listener, TypeManager typeManager) {
        this.listener = listener;
        this.typeManager = typeManager;
    }

    public void submit(List<Card> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCardBinding b = ItemCardBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new VH(b);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Card card = items.get(position);
        CardTypeConfig config = typeManager.getTypeById(card.typeId);

        h.binding.tvTitle.setText(card.title);
        h.binding.tvType.setText(config.displayName);
        h.binding.tvDate.setText(StatusUtils.getHumanDate(card.expiryDate));

        StatusUtils.Status status = StatusUtils.getStatus(card.expiryDate);
        int stripeColor;
        int bgColor;

        // Базовый цвет типа (из конфига)
        int typeColor = Color.parseColor(config.colorHex);

        // Корректируем в зависимости от светофора
        switch (status) {
            case RED:
                stripeColor = Color.parseColor("#E53935"); // Красный светофор
                bgColor = Color.parseColor("#FFEBEE");
                break;
            case YELLOW:
                stripeColor = Color.parseColor("#F9A825"); // Желтый
                bgColor = Color.parseColor("#FFF8E1");
                break;
            default:
                stripeColor = typeColor; // Зеленый светофор = цвет типа
                // Делаем фон очень светлым (смешиваем с белым)
                bgColor = blendWithWhite(typeColor, 0.9f);
        }

        h.binding.rowContainer.setBackgroundColor(bgColor);
        h.binding.statusStripe.setBackgroundColor(stripeColor);

        h.itemView.setOnClickListener(v -> listener.onClick(card));
    }

    // Вспомогательный метод для осветления цвета
    private int blendWithWhite(int color, float factor) {
        int r = (int) (Color.red(color) + (255 - Color.red(color)) * factor);
        int g = (int) (Color.green(color) + (255 - Color.green(color)) * factor);
        int b = (int) (Color.blue(color) + (255 - Color.blue(color)) * factor);
        return Color.rgb(r, g, b);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemCardBinding binding;
        VH(ItemCardBinding b) {
            super(b.getRoot());
            this.binding = b;
        }
    }
}