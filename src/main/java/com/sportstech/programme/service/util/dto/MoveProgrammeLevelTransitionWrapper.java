package com.sportstech.programme.service.util.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

@Data
public class MoveProgrammeLevelTransitionWrapper {

	@JsonProperty("level_transition")
	private List<MoveProgrammeLevelTransitionDTO> levelTransitions;

}
