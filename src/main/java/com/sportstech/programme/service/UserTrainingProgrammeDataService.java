package com.sportstech.programme.service;

import org.springframework.data.domain.Page;

import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.model.common.dto.FilterDTO;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.programme.controller.dto.FeedbackDTO;
import com.sportstech.programme.controller.dto.TrainingProgrammeListMobileDTO;
import com.sportstech.programme.controller.dto.UpdateWeekDaysOrderDTO;
import com.sportstech.programme.controller.dto.WeekResponseDTO;

public interface UserTrainingProgrammeDataService {

	UserTrainingProgramme getOne(Long userProgrammeDataId);

	UserTrainingProgramme getActive();

	TrainingProgrammeListMobileDTO ListTrainingProgrammes(SptRsqlArgs args);

	UserTrainingProgramme joinProgramme(Long programmeId);

	UserTrainingProgramme cancelProgramme(Long userProgrammeDataId);

	void createFeedback(Long userTrainingProgrammeId, FeedbackDTO feedbackData);

	FilterDTO getFilterValues();

	Page<UserTrainingProgramme> find(SptRsqlArgs search);

	UserTrainingProgramme findById(Long challengeId);

	UserTrainingProgramme getSmoveActiveTrainingProgram();

	UserTrainingProgramme getOneUserTrainingProgramme(Long userProgrammeId);

	void updateWeekDaysOrder(UpdateWeekDaysOrderDTO request);

	WeekResponseDTO getUserTrainingProgrammeByWeekId(Long weekId);

}
