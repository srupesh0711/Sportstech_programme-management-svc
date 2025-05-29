package com.sportstech.programme.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sportstech.config.language.SystemMessageHandler;
import com.sportstech.config.language.util.SystemMessageCodeConstants;
import com.sportstech.config.language.util.SystemMessageScopeConstants;
import com.sportstech.config.response.MobileResponseData;
import com.sportstech.config.response.Response;
import com.sportstech.programme.service.UserTrainingProgrammeDataService;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/v1/programme")
public class V1UserTrainingProgrammeController {

	@Autowired
	private SystemMessageHandler systemMessageHandler;

	@Autowired
	private UserTrainingProgrammeDataService userTrainingProgrammeDataService;

	@PostMapping(value = { "/training/{programmeId}/join", "/programme/{programmeId}/join/" })
	public ResponseEntity<MobileResponseData<String>> join(@PathVariable("programmeId") Long programmeId) {
		userTrainingProgrammeDataService.joinProgramme(programmeId);

		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, "Joined Successfully", null);
	}

	@PostMapping(value = { "/training/cancel/{userTrainingProgrammeId}", "/training/cancel/{userTrainingProgrammeId}/" })
	public ResponseEntity<MobileResponseData<String>> cancel(
			@PathVariable("userTrainingProgrammeId") Long userTrainingProgrammeDataId) {
		userTrainingProgrammeDataService.cancelProgramme(userTrainingProgrammeDataId);
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, "Cancelled", null);
	}

}
