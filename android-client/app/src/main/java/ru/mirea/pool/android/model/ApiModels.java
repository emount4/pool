package ru.mirea.pool.android.model;

import java.util.List;
import java.util.Set;

public final class ApiModels {
    private ApiModels() {}

    public record LoginRequest(String username, String password) {}
    public record RefreshRequest(String refreshToken) {}
    public record PasswordRequest(String oldPassword, String newPassword) {}
    public record Registration(String username, String displayName, String password, String passwordConfirmation) {}

    public static final class AuthResponse {
        public String accessToken, refreshToken;
        public CurrentUser user;
    }

    public static final class CurrentUser {
        public String id, username, displayName;
        public Set<String> roles;
        public boolean active, passwordChangeRequired;
        public boolean admin() { return roles != null && roles.contains("ADMIN"); }
        public boolean edits() { return admin() || roles != null && roles.contains("OPERATOR"); }
    }

    public static final class Page<T> {
        public List<T> items;
        public int page, totalPages;
    }

    public static final class Visit {
        public String id, visitNumber, clientName, laneName, visitDate, startTime, title, description, status, priority;
        public long clientId, version;
        public int laneNumber, durationMinutes;
        public boolean individual, archived;
        public Set<String> tags;
    }

    public record VisitRequest(long clientId, int laneNumber, String visitDate, String startTime,
                               int durationMinutes, String title, String description, boolean individual, Long version) {}
    public record BulkRequest(List<String> ids, String action, String status, String tag) {}
    public record LaneRequest(String name, boolean active) {}
    public record NoteRequest(String content, boolean pinned, Long version) {}
    public record ApplyRequest(String previewId) {}
    public record UserRequest(String username, String displayName, Set<String> roles, Boolean active) {}
    public record ClientRequest(String firstName, String lastName, String phone, String email, String birthDate) {}

    public static final class Lane {
        public int number;
        public String name;
        public boolean active;
        @Override public String toString() { return number + " · " + name; }
    }

    public static final class Client {
        public long id;
        public String firstName, lastName, phone;
        @Override public String toString() { return lastName + " " + firstName + " · " + phone; }
    }

    public static final class Slot {
        public String startTime, endTime;
        public List<Integer> laneNumbers;
    }

    public static final class Note {
        public String id, authorName, content, createdAt, updatedAt;
        public boolean pinned;
        public long version;
    }

    public static final class Result {
        public String id, error;
        public boolean success;
        public int row;
    }

    public static final class Preview {
        public String id;
        public long validRows, invalidRows;
        public List<Result> rows;
    }

    public static final class TemporaryPassword {
        public String temporaryPassword;
    }

    public static final class Event {
        public String username, eventType, entityType, entityId, occurredAt, description, correlationId;
    }

    public static final class Summary {
        public Totals totals;
        public List<Group> lanes, statuses, priorities;
    }

    public static final class Totals {
        public long total, active, archived, individual;
        public double averageDuration;
    }

    public static final class Group {
        public String label;
        public long count;
    }
}
