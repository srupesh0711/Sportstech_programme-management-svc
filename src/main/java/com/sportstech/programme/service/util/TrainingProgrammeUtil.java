package com.sportstech.programme.service.util;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import com.sportstech.config.util.AuthUtil;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.TrainingProgrammeAnalytics;
import com.sportstech.programme.controller.dto.AiTrainingProgramDTO;
import com.sportstech.programme.controller.dto.AiTrainingProgramUserDTO;
import com.sportstech.programme.jpa.repository.TrainingProgrammeRepository;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class TrainingProgrammeUtil {

	@Value("${app.training.program.url}")
	private String TRAINING_PROGRAM_API;

	@Autowired
	private RestTemplate restTemplate;

	@Autowired
	private TrainingProgrammeRepository trainingProgrammeRepository;

	public void processAndSaveTrainingPrograms() {
		List<TrainingProgramme> saved = new ArrayList<>();
		AiTrainingProgramDTO result = invokeTrainingProgramAPI();
		if (result.isSuccess()) {
			for (TrainingProgramme tp : result.getData()) {
				// initialize analytics & access
				tp.setAnalytics(
						TrainingProgrammeAnalytics.builder().startedCount(0L).completedCount(0L).cancelledCount(0L).build());
				tp.setContentAccessLevel(1L);
				tp.setContentAccessTypes(List.of("STLPLUS"));

				// persist and collect
				saved.add(trainingProgrammeRepository.save(tp));
			}
		}
	}

	private AiTrainingProgramDTO invokeTrainingProgramAPI() {
		try {
			AiTrainingProgramUserDTO userDto = new AiTrainingProgramUserDTO();
			userDto.setUserId(AuthUtil.getUserPrincipal().getUserId());
			userDto.setPreferredLanguage(AuthUtil.getUserPrincipal().getLanguage());

			String token = AuthUtil.getUserPrincipal().getJwtToken();

			HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_JSON);
			headers.setBearerAuth(token);
			headers.setAccept(List.of(MediaType.APPLICATION_JSON));

			HttpEntity<AiTrainingProgramUserDTO> request = new HttpEntity<>(userDto, headers);

			ResponseEntity<AiTrainingProgramDTO> response = restTemplate.exchange(TRAINING_PROGRAM_API, HttpMethod.POST,
					request, new ParameterizedTypeReference<>() {});

			if (response.getStatusCode().is2xxSuccessful()) {
				return response.getBody();
			} else {
				log.error("API CALL FAILED: {} – body={}", response.getStatusCode(), response.getBody());
				return new AiTrainingProgramDTO(); // will default success=false
			}
		} catch (Exception e) {
			log.error("Error while invoking Training Program API", e);
			throw e;
		}
	}

}
