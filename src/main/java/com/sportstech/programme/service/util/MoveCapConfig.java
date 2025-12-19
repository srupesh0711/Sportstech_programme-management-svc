package com.sportstech.programme.service.util;

import java.io.InputStream;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportstech.programme.service.util.dto.MoveCapConfigWrapper;
import com.sportstech.programme.service.util.dto.MoveCapConfiguration;

@Component
public class MoveCapConfig {

	private final MoveCapConfigWrapper moveCapConfigurations;

	public MoveCapConfig(ObjectMapper objectMapper) {
		try (InputStream is = getClass().getResourceAsStream("/move/programme_default_cap_config.json")) {
			if (is != null) {
				this.moveCapConfigurations = objectMapper.readValue(is, MoveCapConfigWrapper.class);
			} else {
				throw new RuntimeException("programme_default_cap_config.json not found in classpath!");
			}
		} catch (Exception e) {
			throw new RuntimeException("Failed to load cap configurations", e);
		}
	}

	public MoveCapConfiguration getByLevel(String level) {
		return moveCapConfigurations.getCapConfigurations().stream().filter(c -> c.getLevel().equalsIgnoreCase(level))
				.findFirst().orElse(null);
	}

}
