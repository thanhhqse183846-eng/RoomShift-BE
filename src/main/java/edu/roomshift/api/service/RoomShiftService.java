package edu.roomshift.api.service;

import edu.roomshift.api.domain.*;
import edu.roomshift.api.dto.Dtos.*;
import edu.roomshift.api.repository.*;
import edu.roomshift.api.security.AuthenticatedUser;
import edu.roomshift.api.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;

@Service
public class RoomShiftService {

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
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        OutboxProcessorService outboxProcessor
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
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.outboxProcessor = outboxProcessor;
    }

    private String uid(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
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

    public LoginResponse login(LoginRequest req) {
        UserEntity user = userRepo.findByEmailIgnoreCase(req.email().trim())
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng", "INVALID_CREDENTIALS"));
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng", "INVALID_CREDENTIALS");
        }
        AuthenticatedUser authUser = new AuthenticatedUser(user.getId(), user.getName(), user.getEmail(), user.getRole());
        String token = jwtService.generateToken(authUser);
        recordAudit(user.getId(), "LOGIN", "USER", user.getId(), "Đăng nhập thành công");
        return new LoginResponse(token, new UserDto(user.getId(), user.getName(), user.getEmail(), user.getRole()));
    }

    public List<SessionView> getLecturerSessions(String lecturerId) {
        return sessionRepo.findByLecturerIdOrderByStartTimeAsc(lecturerId).stream()
            .map(s -> toSessionView(s, lecturerId))
            .toList();
    }

    private SessionView toSessionView(SessionEntity s, String unused) {
        ClassEntity cls = classRepo.findById(s.getClassId()).orElseThrow();
        UserEntity lec = userRepo.findById(s.getLecturerId()).orElseThrow();
        RoomEntity room = roomRepo.findById(s.getRoomId()).orElseThrow();
        CampusEntity campus = campusRepo.findById(room.getCampusId()).orElseThrow();
        List<ChangeRequestEntity> reqs = requestRepo.findAllByOrderByCreatedAtAsc().stream()
            .filter(r -> r.getSessionId().equals(s.getId()) && r.getStatus() != RequestStatus.APPROVED)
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
            changes.size(), lastOldCode
        );
    }

    @Transactional
    public ChangeRequestView createChangeRequest(String lecturerId, CreateChangeRequestInput input) {
        SessionEntity session = sessionRepo.findById(input.sessionId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy buổi học", "SESSION_NOT_FOUND"));
        if (!session.getLecturerId().equals(lecturerId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Bạn chỉ được tạo yêu cầu cho buổi học được phân công", "FORBIDDEN");
        }
        if (requestRepo.existsBySessionIdAndStatusIn(session.getId(), List.of(RequestStatus.PENDING, RequestStatus.NEEDS_REVISION))) {
            throw new ApiException(HttpStatus.CONFLICT, "Buổi học này đã có yêu cầu đổi phòng đang mở", "DUPLICATE_OPEN_REQUEST");
        }

        OffsetDateTime now = OffsetDateTime.now();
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

        eventRepo.save(new RequestEventEntity(uid("evt"), req.getId(), lecturerId, "SUBMITTED", req.getReason(), now));
        recordAudit(lecturerId, "CREATE_REQUEST", "CHANGE_REQUEST", req.getId(), "Tạo yêu cầu cho buổi " + session.getId());
        return getRequestDetail(req.getId(), lecturerId, Role.LECTURER);
    }

    public List<ChangeRequestView> getLecturerRequests(String lecturerId) {
        return requestRepo.findByRequesterIdOrderByUpdatedAtDesc(lecturerId).stream()
            .map(r -> toRequestView(r))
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

        List<RequestEventView> events = eventRepo.findByRequestIdOrderByCreatedAtAsc(r.getId()).stream()
            .map(ev -> {
                UserEntity actor = userRepo.findById(ev.getActorId()).orElseThrow();
                return new RequestEventView(ev.getId(), actor.getName(), actor.getRole(), ev.getAction(), ev.getComment(), ev.getCreatedAt());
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
            events, rcView
        );
    }

    @Transactional
    public ChangeRequestView resubmitChangeRequest(String lecturerId, String requestId, ResubmitChangeRequestInput input) {
        ChangeRequestEntity req = requestRepo.findById(requestId)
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
        OffsetDateTime now = OffsetDateTime.now();
        req.setReason(input.reason().trim());
        req.setStudentCount(input.studentCount());
        req.setRequiredFeaturesJson(writeFeatures(input.requiredFeatures()));
        req.setStatus(RequestStatus.PENDING);
        req.setUpdatedAt(now);
        requestRepo.save(req);

        eventRepo.save(new RequestEventEntity(uid("evt"), req.getId(), lecturerId, "RESUBMITTED", req.getReason(), now));
        recordAudit(lecturerId, "RESUBMIT_REQUEST", "CHANGE_REQUEST", req.getId(), "Gửi lại yêu cầu sau bổ sung");
        return toRequestView(req);
    }

    public List<ChangeRequestView> listCoordinatorRequests(String date, String campusId, RequestStatus status) {
        return requestRepo.findAllByOrderByCreatedAtAsc().stream()
            .map(this::toRequestView)
            .filter(v -> status == null || v.status() == status)
            .filter(v -> campusId == null || campusId.isBlank() || v.campusId().equals(campusId))
            .filter(v -> date == null || date.isBlank() || v.startTime().toLocalDate().toString().equals(date))
            .toList();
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
            List<RoomFeatureEntity> feats = featureRepo.findByRoomId(room.getId());
            Set<String> codeSet = feats.stream().map(RoomFeatureEntity::getFeatureCode).collect(java.util.stream.Collectors.toSet());
            if (!codeSet.containsAll(requiredFeatures)) {
                continue;
            }
            List<RoomFeatureView> featViews = feats.stream()
                .map(f -> new RoomFeatureView(f.getFeatureCode(), f.getFeatureLabel()))
                .toList();
            result.add(new EligibleRoomView(room.getId(), room.getCode(), room.getBuilding(), room.getFloor(), room.getCapacity(), campus.getName(), room.isActive(), featViews));
        }
        return result;
    }

    @Transactional
    public ChangeRequestView approveChangeRequest(String coordinatorId, String requestId, String targetRoomId) {
        ChangeRequestEntity req = requestRepo.findById(requestId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu", "REQUEST_NOT_FOUND"));

        if (req.getStatus() == RequestStatus.APPROVED) {
            RoomChangeEntity existing = roomChangeRepo.findByRequestId(requestId).orElse(null);
            if (existing != null && existing.getNewRoomId().equals(targetRoomId)) {
                return toRequestView(req); // Idempotent
            }
            throw new ApiException(HttpStatus.CONFLICT, "Yêu cầu này đã được duyệt trước đó", "ALREADY_APPROVED");
        }
        if (req.getStatus() != RequestStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Chỉ được duyệt yêu cầu ở trạng thái PENDING", "INVALID_STATUS");
        }

        // Acquire pessimistic write lock on target room to serialize concurrent approvals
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

        OffsetDateTime now = OffsetDateTime.now();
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

        eventRepo.save(new RequestEventEntity(
            uid("evt"), req.getId(), coordinatorId, "APPROVED",
            "Duyệt đổi từ " + currentRoom.getCode() + " sang " + targetRoom.getCode(), now
        ));

        OutboxEntity obx = new OutboxEntity();
        obx.setId(uid("obx"));
        obx.setRoomChangeId(rc.getId());
        obx.setStatus(OutboxStatus.PENDING);
        obx.setAttempts(0);
        obx.setCreatedAt(now);
        outboxRepo.save(obx);

        recordAudit(coordinatorId, "APPROVE_ROOM_CHANGE", "ROOM_CHANGE", rc.getId(),
            currentRoom.getCode() + " -> " + targetRoom.getCode());

        // Trigger outbox dispatch after commit/flush in separate REQUIRES_NEW tx
        outboxProcessor.processPendingOutbox(false);

        return toRequestView(req);
    }

    @Transactional
    public ChangeRequestView requestRevision(String coordinatorId, String requestId, String comment) {
        ChangeRequestEntity req = requestRepo.findById(requestId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu", "REQUEST_NOT_FOUND"));
        if (req.getStatus() != RequestStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Chỉ được yêu cầu bổ sung khi trạng thái là PENDING", "INVALID_STATUS");
        }
        OffsetDateTime now = OffsetDateTime.now();
        req.setStatus(RequestStatus.NEEDS_REVISION);
        req.setUpdatedAt(now);
        requestRepo.save(req);

        eventRepo.save(new RequestEventEntity(uid("evt"), req.getId(), coordinatorId, "REQUESTED_REVISION", comment.trim(), now));
        recordAudit(coordinatorId, "REQUEST_REVISION", "CHANGE_REQUEST", req.getId(), comment.trim());
        return toRequestView(req);
    }

    public List<SessionView> getStudentSessions(String studentId) {
        List<String> classIds = enrollmentRepo.findByStudentId(studentId).stream()
            .map(EnrollmentEntity::getClassId)
            .toList();
        if (classIds.isEmpty()) return List.of();
        return sessionRepo.findByClassIdInOrderByStartTimeAsc(classIds).stream()
            .map(s -> toSessionView(s, studentId))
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
            .map(n -> {
                RoomChangeEntity rc = roomChangeRepo.findById(n.getRoomChangeId()).orElseThrow();
                return new NotificationView(n.getId(), n.getRoomChangeId(), rc.getSessionId(), n.getTitle(), n.getMessage(), n.getCreatedAt(), n.getReadAt());
            })
            .toList();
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
        RoomChangeEntity rc = roomChangeRepo.findById(n.getRoomChangeId()).orElseThrow();
        return new NotificationView(n.getId(), n.getRoomChangeId(), rc.getSessionId(), n.getTitle(), n.getMessage(), n.getCreatedAt(), n.getReadAt());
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
            return new EligibleRoomView(room.getId(), room.getCode(), room.getBuilding(), room.getFloor(), room.getCapacity(), campus.getName(), room.isActive(), feats);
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
        return new EligibleRoomView(room.getId(), room.getCode(), room.getBuilding(), room.getFloor(), room.getCapacity(), campus.getName(), room.isActive(), feats);
    }

    public List<AuditLogEntity> listAuditLogs() {
        return auditRepo.findTop100ByOrderByCreatedAtDesc();
    }

    public List<CampusEntity> listCampuses() {
        return campusRepo.findAll();
    }
}
