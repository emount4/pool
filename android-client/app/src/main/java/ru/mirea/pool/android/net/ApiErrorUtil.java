package ru.mirea.pool.android.net;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import javax.net.ssl.SSLException;
import okhttp3.ResponseBody;
import retrofit2.Response;

public final class ApiErrorUtil {
    private ApiErrorUtil() {}

    public static String message(Response<?> response) {
        String fallback = switch (response.code()) {
            case 401 -> "Проверьте логин и пароль или войдите снова";
            case 403 -> "Недостаточно прав для этой операции";
            case 409 -> "Данные изменились. Обновите запись и повторите";
            default -> "Ошибка сервера · HTTP " + response.code();
        };
        try (ResponseBody body = response.errorBody()) {
            if (body == null) return fallback;
            JsonObject error = JsonParser.parseReader(body.charStream()).getAsJsonObject();
            String message = text(error, "message", fallback);
            String correlation = text(error, "correlationId", response.headers().get("X-Correlation-ID"));
            return correlation == null ? message : message + "\nID запроса · " + correlation;
        } catch (RuntimeException error) {
            return fallback;
        }
    }

    private static String text(JsonObject error, String name, String fallback) {
        return error.has(name) && error.get(name).isJsonPrimitive() ? error.get(name).getAsString() : fallback;
    }

    public static String throwable(Throwable error) {
        if (error instanceof SocketTimeoutException) return "Сервер не ответил вовремя";
        if (error instanceof UnknownHostException || error instanceof ConnectException) return "Не удалось подключиться к серверу бассейна";
        if (error instanceof SSLException) return "Не удалось установить защищённое соединение";
        if (error instanceof IOException) return "Ошибка сетевого соединения";
        return "Не удалось обработать ответ сервера";
    }
}
