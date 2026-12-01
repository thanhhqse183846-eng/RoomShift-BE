package edu.roomshift.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class RoomShiftBeApplication {
    public static void main(String[] args) {
        SpringApplication.run(RoomShiftBeApplication.class, args);
    }
}
