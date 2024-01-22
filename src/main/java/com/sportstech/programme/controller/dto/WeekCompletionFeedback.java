package com.sportstech.programme.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class WeekCompletionFeedback {

	private Long weekDataId;

	private String experience;

	private String intensity;

	private String motivation;

}
