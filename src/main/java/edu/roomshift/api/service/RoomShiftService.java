package edu.roomshift.api.service;

import edu.roomshift.api.domain.*;
import edu.roomshift.api.dto.Dtos.*;
import edu.roomshift.api.repository.*;
import edu.roomshift.api.security.AuthRateLimiter;
import edu.roomshift.api.security.AuthenticatedUser;
import edu.roomshift.api.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.Valid;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Clock;
import java.time.ZoneId;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@Service
@Validated
public class RoomShiftService {
    private final Clock clock;
    private final long minimumLeadHours;
    private final SseNotificationBroker notificationBroker;
    private final UserRepository userRepo;
    private final CampusRepository campusRepo;
    private final RoomRepository roomRepo;
    private final RoomFeatureRepository featureRepo;
    private final ClassRepository classRepo;
    private final EnrollmentRepository enrollmentRepo;
    private final SessionRepository sessionRepo;
    private final ChangeRequestRepository requestRepo;
    private final RequestEventRepository eventRepo;
    private final RoomChangeRepository roomChangeRepo;
    private final NotificationRepository notificationRepo;
    private final OutboxRepository outboxRepo;
    private final MapAssetRepository mapRepo;
    private final AuditLogRepository auditRepo;
    private final SemesterRepository semesterRepo;
    private final SubjectRepository subjectRepo;
    private final RoomMaintenanceRepository maintenanceRepo;
    private final RefreshTokenRepository refreshTokenRepo;
    private final AuthRateLimiter rateLimiter;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final OutboxProcessorService outboxProcessor;

    public RoomShiftService(
        UserRepository userRepo,
        CampusRepository campusRepo,
        RoomRepository roomRepo,
        RoomFeatureRepository featureRepo,
        ClassRepository classRepo,
        EnrollmentRepository enrollmentRepo,
        SessionRepository sessionRepo,
        ChangeRequestRepository requestRepo,
        RequestEventRepository eventRepo,
        RoomChangeRepository roomChangeRepo,
        NotificationRepository notificationRepo,
        OutboxRepository outboxRepo,
        MapAssetRepository mapRepo,
        AuditLogRepository auditRepo,
        SemesterRepository semesterRepo,
        SubjectRepository subjectRepo,
        RoomMaintenanceRepository maintenanceRepo,
        RefreshTokenRepository refreshTokenRepo,
        AuthRateLimiter rateLimiter,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        OutboxProcessorService outboxProcessor,
        Clock clock,
        @Value("${app.requests.minimum-lead-hours:12}") long minimumLeadHours,
        SseNotificationBroker notificationBroker
    ) {
        this.userRepo = userRepo;
        this.campusRepo = campusRepo;
        this.roomRepo = roomRepo;
        this.featureRepo = featureRepo;
        this.classRepo = classRepo;
        this.enrollmentRepo = enrollmentRepo;
        this.sessionRepo = sessionRepo;
        this.requestRepo = requestRepo;
        this.eventRepo = eventRepo;
        this.roomChangeRepo = roomChangeRepo;
        this.notificationRepo = notificationRepo;
        this.outboxRepo = outboxRepo;
        this.mapRepo = mapRepo;
        this.auditRepo = auditRepo;
        this.semesterRepo = semesterRepo;
        this.subjectRepo = subjectRepo;
        this.maintenanceRepo = maintenanceRepo;
        this.refreshTokenRepo = refreshTokenRepo;
        this.rateLimiter = rateLimiter;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.outboxProcessor = outboxProcessor;
        if (minimumLeadHours < 0) throw new IllegalArgumentException("minimum-lead-hours must be non-negative");
        this.minimumLeadHours = minimumLeadHours;
        this.clock = clock;
        this.notificationBroker = notificationBroker;
    }

    private String uid(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private String sha256(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void recordAudit(String actorId, String action, String targetType, String targetId, String details) {
        auditRepo.save(new AuditLogEntity(uid("aud"), actorId, action, targetType, targetId, details, OffsetDateTime.now()));
    }

    private List<String> parseFeatures(String json) {
        if (json == null || json.isBlank() || json.equals("[]")) return List.of();
        String trimmed = json.trim();
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        }
        if (trimmed.isBlank()) return List.of();
        return Arrays.stream(trimmed.split(","))
            .map(s -> s.trim().replace("\"", ""))
            .filter(s -> !s.isBlank())
            .toList();
    }

    private String writeFeatures(List<String> features) {
        if (features == null || features.isEmpty()) return "[]";
        return "[" + features.stream()
            .filter(Objects::nonNull)
            .map(s -> "\"" + s.replace("\"", "") + "\"")
            .collect(java.util.stream.Collectors.joining(",")) + "]";
    }

    @Transactional
    public LoginResponse login(LoginRequest req) {
        String emailKey = req.email().trim().toLowerCase();
        if (!rateLimiter.allow(emailKey)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Quá nhiều lần đăng nhập, vui lòng thử lại sau 1 phút", "RATE_LIMITED");
        }
        UserEntity user = userRepo.findByEmailIgnoreCase(emailKey)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng", "INVALID_CREDENTIALS"));
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng", "INVALID_CREDENTIALS");
        }
        AuthenticatedUser authUser = new AuthenticatedUser(user.getId(), user.getName(), user.getEmail(), user.getRole());
        String accessToken = jwtService.generateToken(authUser);
        String rawRefresh = UUID.randomUUID() + "." + UUID.randomUUID();
        refreshTokenRepo.save(new RefreshTokenEntity(
            uid("rtk"), user.getId(), sha256(rawRefresh), OffsetDateTime.now().plusDays(7), false
        ));
        recordAudit(user.getId(), "LOGIN", "USER", user.getId(), "Đăng nhập thành công");
        return new LoginResponse(accessToken, rawRefresh, new UserDto(user.getId(), user.getName(), user.getEmail(), user.getRole()));
    }

