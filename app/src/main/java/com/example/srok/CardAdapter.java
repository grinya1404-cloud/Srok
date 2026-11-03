package com.example.srok;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.srok.databinding.ItemCardBinding;
import java.time.LocalDate;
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

  public void updateData(List<Card> newItems) {
    items.clear();
    items.addAll(newItems);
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

    // Получаем настройки светофора
    SettingsManager settings = new SettingsManager(h.itemView.getContext());
    int redDays = settings.getRedDays();
    int yellowDays = settings.getYellowDays();

    // 1. Название и тип
    h.binding.tvTitle.setText(card.title);
    h.binding.tvType.setText(config.displayName);

    // 2. НИЖНЯЯ СТРОКА: Всегда показываем срок истечения
    h.binding.tvDate.setText(StatusUtils.getHumanDate(card.expiryDate));

    // 3. ВЕРХНЯЯ СТРОКА: Показываем напоминание или статус отложки
    boolean isPostponed = card.postponedUntil != null
        && card.postponedUntil.isAfter(LocalDate.now());

    if (isPostponed) {
      // Если отложено — показываем "Напомнить завтра" в верхней строке
      long daysUntil = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(),
          card.postponedUntil);
      if (daysUntil == 1) {
        h.binding.tvReminder.setText("Напомнить завтра");
      } else {
        h.binding.tvReminder.setText("Напомнить через " + daysUntil + " дн.");
      }
      h.binding.tvReminder.setVisibility(android.view.View.VISIBLE);
    } else if (EventManager.isInPast(card) || card.noReminder) {
      h.binding.tvReminder.setVisibility(android.view.View.GONE);
    } else {
      EventManager.CardEvent mainEvent = EventManager.getMainEvent(card);
      if (mainEvent != null && mainEvent.type.equals("REMINDER")) {
        long daysUntil = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(),
            mainEvent.date);
        if (daysUntil == 0) {
          h.binding.tvReminder.setText("Напомнить сегодня");
        } else if (daysUntil > 0) {
          h.binding.tvReminder.setText("Напомнить через " + daysUntil + " дн.");
        } else {
          h.binding.tvReminder.setText("Напоминание просрочено");
        }
        h.binding.tvReminder.setVisibility(android.view.View.VISIBLE);
      } else {
        h.binding.tvReminder.setVisibility(android.view.View.GONE);
      }
    }

    // 4. Цвета (с учетом настроек)
    StatusUtils.Status status = StatusUtils.getStatus(card.expiryDate, redDays, yellowDays);
    int stripeColor;
    int typeColor = Color.parseColor(config.colorHex);

    switch (status) {
      case RED:
        stripeColor = Color.parseColor("#E53935");
        break;
      case YELLOW:
        stripeColor = Color.parseColor("#F9A825");
        break;
      default: 
        stripeColor = Color.parseColor("#43A047"); // Фиксированный зелёный
    }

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

  public Card getCardAt(int position) {
    if (position >= 0 && position < items.size()) {
      return items.get(position);
    }
    return null;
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