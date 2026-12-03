package edu.roomshift.api.service;

import edu.roomshift.api.domain.*;
import edu.roomshift.api.repository.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.Clock;
import java.time.ZoneOffset;

@Component
@Profile({"dev", "test"})
public class DevSeedRunner implements ApplicationRunner {
    private final UserRepository userRepo;
    private final CampusRepository campusRepo;
    private final RoomRepository roomRepo;
    private final RoomFeatureRepository featureRepo;
    private final ClassRepository classRepo;
    private final EnrollmentRepository enrollmentRepo;
    private final SessionRepository sessionRepo;
    private final MapAssetRepository mapRepo;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public DevSeedRunner(
        UserRepository userRepo,
        CampusRepository campusRepo,
        RoomRepository roomRepo,
        RoomFeatureRepository featureRepo,
        ClassRepository classRepo,
        EnrollmentRepository enrollmentRepo,
        SessionRepository sessionRepo,
        MapAssetRepository mapRepo,
        PasswordEncoder passwordEncoder,
        Clock clock
    ) {
        this.userRepo = userRepo;
        this.campusRepo = campusRepo;
        this.roomRepo = roomRepo;
        this.featureRepo = featureRepo;
        this.classRepo = classRepo;
        this.enrollmentRepo = enrollmentRepo;
        this.sessionRepo = sessionRepo;
        this.mapRepo = mapRepo;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepo.count() > 0) return;

        String hash = passwordEncoder.encode("RoomShift@2026");
        userRepo.save(new UserEntity("u-lec-1", "TS. Nguyễn Văn An", "lecturer1@roomshift.edu.vn", hash, Role.LECTURER));
        userRepo.save(new UserEntity("u-lec-2", "ThS. Trần Thị Bình", "lecturer2@roomshift.edu.vn", hash, Role.LECTURER));
        userRepo.save(new UserEntity("u-coord-1", "Lê Minh Điều Phối", "coordinator1@roomshift.edu.vn", hash, Role.COORDINATOR));
        userRepo.save(new UserEntity("u-coord-2", "Phạm Thu Điều Phối", "coordinator2@roomshift.edu.vn", hash, Role.COORDINATOR));
        userRepo.save(new UserEntity("u-stu-1", "Hoàng Sinh Viên (SE1801)", "student1@roomshift.edu.vn", hash, Role.STUDENT));
        userRepo.save(new UserEntity("u-stu-2", "Võ Sinh Viên (SE1801)", "student2@roomshift.edu.vn", hash, Role.STUDENT));
        userRepo.save(new UserEntity("u-stu-3", "Đặng Sinh Viên (SE1802)", "student3@roomshift.edu.vn", hash, Role.STUDENT));
        userRepo.save(new UserEntity("u-admin-1", "Quản Trị Viên Hệ Thống", "admin@roomshift.edu.vn", hash, Role.ADMIN));

        campusRepo.save(new CampusEntity("c-1", "Cơ sở 1 - Quận 1", "268 Lý Thường Kiệt, Quận 10, TP.HCM"));
        campusRepo.save(new CampusEntity("c-2", "Cơ sở 2 - Thủ Đức", "Khu Công Nghệ Cao, TP. Thủ Đức, TP.HCM"));

        roomRepo.save(new RoomEntity("r-101", "A1.101", "c-1", "Tòa A1", "Tầng 1", 35, true));
        roomRepo.save(new RoomEntity("r-102", "A1.102", "c-1", "Tòa A1", "Tầng 1", 39, true));
        roomRepo.save(new RoomEntity("r-201", "A1.201", "c-1", "Tòa A1", "Tầng 2", 40, true));
        roomRepo.save(new RoomEntity("r-202", "A2.202", "c-1", "Tòa A2", "Tầng 2", 60, true));
        roomRepo.save(new RoomEntity("r-301", "A2.301", "c-1", "Tòa A2", "Tầng 3", 80, false));
        roomRepo.save(new RoomEntity("r-302", "B1.302", "c-1", "Tòa B1", "Tầng 3", 50, true));
        roomRepo.save(new RoomEntity("r-c2-101", "H1.101", "c-2", "Tòa H1", "Tầng 1", 70, true));

