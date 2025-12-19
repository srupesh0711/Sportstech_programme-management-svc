package com.sportstech.programme.service.util;

import java.io.InputStream;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportstech.programme.service.util.dto.MoveProgrammeLevelTransitionDTO;
import com.sportstech.programme.service.util.dto.MoveProgrammeLevelTransitionWrapper;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class MoveProgrammeLevelTransitionConfig {

	private final MoveProgrammeLevelTransitionWrapper programmeTransition;

	public MoveProgrammeLevelTransitionConfig(ObjectMapper objectMapper) {
		try (InputStream is = getClass().getResourceAsStream("/move/programme_level_transition.json")) {
			if (is != null) {
				this.programmeTransition = objectMapper.readValue(is, MoveProgrammeLevelTransitionWrapper.class);
				log.info("Loaded week progress configurations: {}", programmeTransition.getLevelTransitions().size());
			} else {
				throw new RuntimeException("programme_level_transition.json not found in classpath!");
			}
		} catch (Exception e) {
			throw new RuntimeException("Failed to load score configurations", e);
		}
	}

	public MoveProgrammeLevelTransitionDTO getConfigurationForLevel(String level, double score) {
		return programmeTransition.getLevelTransitions().stream()
				.filter(c -> c.getLevel().equalsIgnoreCase(level) && score >= c.getMinScore() && score < c.getMaxScore())
				.findFirst().orElse(null);
	}

}
