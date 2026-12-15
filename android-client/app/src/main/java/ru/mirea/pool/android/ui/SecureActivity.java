package ru.mirea.pool.android.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ContextThemeWrapper;
import ru.mirea.pool.android.R;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.button.MaterialButton;
import java.util.function.Consumer;
import retrofit2.*;
import ru.mirea.pool.android.PoolApp;
import ru.mirea.pool.android.net.*;
import ru.mirea.pool.android.model.ApiModels.CurrentUser;

public abstract class SecureActivity extends AppCompatActivity {
    protected LinearLayout panel;


    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    protected final ApiProvider api() { return ((PoolApp) getApplication()).api(); }
    protected final PoolApi rest() { return api().secureApi(); }
    protected final CurrentUser user() { return api().session().user(); }

    protected final boolean requireSession() {
        if (user() != null && !user().passwordChangeRequired && api().session().hasAccessToken()) return true;
        root(LoginActivity.class);
        return false;
    }

    protected final void root(Class<?> target) {
        startActivity(new Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    protected final void open(Class<?> target) { startActivity(new Intent(this, target)); }

    protected final void screen(String title, boolean scroll) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.background));
        root.setFocusableInTouchMode(true);

        LinearLayout header = row(root);
        header.setGravity(Gravity.CENTER_VERTICAL);
        if (!isTaskRoot() && !(this instanceof MainActivity) && !(this instanceof LoginActivity)) {
            MaterialButton back = new MaterialButton(new ContextThemeWrapper(this,
                    com.google.android.material.R.style.Widget_MaterialComponents_Button_TextButton));
            back.setText("‹");
            back.setTextSize(25);
            back.setContentDescription("Назад");
            back.setMinWidth(0);
            back.setPadding(0, 0, 0, 0);
            back.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
            header.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        }
        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextSize(22);
        heading.setTextColor(getColor(R.color.ink));
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setPadding(dp(4), dp(6), 0, dp(8));
        heading.setMinHeight(dp(48));
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(0, dp(8), 0, dp(12));
        View content = panel;
        if (scroll) {
            ScrollView container = new ScrollView(this);
            container.setFillViewport(true);
            container.setClipToPadding(false);
            container.addView(panel);
            content = container;
        }
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            var bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left + dp(12), bars.top + dp(4), bars.right + dp(12), bars.bottom + dp(6));
            return insets;
        });
        setContentView(root);
        root.requestFocus();
        ViewCompat.requestApplyInsets(root);
    }

    protected final LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(12), dp(10), dp(12), dp(10));
        return layout;
    }

    protected final LinearLayout card(LinearLayout parent) {
        LinearLayout content = column();
        content.setBackground(fieldBackground());
        var dimensions = new LinearLayout.LayoutParams(-1, -2);
        dimensions.bottomMargin = dp(12);
        parent.addView(content, dimensions);
        return content;
    }

    protected final void section(LinearLayout parent, String title) {
        TextView heading = label(parent, title);
        heading.setPadding(dp(4), dp(12), dp(4), dp(4));
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    }

    protected final LinearLayout row(LinearLayout parent) {
        LinearLayout layout = new LinearLayout(this);
        parent.addView(layout);
        return layout;
    }

    protected final int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    protected final TextView label(LinearLayout parent, String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(14);
        view.setTextColor(getColor(R.color.ink));
        view.setPadding(dp(4), dp(4), dp(4), dp(4));
        parent.addView(view);
        return view;
    }

    protected final EditText field(LinearLayout parent, String hint, String value, int type) {
        TextView caption = label(parent, hint);
        caption.setTextSize(12);
        caption.setTextColor(getColor(R.color.muted));
        caption.setPadding(dp(4), dp(9), dp(4), dp(4));
        EditText view = new EditText(this);
        view.setId(View.generateViewId());
        caption.setLabelFor(view.getId());
        view.setTextSize(14);
        view.setTextColor(getColor(R.color.ink));
        view.setHintTextColor(getColor(R.color.muted));
        view.setMinHeight(dp(48));
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
        view.setBackground(fieldBackground());
        view.setHint(hint);
        view.setInputType(type);
        view.setSaveEnabled(false);
        view.setText(value);
        var dimensions = new LinearLayout.LayoutParams(-1, -2);
        dimensions.bottomMargin = dp(6);
        parent.addView(view, dimensions);
        return view;
    }

    protected final EditText field(LinearLayout parent, String hint, String value) {
        return field(parent, hint, value, InputType.TYPE_CLASS_TEXT);
    }

    protected final CheckBox check(LinearLayout parent, String caption, boolean checked) {
        CheckBox view = new CheckBox(this);
        view.setText(caption);
        view.setChecked(checked);
        view.setTextSize(14);
        view.setMinHeight(dp(48));
        parent.addView(view);
        return view;
    }

    protected final MaterialButton button(LinearLayout parent, String caption, Runnable action) {
        return actionButton(parent, caption, action, false);
    }

    protected final MaterialButton primary(LinearLayout parent, String caption, Runnable action) {
        return actionButton(parent, caption, action, true);
    }

    private MaterialButton actionButton(LinearLayout parent, String caption, Runnable action, boolean primary) {
        MaterialButton view = new MaterialButton(this);
        view.setText(caption);
        view.setTextSize(13);
        view.setAllCaps(false);
        view.setLetterSpacing(0);
        view.setMinWidth(0);
        view.setMinimumWidth(0);
        view.setMinHeight(dp(48));
        view.setPadding(dp(8), 0, dp(8), 0);
        view.setCornerRadius(dp(12));
        if (!primary) {
            view.setBackgroundTintList(ColorStateList.valueOf(getColor(R.color.tint)));
            view.setTextColor(getColor(R.color.primary_dark));
        }
        view.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams dimensions = parent.getOrientation() == LinearLayout.HORIZONTAL
                ? new LinearLayout.LayoutParams(0, -2, 1)
                : new LinearLayout.LayoutParams(-1, -2);
        dimensions.setMargins(dp(3), dp(2), dp(3), dp(2));
        parent.addView(view, dimensions);
        return view;
    }

    private GradientDrawable fieldBackground() {
        GradientDrawable background = new GradientDrawable();
        background.setColor(getColor(R.color.surface));
        background.setCornerRadius(dp(12));
        background.setStroke(dp(1), getColor(R.color.outline));
        return background;
    }

    protected final <T> Spinner choices(LinearLayout parent, String title, java.util.List<T> values, int selected) {
        label(parent, title);
        Spinner spinner = new Spinner(this);
        spinner.setMinimumHeight(dp(48));
        spinner.setPadding(dp(8), 0, dp(8), 0);
        spinner.setBackgroundTintList(ColorStateList.valueOf(getColor(R.color.primary)));
        var adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        if (!values.isEmpty()) spinner.setSelection(Math.max(0, selected));
        parent.addView(spinner);
        return spinner;
    }

    protected final void form(String title, LinearLayout fields, java.util.function.BooleanSupplier save) {
        form(title, fields, save, null);
    }

    protected final void form(String title, LinearLayout fields, java.util.function.BooleanSupplier save, Runnable reset) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(fields);
        var builder = new MaterialAlertDialogBuilder(this).setTitle(title).setView(scroll)
                .setNegativeButton("Назад", null).setPositiveButton(reset == null ? "Сохранить" : "Применить", null);
        if (reset != null) builder.setNeutralButton("Сбросить", (dialog, button) -> reset.run());
        var dialog = builder.create();
        dialog.setOnShowListener(v -> dialog.getButton(-1).setOnClickListener(b -> {
            if (save.getAsBoolean()) dialog.dismiss();
        }));
        dialog.show();
    }

    protected final void confirm(String caption, String detail, Runnable action) {
        new MaterialAlertDialogBuilder(this).setTitle(caption).setMessage(detail).setNegativeButton("Отмена", null)
                .setPositiveButton("Подтвердить", (d, w) -> action.run()).show();
    }

    protected final void message(String text) {
        new MaterialAlertDialogBuilder(this).setMessage(text).setPositiveButton("ОК", null).show();
    }

    protected final void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show(); }
    protected static String value(EditText input) { return input.getText().toString().trim(); }

    protected final <T> void call(Call<T> call, Consumer<T> success) { call(call, success, this::message); }

    protected final <T> void call(Call<T> call, Consumer<T> success, Consumer<String> error) {
        call.enqueue(new Callback<>() {
            @Override public void onResponse(Call<T> source, Response<T> response) {
                if (isFinishing() || isDestroyed()) {
                    if (response.body() instanceof okhttp3.ResponseBody body) body.close();
                    return;
                }
                if (response.isSuccessful()) {
                    success.accept(response.body());
                } else if (response.code() == 401 && !(SecureActivity.this instanceof LoginActivity)) {
                    api().session().clear();
                    root(LoginActivity.class);
                } else {
                    error.accept(ApiErrorUtil.message(response));
                }
            }

            @Override public void onFailure(Call<T> source, Throwable failure) {
                if (isFinishing() || isDestroyed() || source.isCanceled()) return;
                if (user() == null && !(SecureActivity.this instanceof LoginActivity)) root(LoginActivity.class);
                else error.accept(ApiErrorUtil.throwable(failure));
            }
        });
    }
}
