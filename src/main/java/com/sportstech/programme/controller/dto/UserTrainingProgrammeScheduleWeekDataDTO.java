package com.sportstech.programme.controller.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.springframework.util.CollectionUtils;

import com.fasterxml.jackson.annotation.JsonView;
import com.sportstech.config.jsonview.Views;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserTrainingProgrammeScheduleWeekDataDTO {

	@JsonView(value = { Views.Base.class })
	private Long id;

	@JsonView(value = { Views.Base.class })
	private Long week;

	@JsonView(value = { Views.Base.class })
	private Long totalNumberOfWorkouts;

	@JsonView(value = { Views.Base.class })
	private Long totalDuration;

	@JsonView(value = { Views.Base.class })
	private Long weekId;

	@Builder.Default
	@JsonView(value = { Views.Base.class })
	private String status = "LOCKED";

	@JsonView(value = { Views.Base.class })
	private String feedbackExperience;

	@JsonView(value = { Views.Base.class })
	private String feedbackIntensity;

	@JsonView(value = { Views.Base.class })
	private String feedbackMotivation;

	@Builder.Default
	@JsonView(value = { Views.Base.class })
	private List<UserTrainingProgrammeScheduleDayDataDTO> days = new ArrayList<>();

	public boolean isCompleted() {
		return CollectionUtils.isEmpty(getDays().stream().filter(day -> StringUtils.equals("COMPLETED", day.getStatus()))
				.collect(Collectors.toList()));
	}

}
