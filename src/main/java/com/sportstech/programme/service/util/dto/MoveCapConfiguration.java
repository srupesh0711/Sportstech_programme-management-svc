package com.sportstech.programme.service.util.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

@Data
public class MoveCapConfiguration {

	private String level;

	@JsonProperty("min_duration")
	private int minDuration;

	@JsonProperty("min_session")
	private int minSession;

	@JsonProperty("max_duration")
	private int maxDuration;

	@JsonProperty("max_session")
	private int maxSession;

	private TranslationDTO title;

	private TranslationDTO desc;

	@JsonProperty("img_url")
	private String imgUrl;

}
