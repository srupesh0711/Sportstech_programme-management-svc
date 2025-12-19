package com.sportstech.programme.service.util;

import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportstech.programme.service.util.dto.ActivityScoreDTO;
import com.sportstech.programme.service.util.dto.ActivityScoreWrapper;

@Component
public class ActivityScoreConfig {

	private final List<ActivityScoreDTO> rules;

	public ActivityScoreConfig(ObjectMapper objectMapper) throws Exception {
		ClassPathResource resource = new ClassPathResource("move/activity_score.json");
		ActivityScoreWrapper wrapper = objectMapper.readValue(resource.getInputStream(), ActivityScoreWrapper.class);

		this.rules = wrapper.getActivity_scores();
	}

	public int getScore(String activity, double value) {
		return rules.stream().filter(r -> r.getActivity().equals(activity))
				.filter(r -> value >= r.getMin() && value <= r.getMax()).map(ActivityScoreDTO::getScore).findFirst().orElse(0);
	}

	public List<ActivityScoreDTO> getAll() {
		return rules;
	}

}
