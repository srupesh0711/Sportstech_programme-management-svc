package com.sportstech.programme.jpa.repository.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class WorkoutPositionDTO {

	private boolean isNotLastOfWeek;

	private boolean isLastOfProgramme;

	private boolean isLastOfFirstThreeWeeks;

}
