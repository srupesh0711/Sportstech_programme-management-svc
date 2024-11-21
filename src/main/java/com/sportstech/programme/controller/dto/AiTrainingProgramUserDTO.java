package com.sportstech.programme.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Builder
@Data
public class AiTrainingProgramUserDTO {

	private Long userId;

	private String preferredLanguage;

}
