package com.sportstech.programme.service;

import java.util.List;
import java.util.Map;

import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.programme.controller.dto.TrainingProgrammeListAnalyticsDTO;
import com.sportstech.programme.controller.dto.UpdateMultipleDTO;

public interface TrainingProgrammeService {

	TrainingProgramme create(TrainingProgramme trainingProgramme);

	TrainingProgrammeListAnalyticsDTO findAll(SptRsqlArgs args);

	TrainingProgramme findById(Long id);

	TrainingProgramme update(Long id, Map<String, Object> requestBody);

	List<TrainingProgramme> updatePublishedStatusByIds(UpdateMultipleDTO updateDTO);

	void delete(Long id);

	TrainingProgramme getTrainingProgrammeRecommendation();

}
