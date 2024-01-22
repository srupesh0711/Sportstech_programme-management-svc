package com.sportstech.programme.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class FeedbackDTO {

	private String type;

	private ProgrammeCancellationFeedback programmeCancellationFeedback;

	private ProgrammeCompletionFeedback programmeCompletionFeedback;

	private WeekCompletionFeedback weekCompletionFeedback;

}