    @Transactional
    public LoginResponse refresh(RefreshRequest req) {
        RefreshTokenEntity existing = refreshTokenRepo.findByTokenHashAndRevokedFalse(sha256(req.refreshToken()))
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token không hợp lệ", "INVALID_REFRESH_TOKEN"));
        if (existing.getExpiresAt().isBefore(OffsetDateTime.now())) {
            existing.setRevoked(true);
            refreshTokenRepo.save(existing);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token đã hết hạn", "EXPIRED_REFRESH_TOKEN");
        }
        existing.setRevoked(true);
        refreshTokenRepo.save(existing);

        UserEntity user = userRepo.findById(existing.getUserId()).orElseThrow();
        AuthenticatedUser authUser = new AuthenticatedUser(user.getId(), user.getName(), user.getEmail(), user.getRole());
        String newAccess = jwtService.generateToken(authUser);
        String newRawRefresh = UUID.randomUUID() + "." + UUID.randomUUID();
        refreshTokenRepo.save(new RefreshTokenEntity(
            uid("rtk"), user.getId(), sha256(newRawRefresh), OffsetDateTime.now().plusDays(7), false
        ));
        return new LoginResponse(newAccess, newRawRefresh, new UserDto(user.getId(), user.getName(), user.getEmail(), user.getRole()));
    }

    @Transactional
    public void logout(String userId) {
        refreshTokenRepo.deleteByUserId(userId);
        recordAudit(userId, "LOGOUT", "USER", userId, "Đăng xuất và thu hồi refresh token");
    }

    public List<SessionView> getLecturerSessions(String lecturerId) {
        return sessionRepo.findByLecturerIdOrderByStartTimeAsc(lecturerId).stream()
            .map(this::toSessionView)
            .toList();
    }

    private SessionView toSessionView(SessionEntity s) {
        ClassEntity cls = classRepo.findById(s.getClassId()).orElseThrow();
        UserEntity lec = userRepo.findById(s.getLecturerId()).orElseThrow();
        RoomEntity room = roomRepo.findById(s.getRoomId()).orElseThrow();
        CampusEntity campus = campusRepo.findById(room.getCampusId()).orElseThrow();
        List<ChangeRequestEntity> reqs = requestRepo.findAllByOrderByCreatedAtAsc().stream()
            .filter(r -> r.getSessionId().equals(s.getId()) &&
                (r.getStatus() == RequestStatus.PENDING || r.getStatus() == RequestStatus.NEEDS_REVISION))
            .toList();
        ChangeRequestEntity open = reqs.isEmpty() ? null : reqs.getFirst();
        List<RoomChangeEntity> changes = roomChangeRepo.findBySessionIdOrderByAppliedAtDesc(s.getId());
        String lastOldCode = null;
        if (!changes.isEmpty()) {
            lastOldCode = roomRepo.findById(changes.getFirst().getOldRoomId()).map(RoomEntity::getCode).orElse(null);
        }
        return new SessionView(
            s.getId(), cls.getId(), cls.getCode(), cls.getName(),
            lec.getName(), room.getId(), room.getCode(), room.getBuilding(), room.getFloor(),
            room.getCapacity(), campus.getId(), campus.getName(),
            s.getStartTime(), s.getEndTime(),
            open != null ? open.getId() : null,
            open != null ? open.getStatus() : null,
            changes.size(), lastOldCode, s.getStartTime().minusHours(minimumLeadHours)
        );
    }

