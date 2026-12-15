package ru.mirea.pool.android.ui;

import android.os.Bundle;
import android.widget.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.button.MaterialButton;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import ru.mirea.pool.android.model.ApiModels.*;
import ru.mirea.pool.android.util.PoolRules;

public final class VisitEditActivity extends SecureActivity {
    private Visit visit;
    private List<Lane> lanes = java.util.Arrays.asList();
    private Spinner laneSelect, status;
    private EditText tags;
    private EditText date, time, duration, title, description;
    private CheckBox individual;
    private MaterialButton clientButton, saveButton;
    private long clientId;
    private String clientName;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!requireSession() || !user().edits()) { finish(); return; }
        String id = getIntent().getStringExtra("id");
        screen(id == null ? "Новое посещение" : "Редактирование", true);
        call(rest().lanes(), data -> {
            lanes = data;
            if (id == null) editor();
            else call(rest().visit(id), result -> { visit = result; editor(); });
        });
    }

    private void editor() {
        boolean edit = visit != null;
        clientId = edit ? visit.clientId : 0;
        clientName = edit ? visit.clientName : "Выбрать клиента";
        clientButton = button(panel, clientName, () -> clientPicker(""));
        button(panel, "Новый клиент", () -> ReferenceActivity.clientForm(this, this::selectClient));
        lanes = lanes.stream().filter(l -> l.active || edit && l.number == visit.laneNumber).collect(java.util.stream.Collectors.toList());
        if (lanes.isEmpty()) { label(panel, "Нет активных дорожек"); return; }
        List<Lane> options = new ArrayList<>(lanes);
        int selected = 0;
        for (int i = 0; i < options.size(); i++) {
            if (edit && options.get(i).number == visit.laneNumber) selected = i;
        }
        laneSelect = choices(panel, "Дорожка", options, selected);
        date = field(panel, "Дата (ГГГГ-ММ-ДД)", edit ? visit.visitDate : LocalDate.now().toString());
        time = field(panel, "Начало (ЧЧ:ММ)", edit ? visit.startTime : "");
        duration = field(panel, "Длительность, мин", edit ? Integer.toString(visit.durationMinutes) : "60", 2);
        button(panel, "Свободное время", this::slots);
        title = field(panel, "Название", edit ? visit.title : "");
        description = field(panel, "Описание", edit ? visit.description : "",
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        individual = check(panel, "Индивидуальное посещение", edit && visit.individual);
        status = choices(panel, "Статус", PoolRules.statusLabels(), edit ? PoolRules.STATUSES.indexOf(visit.status) : 0);
        tags = field(panel, "Теги, по одному на строку", edit ? String.join("\n", visit.tags) : "",
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        saveButton = primary(panel, "Сохранить", this::save);
    }

    private void clientPicker(String query) {
        LinearLayout fields = column();
        EditText search = field(fields, "Имя или телефон", query);
        var dialog = new MaterialAlertDialogBuilder(this).setTitle("Клиент")
                .setView(fields).setNegativeButton("Закрыть", null).create();
        LinearLayout matches = column();
        ScrollView scroll = new ScrollView(this);
        scroll.addView(matches);
        fields.addView(scroll, new LinearLayout.LayoutParams(-1, dp(290)));
        Runnable find = () -> call(rest().clients(value(search)), values -> {
            if (!dialog.isShowing()) return;
            matches.removeAllViews();
            if (values.isEmpty()) label(matches, "Клиенты не найдены");
            for (Client client : values) button(matches, client.toString(), () -> { selectClient(client); dialog.dismiss(); });
        });
        var findButton = button(fields, "Найти", find);
        fields.removeView(findButton);
        fields.addView(findButton, 2);
        dialog.show();
        find.run();
    }

    private void selectClient(Client client) {
        clientId = client.id;
        clientName = client.toString();
        clientButton.setText(clientName);
    }

    private int durationValue() {
        try {
            int minutes = Integer.parseInt(value(duration));
            if (PoolRules.validDuration(minutes)) return minutes;
        } catch (NumberFormatException ignored) {}
        duration.setError("Введите от 30 до 180 минут");
        return 0;
    }

    private void slots() {
        int minutes = durationValue();
        if (clientId == 0 || !PoolRules.validDate(value(date)) || minutes == 0) {
            toast("Выберите клиента, дату и длительность");
            return;
        }
        call(rest().slots(value(date), minutes, clientId, visit == null ? null : visit.id), data -> {
            List<String> labels = new ArrayList<>();
            List<Integer> lanePositions = new ArrayList<>();
            List<String> times = new ArrayList<>();
            for (Slot slot : data) {
                for (int i = 0; i < lanes.size(); i++) {
                    if (!slot.laneNumbers.contains(lanes.get(i).number)) continue;
                    labels.add(slot.startTime + "–" + slot.endTime + " · " + lanes.get(i));
                    lanePositions.add(i);
                    times.add(slot.startTime);
                }
            }
            if (labels.isEmpty()) { message("Для этого клиента и даты свободного времени нет"); return; }
            new MaterialAlertDialogBuilder(this).setTitle("Свободное время").setItems(labels.toArray(new String[0]),
                    (dialog, index) -> {
                        time.setText(times.get(index));
                        laneSelect.setSelection(lanePositions.get(index));
                    }).show();
        });
    }

    private void save() {
        int minutes = durationValue();
        if (clientId == 0 || minutes == 0 || !PoolRules.validDate(value(date)) || !PoolRules.validTime(value(time))
                || value(title).isEmpty() || value(title).length() > 120 || value(description).length() > 1000) {
            toast("Проверьте клиента, дату, время, длительность и название");
            return;
        }
        Lane lane = (Lane) laneSelect.getSelectedItem();
        var body = new VisitRequest(clientId, lane.number, value(date), value(time), minutes, value(title),
                value(description), individual.isChecked(), visit == null ? null : visit.version);
        var requested = new java.util.LinkedHashSet<String>();
        for (String text : value(tags).split("\\R")) {
            String tag = text.trim();
            if (tag.length() > 50) { tags.setError("Тег может содержать до 50 символов"); return; }
            if (!tag.isEmpty()) requested.add(tag);
        }
        String newStatus = PoolRules.STATUSES.get(status.getSelectedItemPosition());
        boolean creating = visit == null;
        saveButton.setEnabled(false);
        call(creating ? rest().createVisit(body) : rest().updateVisit(visit.id, body), result -> {
            List<BulkRequest> changes = new ArrayList<>();
            List<String> id = java.util.Collections.singletonList(result.id);
            for (String tag : result.tags) {
                if (!requested.contains(tag)) changes.add(new BulkRequest(id, "REMOVE_TAG", null, tag));
            }
            for (String tag : requested) {
                if (!result.tags.contains(tag)) changes.add(new BulkRequest(id, "ADD_TAG", null, tag));
            }
            if (!newStatus.equals(result.status)) changes.add(new BulkRequest(id, "STATUS", newStatus, null));
            applyChanges(result.id, creating, new java.util.ArrayDeque<>(changes), new ArrayList<>());
        }, error -> {
            saveButton.setEnabled(true);
            message(error);
        });
    }

    private void applyChanges(String id, boolean creating, java.util.Queue<BulkRequest> changes, List<String> errors) {
        BulkRequest next = changes.poll();
        if (next != null) {
            call(rest().bulk(next), rows -> {
                if (!rows.isEmpty() && !rows.get(0).success) errors.add(rows.get(0).error);
                applyChanges(id, creating, changes, errors);
            }, error -> {
                errors.add(error);
                applyChanges(id, creating, changes, errors);
            });
            return;
        }
        Runnable done = () -> {
            if (creating) startActivity(new android.content.Intent(this, VisitDetailActivity.class).putExtra("id", id));
            finish();
        };
        if (errors.isEmpty()) done.run();
        else new MaterialAlertDialogBuilder(this).setTitle("Посещение сохранено")
                .setMessage("При изменении статуса или тегов возникли ошибки:\n" + String.join("\n", errors))
                .setCancelable(false).setPositiveButton("ОК", (dialog, button) -> done.run()).show();
    }
}
