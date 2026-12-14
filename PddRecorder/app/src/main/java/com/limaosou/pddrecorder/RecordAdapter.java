package com.limaosou.pddrecorder;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Locale;

public class RecordAdapter extends RecyclerView.Adapter<RecordAdapter.VH> {

    public interface OnItemClickListener {
        void onEdit(Record r);
        void onDelete(Record r);
    }

    private List<Record> items;
    private OnItemClickListener listener;

    public RecordAdapter(List<Record> items) { this.items = items; }

    public void setItems(List<Record> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    public void setOnItemClickListener(OnItemClickListener l) { this.listener = l; }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvDate, tvProduct, tvPrice, tvSub, tvMeta;
        View btnEdit, btnDel;
        VH(View v) {
            super(v);
            tvDate = v.findViewById(R.id.tvDate);
            tvProduct = v.findViewById(R.id.tvProduct);
            tvPrice = v.findViewById(R.id.tvPrice);
            tvSub = v.findViewById(R.id.tvSub);
            tvMeta = v.findViewById(R.id.tvMeta);
            btnEdit = v.findViewById(R.id.btnEdit);
            btnDel = v.findViewById(R.id.btnDel);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_record, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        Record r = items.get(pos);
        h.tvDate.setText(r.date);
        h.tvProduct.setText(r.product);
        h.tvPrice.setText(String.format(Locale.getDefault(), "¥%.2f", r.price));
        h.tvSub.setText(String.format(Locale.getDefault(), "×%d  =  ¥%.2f", r.qty, r.price * r.qty));
        StringBuilder meta = new StringBuilder();
        if (!android.text.TextUtils.isEmpty(r.shop)) meta.append(r.shop).append("  ");
        if (!android.text.TextUtils.isEmpty(r.category)) meta.append("[").append(r.category).append("]  ");
        if (!android.text.TextUtils.isEmpty(r.note)) meta.append(r.note);
        h.tvMeta.setText(meta.toString());
        h.btnEdit.setOnClickListener(v -> { if (listener != null) listener.onEdit(r); });
        h.btnDel.setOnClickListener(v -> { if (listener != null) listener.onDelete(r); });
    }

    @Override
    public int getItemCount() { return items == null ? 0 : items.size(); }
}
