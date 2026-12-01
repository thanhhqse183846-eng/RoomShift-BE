package edu.roomshift.api.service;

import edu.roomshift.api.domain.*;
import edu.roomshift.api.repository.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OutboxProcessorService {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final OutboxRepository outboxRepo;
    private final RoomChangeRepository roomChangeRepo;
    private final SessionRepository sessionRepo;
    private final ClassRepository classRepo;
    private final RoomRepository roomRepo;
    private final EnrollmentRepository enrollmentRepo;
    private final NotificationRepository notificationRepo;
    private final SseNotificationBroker sseBroker;

    public OutboxProcessorService(
        OutboxRepository outboxRepo,
        RoomChangeRepository roomChangeRepo,
        SessionRepository sessionRepo,
        ClassRepository classRepo,
        RoomRepository roomRepo,
        EnrollmentRepository enrollmentRepo,
        NotificationRepository notificationRepo,
        SseNotificationBroker sseBroker
    ) {
        this.outboxRepo = outboxRepo;
        this.roomChangeRepo = roomChangeRepo;
        this.sessionRepo = sessionRepo;
        this.classRepo = classRepo;
        this.roomRepo = roomRepo;
        this.enrollmentRepo = enrollmentRepo;
        this.notificationRepo = notificationRepo;
        this.sseBroker = sseBroker;
    }

    @Scheduled(fixedDelay = 30000)
    public void scheduledRetry() {
        processPendingOutbox(false);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int processPendingOutbox(boolean simulateFailure) {
        List<OutboxEntity> rows = outboxRepo.findByStatusIn(List.of(OutboxStatus.PENDING, OutboxStatus.FAILED));
        int processed = 0;

        for (OutboxEntity obx : rows) {
            try {
                if (simulateFailure) {
                    throw new IllegalStateException("Simulated notification transport failure");
                }
                RoomChangeEntity rc = roomChangeRepo.findById(obx.getRoomChangeId()).orElse(null);
                if (rc == null) continue;

                SessionEntity ses = sessionRepo.findById(rc.getSessionId()).orElseThrow();
                ClassEntity cls = classRepo.findById(ses.getClassId()).orElseThrow();
                RoomEntity oldRoom = roomRepo.findById(rc.getOldRoomId()).orElseThrow();
                RoomEntity newRoom = roomRepo.findById(rc.getNewRoomId()).orElseThrow();

                String dateStr = rc.getStartTime().format(DATE_FMT);
                String timeRange = rc.getStartTime().format(TIME_FMT) + " - " + rc.getEndTime().format(TIME_FMT);
                String title = "[" + cls.getCode() + "] Đổi phòng học: " + oldRoom.getCode() + " → " + newRoom.getCode();
                String msg = "Lớp " + cls.getCode() + " ngày " + dateStr + " (" + timeRange + ") đổi từ phòng "
                    + oldRoom.getCode() + " sang phòng " + newRoom.getCode() + ".";

                OffsetDateTime now = OffsetDateTime.now();
                List<EnrollmentEntity> enrollments = enrollmentRepo.findByClassId(cls.getId());
                for (EnrollmentEntity enr : enrollments) {
                    if (!notificationRepo.existsByRoomChangeIdAndUserId(rc.getId(), enr.getStudentId())) {
                        NotificationEntity n = new NotificationEntity();
                        n.setId("ntf-" + UUID.randomUUID().toString().substring(0, 8));
                        n.setRoomChangeId(rc.getId());
                        n.setUserId(enr.getStudentId());
                        n.setTitle(title);
                        n.setMessage(msg);
                        n.setCreatedAt(now);
                        notificationRepo.save(n);
                        sseBroker.pushToUser(enr.getStudentId(), Map.of(
                            "id", n.getId(),
                            "sessionId", rc.getSessionId(),
                            "title", title,
                            "message", msg
                        ));
                    }
                }
                obx.setStatus(OutboxStatus.SENT);
                obx.setLastError(null);
                outboxRepo.save(obx);
                processed++;
            } catch (Exception ex) {
                int nextAttempt = obx.getAttempts() + 1;
                long backoffSec = 30L * (1L << Math.min(nextAttempt, 5));
                obx.setStatus(OutboxStatus.FAILED);
                obx.setAttempts(nextAttempt);
                obx.setNextRetryAt(OffsetDateTime.now().plusSeconds(backoffSec));
                obx.setLastError(ex.getMessage());
                outboxRepo.save(obx);
            }
        }
        return processed;
    }
}
