package ru.mirea.pool.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import java.util.List;
import java.util.function.Consumer;
import retrofit2.Call;
import ru.mirea.pool.android.model.ApiModels.*;
import ru.mirea.pool.android.util.PoolRules;

public final class VisitDetailActivity extends SecureActivity {
    private String id;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        id = getIntent().getStringExtra("id");
        if (id == null) { finish(); return; }
        screen("Посещение", true);
    }

    @Override protected void onResume() {
        super.onResume();
        if (id != null && requireSession()) load();
    }

    private void load() { call(rest().visit(id), this::render); }

    private void render(Visit visit) {
        screen(visit.visitNumber + " · " + visit.title, true);
        var details = card(panel);
        label(details, visit.clientName + "\n" + visit.visitDate + " · " + visit.startTime
                + "\nДорожка " + visit.laneNumber + " · " + visit.laneName + "\n" + visit.durationMinutes + " мин"
                + "\n" + (visit.individual ? "Индивидуальное" : "Групповое")
                + "\n" + PoolRules.display(visit.status) + (visit.archived ? " · Архив" : "")
                + "\nПриоритет: " + PoolRules.display(visit.priority)
                + "\nТеги: " + (visit.tags.isEmpty() ? "—" : String.join(", ", visit.tags))
                + (visit.description == null || visit.description.trim().isEmpty() ? "" : "\n" + visit.description));
        if (user().edits()) {
            if (visit.archived) {
                button(panel, "Восстановить", () -> call(rest().restore(id), this::render));
                if (user().admin()) {
                    button(panel, "Удалить окончательно", () -> confirm("Окончательное удаление", visit.visitNumber,
                            () -> call(rest().deleteVisit(id), ignored -> finish())));
                }
            } else {
                primary(panel, "Редактировать", () -> startActivity(new Intent(this, VisitEditActivity.class).putExtra("id", id)));
                button(panel, "Статус и теги", () -> attributes(visit));
                if ("PLANNED".equals(visit.status) || "IN_PROGRESS".equals(visit.status)) {
                    button(panel, "Отменить посещение", () -> confirm("Отмена посещения", visit.visitNumber,
                            () -> call(rest().cancel(id), this::render)));
                }
                button(panel, "Архивировать", () -> confirm("Архивация", visit.visitNumber,
                        () -> call(rest().archive(id), ignored -> load())));
            }
        }
        section(panel, "Заметки");
        if (user().edits()) button(panel, "Добавить заметку", () -> note(null));
        LinearLayout notes = card(panel);
        call(rest().notes(id), rows -> {
            if (rows.isEmpty()) label(notes, "Заметок пока нет");
            for (Note note : rows) {
                label(notes, (note.pinned ? "Закреплена · " : "") + note.authorName + "\n" + note.createdAt
                        + (!note.createdAt.equals(note.updatedAt) ? "\nИзменена · " + note.updatedAt : "")
                        + "\n" + note.content);
                if (user().edits()) {
                    var actions = row(notes);
                    button(actions, "Изменить", () -> note(note));
                    button(actions, "Удалить", () -> confirm("Удаление заметки", note.authorName,
                            () -> call(rest().deleteNote(id, note.id), ignored -> load())));
                }
            }
        });
    }

    private void attributes(Visit visit) {
        LinearLayout fields = column();
        var action = choices(fields, "Действие", java.util.Arrays.asList("Сменить статус", "Добавить тег", "Удалить тег"), 0);
        var status = choices(fields, "Статус", PoolRules.statusLabels(), PoolRules.STATUSES.indexOf(visit.status));
        var tag = field(fields, "Тег", "");
        form("Статус и теги", fields, () -> {
            int index = action.getSelectedItemPosition();
            if (index != 0 && value(tag).trim().isEmpty()) { tag.setError("Введите тег"); return false; }
            var body = new BulkRequest(java.util.Arrays.asList(id), java.util.Arrays.asList("STATUS", "ADD_TAG", "REMOVE_TAG").get(index),
                    index == 0 ? PoolRules.STATUSES.get(status.getSelectedItemPosition()) : null,
                    index == 0 ? null : value(tag));
            call(rest().bulk(body), rows -> {
                if (!rows.isEmpty() && !rows.get(0).success) message(rows.get(0).error);
                load();
            });
            return true;
        });
    }

    private void note(Note note) {
        LinearLayout fields = column();
        var content = field(fields, "Текст", note == null ? "" : note.content,
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        var pinned = check(fields, "Закрепить", note != null && note.pinned);
        form(note == null ? "Новая заметка" : "Изменение заметки", fields, () -> {
            if (value(content).isEmpty() || value(content).length() > 4000) {
                content.setError("Введите от 1 до 4000 символов");
                return false;
            }
            var body = new NoteRequest(value(content), pinned.isChecked(), note == null ? null : note.version);
            Call<Note> request = note == null ? rest().createNote(id, body) : rest().updateNote(id, note.id, body);
            call(request, ignored -> load());
            return true;
        });
    }
}
