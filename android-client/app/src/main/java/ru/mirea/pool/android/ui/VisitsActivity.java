package ru.mirea.pool.android.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.*;
import retrofit2.Call;
import ru.mirea.pool.android.model.ApiModels.*;
import ru.mirea.pool.android.ui.adapter.VisitAdapter;
import ru.mirea.pool.android.util.PoolRules;

public final class VisitsActivity extends SecureActivity {
    private final Map<String, String> filters = new LinkedHashMap<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private final ExecutorService files = Executors.newSingleThreadExecutor();
    private int page, pages;
    private EditText query;
    private TextView pagination, empty;
    private SwipeRefreshLayout refresh;
    private VisitAdapter adapter;
    private Call<Page<Visit>> loading;
    private final ArrayList<String> selectionSnapshot = new ArrayList<>();
    private final Map<String, String> exportFilters = new LinkedHashMap<>();
    private final androidx.activity.result.ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> { if (uri != null) chooseImportMode(uri); });
    private final androidx.activity.result.ActivityResultLauncher<String> saver = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"), uri -> { if (uri != null) export(uri); });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        if (state != null) {
            page = state.getInt("page");
            Bundle saved = state.getBundle("filters");
            if (saved != null) for (String key : saved.keySet()) filters.put(key, saved.getString(key));
            Bundle pending = state.getBundle("export");
            if (pending != null) for (String key : pending.keySet()) exportFilters.put(key, pending.getString(key));
            ArrayList<String> ids = state.getStringArrayList("selected");
            if (ids != null) selected.addAll(ids);
        }
        if (state == null) filters.put("archived", "false");
        screen("Посещения", false);
        query = field(panel, "Номер, название, клиент или телефон", filters.getOrDefault("query", ""));
        LinearLayout search = row(panel);
        button(search, "Найти", () -> { put("query", value(query)); page = 0; load(); });
        button(search, "Фильтры", this::editFilters);
        if (user().edits()) {
            LinearLayout commands = row(panel);
            primary(commands, "Создать", () -> open(VisitEditActivity.class));
            button(commands, "Выбранные", this::bulk);
            button(commands, "Ещё", this::visitActions);
        } else {
            button(panel, "Ещё", this::visitActions);
        }
        LinearLayout nav = row(panel);
        nav.setGravity(android.view.Gravity.CENTER_VERTICAL);
        button(nav, "Пред.", () -> { if (page > 0) { page--; load(); } });
        pagination = label(nav, "");
        button(nav, "След.", () -> { if (page + 1 < pages) { page++; load(); } });
        empty = label(panel, "Посещения не найдены");
        empty.setVisibility(android.view.View.GONE);
        refresh = new SwipeRefreshLayout(this);
        RecyclerView list = new RecyclerView(this);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new VisitAdapter(selected, user().edits(), visit -> startActivity(
                new Intent(this, VisitDetailActivity.class).putExtra("id", visit.id)), this::pageText);
        list.setAdapter(adapter);
        refresh.addView(list);
        panel.addView(refresh, new LinearLayout.LayoutParams(-1, 0, 1));
        refresh.setOnRefreshListener(this::load);
    }

    @Override protected void onResume() {
        super.onResume();
        if (refresh != null && requireSession()) load();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("page", page);
        Bundle saved = new Bundle();
        filters.forEach(saved::putString);
        state.putBundle("filters", saved);
        Bundle pending = new Bundle();
        exportFilters.forEach(pending::putString);
        state.putBundle("export", pending);
        state.putStringArrayList("selected", new ArrayList<>(selected));
    }

    @Override protected void onDestroy() {
        if (loading != null) loading.cancel();
        files.shutdown();
        super.onDestroy();
    }

    private void load() {
        if (loading != null) loading.cancel();
        refresh.setRefreshing(true);
        loading = rest().visits(new LinkedHashMap<>(filters), page, 20);
        Call<Page<Visit>> request = loading;
        call(request, data -> {
            if (request != loading) return;
            pages = data.totalPages;
            if (page > 0 && page >= pages) {
                page = Math.max(0, pages - 1);
                load();
                return;
            }
            refresh.setRefreshing(false);
            adapter.show(data.items);
            empty.setVisibility(data.items.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
            pageText();
        }, error -> {
            if (request != loading) return;
            refresh.setRefreshing(false);
            message(error);
        });
    }

    private void pageText() {
        pagination.setText("  " + (page + 1) + "/" + Math.max(1, pages)
                + (selected.isEmpty() ? "" : " · " + selected.size() + " выбрано") + "  ");
    }

    private void put(String key, String value) {
        if (value.trim().isEmpty()) filters.remove(key); else filters.put(key, value);
    }

    private void editFilters() {
        call(rest().lanes(), lanes -> {
            LinearLayout form = column();
            Map<String, EditText> text = new LinkedHashMap<>();
            text.put("tag", field(form, "Тег", filters.get("tag")));
            text.put("from", field(form, "С даты (ГГГГ-ММ-ДД)", filters.get("from")));
            text.put("to", field(form, "По дату (ГГГГ-ММ-ДД)", filters.get("to")));
            text.put("duration", field(form, "Длительность, мин", filters.get("duration"), 2));
            List<String> numbers = new ArrayList<>(java.util.Arrays.asList(""));
            List<String> captions = new ArrayList<>(java.util.Arrays.asList("Все"));
            for (Lane lane : lanes) { numbers.add(String.valueOf(lane.number)); captions.add(lane.toString()); }
            var lane = choices(form, "Дорожка", captions, numbers.indexOf(filters.getOrDefault("lane", "")));
            var status = filterChoices(form, "Статус", "status", PoolRules.STATUSES);
            var priority = filterChoices(form, "Приоритет", "priority", java.util.Arrays.asList("STANDARD", "ELEVATED", "HIGH"));
            var archived = filterChoices(form, "Архив", "archived", java.util.Arrays.asList("true", "false"), java.util.Arrays.asList("Да", "Нет"));
            var individual = filterChoices(form, "Индивидуальное", "individual", java.util.Arrays.asList("true", "false"), java.util.Arrays.asList("Да", "Нет"));
            var comparison = filterChoices(form, "Сравнение длительности", "comparison", java.util.Arrays.asList("EQ","LT","LTE","GT","GTE"),
                    java.util.Arrays.asList("=", "<", "≤", ">", "≥"));
            var sort = filterChoices(form, "Сортировка", "sort", java.util.Arrays.asList("visitDate", "durationMinutes", "visitNumber"),
                    java.util.Arrays.asList("Дата", "Длительность", "Номер"));
            var descending = check(form, "По убыванию", Boolean.parseBoolean(filters.get("descending")));
            form("Фильтры", form, () -> {
                for (String key : java.util.Arrays.asList("from", "to")) {
                    EditText input = text.get(key);
                    if (!value(input).isEmpty() && !PoolRules.validDate(value(input))) {
                        input.setError("Используйте формат ГГГГ-ММ-ДД");
                        return false;
                    }
                }
                text.forEach((key, input) -> put(key, value(input)));
                put("lane", numbers.get(lane.getSelectedItemPosition()));
                for (FilterChoice choice : java.util.Arrays.asList(status, priority, archived, individual, comparison, sort)) {
                    put(choice.key, choice.values.get(choice.spinner.getSelectedItemPosition()));
                }
                put("descending", String.valueOf(descending.isChecked()));
                page = 0;
                load();
                return true;
            }, () -> {
                filters.clear();
                filters.put("archived", "false");
                query.setText("");
                page = 0;
                load();
            });
        });
    }

    private FilterChoice filterChoices(LinearLayout form, String title, String key, List<String> values) {
        List<String> labels = new ArrayList<>();
        for (String value : values) labels.add(PoolRules.display(value));
        return filterChoices(form, title, key, values, labels);
    }

    private FilterChoice filterChoices(LinearLayout form, String title, String key, List<String> values, List<String> labels) {
        List<String> keys = new ArrayList<>();
        keys.add("");
        keys.addAll(values);
        List<String> captions = new ArrayList<>();
        captions.add("По умолчанию");
        captions.addAll(labels);
        return new FilterChoice(key, keys, choices(form, title, captions, keys.indexOf(filters.getOrDefault(key, ""))));
    }
    private record FilterChoice(String key, List<String> values, android.widget.Spinner spinner) {}

    private void bulk() {
        if (selected.isEmpty()) { toast("Отметьте посещения в списке"); return; }
        selectionSnapshot.clear();
        selectionSnapshot.addAll(selected);
        LinearLayout form = column();
        var action = choices(form, "Операция", java.util.Arrays.asList("Архивировать", "Восстановить", "Изменить статус", "Добавить тег", "Удалить тег"), 0);
        var status = choices(form, "Новый статус", PoolRules.statusLabels(), 0);
        EditText tag = field(form, "Тег для добавления или удаления", "");
        form("Выбрано записей · " + selectionSnapshot.size(), form, () -> {
            int index = action.getSelectedItemPosition();
            if (index >= 3 && value(tag).trim().isEmpty()) { tag.setError("Введите тег"); return false; }
            String command = java.util.Arrays.asList("ARCHIVE", "RESTORE", "STATUS", "ADD_TAG", "REMOVE_TAG").get(index);
            var request = new BulkRequest(new ArrayList<>(selectionSnapshot), command,
                    index == 2 ? PoolRules.STATUSES.get(status.getSelectedItemPosition()) : null,
                    index >= 3 ? value(tag) : null);
            call(rest().bulk(request), result -> { selected.clear(); showResults(result); load(); });
            return true;
        });
    }

    private void visitActions() {
        var actions = new ArrayList<Runnable>();
        var captions = new ArrayList<String>();
        captions.add("Обновить список");
        actions.add(this::load);
        captions.add("Экспорт CSV");
        actions.add(() -> {
            exportFilters.clear();
            exportFilters.putAll(filters);
            saver.launch("visits.csv");
        });
        if (user().edits()) {
            captions.add("Импорт CSV");
            actions.add(() -> picker.launch(new String[]{"text/*", "application/csv", "application/octet-stream"}));
            captions.add("Выбрать записи страницы");
            actions.add(adapter::selectPage);
            captions.add("Снять выделение");
            actions.add(() -> {
                selected.clear();
                adapter.notifyDataSetChanged();
                pageText();
            });
        }
        new MaterialAlertDialogBuilder(this).setTitle("Действия")
                .setItems(captions.toArray(new String[0]), (dialog, index) -> actions.get(index).run())
                .setNegativeButton("Назад", null).show();
    }

    private void chooseImportMode(Uri uri) {
        new MaterialAlertDialogBuilder(this).setTitle("Режим импорта").setItems(
                new String[]{"Только новые записи", "Создать или обновить"}, (d, index) ->
                        files.execute(() -> readCsv(uri, index == 0 ? "NEW_ONLY" : "UPSERT"))).show();
    }

    private void readCsv(Uri uri, String mode) {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) throw new java.io.IOException();
            var data = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (data.size() + count > 1_000_000) {
                    showFileMessage("Размер CSV превышает 1 МБ");
                    return;
                }
                data.write(buffer, 0, count);
            }
            if (data.size() == 0) { showFileMessage("CSV-файл пуст"); return; }
            var part = MultipartBody.Part.createFormData("file", "visits.csv",
                    RequestBody.create(data.toByteArray(), MediaType.get("text/csv")));
            runOnUiThread(() -> {
                if (!isDestroyed() && !isFinishing()) call(rest().preview(part, mode), this::preview);
            });
        } catch (java.io.IOException | SecurityException error) {
            showFileMessage("Не удалось прочитать CSV");
        }
    }

    private void preview(Preview data) {
        String caption = "Корректных: " + data.validRows + "\nОшибок: " + data.invalidRows;
        if (data.validRows == 0) { message(caption + errors(data.rows)); return; }
        confirm("Импорт корректных строк", caption + errors(data.rows), () -> call(rest().importVisits(new ApplyRequest(data.id)), rows -> {
            showResults(rows);
            load();
        }));
    }

    private void export(Uri uri) {
        call(rest().export(new LinkedHashMap<>(exportFilters)), body -> files.execute(() -> {
            try (body; InputStream input = body.byteStream(); OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                if (output == null) throw new java.io.IOException();
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                output.flush();
            } catch (java.io.IOException | SecurityException error) {
                showFileMessage("Не удалось сохранить CSV");
                return;
            }
            showFileMessage("CSV сохранён");
        }));
    }

    private void showFileMessage(String text) {
        runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) message(text); });
    }

    private void showResults(List<Result> results) {
        long successful = results.stream().filter(row -> row.success).count();
        message("Успешно: " + successful + "\nОшибок: " + (results.size() - successful) + errors(results));
    }

    private String errors(List<Result> results) {
        if (results == null) return "";
        StringBuilder text = new StringBuilder();
        results.stream().filter(row -> !row.success).limit(15).forEach(row -> text.append("\n")
                .append(row.row > 0 ? "Строка " + row.row : row.id).append(" · ").append(row.error));
        return text.toString();
    }
}
