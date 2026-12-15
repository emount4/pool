package ru.mirea.pool.android.ui.adapter;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.util.TypedValue;
import ru.mirea.pool.android.R;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import ru.mirea.pool.android.model.ApiModels.Visit;
import ru.mirea.pool.android.util.PoolRules;

public final class VisitAdapter extends RecyclerView.Adapter<VisitAdapter.Holder> {
    private List<Visit> items = java.util.Arrays.asList();
    private final Set<String> selected;
    private final Consumer<Visit> open;
    private final Runnable selectionChanged;
    private final boolean editable;

    public VisitAdapter(Set<String> selected, boolean editable, Consumer<Visit> open, Runnable selectionChanged) {
        this.selected = selected;
        this.editable = editable;
        this.open = open;
        this.selectionChanged = selectionChanged;
    }

    public void show(List<Visit> rows) { items = rows; notifyDataSetChanged(); }
    @Override public int getItemCount() { return items.size(); }

    @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
        Context context = parent.getContext();
        LinearLayout row = new LinearLayout(context);
        float density = context.getResources().getDisplayMetrics().density;
        int padding = Math.round(density * 12);
        var dimensions = new RecyclerView.LayoutParams(-1, -2);
        dimensions.setMargins(0, 0, 0, Math.round(density * 9));
        row.setLayoutParams(dimensions);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(padding, padding, Math.round(density * 2), padding);
        var card = new GradientDrawable();
        card.setColor(context.getColor(R.color.surface));
        card.setCornerRadius(Math.round(density * 12));
        card.setStroke(Math.max(1, Math.round(density)), context.getColor(R.color.outline));
        row.setBackground(card);
        var feedback = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, feedback, true);
        row.setForeground(context.getDrawable(feedback.resourceId));
        row.setFocusable(true);
        var info = new LinearLayout(context);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(context);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(context.getColor(R.color.ink));
        info.addView(title);
        TextView details = new TextView(context);
        details.setTextSize(13);
        details.setPadding(0, Math.round(density * 3), 0, 0);
        details.setTextColor(context.getColor(R.color.muted));
        info.addView(details);
        row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        CheckBox mark = new CheckBox(context);
        mark.setContentDescription("Выбрать посещение");
        row.addView(mark);
        mark.setVisibility(editable ? android.view.View.VISIBLE : android.view.View.GONE);
        return new Holder(row, title, details, mark);
    }

    @Override public void onBindViewHolder(Holder holder, int position) {
        Visit visit = items.get(position);
        holder.title.setText(visit.visitNumber + " · " + visit.title);
        holder.details.setText(visit.clientName + " · "
                + visit.visitDate + " " + visit.startTime + "\n" + PoolRules.display(visit.status)
                + (visit.archived ? " · Архив" : ""));
        holder.itemView.setOnClickListener(v -> open.accept(visit));
        holder.mark.setOnCheckedChangeListener(null);
        holder.mark.setChecked(selected.contains(visit.id));
        holder.mark.setOnCheckedChangeListener((box, checked) -> {
            if (checked && selected.size() >= 100) {
                box.setChecked(false);
                return;
            }
            if (checked) selected.add(visit.id); else selected.remove(visit.id);
            selectionChanged.run();
        });
    }

    public void selectPage() {
        for (Visit item : items) {
            if (selected.size() >= 100) break;
            selected.add(item.id);
        }
        notifyDataSetChanged();
        selectionChanged.run();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView title, details;
        final CheckBox mark;

        Holder(LinearLayout row, TextView title, TextView details, CheckBox mark) {
            super(row);
            this.title = title;
            this.details = details;
            this.mark = mark;
        }
    }
}
