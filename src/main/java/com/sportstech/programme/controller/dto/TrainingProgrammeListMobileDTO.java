package com.sportstech.programme.controller.dto;

import org.springframework.data.domain.Page;

import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.view.UserTrainingProgramme;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TrainingProgrammeListMobileDTO {

	private UserTrainingProgramme activeProgramme;

	private Page<TrainingProgramme> trainingProgrammes;

	private Page<TrainingProgramme> aiTrainingProgrammes;

}
