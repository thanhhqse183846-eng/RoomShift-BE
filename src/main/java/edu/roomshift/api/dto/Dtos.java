package edu.roomshift.api.dto;

import edu.roomshift.api.domain.RequestStatus;
import edu.roomshift.api.domain.Role;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.List;

public final class Dtos {
    private Dtos() {}

    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}
    public record RefreshRequest(@NotBlank String refreshToken) {}
    public record UserDto(String id, String name, String email, Role role) {}
    public record LoginResponse(String accessToken, String refreshToken, UserDto user) {}

    public record CreateChangeRequestInput(
        @NotBlank String sessionId,
        @NotBlank @Size(min = 5, max = 500) String reason,
        @Positive @Max(1000) int studentCount,
        List<String> requiredFeatures
    ) {}

    public record ResubmitChangeRequestInput(
        @NotBlank @Size(min = 5, max = 500) String reason,
        @Positive @Max(1000) int studentCount,
        List<String> requiredFeatures
    ) {}

    public record ApproveRequestInput(@NotBlank String targetRoomId) {}
    public record RevisionRequestInput(@NotBlank @Size(min = 3, max = 500) String comment) {}
    public record CreateRoomInput(
        @NotBlank String code,
        @NotBlank String campusId,
        @NotBlank String building,
        @NotBlank String floor,
        @Positive int capacity,
        List<String> features
    ) {}
    public record ToggleRoomStatusInput(boolean active) {}

    public record SessionView(
        String id, String classId, String classCode, String className,
        String lecturerName, String roomId, String roomCode, String building, String floor,
        int capacity, String campusId, String campusName,
        OffsetDateTime startTime, OffsetDateTime endTime,
        String openRequestId, RequestStatus openRequestStatus,
        long changeCount, String lastOldRoomCode, OffsetDateTime requestDeadline
    ) {}

    public record RequestEventView(String id, String actorName, Role actorRole, String action, String comment, OffsetDateTime createdAt, String fromStatus, String toStatus) {}
    public record RoomChangeView(String id, String oldRoomCode, String newRoomCode, OffsetDateTime appliedAt) {}

    public record ChangeRequestView(
        String id, String sessionId, String classCode, String className,
        String requesterName, String campusId, String campusName,
        String currentRoomCode, OffsetDateTime startTime, OffsetDateTime endTime,
        String reason, int studentCount, List<String> requiredFeatures,
        RequestStatus status, OffsetDateTime createdAt, OffsetDateTime updatedAt,
        List<RequestEventView> events, RoomChangeView roomChange,
        String claimedBy, String claimedByName, OffsetDateTime claimedAt
    ) {}

    public record RoomFeatureView(String code, String label) {}
    public record EligibleRoomView(
        String id, String code, String building, String floor, int capacity, String campusName, boolean active,
        List<RoomFeatureView> features, int score, List<String> matchReasons
    ) {}

    public record CreateSemesterInput(@NotBlank String code, @NotBlank String name, @NotBlank String startDate, @NotBlank String endDate) {}
    public record CreateSubjectInput(@NotBlank String code, @NotBlank String name, @Positive int credits) {}
    public record CreateMaintenanceInput(@NotBlank String roomId, @NotBlank String reason, @NotBlank String startTime, @NotBlank String endTime) {}

    public record CsvImportRequest(@NotBlank String csvContent) {}
    public record CsvRoomRowPreview(int rowNumber, String code, String campusId, String building, String floor, int capacity, boolean valid, String error) {}
    public record CsvRoomImportPreviewResponse(int totalRows, int validRows, int invalidRows, List<CsvRoomRowPreview> rows) {}
    public record CsvRoomImportCommitResponse(int importedCount) {}

    public record CampusUtilizationView(String campusId, String campusName, long roomCount, long sessionCount) {}
    public record AnalyticsOverviewView(
        long totalRooms, long activeRooms, long totalSessions, double roomUtilizationRate,
        long totalRequests, long pendingRequests, long approvedRequests, long needsRevisionRequests,
        double avgProcessingMinutes, long outboxSent, long outboxPending, long outboxFailed,
        List<CampusUtilizationView> campusStats
    ) {}

    public record NotificationView(String id, String roomChangeId, String sessionId, String title, String message, OffsetDateTime createdAt, OffsetDateTime readAt, String requestId) {}
    public record MapAssetView(String svgOrImageUrl, String directionsText) {}
    public record StudentSessionDetailView(
        String id, String classCode, String className, String lecturerName,
        String currentRoomCode, String building, String floor, String campusName, String campusAddress,
        OffsetDateTime startTime, OffsetDateTime endTime,
        List<RoomChangeView> changes, MapAssetView mapAsset, String fallbackLocation
    ) {}

    public record AdminOverviewView(long totalRooms, long activeRooms, long pendingRequests, long approvedChanges, long pendingOutbox, long failedOutbox) {}
}
