package com.sportstech.programme.controller.mobile;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import com.sportstech.programme.controller.dto.RecommendationTrainingReplaceRequestDTO;
import com.sportstech.programme.controller.dto.RecommendationTrainingRequestDTO;
import com.sportstech.programme.controller.dto.TrainingProgrammeListMobileDTO;
import com.sportstech.programme.service.TrainingProgrammeService;
import com.sportstech.programme.service.UserTrainingProgrammeDataService;
import com.sportstech.programme.service.util.TrainingProgrammeUtil;

@RestController
@RequestMapping("/mobile/programme")
public class TrainingProgrammeMobileController {

	@Autowired
	private SystemMessageHandler systemMessageHandler;

	@Autowired
	private UserTrainingProgrammeDataService programmeDataService;

	@Autowired
	private TrainingProgrammeService programmeService;

	@Autowired
	private TrainingProgrammeUtil trainingProgrammeUtil;

	@GetMapping(value = { "/training/", "/training" })
	@JsonView(value = { Views.AppSummarized.class })
	public ResponseEntity<MobileResponseData<TrainingProgrammeListMobileDTO>> getAllTrainingProgrammes(
			@SptRsql(TrainingProgramme.class) SptRsqlArgs args) {
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeDataService.ListTrainingProgrammes(args), null);
	}

	@GetMapping(value = { "/training/active/", "/training/active" })
	@JsonView(value = { Views.AppDetailedWithoutNested.class })
	public ResponseEntity<MobileResponseData<UserTrainingProgramme>> getOneTrainingProgrammeDetails() {
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeDataService.getActive(), null);
	}

	@GetMapping("/training/{programmeId}")
	@JsonView(Views.AppDetailed.class)
	public ResponseEntity<MobileResponseData<TrainingProgramme>> getTrainingProgrammeDetails(
			@PathVariable("programmeId") Long programmeId) {
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeService.findById(programmeId), null);
	}

	@GetMapping(value = { "/recommendation/", "/recommendation" })
	@JsonView(value = { Views.AppSummarized.class })
	public ResponseEntity<MobileResponseData<TrainingProgramme>> getTrainingProgrammeRecommendation() {
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeService.getTrainingProgrammeRecommendation(), null);
	}

	@PostMapping(value = { "/add/", "/add" })
	@JsonView(value = { Views.AppSummarized.class })
	public ResponseEntity<MobileResponseData<List<TrainingProgramme>>> addTrainingProgrammeRecommendation(
			@RequestBody RecommendationTrainingRequestDTO type) {
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeService.addTrainingProgramV2(type), null);
	}

	@GetMapping(value = { "/training/completed/", "/training/completed" })
	public ResponseEntity<StandardResponseData<Page<TrainingProgramme>>> getSubscriptionRevenueReport(
			@RequestParam(value = "language", required = false, defaultValue = "") String language,
			@RequestParam(value = "title", required = false, defaultValue = "") String title,
			@SptRsql(TrainingProgramme.class) SptRsqlArgs args) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeService.getCompletedTrainingProgramme(language, title, args));
	}

	@GetMapping(value = { "/recommendation/onboarding/", "/recommendation/onboarding" })
	@JsonView(Views.AppSummarized.class)
	public ResponseEntity<StandardResponseData<List<TrainingProgramme>>> getOnboardingTrainingProgrammeRecommendation(
			@SptRsql(TrainingProgramme.class) SptRsqlArgs args) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeService.getOnboardingTrainingProgrammeRecommendation());
	}

	// Test v2
	@PostMapping(value = { "/add/v2/", "/add/v2" })
	@JsonView(value = { Views.AppSummarized.class })
	public ResponseEntity<MobileResponseData<List<TrainingProgramme>>> addTrainingProgrammeRecommendationv2(
			@RequestBody RecommendationTrainingRequestDTO type) {
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeService.addTrainingProgramV2(type), null);
	}

	@PostMapping(value = { "/replace/", "/replace" })
	@JsonView(value = { Views.AppSummarized.class })
	public ResponseEntity<MobileResponseData<List<TrainingProgramme>>> addTrainingProgrammeRecommendation(
			@RequestBody RecommendationTrainingReplaceRequestDTO requestBody) {
		return Response.standardMobile(
				systemMessageHandler.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL)
						.getBody(),
				HttpStatus.OK, programmeService.addTrainingProgramReplace(requestBody.getType(), requestBody.getUserId()),
				null);
	}

}
