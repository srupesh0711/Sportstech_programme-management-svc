package com.sportstech.programme.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.rest.webmvc.ResourceNotFoundException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.config.util.RestUtil;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.TrainingProgrammeAnalytics;
import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import com.sportstech.programme.controller.dto.AiTrainingProgramDTO;
import com.sportstech.programme.controller.dto.AiTrainingProgramUserDTO;
import com.sportstech.programme.controller.dto.RecommendationTrainingRequestDTO;
import com.sportstech.programme.controller.dto.TrainingProgrammeListAnalyticsDTO;
import com.sportstech.programme.controller.dto.UpdateMultipleDTO;
import com.sportstech.programme.jpa.repository.TrainingProgrammeRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeDataRepository;
import com.sportstech.programme.service.TrainingProgrammeService;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class TrainingProgrammeServiceImpl implements TrainingProgrammeService {

	@Value("${app.training.program.url}")
	private String TRAINING_PROGRAM_API;

	@Autowired
	private RestTemplate restTemplate;

	@Autowired
	private TrainingProgrammeRepository trainingProgrammeRepository;

	@Autowired
	private UserTrainingProgrammeDataRepository userTrainingProgrammeDataRepository;

	@Value("${equipment.svc.url}")
	private String categoryServiceUrl;

	@Autowired
	private RedissonClient redisClient;

	@Override
	public TrainingProgramme create(TrainingProgramme trainingProgramme) {
		TrainingProgrammeAnalytics analytics = TrainingProgrammeAnalytics.builder().startedCount(0L).completedCount(0L)
				.cancelledCount(0L).build();
		trainingProgramme.setAnalytics(analytics);
		return trainingProgrammeRepository.save(trainingProgramme);
	}

	@Override
	public TrainingProgrammeListAnalyticsDTO findAll(SptRsqlArgs args) {

		TrainingProgrammeListAnalyticsDTO programmeAnalyticsDTO = TrainingProgrammeListAnalyticsDTO.builder()
				.anayltics(trainingProgrammeRepository.getAnalyticsCount())
				.trainingProgramme(trainingProgrammeRepository.findAll(args)).build();

		return programmeAnalyticsDTO;
	}

	@Override
	public TrainingProgramme findById(Long id) {
		return getTrainingProgramme(id);
	}

	@Override
	public TrainingProgramme update(Long id, Map<String, Object> requestBody) {
		TrainingProgramme trainingProgramme = getTrainingProgramme(id);
		RestUtil.applyPatch(trainingProgramme, requestBody, TrainingProgramme.class);
		return trainingProgrammeRepository.save(trainingProgramme);
	}

	@Override
	public List<TrainingProgramme> updatePublishedStatusByIds(UpdateMultipleDTO updateDTO) {
		List<TrainingProgramme> trainingProgrammeList = trainingProgrammeRepository.findAllById(updateDTO.getIds()).stream()
				.map(trainingProgramme -> {
					if (updateDTO.isPublished() == false) {
						Optional<UserTrainingProgrammeData> userTrainingProgrammeData = userTrainingProgrammeDataRepository
								.findActiveProgramByProgrammeId(trainingProgramme.getId());
						if (userTrainingProgrammeData.isPresent()) {
							throw new IllegalArgumentException(
									"There is active user base for programme with id: " + trainingProgramme.getId());
						}
					}
					trainingProgramme.setPublished(updateDTO.isPublished());
					return trainingProgramme;
				}).collect(Collectors.toList());
		return trainingProgrammeRepository.saveAll(trainingProgrammeList);
	}

	@Override
	public void delete(Long id) {
		trainingProgrammeRepository.deleteById(id);
	}

	@Override
	public TrainingProgramme getTrainingProgrammeRecommendation() {
		return trainingProgrammeRepository.getTrainingProgrammeRecommendation().orElseThrow(() -> {
			throw new ResourceNotFoundException(String.format("Unable to find training programme"));
		});

	}

	private TrainingProgramme getTrainingProgramme(Long id) {
		return trainingProgrammeRepository.findById(id).orElseThrow(() -> {
			throw new ResourceNotFoundException(String.format("Unable to find training programme %s", id));
		});
	}

	@Override
	public TrainingProgramme addTrainingProgram(RecommendationTrainingRequestDTO requestDTO) {
		TrainingProgramme response = null;
		Long userId = AuthUtil.getUserPrincipal().getUserId();

		String trainingProgramGenLockName = (new StringBuilder()).append("STL-AI-TRAININGPROGRAM-GENERATION-")
				.append(userId).toString();

		RLock lock = redisClient.getFairLock(trainingProgramGenLockName);
		try {
			lock.lock();
			Optional<TrainingProgramme> existingProgram = trainingProgrammeRepository.checkAvailAiTrainingProgram(userId);

			if (existingProgram.isEmpty()) {
				log.info("Program is empty");
				AiTrainingProgramDTO result = invokeTrainingProgramAPI();

				if (result.isSuccess()) {
					TrainingProgramme trainingProgramme = result.getData();
					TrainingProgrammeAnalytics analytics = TrainingProgrammeAnalytics.builder().startedCount(0L)
							.completedCount(0L).cancelledCount(0L).build();

					trainingProgramme.setAnalytics(analytics);
					trainingProgramme.setContentAccessLevel((long) 1);
					trainingProgramme.setContentAccessTypes(List.of("STLPLUS"));
					response = trainingProgrammeRepository.save(trainingProgramme);
				}
			} else if ("UPDATE_PROFILE".equals(requestDTO.getType())) {
				log.info("Profile updated");

				AiTrainingProgramDTO result = invokeTrainingProgramAPI();

				if (result.isSuccess()) {
					trainingProgrammeRepository.delete(existingProgram.get());

					TrainingProgramme newTrainingProgramme = result.getData();
					TrainingProgrammeAnalytics analytics = TrainingProgrammeAnalytics.builder().startedCount(0L)
							.completedCount(0L).cancelledCount(0L).build();

					newTrainingProgramme.setAnalytics(analytics);
					newTrainingProgramme.setContentAccessLevel((long) 1);
					newTrainingProgramme.setContentAccessTypes(List.of("STLPLUS"));
					response = trainingProgrammeRepository.save(newTrainingProgramme);
				}
			}
		} catch (Exception e) {
			log.error("Exception occurred during adding or updating the training program", e);
			throw new RuntimeException("Error occurred while processing the training program", e);
		} finally {
			lock.unlock();
		}
		return response;
	}

	private AiTrainingProgramDTO invokeTrainingProgramAPI() {
		try {
			AiTrainingProgramUserDTO aiTrainingProgramUserDTO = new AiTrainingProgramUserDTO();
			aiTrainingProgramUserDTO.setUserId(AuthUtil.getUserPrincipal().getUserId());
			aiTrainingProgramUserDTO.setPreferredLanguage(AuthUtil.getUserPrincipal().getLanguage());

			String token = AuthUtil.getUserPrincipal().getJwtToken();

			HttpHeaders headers = new HttpHeaders();
			headers.add("Content-Type", "application/json");
			headers.add("Authorization", "Bearer " + token);
			headers.add("Accept", MediaType.APPLICATION_JSON_VALUE);

			HttpEntity<AiTrainingProgramUserDTO> request = new HttpEntity<>(aiTrainingProgramUserDTO, headers);

			ResponseEntity<AiTrainingProgramDTO> response = restTemplate.exchange(TRAINING_PROGRAM_API, HttpMethod.POST,
					request, AiTrainingProgramDTO.class);

			if (response.getStatusCode().is2xxSuccessful()) {
				return response.getBody();
			} else {
				log.error("API CALL FAILED: {}\n{}", response.getStatusCode(), response.getBody());
				return AiTrainingProgramDTO.builder().success(false).build();
			}

		} catch (Exception e) {
			log.error("Error while invoking Taining Program API", e);
			throw e;
		}
	}

	@Override
	@SuppressWarnings("unchecked")
	public Page<TrainingProgramme> getCompletedTrainingProgramme(String language, String title, SptRsqlArgs args) {

		Long userId = AuthUtil.getUserPrincipal().getUserId();

		List<String> languageValues = new ArrayList<>();

		if (StringUtils.isBlank(language)) {
			languageValues = List.of("en", "de", "es", "it", "fr");
		} else {
			languageValues.add(language);
		}

		Page<TrainingProgramme> completedTrainingProgramme = trainingProgrammeRepository.findCompletedProgram(userId,
				languageValues, title, args.getPageable());

		return completedTrainingProgramme;
	}

}
