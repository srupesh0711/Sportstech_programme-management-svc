package com.sportstech.programme.controller.dto;

import com.fasterxml.jackson.annotation.JsonView;
import com.sportstech.config.jsonview.Views;

import com.sportstech.programme.service.util.dto.MoveCapConfiguration;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class WeekResponseDTO {

	@JsonView(value = { Views.Base.class })
	private UserTrainingProgrammeScheduleWeekDataDTO weekData;

	@JsonView(value = { Views.Base.class })
	private Integer totalRestDay;

	@JsonView(value = { Views.Base.class })
	private Integer totalWorkoutDay;

	@JsonView(value = { Views.Base.class })
	private Long weekNumber;

	@JsonView(value = { Views.Base.class })
	private String weekStatus;

	@JsonView({ Views.Base.class, Views.AppDetailedWithoutNested.class })
	private String userProfilePic;

	@JsonView(value = { Views.Base.class })
	private MoveCapConfiguration capConfig;

	@JsonView(Views.Base.class)
	private Long totalMoveDuration;

}
