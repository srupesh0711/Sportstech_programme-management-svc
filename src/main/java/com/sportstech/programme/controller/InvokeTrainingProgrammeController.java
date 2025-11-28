package com.sportstech.programme.controller;

import com.sportstech.config.language.SystemMessageHandler;
import com.sportstech.config.response.MobileResponseData;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.programme.service.TrainingProgrammeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class InvokeTrainingProgrammeController {

	@Autowired
	private SystemMessageHandler systemMessageHandler;

	@Autowired
	private TrainingProgrammeService trainingProgrammeService;

	@GetMapping("/mobile/invoke/training-program")
	public ResponseEntity<MobileResponseData<List<TrainingProgramme>>> invokeTrainingProgram(@RequestParam String type) {
		String token = AuthUtil.getAuthToken();
		Boolean isNotification = true;
		return ResponseEntity.ok(trainingProgrammeService.invokeTrainingProgramAPI(token, type, isNotification));
	}

}
