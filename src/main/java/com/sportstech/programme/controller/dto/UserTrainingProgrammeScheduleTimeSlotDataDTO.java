package com.sportstech.programme.controller.dto;

import com.fasterxml.jackson.annotation.JsonView;
import com.sportstech.config.jsonview.Views;
import com.sportstech.model.workout.Workout;
import com.sportstech.model.workout.move.MoveWorkoutConfig;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserTrainingProgrammeScheduleTimeSlotDataDTO {

	@JsonView(value = { Views.Base.class })
	private Long id;

	@JsonView(value = { Views.Base.class })
	private Long dayId;

	@JsonView(value = { Views.Base.class })
	@com.fasterxml.jackson.annotation.JsonIgnoreProperties({ "hibernateLazyInitializer", "handler", "createdBy",
			"createdDate", "lastModifiedBy", "lastModifiedDate", "version", "day" })
	private String activityType;

	@JsonView(value = { Views.Base.class })
	private Long activityOrder;

	@JsonView(value = { Views.Base.class })
	private Workout workout;

	@JsonView(value = { Views.Base.class })
	private MoveWorkoutConfig moveWorkoutConfig;

	@JsonView(value = { Views.Base.class })
	private Long timeSlotId;

	@JsonView(value = { Views.Base.class })
	private Long workoutHistoryId;

	@Builder.Default
	@JsonView(value = { Views.Base.class })
	private String status = "LOCKED";

}
