package com.sportstech.programme.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RecommendationTrainingReplaceRequestDTO {

	private String type;

	private Long userId;

}
