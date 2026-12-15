package ru.mirea.pool.android.ui;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import ru.mirea.pool.android.model.ApiModels.*;
import ru.mirea.pool.android.util.PoolRules;

public final class ReferenceActivity extends SecureActivity {
    private int page;
    private boolean oldestFirst;
    private LinearLayout results;
    private EditText search;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        String screen = getIntent().getStringExtra("screen");
        if (screen == null) { finish(); return; }
        switch (screen) {
            case "analytics" -> analytics();
            case "lanes" -> lanes();
            case "clients" -> clients();
            case "users" -> { if (user().admin()) users(); else finish(); }
            case "audit" -> { if (user().admin()) audit(); else finish(); }
            case "password" -> {
                screen("Смена пароля", true);
                LoginActivity.passwordFields(this, panel, this::finish);
            }
            default -> finish();
        }
    }

    private void analytics() {
        screen("Аналитика", true);
        EditText from = field(panel, "С даты (ГГГГ-ММ-ДД)", "");
        EditText to = field(panel, "По дату (ГГГГ-ММ-ДД)", "");
        Runnable load = () -> call(rest().summary(PoolRules.optional(value(from)), PoolRules.optional(value(to))), summary -> {
            results.removeAllViews();
            Totals counts = summary.totals;
            label(results, "Всего: " + counts.total + "\nАктивных: " + counts.active + "\nАрхивных: " + counts.archived
                    + "\nИндивидуальных: " + counts.individual
                    + "\nСредняя длительность: " + String.format("%.1f мин", counts.averageDuration));
            groups("По дорожкам", summary.lanes);
            groups("По статусам", summary.statuses);
            groups("По приоритету", summary.priorities);
        });
        var period = row(panel);
        primary(period, "Применить", load);
        button(period, "Все даты", () -> {
            from.setText("");
            to.setText("");
            load.run();
        });
        results = column();
        panel.addView(results);
        load.run();
    }

    private void groups(String caption, List<Group> groups) {
        label(results, caption);
        for (Group group : groups) label(results, PoolRules.display(group.label) + " · " + group.count);
    }

    private void lanes() {
        screen("Дорожки", true);
        if (user().admin()) button(panel, "Добавить дорожку", () -> editLane(null));
        button(panel, "Обновить", this::loadLanes);
        results = column();
        panel.addView(results);
        loadLanes();
    }

    private void loadLanes() {
        call(rest().lanes(), lanes -> {
            results.removeAllViews();
            for (Lane lane : lanes) {
                String title = lane + (lane.active ? "" : " · отключена");
                if (user().admin()) button(results, title, () -> editLane(lane));
                else label(results, title);
            }
        });
    }

    private void editLane(Lane lane) {
        LinearLayout form = column();
        EditText name = field(form, "Название", lane == null ? "" : lane.name);
        var active = check(form, "Активна", lane == null || lane.active);
        form(lane == null ? "Новая дорожка" : "Дорожка " + lane.number, form, () -> {
            if (value(name).isEmpty()) { name.setError("Введите название"); return false; }
            LaneRequest request = new LaneRequest(value(name), active.isChecked());
            call(lane == null ? rest().createLane(request) : rest().updateLane(lane.number, request), row -> loadLanes());
            return true;
        });
    }

    private void clients() {
        screen("Клиенты", true);
        search = field(panel, "Имя или телефон", "");
        button(panel, "Найти", this::loadClients);
        if (user().edits()) button(panel, "Добавить клиента", () -> clientForm(this, client -> loadClients()));
        results = column();
        panel.addView(results);
        loadClients();
    }

    private void loadClients() {
        call(rest().clients(value(search)), common -> {
            results.removeAllViews();
            if (common.isEmpty()) label(results, "Клиенты не найдены");
            for (Client client : common) label(results, client.toString());
        });
    }

    static void clientForm(SecureActivity activity, java.util.function.Consumer<Client> done) {
        LinearLayout form = activity.column();
        EditText first = activity.field(form, "Имя", "");
        EditText last = activity.field(form, "Фамилия", "");
        EditText phone = activity.field(form, "Телефон", "", android.text.InputType.TYPE_CLASS_PHONE);
        EditText email = activity.field(form, "Email (необязательно)", "", android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText birth = activity.field(form, "Дата рождения (ГГГГ-ММ-ДД)", "");
        activity.form("Новый клиент", form, () -> {
            String digits = value(phone).replaceAll("[+ ()-]", "");
            if (value(first).length() < 2 || value(last).length() < 2 || !digits.matches("[0-9]{7,15}")
                    || !PoolRules.validDate(value(birth))) {
                activity.toast("Проверьте имя, фамилию, телефон и дату рождения");
                return false;
            }
            activity.call(activity.rest().createClient(new ClientRequest(value(first), value(last), digits,
                    PoolRules.optional(value(email)), value(birth))), done);
            return true;
        });
    }

    private void users() {
        screen("Пользователи", true);
        button(panel, "Добавить пользователя", () -> editUser(null));
        results = column();
        panel.addView(results);
        loadUsers();
    }

    private void loadUsers() {
        call(rest().users(page, 20), data -> {
            results.removeAllViews();
            for (CurrentUser account : data.items) {
                button(results, account.displayName + " · " + account.username + " · " + String.join(", ", account.roles)
                        + (account.active ? "" : " · отключён"), () -> editUser(account));
                button(results, "Сбросить пароль " + account.username, () ->
                        confirm("Сброс пароля", account.username, () -> call(rest().resetPassword(account.id), this::showPassword)));
            }
            pagination(data, this::loadUsers);
        });
    }

    private void editUser(CurrentUser account) {
        LinearLayout fields = column();
        EditText login = field(fields, "Логин", account == null ? "" : account.username);
        EditText name = field(fields, "Имя", account == null ? "" : account.displayName);
        var viewer = check(fields, "VIEWER", account == null || account.roles.contains("VIEWER"));
        var operator = check(fields, "OPERATOR", account != null && account.roles.contains("OPERATOR"));
        var admin = check(fields, "ADMIN", account != null && account.roles.contains("ADMIN"));
        var active = account == null ? null : check(fields, "Активен", account.active);
        form("Учётная запись", fields, () -> {
            Set<String> roles = new LinkedHashSet<>();
            if (viewer.isChecked()) roles.add("VIEWER");
            if (operator.isChecked()) roles.add("OPERATOR");
            if (admin.isChecked()) roles.add("ADMIN");
            if (value(login).length() < 3 || value(name).isEmpty() || roles.isEmpty()) {
                toast("Укажите логин, имя и роль");
                return false;
            }
            UserRequest request = new UserRequest(value(login), value(name), roles, active == null ? null : active.isChecked());
            if (account == null) call(rest().createUser(request), result -> { showPassword(result); loadUsers(); });
            else call(rest().updateUser(account.id, request), result -> loadUsers());
            return true;
        });
    }

    private void showPassword(TemporaryPassword value) { message("Временный пароль\n" + value.temporaryPassword); }

    private void audit() {
        screen("Журнал аудита", true);
        search = field(panel, "Поиск событий", "");
        var controls = row(panel);
        primary(controls, "Найти", () -> { page = 0; loadAudit(); });
        var sort = check(panel, "Сначала старые события", oldestFirst);
        sort.setOnCheckedChangeListener((view, checked) -> {
            oldestFirst = checked;
            page = 0;
            loadAudit();
        });
        results = column();
        panel.addView(results);
        loadAudit();
    }

    private void loadAudit() {
        call(rest().audit(value(search), page, 20, oldestFirst), data -> {
            results.removeAllViews();
            for (Event event : data.items) {
                label(results, event.eventType + " · " + event.username + "\n" + event.occurredAt
                        + "\n" + event.description + "\n" + event.entityType
                        + (event.entityId == null ? "" : " · " + event.entityId)
                        + (event.correlationId == null ? "" : "\nID запроса · " + event.correlationId));
            }
            pagination(data, this::loadAudit);
        });
    }

    private void pagination(Page<?> data, Runnable load) {
        LinearLayout row = row(results);
        if (data.page > 0) button(row, "Пред.", () -> { page--; load.run(); });
        label(row, " " + (data.page + 1) + " / " + Math.max(1, data.totalPages) + " ");
        if (data.page + 1 < data.totalPages) button(row, "Далее", () -> { page++; load.run(); });
    }
}
