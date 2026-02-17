package com.sportstech.programme.service.util.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ScheduleDayStatusDTO {

	private String activityType;

	private String status;

	private Integer dayOrder;

}
