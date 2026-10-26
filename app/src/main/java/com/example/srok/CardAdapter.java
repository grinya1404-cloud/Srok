package com.example.srok;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.srok.databinding.ItemCardBinding;

import java.util.ArrayList;
import java.util.List;

import java.time.LocalDate;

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

  public void updateData(List<Card> newItems) {
    items.clear();
    for (Card c : newItems) {
      Card clone = new Card(c.id, c.title, c.typeId, c.expiryDate, c.note,
          new ArrayList<>(c.photoPaths));
      // Безопасная передача remindDays
      if (c.remindDays != null) {
        clone.remindDays = new ArrayList<>(c.remindDays);
      } else {
        clone.remindDays = new ArrayList<>();
      }
      items.add(clone);
    }
    notifyDataSetChanged();
  }

  @NonNull
  @Override
  public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    ItemCardBinding b = ItemCardBinding.inflate(LayoutInflater.from(parent.getContext()), parent,
        false);
    return new VH(b);
  }

  @Override
  public void onBindViewHolder(@NonNull VH h, int position) {
    Card card = items.get(position);
    CardTypeConfig config = typeManager.getTypeById(card.typeId);

    h.binding.tvTitle.setText(card.title);
    h.binding.tvType.setText(config.displayName);
    // 1. Устанавливаем срок действия
    h.binding.tvDate.setText(StatusUtils.getHumanDate(card.expiryDate));

    // 2. Вычисляем ближайшее напоминание
    if (card.remindDays != null && !card.remindDays.isEmpty()) {
      LocalDate today = LocalDate.now();
      LocalDate nearestFutureReminder = null;
      int nearestDaysBefore = -1;

      // Проходим по всем напоминаниям и ищем самое близкое по дате (но не прошедшее)
      for (int days : card.remindDays) {
        LocalDate reminderDate = card.expiryDate.minusDays(days);

        // Если дата напоминания еще не наступила (или сегодня)
        if (!reminderDate.isBefore(today)) {
          // Если это первое подходящее или его дата раньше, чем у текущего "ближайшего"
          if (nearestFutureReminder == null || reminderDate.isBefore(nearestFutureReminder)) {
            nearestFutureReminder = reminderDate;
            nearestDaysBefore = days;
          }
        }
      }

      if (nearestFutureReminder != null) {
        long daysUntil = java.time.temporal.ChronoUnit.DAYS.between(today, nearestFutureReminder);
        if (daysUntil == 0) {
          h.binding.tvReminder.setText("Напомнить сегодня");
        } else {
          h.binding.tvReminder.setText("Напомнить через " + daysUntil + " дн.");
        }
        h.binding.tvReminder.setVisibility(android.view.View.VISIBLE);
      } else {
        // Все напоминания уже в прошлом
        h.binding.tvReminder.setVisibility(android.view.View.GONE);
      }
    } else {
      h.binding.tvReminder.setVisibility(android.view.View.GONE);
    }
    
    StatusUtils.Status status = StatusUtils.getStatus(card.expiryDate);
    int stripeColor;

    // Базовый цвет типа (из конфига)
    int typeColor = Color.parseColor(config.colorHex);

    // 1. ПОЛОСКА СЛЕВА — зависит от СТАТУСА (светофор)
    switch (status) {
      case RED:
        stripeColor = Color.parseColor("#E53935"); // Красный
        break;
      case YELLOW:
        stripeColor = Color.parseColor("#F9A825"); // Желтый
        break;
      default:
        stripeColor = typeColor; // Зеленый (цвет типа)
    }

    // 2. ФОН КАРТОЧКИ — очень светлый оттенок ЦВЕТА ТИПА
    int bgColor = blendWithWhite(typeColor, 0.92f);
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