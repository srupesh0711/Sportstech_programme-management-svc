package com.sportstech.programme.service.util.dto;

import lombok.Data;

@Data
public class MoveProgrammeLevelTransitionDTO {

	private String level;

	private int minScore;

	private int maxScore;

	private String action;

	private String nextLevel;

}
