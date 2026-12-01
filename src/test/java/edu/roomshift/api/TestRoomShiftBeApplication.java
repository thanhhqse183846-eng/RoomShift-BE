package edu.roomshift.api;

import org.springframework.boot.SpringApplication;

public class TestRoomShiftBeApplication {

	public static void main(String[] args) {
		SpringApplication.from(RoomShiftBeApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
