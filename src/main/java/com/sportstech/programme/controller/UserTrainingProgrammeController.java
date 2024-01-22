package com.sportstech.programme.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sportstech.config.language.SystemMessageHandler;
import com.sportstech.config.language.util.SystemMessageCodeConstants;
import com.sportstech.config.language.util.SystemMessageScopeConstants;
import com.sportstech.config.response.Response;
import com.sportstech.config.response.StandardResponseData;
import com.sportstech.model.common.dto.FilterDTO;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.programme.controller.dto.FeedbackDTO;
import com.sportstech.programme.service.UserTrainingProgrammeDataService;

@RestController
@RequestMapping("/programme")
public class UserTrainingProgrammeController {

	@Autowired
	private SystemMessageHandler systemMessageHandler;

	@Autowired
	private UserTrainingProgrammeDataService userTrainingProgrammeDataService;

	@PostMapping(value = { "/training/{programmeId}/join", "/programme/{programmeId}/join/" })
	public ResponseEntity<StandardResponseData<UserTrainingProgramme>> join(
			@PathVariable("programmeId") Long programmeId) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, userTrainingProgrammeDataService.joinProgramme(programmeId));
	}

	@PostMapping(value = { "/training/cancel/{userTrainingProgrammeId}", "/training/cancel/{userTrainingProgrammeId}/" })
	public ResponseEntity<StandardResponseData<UserTrainingProgramme>> cancel(
			@PathVariable("userTrainingProgrammeId") Long userTrainingProgrammeDataId) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, userTrainingProgrammeDataService.cancelProgramme(userTrainingProgrammeDataId));
	}

	@PostMapping(value = { "/training/feedback/{userTrainingProgrammeId}" })
	public ResponseEntity<StandardResponseData<Object>> createFeedback(
			@PathVariable("userTrainingProgrammeId") Long userTrainingProgrammeId, @RequestBody FeedbackDTO feedbackData) {
		userTrainingProgrammeDataService.createFeedback(userTrainingProgrammeId, feedbackData);
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, null);
	}

	@GetMapping("/training/filters")
	public ResponseEntity<StandardResponseData<FilterDTO>> getFilterValues() {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, userTrainingProgrammeDataService.getFilterValues());
	}


}
