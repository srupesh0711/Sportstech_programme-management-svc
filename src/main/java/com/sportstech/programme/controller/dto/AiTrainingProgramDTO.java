package com.sportstech.programme.controller.dto;

import com.sportstech.model.programme.TrainingProgramme;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Builder
@Data
public class AiTrainingProgramDTO {

	private boolean success;

	private TrainingProgramme data;

}
