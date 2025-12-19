package com.sportstech.programme.service.util.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

@Data
public class MoveProgrammeDefaultScore {

	private String level;

	@JsonProperty("min_score")
	private int minScore;

	@JsonProperty("max_score")
	private int maxScore;

	private int duration;

	private int session;

	private String cap;

}
