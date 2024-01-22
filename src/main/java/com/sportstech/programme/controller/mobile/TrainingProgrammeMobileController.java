package com.sportstech.programme.controller.mobile;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.programme.controller.dto.TrainingProgrammeListMobileDTO;
import com.sportstech.programme.service.TrainingProgrammeService;
import com.sportstech.programme.service.UserTrainingProgrammeDataService;

@RestController
@RequestMapping("/mobile/programme")
public class TrainingProgrammeMobileController {

	@Autowired
	private SystemMessageHandler systemMessageHandler;

	@Autowired
	private UserTrainingProgrammeDataService programmeDataService;

	@Autowired
	private TrainingProgrammeService programmeService;

	@GetMapping(value = { "/training/", "/training" })
	@JsonView(value = { Views.AppSummarized.class })
	public ResponseEntity<StandardResponseData<TrainingProgrammeListMobileDTO>> getAllTrainingProgrammes(
			@SptRsql(TrainingProgramme.class) SptRsqlArgs args) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeDataService.ListTrainingProgrammes(args));
	}

	@GetMapping(value = { "/training/active/", "/training/active" })
	@JsonView(value = { Views.AppDetailed.class })
	public ResponseEntity<StandardResponseData<UserTrainingProgramme>> getOneTrainingProgrammeDetails() {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeDataService.getActive());
	}

	@GetMapping("/training/{programmeId}")
	@JsonView(Views.AppDetailed.class)
	public ResponseEntity<StandardResponseData<TrainingProgramme>> getTrainingProgrammeDetails(
			@PathVariable("programmeId") Long programmeId) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeService.findById(programmeId));
	}

}
