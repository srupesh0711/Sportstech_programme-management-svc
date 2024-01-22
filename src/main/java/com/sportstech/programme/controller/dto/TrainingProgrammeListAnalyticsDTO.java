package com.sportstech.programme.controller.dto;

import org.springframework.data.domain.Page;

import com.sportstech.model.programme.TrainingProgramme;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TrainingProgrammeListAnalyticsDTO {

	private Page<TrainingProgramme> trainingProgramme;

	private TrainingProgrammeAnalytics anayltics;

}
