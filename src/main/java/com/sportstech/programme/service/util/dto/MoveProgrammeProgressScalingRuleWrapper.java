package com.sportstech.programme.service.util.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

@Data
public class MoveProgrammeProgressScalingRuleWrapper {

	@JsonProperty("week_progress_rule")
	private List<MoveProgrammeProgressScalingRuleDTO> weekProgessRules;

}
