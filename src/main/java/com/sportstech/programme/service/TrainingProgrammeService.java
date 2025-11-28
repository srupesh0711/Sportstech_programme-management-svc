package com.sportstech.programme.service;

import java.util.List;
import java.util.Map;

import com.sportstech.config.response.MobileResponseData;
import org.springframework.data.domain.Page;

import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.programme.controller.dto.RecommendationTrainingRequestDTO;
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

	List<TrainingProgramme> addTrainingProgram(RecommendationTrainingRequestDTO type);

	Page<TrainingProgramme> getCompletedTrainingProgramme(String language, String title, SptRsqlArgs args);

	List<TrainingProgramme> getOnboardingTrainingProgrammeRecommendation();

	List<TrainingProgramme> addTrainingProgramV2(RecommendationTrainingRequestDTO type);

	List<TrainingProgramme> addTrainingProgramReplace(String type, Long userId);

	MobileResponseData<List<TrainingProgramme>> invokeTrainingProgramAPI(String internalToken, String type,
			Boolean isNotification);

}