    @Transactional
    public ChangeRequestView createChangeRequest(String lecturerId, @Valid CreateChangeRequestInput input) {
        SessionEntity session = sessionRepo.findByIdForUpdate(input.sessionId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy buổi học", "SESSION_NOT_FOUND"));
        if (!session.getLecturerId().equals(lecturerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Bạn chỉ được tạo yêu cầu cho buổi học được phân công", "FORBIDDEN");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (!session.getStartTime().isAfter(now) || now.isAfter(session.getStartTime().minusHours(minimumLeadHours))) {
            throw new ApiException(HttpStatus.CONFLICT, "Phải gửi yêu cầu ít nhất " + minimumLeadHours + " tiếng trước giờ học", "REQUEST_DEADLINE_PASSED");
        }
        if (requestRepo.existsBySessionIdAndStatusIn(session.getId(), List.of(RequestStatus.PENDING, RequestStatus.NEEDS_REVISION))) {
            throw new ApiException(HttpStatus.CONFLICT, "Buổi học này đã có yêu cầu đổi phòng đang mở", "DUPLICATE_OPEN_REQUEST");
        }

        ChangeRequestEntity req = new ChangeRequestEntity();
        req.setId(uid("req"));
        req.setSessionId(session.getId());
        req.setRequesterId(lecturerId);
        req.setReason(input.reason().trim());
        req.setStudentCount(input.studentCount());
        req.setRequiredFeaturesJson(writeFeatures(input.requiredFeatures()));
        req.setStatus(RequestStatus.PENDING);
        req.setCreatedAt(now);
        req.setUpdatedAt(now);
        requestRepo.save(req);

        recordEvent(req, lecturerId, "SUBMITTED", req.getReason(), null, RequestStatus.PENDING, now);
        notifyCoordinators(req, "Yêu cầu đổi phòng mới", "Giảng viên đã gửi yêu cầu đổi phòng.");
        recordAudit(lecturerId, "CREATE_REQUEST", "CHANGE_REQUEST", req.getId(), "Tạo yêu cầu cho buổi " + session.getId());
        return getRequestDetail(req.getId(), lecturerId, Role.LECTURER);
    }

    public List<ChangeRequestView> getLecturerRequests(String lecturerId) {
        return getLecturerRequests(lecturerId, null);
    }

    public List<ChangeRequestView> getLecturerRequests(String lecturerId, RequestStatus status) {
        return requestRepo.findByRequesterIdOrderByUpdatedAtDesc(lecturerId).stream()
            .filter(r -> status == null || r.getStatus() == status)
            .map(this::toRequestView)
            .toList();
    }

    public ChangeRequestView getRequestDetail(String requestId, String actorId, Role actorRole) {
        ChangeRequestEntity req = requestRepo.findById(requestId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu", "REQUEST_NOT_FOUND"));
        if (actorRole == Role.LECTURER && !req.getRequesterId().equals(actorId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Không có quyền xem yêu cầu của giảng viên khác", "FORBIDDEN");
        }
        if (actorRole == Role.STUDENT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Sinh viên không có quyền truy cập", "FORBIDDEN");
        }
        return toRequestView(req);
    }

    private ChangeRequestView toRequestView(ChangeRequestEntity r) {
        SessionEntity s = sessionRepo.findById(r.getSessionId()).orElseThrow();
        ClassEntity cls = classRepo.findById(s.getClassId()).orElseThrow();
        UserEntity requester = userRepo.findById(r.getRequesterId()).orElseThrow();
        RoomEntity room = roomRepo.findById(s.getRoomId()).orElseThrow();
        CampusEntity campus = campusRepo.findById(room.getCampusId()).orElseThrow();

        List<RequestEventView> events = eventRepo.findByRequestIdOrderByEventSequenceAscCreatedAtAscIdAsc(r.getId()).stream()
            .map(ev -> {
                UserEntity actor = userRepo.findById(ev.getActorId()).orElseThrow();
                return new RequestEventView(ev.getId(), actor.getName(), actor.getRole(), ev.getAction(), ev.getComment(), ev.getCreatedAt(), ev.getFromStatus(), ev.getToStatus());
            })
            .toList();

        RoomChangeView rcView = roomChangeRepo.findByRequestId(r.getId())
            .map(rc -> new RoomChangeView(
                rc.getId(),
                roomRepo.findById(rc.getOldRoomId()).map(RoomEntity::getCode).orElse(""),
                roomRepo.findById(rc.getNewRoomId()).map(RoomEntity::getCode).orElse(""),
                rc.getAppliedAt()
            ))
            .orElse(null);

        return new ChangeRequestView(
            r.getId(), s.getId(), cls.getCode(), cls.getName(),
            requester.getName(), campus.getId(), campus.getName(),
            room.getCode(), s.getStartTime(), s.getEndTime(),
            r.getReason(), r.getStudentCount(), parseFeatures(r.getRequiredFeaturesJson()),
            r.getStatus(), r.getCreatedAt(), r.getUpdatedAt(),
            events, rcView, r.getClaimedBy(),
            r.getClaimedBy() == null ? null : userRepo.findById(r.getClaimedBy()).map(UserEntity::getName).orElse(null),
            r.getClaimedAt()
        );
    }

    @Transactional
    public ChangeRequestView resubmitChangeRequest(String lecturerId, String requestId, @Valid ResubmitChangeRequestInput input) {
        ChangeRequestEntity req = requestRepo.findByIdForUpdate(requestId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu", "REQUEST_NOT_FOUND"));
        if (!req.getRequesterId().equals(lecturerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Không có quyền chỉnh sửa yêu cầu này", "FORBIDDEN");
        }
        if (req.getStatus() == RequestStatus.APPROVED) {
            throw new ApiException(HttpStatus.CONFLICT, "Yêu cầu đã duyệt không được phép chỉnh sửa", "ALREADY_APPROVED");
        }
        if (req.getStatus() != RequestStatus.NEEDS_REVISION) {
            throw new ApiException(HttpStatus.CONFLICT, "Chỉ được bổ sung khi ở trạng thái NEEDS_REVISION", "INVALID_STATUS");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        ensureSessionNotStarted(req);
        req.setReason(input.reason().trim());
        req.setStudentCount(input.studentCount());
        req.setRequiredFeaturesJson(writeFeatures(input.requiredFeatures()));
        req.setStatus(RequestStatus.PENDING);
        req.setUpdatedAt(now);
        requestRepo.save(req);

        recordEvent(req, lecturerId, "RESUBMITTED", req.getReason(), RequestStatus.NEEDS_REVISION, RequestStatus.PENDING, now);
        notifyCoordinators(req, "Yêu cầu đã được bổ sung", "Giảng viên đã bổ sung thông tin và gửi lại yêu cầu.");
        recordAudit(lecturerId, "RESUBMIT_REQUEST", "CHANGE_REQUEST", req.getId(), "Gửi lại yêu cầu sau bổ sung");
        return toRequestView(req);
    }

    public List<ChangeRequestView> listCoordinatorRequests(String date, String campusId, RequestStatus status) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return requestRepo.findAllByOrderByCreatedAtAsc().stream()
            .map(this::toRequestView)
            .filter(v -> status == null || v.status() == status)
            .filter(v -> campusId == null || campusId.isBlank() || v.campusId().equals(campusId))
            .filter(v -> date == null || date.isBlank() || v.startTime().atZoneSameInstant(ZoneId.of("Asia/Bangkok")).toLocalDate().toString().equals(date))
            .sorted(Comparator.comparing((ChangeRequestView v) -> !v.startTime().isAfter(now))
                .thenComparing(ChangeRequestView::startTime).thenComparing(ChangeRequestView::id))
            .toList();
    }

    private ChangeRequestEntity lockedRequest(String id) {
        return requestRepo.findByIdForUpdate(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu", "REQUEST_NOT_FOUND"));
    }

    private void ensureOpen(ChangeRequestEntity request) {
        if (request.getStatus() != RequestStatus.PENDING && request.getStatus() != RequestStatus.NEEDS_REVISION) {
            throw new ApiException(HttpStatus.CONFLICT, "Yêu cầu không còn trong quá trình xử lý", "INVALID_STATUS");
        }
    }

    private void ensureSessionNotStarted(ChangeRequestEntity request) {
        SessionEntity session = sessionRepo.findById(request.getSessionId()).orElseThrow();
        if (!session.getStartTime().isAfter(OffsetDateTime.now(clock))) {
            throw new ApiException(HttpStatus.CONFLICT, "Buổi học đã bắt đầu", "SESSION_STARTED");
        }
    }

    private void ensureClaimOwner(ChangeRequestEntity request, String coordinatorId) {
        if (request.getClaimedBy() != null && !request.getClaimedBy().equals(coordinatorId)) {
            throw new ApiException(HttpStatus.CONFLICT, "Yêu cầu đang được điều phối viên khác xử lý", "REQUEST_CLAIMED");
        }
    }

    @Transactional
    public ChangeRequestView claimRequest(String coordinatorId, String id) {
        ChangeRequestEntity request = lockedRequest(id);
        ensureOpen(request);
        ensureSessionNotStarted(request);
        ensureClaimOwner(request, coordinatorId);
        if (request.getClaimedBy() == null) {
            OffsetDateTime now = OffsetDateTime.now(clock);
            request.setClaimedBy(coordinatorId);
            request.setClaimedAt(now);
            request.setUpdatedAt(now);
            requestRepo.save(request);
            recordEvent(request, coordinatorId, "CLAIMED", "Nhận xử lý yêu cầu", request.getStatus(), request.getStatus(), now);
        }
        return toRequestView(request);
    }

    @Transactional
    public ChangeRequestView releaseRequest(String coordinatorId, String id) {
        ChangeRequestEntity request = lockedRequest(id);
        ensureOpen(request);
        if (!coordinatorId.equals(request.getClaimedBy())) {
            throw new ApiException(HttpStatus.CONFLICT, "Chỉ người đang nhận xử lý mới được trả lại", "NOT_CLAIM_OWNER");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        request.setClaimedBy(null);
        request.setClaimedAt(null);
        request.setUpdatedAt(now);
        requestRepo.save(request);
        recordEvent(request, coordinatorId, "RELEASED", "Trả lại yêu cầu để điều phối viên khác tiếp nhận", request.getStatus(), request.getStatus(), now);
        return toRequestView(request);
    }

    @Transactional
    public ChangeRequestView withdrawRequest(String lecturerId, String id) {
        ChangeRequestEntity request = lockedRequest(id);
        if (!request.getRequesterId().equals(lecturerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Bạn chỉ được rút yêu cầu của mình", "FORBIDDEN");
        }
        ensureOpen(request);
        RequestStatus previous = request.getStatus();
        OffsetDateTime now = OffsetDateTime.now(clock);
        request.setStatus(RequestStatus.CANCELLED);
        request.setUpdatedAt(now);
        requestRepo.save(request);
        recordEvent(request, lecturerId, "CANCELLED", "Giảng viên rút yêu cầu", previous, RequestStatus.CANCELLED, now);
        if (request.getClaimedBy() != null) {
            notifyRequestUser(request, request.getClaimedBy(), "Yêu cầu đã được rút", "Giảng viên đã rút yêu cầu đang được bạn xử lý.");
        }
        recordAudit(lecturerId, "WITHDRAW_REQUEST", "CHANGE_REQUEST", id, "Giảng viên rút yêu cầu");
        return toRequestView(request);
    }

    private void recordEvent(ChangeRequestEntity request, String actor, String action, String comment,
                             RequestStatus from, RequestStatus to, OffsetDateTime now) {
        RequestEventEntity event = new RequestEventEntity(uid("evt"), request.getId(), actor, action, comment, now);
        event.setFromStatus(from == null ? null : from.name());
        event.setToStatus(to == null ? null : to.name());
        event.setEventSequence(eventRepo.countByRequestId(request.getId()) + 1);
        eventRepo.save(event);
    }

    private void notifyCoordinators(ChangeRequestEntity request, String title, String message) {
        if (request.getClaimedBy() != null) {
            notifyRequestUser(request, request.getClaimedBy(), title, message);
        } else {
            userRepo.findByRole(Role.COORDINATOR).forEach(user -> notifyRequestUser(request, user.getId(), title, message));
        }
    }

    private void notifyRequestUser(ChangeRequestEntity request, String userId, String title, String message) {
        NotificationEntity notification = new NotificationEntity();
        notification.setId(uid("ntf"));
        notification.setUserId(userId);
        notification.setRequestId(request.getId());
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setCreatedAt(OffsetDateTime.now(clock));
        notificationRepo.save(notification);
        NotificationView payload = toNotificationView(notification);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { notificationBroker.pushToUser(userId, payload); }
        });
    }

    public List<EligibleRoomView> findEligibleRooms(String requestId) {
        ChangeRequestEntity req = requestRepo.findById(requestId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu", "REQUEST_NOT_FOUND"));
        SessionEntity session = sessionRepo.findById(req.getSessionId()).orElseThrow();
        RoomEntity currentRoom = roomRepo.findById(session.getRoomId()).orElseThrow();
        List<String> requiredFeatures = parseFeatures(req.getRequiredFeaturesJson());

        List<RoomEntity> candidates = roomRepo
            .findByCampusIdAndActiveTrueAndCapacityGreaterThanEqualAndIdNotOrderByCapacityAscCodeAsc(
                currentRoom.getCampusId(), req.getStudentCount(), currentRoom.getId()
            );

        CampusEntity campus = campusRepo.findById(currentRoom.getCampusId()).orElseThrow();
        List<EligibleRoomView> result = new ArrayList<>();

        for (RoomEntity room : candidates) {
            if (sessionRepo.existsOverlappingSession(room.getId(), session.getId(), session.getStartTime(), session.getEndTime())) {
                continue;
            }
            if (maintenanceRepo.existsOverlappingMaintenance(room.getId(), session.getStartTime(), session.getEndTime())) {
                continue;
            }
            List<RoomFeatureEntity> feats = featureRepo.findByRoomId(room.getId());
            Set<String> codeSet = feats.stream().map(RoomFeatureEntity::getFeatureCode).collect(java.util.stream.Collectors.toSet());
            if (!codeSet.containsAll(requiredFeatures)) {
                continue;
            }

            // Deterministic Ranking Score
            int score = 50;
            List<String> reasons = new ArrayList<>();
            reasons.add("Đủ sức chứa (" + room.getCapacity() + "/" + req.getStudentCount() + ")");
            if (room.getBuilding().equals(currentRoom.getBuilding())) {
                score += 30;
                reasons.add("Cùng tòa nhà (+30)");
            }
            if (room.getFloor().equals(currentRoom.getFloor())) {
                score += 10;
                reasons.add("Cùng tầng (+10)");
            }
            int fitBonus = Math.max(0, 20 - (room.getCapacity() - req.getStudentCount()));
            score += fitBonus;
            if (fitBonus > 0) {
                reasons.add("Tối ưu sức chứa (+" + fitBonus + ")");
            }

            List<RoomFeatureView> featViews = feats.stream()
                .map(f -> new RoomFeatureView(f.getFeatureCode(), f.getFeatureLabel()))
                .toList();
            result.add(new EligibleRoomView(room.getId(), room.getCode(), room.getBuilding(), room.getFloor(), room.getCapacity(), campus.getName(), room.isActive(), featViews, score, reasons));
        }

        result.sort(Comparator.comparingInt(EligibleRoomView::score).reversed().thenComparing(EligibleRoomView::code));
        return result;
    }

    @Transactional
    public ChangeRequestView approveChangeRequest(String coordinatorId, String requestId, String targetRoomId) {
        ChangeRequestEntity req = requestRepo.findByIdForUpdate(requestId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu", "REQUEST_NOT_FOUND"));

        ensureClaimOwner(req, coordinatorId);
        if (req.getStatus() == RequestStatus.APPROVED) {
            RoomChangeEntity existing = roomChangeRepo.findByRequestId(requestId).orElse(null);
            if (existing != null && existing.getNewRoomId().equals(targetRoomId)) {
                return toRequestView(req);
            }
            throw new ApiException(HttpStatus.CONFLICT, "Yêu cầu này đã được duyệt trước đó", "ALREADY_APPROVED");
        }
        if (req.getStatus() != RequestStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Chỉ được duyệt yêu cầu ở trạng thái PENDING", "INVALID_STATUS");
        }
        ensureSessionNotStarted(req);

        RoomEntity targetRoom = roomRepo.findByIdForUpdate(targetRoomId)
            .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "Phòng đích không tồn tại", "ROOM_NOT_FOUND"));

        SessionEntity session = sessionRepo.findById(req.getSessionId()).orElseThrow();
        RoomEntity currentRoom = roomRepo.findById(session.getRoomId()).orElseThrow();

        if (!targetRoom.isActive()) {
            throw new ApiException(HttpStatus.CONFLICT, "Phòng đích đã ngừng hoạt động", "ROOM_INACTIVE");
        }
        if (targetRoom.getId().equals(currentRoom.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "Phòng mới phải khác phòng hiện tại", "SAME_ROOM");
        }
        if (!targetRoom.getCampusId().equals(currentRoom.getCampusId())) {
            throw new ApiException(HttpStatus.CONFLICT, "Phòng mới phải cùng cơ sở", "DIFFERENT_CAMPUS");
        }
        if (targetRoom.getCapacity() < req.getStudentCount()) {
            throw new ApiException(HttpStatus.CONFLICT, "Phòng mới không đủ sức chứa", "INSUFFICIENT_CAPACITY");
        }
        if (maintenanceRepo.existsOverlappingMaintenance(targetRoomId, session.getStartTime(), session.getEndTime())) {
            throw new ApiException(HttpStatus.CONFLICT, "Phòng đang có lịch bảo trì trong khung giờ này", "ROOM_MAINTENANCE");
        }

        List<String> requiredFeatures = parseFeatures(req.getRequiredFeaturesJson());
        if (!requiredFeatures.isEmpty()) {
            Set<String> codeSet = featureRepo.findByRoomId(targetRoomId).stream()
                .map(RoomFeatureEntity::getFeatureCode)
                .collect(java.util.stream.Collectors.toSet());
            if (!codeSet.containsAll(requiredFeatures)) {
                throw new ApiException(HttpStatus.CONFLICT, "Phòng mới thiếu thiết bị bắt buộc", "MISSING_FEATURES");
            }
        }

        if (sessionRepo.existsOverlappingSession(targetRoomId, session.getId(), session.getStartTime(), session.getEndTime())) {
            throw new ApiException(HttpStatus.CONFLICT, "Phòng vừa được bố trí cho buổi học khác trùng giờ", "ROOM_CONFLICT");
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        session.setRoomId(targetRoomId);
        sessionRepo.save(session);

        RoomChangeEntity rc = new RoomChangeEntity();
        rc.setId(uid("rc"));
        rc.setRequestId(req.getId());
        rc.setSessionId(session.getId());
        rc.setOldRoomId(currentRoom.getId());
        rc.setNewRoomId(targetRoomId);
        rc.setApprovedBy(coordinatorId);
        rc.setAppliedAt(now);
        rc.setStartTime(session.getStartTime());
        rc.setEndTime(session.getEndTime());
        roomChangeRepo.save(rc);

        req.setStatus(RequestStatus.APPROVED);
        req.setUpdatedAt(now);
        requestRepo.save(req);

        recordEvent(req, coordinatorId, "APPROVED", "Duyệt đổi từ " + currentRoom.getCode() + " sang " + targetRoom.getCode(), RequestStatus.PENDING, RequestStatus.APPROVED, now);

        OutboxEntity obx = new OutboxEntity();
        obx.setId(uid("obx"));
        obx.setRoomChangeId(rc.getId());
        obx.setStatus(OutboxStatus.PENDING);
        obx.setAttempts(0);
        obx.setCreatedAt(now);
        outboxRepo.save(obx);

        recordAudit(coordinatorId, "APPROVE_ROOM_CHANGE", "ROOM_CHANGE", rc.getId(),
            currentRoom.getCode() + " -> " + targetRoom.getCode());

        outboxProcessor.processPendingOutbox(false);
        return toRequestView(req);
    }

    @Transactional
    public ChangeRequestView requestRevision(String coordinatorId, String requestId, String comment) {
        ChangeRequestEntity req = requestRepo.findByIdForUpdate(requestId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu", "REQUEST_NOT_FOUND"));
        ensureClaimOwner(req, coordinatorId);
        if (req.getStatus() != RequestStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Chỉ được yêu cầu bổ sung khi trạng thái là PENDING", "INVALID_STATUS");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        req.setStatus(RequestStatus.NEEDS_REVISION);
        req.setUpdatedAt(now);
        requestRepo.save(req);

        recordEvent(req, coordinatorId, "REQUESTED_REVISION", comment.trim(), RequestStatus.PENDING, RequestStatus.NEEDS_REVISION, now);
        notifyRequestUser(req, req.getRequesterId(), "Yêu cầu cần bổ sung", comment.trim());
        recordAudit(coordinatorId, "REQUEST_REVISION", "CHANGE_REQUEST", req.getId(), comment.trim());
        return toRequestView(req);
    }

    public List<SessionView> getStudentSessions(String studentId) {
        List<String> classIds = enrollmentRepo.findByStudentId(studentId).stream()
            .map(EnrollmentEntity::getClassId)
            .toList();
        if (classIds.isEmpty()) return List.of();
        return sessionRepo.findByClassIdInOrderByStartTimeAsc(classIds).stream()
            .map(this::toSessionView)
            .toList();
    }

    public StudentSessionDetailView getStudentSessionDetail(String studentId, String sessionId) {
        SessionEntity s = sessionRepo.findById(sessionId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy buổi học", "SESSION_NOT_FOUND"));
        if (!enrollmentRepo.existsByClassIdAndStudentId(s.getClassId(), studentId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Bạn không thuộc lớp học của buổi này", "FORBIDDEN");
        }
        ClassEntity cls = classRepo.findById(s.getClassId()).orElseThrow();
        UserEntity lec = userRepo.findById(s.getLecturerId()).orElseThrow();
        RoomEntity room = roomRepo.findById(s.getRoomId()).orElseThrow();
        CampusEntity campus = campusRepo.findById(room.getCampusId()).orElseThrow();

        List<RoomChangeView> changes = roomChangeRepo.findBySessionIdOrderByAppliedAtDesc(sessionId).stream()
            .map(rc -> new RoomChangeView(
                rc.getId(),
                roomRepo.findById(rc.getOldRoomId()).map(RoomEntity::getCode).orElse(""),
                roomRepo.findById(rc.getNewRoomId()).map(RoomEntity::getCode).orElse(""),
                rc.getAppliedAt()
            ))
            .toList();

        MapAssetView mapAsset = mapRepo.findByCampusIdAndBuildingAndFloor(campus.getId(), room.getBuilding(), room.getFloor())
            .map(m -> new MapAssetView(m.getSvgOrImageUrl(), m.getDirectionsText()))
            .orElse(null);

        String fallback = campus.getName() + " (" + campus.getAddress() + ") — " + room.getBuilding() + ", " + room.getFloor() + ", Phòng " + room.getCode();
        return new StudentSessionDetailView(
            s.getId(), cls.getCode(), cls.getName(), lec.getName(),
            room.getCode(), room.getBuilding(), room.getFloor(), campus.getName(), campus.getAddress(),
            s.getStartTime(), s.getEndTime(), changes, mapAsset, fallback
        );
    }

    public List<NotificationView> getStudentNotifications(String studentId) {
        return notificationRepo.findByUserIdOrderByCreatedAtDesc(studentId).stream()
            .map(this::toNotificationView)
            .toList();
    }

    private NotificationView toNotificationView(NotificationEntity notification) {
        String sessionId = notification.getRoomChangeId() != null
            ? roomChangeRepo.findById(notification.getRoomChangeId()).orElseThrow().getSessionId()
            : requestRepo.findById(notification.getRequestId()).orElseThrow().getSessionId();
        return new NotificationView(notification.getId(), notification.getRoomChangeId(), sessionId,
            notification.getTitle(), notification.getMessage(), notification.getCreatedAt(), notification.getReadAt(), notification.getRequestId());
    }

    @Transactional
    public NotificationView markNotificationRead(String studentId, String notificationId) {
        NotificationEntity n = notificationRepo.findById(notificationId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy thông báo", "NOT_FOUND"));
        if (!n.getUserId().equals(studentId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Không có quyền thao tác thông báo của người khác", "FORBIDDEN");
        }
        if (n.getReadAt() == null) {
            n.setReadAt(OffsetDateTime.now());
            notificationRepo.save(n);
        }
        return toNotificationView(n);
    }

    public AdminOverviewView getAdminOverview() {
        List<RoomEntity> rooms = roomRepo.findAll();
        long activeRooms = rooms.stream().filter(RoomEntity::isActive).count();
        long pendingRequests = requestRepo.findAllByOrderByCreatedAtAsc().stream()
            .filter(r -> r.getStatus() == RequestStatus.PENDING).count();
        long approvedChanges = roomChangeRepo.count();
        long pendingOutbox = outboxRepo.findByStatusIn(List.of(OutboxStatus.PENDING)).size();
        long failedOutbox = outboxRepo.findByStatusIn(List.of(OutboxStatus.FAILED)).size();
        return new AdminOverviewView(rooms.size(), activeRooms, pendingRequests, approvedChanges, pendingOutbox, failedOutbox);
    }

    public List<EligibleRoomView> listAllRooms() {
        return roomRepo.findAll().stream().map(room -> {
            CampusEntity campus = campusRepo.findById(room.getCampusId()).orElseThrow();
            List<RoomFeatureView> feats = featureRepo.findByRoomId(room.getId()).stream()
                .map(f -> new RoomFeatureView(f.getFeatureCode(), f.getFeatureLabel()))
                .toList();
            return new EligibleRoomView(room.getId(), room.getCode(), room.getBuilding(), room.getFloor(), room.getCapacity(), campus.getName(), room.isActive(), feats, 0, List.of());
        }).toList();
    }

    @Transactional
    public EligibleRoomView toggleRoomStatus(String adminId, String roomId, boolean active) {
        RoomEntity room = roomRepo.findById(roomId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy phòng", "ROOM_NOT_FOUND"));
        room.setActive(active);
        roomRepo.save(room);
        recordAudit(adminId, "TOGGLE_ROOM_STATUS", "ROOM", roomId, "active=" + active);
        CampusEntity campus = campusRepo.findById(room.getCampusId()).orElseThrow();
        List<RoomFeatureView> feats = featureRepo.findByRoomId(room.getId()).stream()
            .map(f -> new RoomFeatureView(f.getFeatureCode(), f.getFeatureLabel()))
            .toList();
        return new EligibleRoomView(room.getId(), room.getCode(), room.getBuilding(), room.getFloor(), room.getCapacity(), campus.getName(), room.isActive(), feats, 0, List.of());
    }

    @Transactional
    public EligibleRoomView createRoom(String adminId, CreateRoomInput input) {
        CampusEntity campus = campusRepo.findById(input.campusId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy cơ sở", "CAMPUS_NOT_FOUND"));
        RoomEntity room = new RoomEntity(uid("r"), input.code().trim(), input.campusId(), input.building().trim(), input.floor().trim(), input.capacity(), true);
        roomRepo.save(room);
        if (input.features() != null) {
            for (String code : input.features()) {
                featureRepo.save(new RoomFeatureEntity(uid("rf"), room.getId(), code.trim().toUpperCase(), code.trim()));
            }
        }
        recordAudit(adminId, "CREATE_ROOM", "ROOM", room.getId(), "Tạo phòng " + room.getCode());
        return new EligibleRoomView(room.getId(), room.getCode(), room.getBuilding(), room.getFloor(), room.getCapacity(), campus.getName(), true, List.of(), 0, List.of());
    }

    public List<SemesterEntity> listSemesters() { return semesterRepo.findAll(); }

    @Transactional
    public SemesterEntity createSemester(String adminId, CreateSemesterInput input) {
        if (semesterRepo.existsByCode(input.code().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "Mã học kỳ đã tồn tại", "DUPLICATE_SEMESTER");
        }
        SemesterEntity sem = semesterRepo.save(new SemesterEntity(
            uid("sem"), input.code().trim(), input.name().trim(),
            LocalDate.parse(input.startDate()), LocalDate.parse(input.endDate()), true
        ));
        recordAudit(adminId, "CREATE_SEMESTER", "SEMESTER", sem.getId(), sem.getCode());
        return sem;
    }

    public List<SubjectEntity> listSubjects() { return subjectRepo.findAll(); }

    @Transactional
    public SubjectEntity createSubject(String adminId, CreateSubjectInput input) {
        if (subjectRepo.existsByCode(input.code().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "Mã môn học đã tồn tại", "DUPLICATE_SUBJECT");
        }
        SubjectEntity sub = subjectRepo.save(new SubjectEntity(uid("sub"), input.code().trim(), input.name().trim(), input.credits()));
        recordAudit(adminId, "CREATE_SUBJECT", "SUBJECT", sub.getId(), sub.getCode());
        return sub;
    }

    public List<RoomMaintenanceEntity> listMaintenance() { return maintenanceRepo.findAllByOrderByStartTimeDesc(); }

    @Transactional
    public RoomMaintenanceEntity createMaintenance(String adminId, CreateMaintenanceInput input) {
        OffsetDateTime start = OffsetDateTime.parse(input.startTime());
        OffsetDateTime end = OffsetDateTime.parse(input.endTime());
        if (!end.isAfter(start)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Thời gian kết thúc phải sau thời gian bắt đầu", "INVALID_TIME_RANGE");
        }
        RoomMaintenanceEntity m = maintenanceRepo.save(new RoomMaintenanceEntity(
            uid("mnt"), input.roomId(), input.reason().trim(), start, end, adminId, OffsetDateTime.now()
        ));
        recordAudit(adminId, "CREATE_MAINTENANCE", "ROOM_MAINTENANCE", m.getId(), "Bảo trì phòng " + input.roomId());
        return m;
    }

    public CsvRoomImportPreviewResponse previewRoomsCsv(String csvContent) {
        String[] lines = csvContent.split("\\r?\\n");
        List<CsvRoomRowPreview> rows = new ArrayList<>();
        Set<String> seenCodes = new HashSet<>();
        roomRepo.findAll().forEach(r -> seenCodes.add(r.getCode().toUpperCase()));

        int validCount = 0;
        int rowNum = 0;
        for (String line : lines) {
            if (line.isBlank()) continue;
            rowNum++;
            if (rowNum == 1 && line.toLowerCase().contains("code") && line.toLowerCase().contains("capacity")) {
                continue; // skip header
            }
            String[] cols = line.split(",");
            if (cols.length < 5) {
                rows.add(new CsvRoomRowPreview(rowNum, "", "", "", "", 0, false, "Thiếu cột (cần: code,campusId,building,floor,capacity)"));
                continue;
            }
            String code = cols[0].trim();
            String campusId = cols[1].trim();
            String building = cols[2].trim();
            String floor = cols[3].trim();
            int cap = 0;
            String err = null;
            try {
                cap = Integer.parseInt(cols[4].trim());
                if (cap <= 0) err = "Sức chứa phải > 0";
            } catch (NumberFormatException e) {
                err = "Sức chứa không phải số nguyên";
            }
            if (err == null && code.isBlank()) err = "Mã phòng trống";
            if (err == null && !campusRepo.existsById(campusId)) err = "Cơ sở không tồn tại: " + campusId;
            if (err == null && !seenCodes.add(code.toUpperCase())) err = "Trùng mã phòng: " + code;

            boolean valid = (err == null);
            if (valid) validCount++;
            rows.add(new CsvRoomRowPreview(rowNum, code, campusId, building, floor, cap, valid, err));
        }
        return new CsvRoomImportPreviewResponse(rows.size(), validCount, rows.size() - validCount, rows);
    }

    @Transactional
    public CsvRoomImportCommitResponse commitRoomsCsv(String adminId, String csvContent) {
        CsvRoomImportPreviewResponse preview = previewRoomsCsv(csvContent);
        if (preview.invalidRows() > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV còn " + preview.invalidRows() + " dòng lỗi, không thể import", "CSV_VALIDATION_FAILED");
        }
        for (CsvRoomRowPreview row : preview.rows()) {
            roomRepo.save(new RoomEntity(uid("r"), row.code(), row.campusId(), row.building(), row.floor(), row.capacity(), true));
        }
        recordAudit(adminId, "IMPORT_ROOMS_CSV", "ROOM", "BATCH", "Imported " + preview.validRows() + " rooms");
        return new CsvRoomImportCommitResponse(preview.validRows());
    }

    public AnalyticsOverviewView getAnalyticsOverview() {
        List<RoomEntity> rooms = roomRepo.findAll();
        List<SessionEntity> sessions = sessionRepo.findAll();
        List<ChangeRequestEntity> requests = requestRepo.findAll();
        List<OutboxEntity> outboxes = outboxRepo.findAll();
        List<CampusEntity> campuses = campusRepo.findAll();

        long activeRooms = rooms.stream().filter(RoomEntity::isActive).count();
        long busyRooms = sessions.stream().map(SessionEntity::getRoomId).distinct().count();
        double utilization = activeRooms == 0 ? 0.0 : Math.round((busyRooms * 1000.0 / activeRooms)) / 10.0;

        long pending = requests.stream().filter(r -> r.getStatus() == RequestStatus.PENDING).count();
        long approved = requests.stream().filter(r -> r.getStatus() == RequestStatus.APPROVED).count();
        long needsRev = requests.stream().filter(r -> r.getStatus() == RequestStatus.NEEDS_REVISION).count();

        double avgMinutes = requests.stream()
            .filter(r -> r.getStatus() == RequestStatus.APPROVED)
            .mapToLong(r -> Math.max(1, Duration.between(r.getCreatedAt(), r.getUpdatedAt()).toMinutes()))
            .average()
            .orElse(0.0);

        long obSent = outboxes.stream().filter(o -> o.getStatus() == OutboxStatus.SENT).count();
        long obPending = outboxes.stream().filter(o -> o.getStatus() == OutboxStatus.PENDING).count();
        long obFailed = outboxes.stream().filter(o -> o.getStatus() == OutboxStatus.FAILED).count();

        Map<String, String> roomCampusMap = new HashMap<>();
        rooms.forEach(r -> roomCampusMap.put(r.getId(), r.getCampusId()));

        List<CampusUtilizationView> campusStats = campuses.stream().map(c -> {
            long rCount = rooms.stream().filter(r -> r.getCampusId().equals(c.getId())).count();
            long sCount = sessions.stream().filter(s -> c.getId().equals(roomCampusMap.get(s.getRoomId()))).count();
            return new CampusUtilizationView(c.getId(), c.getName(), rCount, sCount);
        }).toList();

        return new AnalyticsOverviewView(
            rooms.size(), activeRooms, sessions.size(), utilization,
            requests.size(), pending, approved, needsRev,
            Math.round(avgMinutes * 10.0) / 10.0, obSent, obPending, obFailed, campusStats
        );
    }

    public List<AuditLogEntity> listAuditLogs() { return auditRepo.findTop100ByOrderByCreatedAtDesc(); }
    public List<CampusEntity> listCampuses() { return campusRepo.findAll(); }
}
