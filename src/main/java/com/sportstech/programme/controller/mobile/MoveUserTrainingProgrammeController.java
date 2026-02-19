package com.sportstech.programme.controller.mobile;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.annotation.JsonView;
import com.sportstech.config.jsonview.Views;
import com.sportstech.config.language.SystemMessageHandler;
import com.sportstech.config.language.util.SystemMessageCodeConstants;
import com.sportstech.config.language.util.SystemMessageScopeConstants;
import com.sportstech.config.request.filter.SptRsql;
import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.config.response.Response;
import com.sportstech.config.response.StandardResponseData;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.model.workout.kafka.WorkoutSessionCompletedEventData;
import com.sportstech.programme.controller.dto.WeekResponseDTO;
import com.sportstech.programme.service.MoveTrainingProgrammeService;
import com.sportstech.programme.service.UserTrainingProgrammeDataService;

@RestController
@RequestMapping("/mobile/smove/customer/programme")
public class MoveUserTrainingProgrammeController {

	@Autowired
	private SystemMessageHandler systemMessageHandler;

	@Autowired
	private UserTrainingProgrammeDataService programmeDataService;

	@Autowired
	private MoveTrainingProgrammeService moveTrainingProgrammeService;

	@GetMapping(value = { "/training/active/", "/training/active" })
	@JsonView(value = { Views.AppDetailedWithoutNested.class })
	public ResponseEntity<StandardResponseData<UserTrainingProgramme>> getActiveTrainingProgrammeDetails() {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeDataService.getSmoveActiveTrainingProgram());
	}

	@GetMapping(value = { "/training/{uesrProgrammeId}", "/training/{uesrProgrammeId}/" })
	@JsonView(value = { Views.AppDetailedWithoutNested.class })
	public ResponseEntity<StandardResponseData<UserTrainingProgramme>> getOneUserTrainingProgramme(
			@PathVariable("uesrProgrammeId") Long uesrProgrammeId) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeDataService.getOneUserTrainingProgramme(uesrProgrammeId));
	}

	@PostMapping(value = { "/training/cancel/{userTrainingProgrammeDataId}",
			"/training/cancel/{userTrainingProgrammeDataId}/" })
	public ResponseEntity<StandardResponseData<String>> cancelProgramme(
			@PathVariable("userTrainingProgrammeDataId") Long userTrainingProgrammeDataId) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, moveTrainingProgrammeService.cancelProgramme(userTrainingProgrammeDataId));

	}

	@PostMapping(value = { "/training/cancel", "/training/cancel/" })
	public ResponseEntity<StandardResponseData<String>> cancelCurrentProgramme() {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, moveTrainingProgrammeService.cancelCurrentProgramme());
	}

	@GetMapping(value = { "/training/completed/", "/training/completed" })
	@JsonView(value = { Views.AppDetailedWithoutNested.class })
	public ResponseEntity<StandardResponseData<Page<UserTrainingProgramme>>> getCompletedTrainingProgrammes(
			@SptRsql(UserTrainingProgramme.class) SptRsqlArgs args) {

		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, moveTrainingProgrammeService.getCompletedTrainingProgrammes(args));
	}

	@GetMapping(value = { "/training/week/{weekId}", "/training/week/{weekId}/" })
	@JsonView(value = { Views.AppDetailedWithoutNested.class })
	public ResponseEntity<StandardResponseData<WeekResponseDTO>> getUserTrainingProgrammeByWeekId(
			@PathVariable("weekId") Long weekId) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeDataService.getUserTrainingProgrammeByWeekId(weekId));
	}

	@PostMapping(value = { "/training/feedback", "/training/feedback/" })
	public ResponseEntity<StandardResponseData<String>> updateFeedbackScore(
			@RequestBody WorkoutSessionCompletedEventData request) {
		moveTrainingProgrammeService.updateFeedbackScore(request);
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, "Success");
	}

	@PostMapping(value = { "/training/recommended-week/skip", "/training/recommended-week/skip/" })
	@JsonView(value = { Views.AppDetailedWithoutNested.class })
	public ResponseEntity<StandardResponseData<String>> skipRecommendedWeek() {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, moveTrainingProgrammeService.skipRecommendedWeek());
	}

	@PostMapping(value = { "/training/day0-nudge/stop/{userTrainingProgrammeDataId}",
			"/training/day0-nudge/stop/{userTrainingProgrammeDataId}/" })
	public ResponseEntity<StandardResponseData<String>> stopDay0Nudge(
			@PathVariable("userTrainingProgrammeDataId") Long userTrainingProgrammeDataId) {
		moveTrainingProgrammeService.stopDay0Nudge(userTrainingProgrammeDataId);
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, "Success");
	}

}
