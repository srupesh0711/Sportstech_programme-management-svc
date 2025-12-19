package com.sportstech.programme.service.util;

import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportstech.programme.service.util.dto.OnboardingScoreDTO;

@Component
public class OnboardingScoreConfig {

	private final Map<String, Map<String, Integer>> scores;

	public OnboardingScoreConfig(ObjectMapper objectMapper) throws Exception {
		ClassPathResource resource = new ClassPathResource("move/onboarding_score.json");
		OnboardingScoreDTO wrapper = objectMapper.readValue(resource.getInputStream(), OnboardingScoreDTO.class);
		this.scores = wrapper.getOnboarding_scores();
	}

	public int getScore(String category, String key) {
		return scores.getOrDefault(category, Map.of()).getOrDefault(key, 0);
	}

}
