package com.sportstech.programme.service.util.dto;

import java.util.Map;

import lombok.Data;

@Data
public class OnboardingScoreDTO {

	private Map<String, Map<String, Integer>> onboarding_scores;

}
