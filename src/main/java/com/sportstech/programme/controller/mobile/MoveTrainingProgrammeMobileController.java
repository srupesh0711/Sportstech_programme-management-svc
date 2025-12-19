package com.sportstech.programme.controller.mobile;

import com.sportstech.model.programme.TrainingProgrammeScheduleDay;
import com.sportstech.model.programme.view.UserTrainingProgramme;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
import com.sportstech.programme.controller.dto.MoveDefaultProgrammeScore;
import com.sportstech.programme.controller.dto.TrainingProgrammeListMobileDTO;
import com.sportstech.programme.controller.dto.UpdateWeekDaysOrderDTO;
import com.sportstech.programme.service.MoveTrainingProgrammeService;
import com.sportstech.programme.service.TrainingProgrammeService;
import com.sportstech.programme.service.UserTrainingProgrammeDataService;

@RestController
@RequestMapping("/mobile/smove/programme")
public class MoveTrainingProgrammeMobileController {

	@Autowired
	private SystemMessageHandler systemMessageHandler;

	@Autowired
	private TrainingProgrammeService programmeService;

	@Autowired
	private MoveTrainingProgrammeService moveTrainingProgrammeService;

	@Autowired
	private UserTrainingProgrammeDataService userTrainingProgrammeDataService;

	@GetMapping(value = { "/training/", "/training" })
	@JsonView(value = { Views.AppDetailedWithoutNested.class })
	public ResponseEntity<MobileResponseData<TrainingProgrammeListMobileDTO>> getTrainingProgrammeById(
			@SptRsql(TrainingProgramme.class) SptRsqlArgs args) {
		return Response
				.standardMobile(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, moveTrainingProgrammeService.ListTrainingProgrammes(args), null);
	}

	@GetMapping("/training/{id}")
	@JsonView(Views.AppDetailed.class)
	public ResponseEntity<StandardResponseData<TrainingProgramme>> getTrainingProgrammeById(@PathVariable("id") Long id) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, programmeService.findById(id));
	}

	@PostMapping(value = { "/default-plan/", "/default-plan" })
	public ResponseEntity<StandardResponseData<Object>> addTrainingProgrammeRecommendation(
			@RequestBody MoveDefaultProgrammeScore request) {

		moveTrainingProgrammeService.generateScoreBasedPlan(request);

		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, "Success");
	}

	@PostMapping(value = { "/training/join/{programmeId}", "/training/join/{programmeId}/" })
	public ResponseEntity<StandardResponseData<UserTrainingProgramme>> join(
			@PathVariable("programmeId") Long programmeId) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, moveTrainingProgrammeService.joinProgramme(programmeId));
	}

	@PostMapping(value = { "/training/week-days/order", "/training/week-days/order/" })
	public ResponseEntity<StandardResponseData<String>> updateWeekDaysOrder(@RequestBody UpdateWeekDaysOrderDTO request) {
		userTrainingProgrammeDataService.updateWeekDaysOrder(request);
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, "Week days order updated successfully");
	}

	@PatchMapping(value = { "/training/timeslot", "/training/timeslot/" })
	public ResponseEntity<StandardResponseData<TrainingProgrammeScheduleDay>> join(
			@RequestBody TrainingProgrammeScheduleDay trainingProgrammeScheduleDay) {
		return Response.standard(
				systemMessageHandler.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL)
						.getBody(),
				HttpStatus.OK, moveTrainingProgrammeService.updateTrainingProgrammeScheduleDay(trainingProgrammeScheduleDay));
	}

}
