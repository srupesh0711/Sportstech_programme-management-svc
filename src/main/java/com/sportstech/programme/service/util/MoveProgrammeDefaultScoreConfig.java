package com.sportstech.programme.service.util;

import java.io.InputStream;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportstech.programme.service.util.dto.MoveProgrammeDefaultScore;
import com.sportstech.programme.service.util.dto.MoveProgrammeDefaultScoreWrapper;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class MoveProgrammeDefaultScoreConfig {

	private final MoveProgrammeDefaultScoreWrapper scoreConfigurations;

	public MoveProgrammeDefaultScoreConfig(ObjectMapper objectMapper) {
		try (InputStream is = getClass().getResourceAsStream("/move/programme_default_score_config.json")) {
			if (is != null) {
				this.scoreConfigurations = objectMapper.readValue(is, MoveProgrammeDefaultScoreWrapper.class);
				log.info("Loaded score configurations: {}", scoreConfigurations.getScoreConfigurations().size());
			} else {
				throw new RuntimeException("programme_default_score_config.json not found in classpath!");
			}
		} catch (Exception e) {
			throw new RuntimeException("Failed to load score configurations", e);
		}
	}

	public MoveProgrammeDefaultScore getConfigurationForLevel(String level, int score) {
		return scoreConfigurations.getScoreConfigurations().stream()
				.filter(c -> c.getLevel().equalsIgnoreCase(level) && score >= c.getMaxScore() && score <= c.getMaxScore())
				.findFirst().orElse(null);
	}

	public MoveProgrammeDefaultScore getConfigurationForLevelAndCap(String level, String cap) {
		return scoreConfigurations.getScoreConfigurations().stream()
				.filter(c -> c.getLevel().equalsIgnoreCase(level) && c.getCap().equalsIgnoreCase(cap)).findFirst().orElse(null);
	}

	public MoveProgrammeDefaultScore getConfigurationForScore(int score) {

		return scoreConfigurations.getScoreConfigurations().stream()
				.filter(c -> score >= c.getMinScore() && score <= c.getMaxScore()).findFirst().orElse(null);
	}

}
