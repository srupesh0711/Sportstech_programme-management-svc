package com.sportstech.programme.controller;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
import com.sportstech.config.model.Event;
import com.sportstech.config.request.filter.SptRsql;
import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.config.response.Response;
import com.sportstech.config.response.StandardResponseData;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.config.util.KafkaUtil;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.workout.kafka.WorkoutSessionCompletedEventData;
import com.sportstech.programme.controller.dto.TrainingProgrammeListAnalyticsDTO;
import com.sportstech.programme.controller.dto.UpdateMultipleDTO;
import com.sportstech.programme.service.TrainingProgrammeService;

@RestController
@RequestMapping("/programme")
public class TrainingProgrammeController {

	@Autowired
	private SystemMessageHandler systemMessageHandler;

	@Autowired
	private KafkaUtil kafkaUtil;

	@Autowired
	private TrainingProgrammeService trainingProgrammeService;

	@PostMapping(value = { "/training/", "/training" })
	public ResponseEntity<StandardResponseData<TrainingProgramme>> createTrainingProgramme(
			@RequestBody TrainingProgramme trainingProgramme) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, trainingProgrammeService.create(trainingProgramme));
	}

	@GetMapping(value = { "/training/", "/training" })
	@JsonView(Views.CmsSummarized.class)
	public ResponseEntity<StandardResponseData<TrainingProgrammeListAnalyticsDTO>> getAllTrainingProgrammes(
			@SptRsql(TrainingProgramme.class) SptRsqlArgs args) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, trainingProgrammeService.findAll(args));
	}

	@GetMapping("/training/{id}")
	@JsonView(Views.CmsDetailed.class)
	public ResponseEntity<StandardResponseData<TrainingProgramme>> getOneTrainingProgrammeDetails(
			@PathVariable("id") Long id) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, trainingProgrammeService.findById(id));
	}

	@PatchMapping("/training/{id}")
	@JsonView(Views.Patch.class)
	public ResponseEntity<StandardResponseData<TrainingProgramme>> updateTrainingProgramme(@PathVariable("id") Long id,
			@RequestBody Map<String, Object> requestBody) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, trainingProgrammeService.update(id, requestBody));
	}

	@PatchMapping(value = { "/training/", "/training" })
	@JsonView(Views.Patch.class)
	public ResponseEntity<StandardResponseData<List<TrainingProgramme>>> updatePublishStatus(
			@RequestBody UpdateMultipleDTO data) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, trainingProgrammeService.updatePublishedStatusByIds(data));
	}

	@DeleteMapping("/training/{id}")
	public ResponseEntity<StandardResponseData<String>> deleteTrainingProgrammeById(@PathVariable("id") Long id) {
		trainingProgrammeService.delete(id);
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, null);
	}

	@PostMapping("/test")
	public ResponseEntity<StandardResponseData<String>> test(@RequestBody WorkoutSessionCompletedEventData data) {
		String token = AuthUtil.getUserPrincipal().getJwtToken();
		Event<WorkoutSessionCompletedEventData> event = Event.<WorkoutSessionCompletedEventData>builder()
				.name("workout-history-data").token(token).data(data).build();
		kafkaUtil.sendMessage("dev-user_workout_session_completed", event);
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, "success");
	}

	@GetMapping(value = { "/training/ai/", "/training/ai" })
	@JsonView(Views.CmsSummarized.class)
	public ResponseEntity<StandardResponseData<TrainingProgramme>> getAiTrainingProgrammes(
			@SptRsql(TrainingProgramme.class) SptRsqlArgs args) {
		return Response
				.standard(
						systemMessageHandler
								.getSystemMessage(SystemMessageCodeConstants.SUCCESS, SystemMessageScopeConstants.GLOBAL).getBody(),
						HttpStatus.OK, trainingProgrammeService.getTrainingProgrammeRecommendation());
	}

}
