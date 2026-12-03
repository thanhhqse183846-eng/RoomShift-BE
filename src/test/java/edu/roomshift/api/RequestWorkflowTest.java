package edu.roomshift.api;

import edu.roomshift.api.domain.*;
import edu.roomshift.api.dto.Dtos.*;
import edu.roomshift.api.repository.*;
import edu.roomshift.api.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "spring.datasource.url=${WORKFLOW_TEST_DATABASE_URL:jdbc:h2:mem:workflow;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH}")
@ActiveProfiles("test")
@Import(WorkflowClockConfig.class)
class RequestWorkflowTest {
    @Autowired RoomShiftService service;
    @Autowired SessionRepository sessions;
    @Autowired ChangeRequestRepository requests;
    @Autowired NotificationRepository notifications;
    @Autowired RoomChangeRepository roomChanges;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Value("${local.server.port}") int port;
    private final HttpClient client = HttpClient.newHttpClient();

    private String session(OffsetDateTime start) {
        String id = "workflow-" + UUID.randomUUID();
        sessions.saveAndFlush(new SessionEntity(id, "cls-1", "u-lec-1", "r-101", start, start.plusHours(1)));
        return id;
    }
    private ChangeRequestView request() {
        return service.createChangeRequest("u-lec-1", input(session(OffsetDateTime.now(clock).plusDays(2))));
    }
    private CreateChangeRequestInput input(String sessionId) {
        return new CreateChangeRequestInput(sessionId, "Cần đổi sang phòng phù hợp", 40, List.of("PROJECTOR"));
    }
    private HttpResponse<String> call(String email, String method, String path, String body) throws Exception {
        String token = service.login(new LoginRequest(email + "@roomshift.edu.vn", "RoomShift@2026")).accessToken();
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path))
            .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
            .method(method, HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test void creationAcceptsExactlyTwelveHoursAndRejectsOneSecondInsideDeadline() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        assertNotNull(service.createChangeRequest("u-lec-1", input(session(now.plusHours(12)))));
        ApiException error = assertThrows(ApiException.class, () ->
            service.createChangeRequest("u-lec-1", input(session(now.plusHours(12).minusSeconds(1)))));
        assertEquals("REQUEST_DEADLINE_PASSED", error.getCode());
        assertThrows(ApiException.class, () -> service.createChangeRequest("u-lec-1", input(session(now.minusHours(1)))));
    }

    @Test void migratedStatusConstraintKeepsNotNullAndRejectsUnknownStates() {
        ChangeRequestView request = request();
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            () -> jdbc.update("UPDATE change_requests SET status = NULL WHERE id = ?", request.id()));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            () -> jdbc.update("UPDATE change_requests SET status = 'UNKNOWN_STATE' WHERE id = ?", request.id()));
        assertEquals(RequestStatus.PENDING, requests.findById(request.id()).orElseThrow().getStatus());
    }

    @Test void concurrentCreationMakesOnlyOneOpenRequest() throws Exception {
        String sid = session(OffsetDateTime.now(clock).plusDays(3));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Boolean> create = () -> {
                start.await();
                try { service.createChangeRequest("u-lec-1", input(sid)); return true; }
                catch (ApiException e) { return false; }
            };
            Future<Boolean> a = pool.submit(create), b = pool.submit(create);
            start.countDown();
            assertEquals(1, (a.get(15, TimeUnit.SECONDS) ? 1 : 0) + (b.get(15, TimeUnit.SECONDS) ? 1 : 0));
            assertEquals(1, requests.findAll().stream().filter(r -> r.getSessionId().equals(sid)).count());
        } finally { pool.shutdownNow(); }
    }

    @Test void invalidStudentCountsAndForeignSessionsAreRejectedAtApi() throws Exception {
        String sid = session(OffsetDateTime.now(clock).plusDays(4));
        for (String count : List.of("0", "-1", "2.5")) {
            assertEquals(400, call("lecturer1", "POST", "/lecturer/requests",
                "{\"sessionId\":\"" + sid + "\",\"reason\":\"Cần đổi phòng\",\"studentCount\":" + count + "}").statusCode(), "studentCount=" + count);
        }
        assertEquals(403, call("lecturer2", "POST", "/lecturer/requests",
            "{\"sessionId\":\"" + sid + "\",\"reason\":\"Cần đổi phòng\",\"studentCount\":40}").statusCode());
    }

    @Test void lecturerCanFilterOwnRequestsAndCannotReadAnotherLecturersRequest() throws Exception {
        ChangeRequestView pending = request();
        ChangeRequestView approved = request();
        ChangeRequestEntity entity = requests.findById(approved.id()).orElseThrow();
        entity.setStatus(RequestStatus.APPROVED);
        requests.saveAndFlush(entity);
        HttpResponse<String> response = call("lecturer1", "GET", "/lecturer/requests?status=PENDING", "");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains(pending.id()));
        assertFalse(response.body().contains(approved.id()));
        assertEquals(403, call("lecturer2", "GET", "/lecturer/requests/" + pending.id(), "").statusCode());
    }

    @Test void withdrawalIsOwnedStateCheckedAndNotifiesAssignedCoordinator() throws Exception {
        ChangeRequestView request = request();
        assertEquals(403, call("lecturer1", "POST", "/coordinator/requests/" + request.id() + "/claim", "").statusCode());
        assertEquals(200, call("coordinator1", "POST", "/coordinator/requests/" + request.id() + "/claim", "").statusCode());
        long before = notifications.findByUserIdOrderByCreatedAtDesc("u-coord-1").size();
        assertEquals(403, call("lecturer2", "POST", "/lecturer/requests/" + request.id() + "/withdraw", "").statusCode());
        HttpResponse<String> cancelled = call("lecturer1", "POST", "/lecturer/requests/" + request.id() + "/withdraw", "");
        assertEquals(200, cancelled.statusCode());
        assertTrue(cancelled.body().contains("\"status\":\"CANCELLED\""));
        assertEquals(before + 1, notifications.findByUserIdOrderByCreatedAtDesc("u-coord-1").size());
        assertTrue(service.getRequestDetail(request.id(), "u-lec-1", Role.LECTURER).events().stream().anyMatch(e -> e.action().equals("CANCELLED")));
        assertNull(service.getLecturerSessions("u-lec-1").stream().filter(s -> s.id().equals(request.sessionId())).findFirst().orElseThrow().openRequestId());
        assertEquals(409, call("coordinator1", "POST", "/coordinator/requests/" + request.id() + "/approve", "{\"targetRoomId\":\"r-201\"}").statusCode());
        // Cancellation releases the one-open-request constraint without changing the timetable.
        assertNotNull(service.createChangeRequest("u-lec-1", input(request.sessionId())));
    }

    @Test void revisionCanBeWithdrawnButApprovalCannotBeWithdrawnOrEdited() throws Exception {
        ChangeRequestView revise = request();
        service.requestRevision("u-coord-1", revise.id(), "Bổ sung số sinh viên");
        assertEquals(200, call("lecturer1", "POST", "/lecturer/requests/" + revise.id() + "/withdraw", "").statusCode());
        ChangeRequestView approved = request();
        ChangeRequestEntity entity = requests.findById(approved.id()).orElseThrow();
        entity.setStatus(RequestStatus.APPROVED);
        requests.saveAndFlush(entity);
        assertEquals(409, call("lecturer1", "POST", "/lecturer/requests/" + approved.id() + "/withdraw", "").statusCode());
        assertThrows(ApiException.class, () -> service.resubmitChangeRequest("u-lec-1", approved.id(),
            new ResubmitChangeRequestInput("Thông tin đã cập nhật", 45, List.of())));
    }

    @Test void resubmissionRecordsHistoryAndNotifiesCoordinator() throws Exception {
        ChangeRequestView request = request();
        assertEquals(200, call("coordinator1", "POST", "/coordinator/requests/" + request.id() + "/claim", "").statusCode());
        service.requestRevision("u-coord-1", request.id(), "Cần làm rõ thiết bị");
        assertEquals(403, call("lecturer2", "PATCH", "/lecturer/requests/" + request.id(),
            "{\"reason\":\"Không thuộc giảng viên này\",\"studentCount\":45,\"requiredFeatures\":[]}").statusCode());
        long before = notifications.findByUserIdOrderByCreatedAtDesc("u-coord-1").size();
        ChangeRequestView updated = service.resubmitChangeRequest("u-lec-1", request.id(),
            new ResubmitChangeRequestInput("Cần máy chiếu và âm thanh", 45, List.of("PROJECTOR", "AUDIO")));
        assertEquals(RequestStatus.PENDING, updated.status());
        assertEquals(45, updated.studentCount());
        assertTrue(updated.events().stream().anyMatch(e -> e.action().equals("RESUBMITTED")));
        assertEquals(List.of("SUBMITTED", "CLAIMED", "REQUESTED_REVISION", "RESUBMITTED"), updated.events().stream().map(RequestEventView::action).toList());
        assertEquals(before + 1, notifications.findByUserIdOrderByCreatedAtDesc("u-coord-1").size());
    }

    @Test void coordinatorRequestsAreOrderedBySessionUrgencyAndFilterCampusAndDate() {
        ChangeRequestView later = service.createChangeRequest("u-lec-1", input(session(OffsetDateTime.now(clock).plusDays(8))));
        ChangeRequestView sooner = service.createChangeRequest("u-lec-1", input(session(OffsetDateTime.now(clock).plusDays(7))));
        List<ChangeRequestView> ordered = service.listCoordinatorRequests(null, "c-1", RequestStatus.PENDING);
        assertTrue(ordered.stream().map(ChangeRequestView::id).toList().indexOf(sooner.id()) < ordered.stream().map(ChangeRequestView::id).toList().indexOf(later.id()));
        assertTrue(service.listCoordinatorRequests(sooner.startTime().toLocalDate().toString(), "c-1", RequestStatus.PENDING).stream().anyMatch(r -> r.id().equals(sooner.id())));
        assertFalse(service.listCoordinatorRequests(null, "c-2", null).stream().anyMatch(r -> r.id().equals(sooner.id())));
    }

    @Test void onlyOneCoordinatorClaimsAndOnlyOwnerCanReleaseOrApprove() throws Exception {
        ChangeRequestView request = request();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start = new CountDownLatch(1);
            Future<HttpResponse<String>> a = pool.submit(() -> { start.await(); return call("coordinator1", "POST", "/coordinator/requests/" + request.id() + "/claim", ""); });
            Future<HttpResponse<String>> b = pool.submit(() -> { start.await(); return call("coordinator2", "POST", "/coordinator/requests/" + request.id() + "/claim", ""); });
            start.countDown();
            int first = a.get(20, TimeUnit.SECONDS).statusCode(), second = b.get(20, TimeUnit.SECONDS).statusCode();
            assertTrue((first == 200 && second == 409) || (first == 409 && second == 200));
            String owner = first == 200 ? "coordinator1" : "coordinator2";
            String other = first == 200 ? "coordinator2" : "coordinator1";
            assertEquals(409, call(other, "POST", "/coordinator/requests/" + request.id() + "/approve", "{\"targetRoomId\":\"r-201\"}").statusCode());
            assertEquals(409, call(other, "POST", "/coordinator/requests/" + request.id() + "/release", "").statusCode());
            assertEquals(409, call(other, "POST", "/coordinator/requests/" + request.id() + "/revision", "{\"comment\":\"Cần bổ sung thêm\"}").statusCode());
            assertEquals(200, call(owner, "POST", "/coordinator/requests/" + request.id() + "/release", "").statusCode());
            assertEquals(200, call(other, "POST", "/coordinator/requests/" + request.id() + "/claim", "").statusCode());
        } finally { pool.shutdownNow(); }
    }

    @Test void withdrawalAndApprovalCannotBothWin() throws Exception {
        ChangeRequestView request = request();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start = new CountDownLatch(1);
            Future<Integer> withdraw = pool.submit(() -> { start.await(); return call("lecturer1", "POST", "/lecturer/requests/" + request.id() + "/withdraw", "").statusCode(); });
            Future<Integer> approve = pool.submit(() -> { start.await(); return call("coordinator1", "POST", "/coordinator/requests/" + request.id() + "/approve", "{\"targetRoomId\":\"r-201\"}").statusCode(); });
            start.countDown();
            int withdrawn = withdraw.get(20, TimeUnit.SECONDS), approved = approve.get(20, TimeUnit.SECONDS);
            assertTrue((withdrawn == 200 && approved == 409) || (withdrawn == 409 && approved == 200));
            boolean hasRoomChange = roomChanges.findByRequestId(request.id()).isPresent();
            assertEquals(approved == 200, hasRoomChange);
            assertEquals(hasRoomChange ? RequestStatus.APPROVED : RequestStatus.CANCELLED, requests.findById(request.id()).orElseThrow().getStatus());
            assertEquals(hasRoomChange ? "r-201" : "r-101", sessions.findById(request.sessionId()).orElseThrow().getRoomId());
        } finally { pool.shutdownNow(); }
    }

    @Test void notificationInboxAndReadAccessAreScopedToAuthenticatedUser() throws Exception {
        ChangeRequestView request = request();
        service.requestRevision("u-coord-1", request.id(), "Cần xác nhận lại sĩ số");
        NotificationEntity notification = notifications.findByUserIdOrderByCreatedAtDesc("u-lec-1").stream()
            .filter(n -> request.id().equals(n.getRequestId())).findFirst().orElseThrow();
        HttpResponse<String> inbox = call("lecturer1", "GET", "/notifications", "");
        assertEquals(200, inbox.statusCode());
        assertTrue(inbox.body().contains(notification.getId()));
        assertTrue(inbox.body().contains("\"requestId\":\"" + request.id() + "\""));
        assertFalse(call("lecturer2", "GET", "/notifications", "").body().contains(notification.getId()));
        assertEquals(403, call("lecturer2", "POST", "/notifications/" + notification.getId() + "/read", "").statusCode());
        assertEquals(200, call("lecturer1", "POST", "/notifications/" + notification.getId() + "/read", "").statusCode());
        assertNotNull(notifications.findById(notification.getId()).orElseThrow().getReadAt());
        assertEquals(200, call("coordinator1", "GET", "/coordinator/campuses", "").statusCode());
    }
}
