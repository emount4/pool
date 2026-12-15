package ru.mirea.pool.android.ui;

import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;

import ru.mirea.pool.android.model.ApiModels.*;
import ru.mirea.pool.android.util.PoolRules;

public final class LoginActivity extends SecureActivity {
    private static final int PASSWORD = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    private boolean busy;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        loginScreen();
        String refresh = api().session().refreshToken();
        if (api().session().hasAccessToken() && user() != null) {
            afterLogin();
        } else if (refresh != null) {
            busy = true;
            call(api().publicApi().refresh(new RefreshRequest(refresh)), this::accept, error -> {
                busy = false;
                api().session().clear();
                toast("Войдите снова. " + error);
            });
        }
    }

    private void loginScreen() {
        screen("Бассейн", true);
        panel.setGravity(android.view.Gravity.CENTER_VERTICAL);
        var credentials = card(panel);
        section(credentials, "Вход в приложение");
        EditText username = field(credentials, "Логин", "");
        EditText password = field(credentials, "Пароль", "", PASSWORD);
        primary(credentials, "Войти", () -> {
            if (busy) return;
            String secret = password.getText().toString();
            if (value(username).isEmpty() || secret.isEmpty()) {
                toast("Введите логин и пароль");
                return;
            }
            busy = true;
            call(api().publicApi().login(new LoginRequest(value(username), secret)), result -> {
                password.setText("");
                accept(result);
            }, this::failed);
        });
        button(credentials, "Регистрация", () -> {
            if (!busy) registration();
        });
    }

    private void registration() {
        LinearLayout fields = column();
        EditText name = field(fields, "Имя", "");
        EditText login = field(fields, "Логин", "");
        EditText password = field(fields, "Пароль", "", PASSWORD);
        EditText confirmation = field(fields, "Повторите пароль", "", PASSWORD);
        form("Регистрация", fields, () -> {
            String secret = password.getText().toString();
            if (value(name).isEmpty() || value(login).length() < 3 || !PoolRules.validPassword(secret)
                    || !secret.equals(confirmation.getText().toString())) {
                toast("Проверьте имя, логин и подтверждение. " + PoolRules.PASSWORD_HINT);
                return false;
            }
            busy = true;
            call(api().publicApi().register(new Registration(value(login), value(name), secret, secret)),
                    this::accept, this::failed);
            return true;
        });
    }

    private void failed(String error) { busy = false; message(error); }

    private void accept(AuthResponse response) {
        busy = false;
        if (!api().session().apply(response)) { message("Не удалось сохранить сессию"); return; }
        afterLogin();
    }

    private void afterLogin() {
        if (user() == null || !api().session().hasAccessToken()) {
            api().session().clear();
            message("Сервер не вернул данные для входа");
            return;
        }
        if (!user().passwordChangeRequired) { root(MainActivity.class); return; }
        screen("Смена временного пароля", true);
        passwordFields(this, panel, this::afterLogin);
        button(panel, "Выйти", () -> MainActivity.logout(this));
    }

    static void passwordFields(SecureActivity activity, LinearLayout parent, Runnable done) {
        EditText old = activity.field(parent, "Текущий пароль", "", PASSWORD);
        EditText next = activity.field(parent, "Новый пароль", "", PASSWORD);
        EditText repeat = activity.field(parent, "Повторите новый пароль", "", PASSWORD);
        activity.label(parent, PoolRules.PASSWORD_HINT);
        var submitting = new java.util.concurrent.atomic.AtomicBoolean();
        activity.button(parent, "Изменить пароль", () -> {
            String password = next.getText().toString();
            if (old.getText().length() == 0 || !PoolRules.validPassword(password)
                    || !password.equals(repeat.getText().toString())) {
                activity.toast("Проверьте текущий пароль и подтверждение нового");
                return;
            }
            if (!submitting.compareAndSet(false, true)) return;
            activity.call(activity.rest().changePassword(new PasswordRequest(old.getText().toString(), password)), data -> {
                if (!activity.api().session().apply(data)) { activity.root(LoginActivity.class); return; }
                done.run();
            }, error -> {
                submitting.set(false);
                activity.message(error);
            });
        });

    }
}
