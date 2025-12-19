package com.sportstech.programme.service.util.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

@Data
public class MoveCapConfigWrapper {

	@JsonProperty("cap_configurations")
	private List<MoveCapConfiguration> capConfigurations;

}
