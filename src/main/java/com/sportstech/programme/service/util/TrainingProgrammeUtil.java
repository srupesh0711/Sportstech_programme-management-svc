package com.sportstech.programme.service.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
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
import com.sportstech.model.communication.dto.SendPushNotificationRequestDTO;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.TrainingProgrammeAnalytics;
import com.sportstech.model.user.User;
import com.sportstech.programme.controller.dto.AiTrainingProgramDTO;
import com.sportstech.programme.controller.dto.AiTrainingProgramUserDTO;
import com.sportstech.programme.jpa.repository.TrainingProgrammeRepository;
import com.sportstech.util.communication.CommunicationUtils;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class TrainingProgrammeUtil {

	@Value("${app.training.program.url}")
	private String TRAINING_PROGRAM_API;

	@Value("${app.training.programme.generation.notification.en}")
	private String trainingProgrammeGenerationNotificationTemplateKeyEn;

	@Value("${app.training.programme.generation.notification.de}")
	private String trainingProgrammeGenerationNotificationTemplateKeyDe;

	@Value("${app.training.programme.generation.notification.fr}")
	private String trainingProgrammeGenerationNotificationTemplateKeyFr;

	@Autowired
	private RestTemplate restTemplate;

	@Autowired
	private CommunicationUtils communicationUtils;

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

	public void sendNotificationForAITrainingProgrammegeneration() {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		List<String> deviceTokens = trainingProgrammeRepository.getUserDeviceToken(userId);

		if (Objects.nonNull(deviceTokens)) {
			Map<String, String> templateKeyMap = Map.of("en", trainingProgrammeGenerationNotificationTemplateKeyEn, "de",
					trainingProgrammeGenerationNotificationTemplateKeyDe, "fr",
					trainingProgrammeGenerationNotificationTemplateKeyFr);
			String language = AuthUtil.getUserPrincipal().getLanguage();
			String templateKey = templateKeyMap.getOrDefault(language, trainingProgrammeGenerationNotificationTemplateKeyDe);

			List<String> templateKeys = new ArrayList<>(templateKeyMap.values());

			Map<String, String> data = new HashMap<>();
			data.put("type", "TRAINING-PROGRAMME-AI-GENETARION");

			Map<String, Object> actionData = new HashMap<>();
			data.put("type", "TRAINING_PROGRAMME");

			SendPushNotificationRequestDTO pushNotificationDTO = SendPushNotificationRequestDTO.builder()
					.deviceTokens(deviceTokens).user(User.builder().id(userId).build()).silent(false).data(data)
					.templateKey(templateKey).scheduled(false).actionType("INTERNAL_REDIRECTION").actionData(actionData)
					.templateKeys(templateKeys).build();

			communicationUtils.sendPushNotification(pushNotificationDTO);
		}
	}

	public List<String> fetchDeviceTokens(Long userId) {
		try {
			log.info("Fetching device tokens for userId={} from repository", userId);

			return trainingProgrammeRepository.getUserDeviceToken(userId);
		} catch (Exception e) {
			log.error("Failed to fetch device tokens for userId={}. Reason: {}", userId, e.getMessage());
			return List.of();
		}
	}

}
