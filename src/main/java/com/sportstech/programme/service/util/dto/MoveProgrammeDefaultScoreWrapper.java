package com.sportstech.programme.service.util.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

@Data
public class MoveProgrammeDefaultScoreWrapper {

	@JsonProperty("score_configurations")
	private List<MoveProgrammeDefaultScore> scoreConfigurations;

}
