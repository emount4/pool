package ru.mirea.pool.android.security;

import ru.mirea.pool.android.model.ApiModels;

public final class SessionManager {
    private final EncryptedTokenStore store;
    private final Object refreshLock = new Object();
    private volatile ApiModels.AuthResponse state;

    public SessionManager(EncryptedTokenStore store) { this.store = store; }

    public synchronized boolean apply(ApiModels.AuthResponse response) {
        if (response == null || response.accessToken == null || response.accessToken.isEmpty()
                || response.refreshToken == null || response.refreshToken.isEmpty() || response.user == null) return false;
        try {
            store.save(response.refreshToken);
        } catch (IllegalStateException error) {
            clear();
            return false;
        }
        state = response;
        return true;
    }

    public String accessToken() {
        var current = state;
        return current == null ? null : current.accessToken;
    }

    public String refreshToken() { return store.load(); }

    public ApiModels.CurrentUser user() {
        var current = state;
        return current == null ? null : current.user;
    }

    public synchronized void setUser(ApiModels.CurrentUser user) {
        if (state == null || user == null) return;
        var updated = new ApiModels.AuthResponse();
        updated.accessToken = state.accessToken;
        updated.user = user;
        state = updated;
    }

    public Object refreshLock() { return refreshLock; }
    public boolean hasAccessToken() { return accessToken() != null; }

    public synchronized void clear() {
        state = null;
        store.clear();
    }
}
