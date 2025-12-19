package com.sportstech.programme.service.util.dto;

import lombok.Data;

@Data
public class MoveProgrammeProgressScalingRuleDTO {

	private String level;

	private double minScore;

	private double maxScore;

	private boolean adjustment;

	private int duration;

	private int session;

	private String action;

}
