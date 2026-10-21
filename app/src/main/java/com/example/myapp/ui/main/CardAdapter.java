package com.example.srok.ui.main;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.srok.R;
import com.example.srok.data.model.Card;
import com.example.srok.data.model.CardType;
import com.example.srok.databinding.ItemCardBinding;
import com.example.srok.utils.StatusUtils;

import java.util.ArrayList;
import java.util.List;

public class CardAdapter extends RecyclerView.Adapter<CardAdapter.VH> {

    public interface OnCardClick {
        void onClick(Card card);
    }

    private final List<Card> items = new ArrayList<>();
    private final OnCardClick listener;

    public CardAdapter(OnCardClick listener) {
        this.listener = listener;
    }

    public void submit(List<Card> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged(); // для MVP; DiffUtil — позже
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
        h.binding.tvTitle.setText(card.title);
        h.binding.tvType.setText(typeLabel(card.type));
        h.binding.tvDate.setText(StatusUtils.getHumanDate(card.expiryDate));

        StatusUtils.Status status = StatusUtils.getStatus(card.expiryDate);

        int bgRes, stripeRes;
        switch (status) {
            case RED:
                bgRes = R.color.bg_red;
                stripeRes = R.color.accent_red;
                break;
            case YELLOW:
                bgRes = R.color.bg_yellow;
                stripeRes = R.color.accent_yellow;
                break;
            default:
                bgRes = R.color.bg_green;
                stripeRes = R.color.accent_green;
        }

        h.binding.rowContainer.setBackgroundColor(
                ContextCompat.getColor(h.itemView.getContext(), bgRes));
        h.binding.statusStripe.setBackgroundColor(
                ContextCompat.getColor(h.itemView.getContext(), stripeRes));

        h.itemView.setOnClickListener(v -> listener.onClick(card));
    }

    private String typeLabel(CardType type) {
        switch (type) {
            case WARRANTY:  return "Гарантия";
            case INSURANCE: return "Страховка";
            default:        return "Документ";
        }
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