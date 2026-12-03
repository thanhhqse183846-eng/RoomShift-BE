package edu.roomshift.api;

import edu.roomshift.api.domain.RequestStatus;
import edu.roomshift.api.dto.Dtos.*;
import edu.roomshift.api.service.ApiException;
import edu.roomshift.api.service.RoomShiftService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Import(WorkflowClockConfig.class)
class RoomShiftIntegrationTest {

    @Autowired
    private RoomShiftService service;

    @Test
    void fullWorkflowAndConcurrentBookingIntegrity() throws Exception {
        // 1. Login with BCrypt & JWT
        LoginResponse lecLogin = service.login(new LoginRequest("lecturer1@roomshift.edu.vn", "RoomShift@2026"));
        assertNotNull(lecLogin.accessToken());

        // 2. Ownership check: Lecturer 1 cannot create request for ses-2 (Lecturer 2)
        assertThrows(ApiException.class, () ->
            service.createChangeRequest("u-lec-1", new CreateChangeRequestInput("ses-2", "Cần đổi phòng", 40, List.of("PROJECTOR")))
        );

        // 3. Create two competing requests for same timeslot (07:30 - 09:30)
        ChangeRequestView req1 = service.createChangeRequest(
            "u-lec-1", new CreateChangeRequestInput("ses-1", "Lớp tăng sĩ số lên 40 SV", 40, List.of("PROJECTOR", "AUDIO"))
        );
        ChangeRequestView req2 = service.createChangeRequest(
            "u-lec-2", new CreateChangeRequestInput("ses-2", "Cũng cần phòng 40 chỗ", 40, List.of("PROJECTOR"))
        );

        // 4. Eligible rooms check (39-seat r-102 excluded, 40-seat r-201 with adjacent 09:30 session included)
        List<String> eligibleIds = service.findEligibleRooms(req1.id()).stream().map(EligibleRoomView::id).toList();
        assertFalse(eligibleIds.contains("r-102"));
        assertFalse(eligibleIds.contains("r-301"));
        assertFalse(eligibleIds.contains("r-202"));
        assertTrue(eligibleIds.contains("r-201"));

        // 5. Concurrent approval race condition into r-201 -> at most 1 succeeds!
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(1);

        Future<Boolean> f1 = pool.submit(() -> {
            latch.await();
            try {
                service.approveChangeRequest("u-coord-1", req1.id(), "r-201");
                return true;
            } catch (ApiException ex) {
                return false;
            }
        });
        Future<Boolean> f2 = pool.submit(() -> {
            latch.await();
            try {
                service.approveChangeRequest("u-coord-2", req2.id(), "r-201");
                return true;
            } catch (ApiException ex) {
                return false;
            }
        });

        latch.countDown();
        boolean r1Success = f1.get(10, TimeUnit.SECONDS);
        boolean r2Success = f2.get(10, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(1, (r1Success ? 1 : 0) + (r2Success ? 1 : 0), "Exactly one concurrent approval must win");

        // 6. Verify Admin overview & Audit logs recorded
        AdminOverviewView overview = service.getAdminOverview();
        assertTrue(overview.approvedChanges() >= 1);
        assertFalse(service.listAuditLogs().isEmpty());

        // 7. Refresh token rotation & logout revocation
        LoginResponse refreshed = service.refresh(new RefreshRequest(lecLogin.refreshToken()));
        assertNotNull(refreshed.accessToken());
        assertNotEquals(lecLogin.refreshToken(), refreshed.refreshToken());
        service.logout("u-lec-1");
        assertThrows(ApiException.class, () -> service.refresh(new RefreshRequest(refreshed.refreshToken())));

        // 8. CSV Room Import Preview & Commit
        CsvRoomImportPreviewResponse previewBad = service.previewRoomsCsv("code,campusId,building,floor,capacity\nA1.101,c-1,Tòa A1,Tầng 1,40");
        assertEquals(1, previewBad.invalidRows()); // Duplicate A1.101

        CsvRoomImportPreviewResponse previewGood = service.previewRoomsCsv("code,campusId,building,floor,capacity\nC1.401,c-1,Tòa C1,Tầng 4,55");
        assertEquals(1, previewGood.validRows());
        assertEquals(1, service.commitRoomsCsv("u-admin-1", "code,campusId,building,floor,capacity\nC1.401,c-1,Tòa C1,Tầng 4,55").importedCount());

        // 9. Database-backed Analytics Overview
        AnalyticsOverviewView analytics = service.getAnalyticsOverview();
        assertTrue(analytics.totalRooms() >= 8);
        assertTrue(analytics.approvedRequests() >= 1);
    }
}