        featureRepo.save(new RoomFeatureEntity("rf-1", "r-101", "PROJECTOR", "Máy chiếu"));
        featureRepo.save(new RoomFeatureEntity("rf-2", "r-102", "PROJECTOR", "Máy chiếu"));
        featureRepo.save(new RoomFeatureEntity("rf-3", "r-102", "AUDIO", "Âm thanh"));
        featureRepo.save(new RoomFeatureEntity("rf-4", "r-201", "PROJECTOR", "Máy chiếu"));
        featureRepo.save(new RoomFeatureEntity("rf-5", "r-201", "AUDIO", "Âm thanh"));
        featureRepo.save(new RoomFeatureEntity("rf-6", "r-202", "PROJECTOR", "Máy chiếu"));
        featureRepo.save(new RoomFeatureEntity("rf-7", "r-202", "AUDIO", "Âm thanh"));
        featureRepo.save(new RoomFeatureEntity("rf-8", "r-202", "COMPUTER_LAB", "Phòng máy tính"));
        featureRepo.save(new RoomFeatureEntity("rf-9", "r-302", "PROJECTOR", "Máy chiếu"));
        featureRepo.save(new RoomFeatureEntity("rf-10", "r-302", "AUDIO", "Âm thanh"));
        featureRepo.save(new RoomFeatureEntity("rf-11", "r-c2-101", "PROJECTOR", "Máy chiếu"));
        featureRepo.save(new RoomFeatureEntity("rf-12", "r-c2-101", "AUDIO", "Âm thanh"));

        classRepo.save(new ClassEntity("cls-1", "SE1801", "Kỹ thuật phần mềm 1801"));
        classRepo.save(new ClassEntity("cls-2", "SE1802", "Kỹ thuật phần mềm 1802"));

        enrollmentRepo.save(new EnrollmentEntity("enr-1", "cls-1", "u-stu-1"));
        enrollmentRepo.save(new EnrollmentEntity("enr-2", "cls-1", "u-stu-2"));
        enrollmentRepo.save(new EnrollmentEntity("enr-3", "cls-2", "u-stu-3"));

        OffsetDateTime firstStart = OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.ofHours(7))
            .plusDays(2).withHour(7).withMinute(30).withSecond(0).withNano(0);
        sessionRepo.save(new SessionEntity("ses-1", "cls-1", "u-lec-1", "r-101", firstStart, firstStart.plusHours(2)));
        sessionRepo.save(new SessionEntity("ses-2", "cls-2", "u-lec-2", "r-102",
            firstStart, firstStart.plusHours(2)));
        sessionRepo.save(new SessionEntity("ses-3", "cls-1", "u-lec-1", "r-201",
            firstStart.plusHours(2), firstStart.plusHours(4)));
        sessionRepo.save(new SessionEntity("ses-4", "cls-2", "u-lec-2", "r-202",
            firstStart.plusMinutes(30), firstStart.plusHours(2).plusMinutes(30)));

        mapRepo.save(new MapAssetEntity("map-1", "c-1", "Tòa A1", "Tầng 2", "/maps/a1-floor2.svg",
            "Từ cổng chính Cơ sở 1 đi thẳng 50m vào sảnh Tòa A1, lên Tầng 2 rẽ phải vào phòng A1.201."));
        mapRepo.save(new MapAssetEntity("map-2", "c-1", "Tòa A2", "Tầng 2", "/maps/a2-floor2.svg",
            "Từ sảnh Tòa A1 đi qua cầu nối sang Tòa A2, lên Tầng 2 phòng A2.202."));
    }
}
