package com.sportstech.programme.jpa.repository.dto;

public interface ActiveProgrammeWithScoreDTO {

	Long getUserProgrammeId();

	Long getUserActiveWeekId();

	Long getUserActiveDayId();

	Long getProgrammeId();

	String getProgrammeLevel();

	String getStatus();

}
