package com.sportstech.programme.service;

import org.springframework.data.domain.Page;

import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.model.programme.TrainingProgrammeScheduleDay;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.model.workout.kafka.WorkoutSessionCompletedEventData;
import com.sportstech.programme.controller.dto.MoveDefaultProgrammeScore;
import com.sportstech.programme.controller.dto.TrainingProgrammeListMobileDTO;

public interface MoveTrainingProgrammeService {

	void generateScoreBasedPlan(MoveDefaultProgrammeScore request);

	TrainingProgrammeListMobileDTO ListTrainingProgrammes(SptRsqlArgs args);

	String cancelProgramme(Long userTrainingProgrammeDataId);

	String cancelCurrentProgramme();

	Page<UserTrainingProgramme> getCompletedTrainingProgrammes(SptRsqlArgs args);

	TrainingProgrammeScheduleDay updateTrainingProgrammeScheduleDay(
			TrainingProgrammeScheduleDay trainingProgrammeScheduleDay);

	UserTrainingProgramme joinProgramme(Long programmeId);

	void updateFeedbackScore(WorkoutSessionCompletedEventData request);

	String skipRecommendedWeek();

	void stopDay0Nudge(Long userTrainingProgrammeDataId);

}
