package com.sportstech.programme.controller;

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
import com.sportstech.config.response.MobileResponseData;
import com.sportstech.config.response.Response;
import com.sportstech.config.response.StandardResponseData;
import com.sportstech.model.common.dto.FilterDTO;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.programme.controller.dto.FeedbackDTO;
import com.sportstech.programme.service.UserTrainingProgrammeDataService;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/programme")
public class UserTrainingProgrammeController {

	@Autowired
	private SystemMessageHandler systemMessageHandler;

	@Autowired
	private UserTrainingProgrammeDataService userTrainingProgrammeDataService;

	@PostMapping(value = { "/training/{programmeId}/join", "/programme/{programmeId}/join/" })
	public ResponseEntity<MobileResponseData<UserTrainingProgramme>> join(@PathVariable("programmeId") Long programmeId) {
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, userTrainingProgrammeDataService.joinProgramme(programmeId), null);
	}

	@PostMapping(value = { "/training/cancel/{userTrainingProgrammeId}", "/training/cancel/{userTrainingProgrammeId}/" })
	public ResponseEntity<MobileResponseData<UserTrainingProgramme>> cancel(
			@PathVariable("userTrainingProgrammeId") Long userTrainingProgrammeDataId) {
		log.info("CANCEL METHOD");
		return Response.standardMobile(
				systemMessageHandler.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL)
						.getBody(),
				HttpStatus.OK, userTrainingProgrammeDataService.cancelProgramme(userTrainingProgrammeDataId), null);
	}

	@PostMapping(value = { "/training/feedback/{userTrainingProgrammeId}" })
	public ResponseEntity<MobileResponseData<Object>> createFeedback(
			@PathVariable("userTrainingProgrammeId") Long userTrainingProgrammeId, @RequestBody FeedbackDTO feedbackData) {
		userTrainingProgrammeDataService.createFeedback(userTrainingProgrammeId, feedbackData);
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, null, null);
	}

	@GetMapping("/training/filters")
	public ResponseEntity<MobileResponseData<FilterDTO>> getFilterValues() {
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, userTrainingProgrammeDataService.getFilterValues(), null);
	}

	@GetMapping(value = { "/training/view/", "/training/view" })
	@JsonView(Views.Cms.class)
	public ResponseEntity<StandardResponseData<Page<UserTrainingProgramme>>> allFaq(
			@SptRsql(UserTrainingProgramme.class) SptRsqlArgs args) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, userTrainingProgrammeDataService.find(args));
	}

	@GetMapping(value = { "/training/view/{trainingId}/", "/training/view/{trainingId}" })
	public ResponseEntity<StandardResponseData<UserTrainingProgramme>> getTrainingProgramById(
			@PathVariable("trainingId") Long trainingId) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, userTrainingProgrammeDataService.findById(trainingId));
	}

}
