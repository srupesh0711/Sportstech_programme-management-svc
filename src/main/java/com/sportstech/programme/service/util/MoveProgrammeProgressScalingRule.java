package com.sportstech.programme.service.util;

import java.io.InputStream;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportstech.programme.service.util.dto.MoveProgrammeProgressScalingRuleDTO;
import com.sportstech.programme.service.util.dto.MoveProgrammeProgressScalingRuleWrapper;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class MoveProgrammeProgressScalingRule {

	private final MoveProgrammeProgressScalingRuleWrapper progressScaling;

	public MoveProgrammeProgressScalingRule(ObjectMapper objectMapper) {
		try (InputStream is = getClass().getResourceAsStream("/move/programme_progress_scaling_rule.json")) {
			if (is != null) {
				this.progressScaling = objectMapper.readValue(is, MoveProgrammeProgressScalingRuleWrapper.class);
				log.info("Loaded week progress configurations: {}", progressScaling.getWeekProgessRules().size());
			} else {
				throw new RuntimeException("programme_progress_scaling_rule.json not found in classpath!");
			}
		} catch (Exception e) {
			throw new RuntimeException("Failed to load score configurations", e);
		}
	}

	public MoveProgrammeProgressScalingRuleDTO getConfigurationForLevel(String level, double score) {
		return progressScaling.getWeekProgessRules().stream()
				.filter(c -> c.getLevel().equalsIgnoreCase(level) && score >= c.getMinScore() && score < c.getMaxScore())
				.findFirst().orElse(null);
	}

	public MoveProgrammeProgressScalingRuleDTO getConfigurationForScore(double score) {

		return progressScaling.getWeekProgessRules().stream()
				.filter(c -> score >= c.getMinScore() && score <= c.getMaxScore()).findFirst().orElse(null);
	}

}
