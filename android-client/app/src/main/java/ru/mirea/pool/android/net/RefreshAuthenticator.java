package ru.mirea.pool.android.net;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.io.IOException;
import okhttp3.Authenticator;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;
import ru.mirea.pool.android.security.SessionManager;
import ru.mirea.pool.android.model.ApiModels.RefreshRequest;

public final class RefreshAuthenticator implements Authenticator {
    private final SessionManager session;
    private final PoolApi publicApi;

    public RefreshAuthenticator(SessionManager session, PoolApi publicApi) {
        this.session = session;
        this.publicApi = publicApi;
    }

    @Nullable @Override public Request authenticate(@Nullable Route route, @NonNull Response response) throws IOException {
        for (Response previous = response.priorResponse(); previous != null; previous = previous.priorResponse()) {
            if (previous.code() == 401) return null;
        }
        synchronized (session.refreshLock()) {
            String access = session.accessToken();
            String sent = response.request().header("Authorization");
            if (access != null && !("Bearer " + access).equals(sent)) return retry(response, access);
            String refresh = session.refreshToken();
            if (refresh == null) return null;
            try {
                var result = publicApi.refresh(new RefreshRequest(refresh)).execute();
                if (result.isSuccessful() && session.apply(result.body())) return retry(response, session.accessToken());
                if (result.errorBody() != null) result.errorBody().close();
            } catch (IOException | RuntimeException error) {
                session.clear();
                return null;
            }
            session.clear();
            return null;
        }
    }

    private Request retry(Response response, String token) {
        return response.request().newBuilder().header("Authorization", "Bearer " + token).build();
    }
}
