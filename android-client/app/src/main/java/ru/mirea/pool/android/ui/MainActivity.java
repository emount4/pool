package ru.mirea.pool.android.ui;

import android.os.Bundle;
import ru.mirea.pool.android.model.ApiModels.RefreshRequest;

public final class MainActivity extends SecureActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        menu();
        call(rest().me(), profile -> {
            api().session().setUser(profile);
            if (requireSession()) menu();
        }, this::toast);
    }

    private void menu() {
        screen("Бассейн", true);
        var profile = card(panel);
        var name = label(profile, user().displayName);
        name.setTextSize(17);
        name.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        label(profile, user().username + " · " + String.join(", ", user().roles));
        section(panel, "Работа с бассейном");
        primary(panel, "Посещения", () -> open(VisitsActivity.class));
        var reference = row(panel);
        button(reference, "Аналитика", () -> reference("analytics"));
        button(reference, "Дорожки", () -> reference("lanes"));
        button(reference, "Клиенты", () -> reference("clients"));
        if (user().admin()) {
            section(panel, "Управление");
            var administration = row(panel);
            button(administration, "Пользователи", () -> reference("users"));
            button(administration, "Журнал аудита", () -> reference("audit"));
        }
        section(panel, "Учётная запись");
        var account = row(panel);
        button(account, "Сменить пароль", () -> reference("password"));
        button(account, "Выйти", () -> logout(this));
    }

    private void reference(String page) {
        startActivity(new android.content.Intent(this, ReferenceActivity.class).putExtra("screen", page));
    }

    static void logout(SecureActivity activity) {
        var session = activity.api().session();
        activity.screen("Выход…", false);
        new Thread(() -> {
          synchronized (session.refreshLock()) {
            String refresh = session.refreshToken();
            session.clear();
            if (refresh != null) {
                activity.api().publicApi().logout(new RefreshRequest(refresh)).enqueue(new retrofit2.Callback<>() {
                    @Override public void onResponse(retrofit2.Call<Void> c, retrofit2.Response<Void> r) {
                        if (r.errorBody() != null) r.errorBody().close();
                    }
                    @Override public void onFailure(retrofit2.Call<Void> c, Throwable error) {}
                });
            }
        }
          activity.runOnUiThread(() -> activity.root(LoginActivity.class));
        }, "pool-logout").start();
    }
}
