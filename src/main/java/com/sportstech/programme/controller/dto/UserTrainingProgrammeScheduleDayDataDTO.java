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
public class UserTrainingProgrammeScheduleDayDataDTO {

	@JsonView(value = { Views.Base.class })
	private Long id;

	@JsonView(value = { Views.Base.class })
	private Long weekId;

	@JsonView(value = { Views.Base.class })
	@com.fasterxml.jackson.annotation.JsonIgnoreProperties({ "hibernateLazyInitializer", "handler", "createdBy",
			"createdDate", "lastModifiedBy", "lastModifiedDate", "version", "timeSlots", "week" })
	private Long day;

	@JsonView(value = { Views.Base.class })
	private Boolean restDay;

	@JsonView(value = { Views.Base.class })
	private Long dayId;

	@Builder.Default
	@JsonView(value = { Views.Base.class })
	private String status = "LOCKED";

	@Builder.Default
	@JsonView(value = { Views.Base.class })
	private List<UserTrainingProgrammeScheduleTimeSlotDataDTO> timeSlots = new ArrayList<>();

	public boolean isCompleted() {
		return CollectionUtils
				.isEmpty(getTimeSlots().stream().filter(timeSlot -> StringUtils.equals("LOCKED", timeSlot.getStatus())
						|| StringUtils.equals("ACTIVE", timeSlot.getStatus())).collect(Collectors.toList()));
	}

}
