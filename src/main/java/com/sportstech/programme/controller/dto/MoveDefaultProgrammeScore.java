package com.sportstech.programme.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MoveDefaultProgrammeScore {

	private double onboadringScore;

	private double activityScore;

	@Builder.Default
	private boolean userActive = Boolean.FALSE;

	private Long moveQuickStartId;

}
