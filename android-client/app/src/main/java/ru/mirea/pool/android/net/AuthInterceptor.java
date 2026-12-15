package ru.mirea.pool.android.net;

import androidx.annotation.NonNull;
import java.io.IOException;
import java.util.UUID;
import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;
import ru.mirea.pool.android.security.SessionManager;

public final class AuthInterceptor implements Interceptor {
    private final SessionManager session;

    public AuthInterceptor(SessionManager session) { this.session = session; }

    @NonNull @Override public Response intercept(@NonNull Chain chain) throws IOException {
        Request original = chain.request();
        Request.Builder request = original.newBuilder()
                .header("X-Pool-Client", "NATIVE")
                .header("X-Correlation-ID", UUID.randomUUID().toString());
        String token = session == null ? null : session.accessToken();
        if (token != null) request.header("Authorization", "Bearer " + token);
        return chain.proceed(request.build());
    }
}
