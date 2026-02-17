package com.sportstech.programme.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import com.sportstech.config.response.MobileResponseData;
import com.sportstech.programme.service.util.TrainingPlanReminderNotificationHelper;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.domain.Page;
import org.springframework.data.rest.webmvc.ResourceNotFoundException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.sportstech.config.dto.UserPrincipal;
import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.config.util.AuthUtil;
import com.sportstech.config.util.RestUtil;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.TrainingProgrammeAnalytics;
import com.sportstech.model.programme.TrainingProgrammeUserFilter;
import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import com.sportstech.model.user.User;
import com.sportstech.programme.controller.dto.AiTrainingProgramDTO;
import com.sportstech.programme.controller.dto.AiTrainingProgramUserDTO;
import com.sportstech.programme.controller.dto.RecommendationTrainingRequestDTO;
import com.sportstech.programme.controller.dto.TrainingProgrammeListAnalyticsDTO;
import com.sportstech.programme.controller.dto.UpdateMultipleDTO;
import com.sportstech.programme.jpa.repository.TrainingProgrammeRepository;
import com.sportstech.programme.jpa.repository.TrainingProgrammeUserFilterRepository;
import com.sportstech.programme.jpa.repository.UserRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeDataRepository;
import com.sportstech.programme.service.TrainingProgrammeService;
import com.sportstech.programme.service.util.AuthJwtUtil;
import com.sportstech.programme.service.util.InactivityNotificationHelper;
import com.sportstech.programme.service.util.TrainingProgrammeUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class TrainingProgrammeServiceImpl implements TrainingProgrammeService {

	@Value("${app.training.program.url}")
	private String TRAINING_PROGRAM_API;

	@Value("${app.training.program.url.v2}")
	private String TRAINING_PROGRAM_API_v2;

	@Value("${app.training.program.add.url}")
	private String TRAINING_PROGRAM_API_ADD;

	@Autowired
	private RestTemplate restTemplate;

	@Autowired
	private TrainingProgrammeRepository trainingProgrammeRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private AuthJwtUtil jwtUtil;

	@Autowired
	private UserTrainingProgrammeDataRepository userTrainingProgrammeDataRepository;

	@Autowired
	private TrainingProgrammeUserFilterRepository trainingProgrammeUserFilterRepository;

	@Value("${equipment.svc.url}")
	private String categoryServiceUrl;

	@Autowired
	private RedissonClient redisClient;

	@Autowired
	private TrainingProgrammeUtil trainingProgrammeUtil;

	@Autowired
	private TrainingPlanReminderNotificationHelper reminderHelper;

	@Autowired
	private InactivityNotificationHelper inactivityNotificationHelper;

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
		trainingProgrammeRepository.findById(id).ifPresent(p -> {
			if (p.getUserId() != null) {
				inactivityNotificationHelper.cancelInactivityNotification(p.getUserId());
			}
		});
		trainingProgrammeRepository.deleteById(id);
	}

	@Override
	public TrainingProgramme getTrainingProgrammeRecommendation() {
		return trainingProgrammeRepository.getTrainingProgrammeRecommendation().orElseThrow(() -> {
			throw new ResourceNotFoundException(String.format("Unable to find training programme"));
		});

	}

	@Override
	public List<TrainingProgramme> getOnboardingTrainingProgrammeRecommendation() {
		Long userId = AuthUtil.getUserPrincipal().getUserId();

		// Get AI-generated and available training programmes
		List<TrainingProgramme> aiProgrammes = trainingProgrammeRepository.getAvailAiTrainingProgram(userId);
		List<Long> programmesIds = trainingProgrammeRepository.getAvailTrainingProgrammeIds(userId);
		List<TrainingProgramme> programmes = trainingProgrammeRepository.getAvailTrainingProgramme(programmesIds);

		// Combine both lists, avoiding duplicates by ID
		List<TrainingProgramme> combined = new ArrayList<>();
		Set<Long> seenIds = new HashSet<>();

		// First add 'programmes' (preferred)
		if (programmes != null) {
			for (TrainingProgramme tp : programmes) {
				if (seenIds.add(tp.getId())) {
					combined.add(tp);
				}
			}
		}

		// Then add 'aiProgrammes'
		if (aiProgrammes != null) {
			for (TrainingProgramme tp : aiProgrammes) {
				if (seenIds.add(tp.getId())) {
					combined.add(tp);
				}
			}
		}

		if (combined.isEmpty()) {
			throw new ResourceNotFoundException("Unable to find training programme");
		}

		return combined;
	}

	private TrainingProgramme getTrainingProgramme(Long id) {
		return trainingProgrammeRepository.findById(id).orElseThrow(() -> {
			throw new ResourceNotFoundException(String.format("Unable to find training programme %s", id));
		});
	}

	@Override
	public List<TrainingProgramme> addTrainingProgram(RecommendationTrainingRequestDTO requestDTO) {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		String lockName = "STL-AI-TRAININGPROGRAM-GENERATION-" + userId;
		RLock lock = redisClient.getFairLock(lockName);

		List<TrainingProgramme> saved = new ArrayList<>();

		lock.lock();
		try {
			boolean hasExisting = trainingProgrammeRepository.checkAvailAiTrainingProgram(userId).isPresent();

			if (!hasExisting || "UPDATE_PROFILE".equals(requestDTO.getType())) {
				if (hasExisting) {
					// delete *all* old programmes for this user
					trainingProgrammeRepository.findByUserId(userId).forEach(trainingProgrammeRepository::delete);
					log.info("Deleted existing programmes for update");
				}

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
			} else {
				log.info("Existing programme(s) found and no UPDATE_PROFILE requested; skipping generation");
			}
		} catch (Exception e) {
			log.error("Exception during add/update of training programmes", e);
			throw new RuntimeException("Error processing training programmes", e);
		} finally {
			lock.unlock();
		}

		return saved;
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

	@Override
	public List<TrainingProgramme> addTrainingProgramV2(RecommendationTrainingRequestDTO requestDTO) {
		Long userId = AuthUtil.getUserPrincipal().getUserId();
		String lockName = "STL-AI-TRAININGPROGRAM-GENERATION-" + userId;
		RLock lock = redisClient.getFairLock(lockName);
		List<TrainingProgramme> saved = new ArrayList<>();

		lock.lock();
		try {
			boolean hasExisting = trainingProgrammeRepository.checkAvailAiTrainingProgram(userId).isPresent();

			String requestType = requestDTO.getType();
			boolean shouldGenerate = false;

			if (!hasExisting) {
				shouldGenerate = true;
				log.info("No existing training programs found for user {}, generating new ones", userId);
			} else if ("UPDATE_PROFILE".equals(requestType)) {
				trainingProgrammeRepository.findByUserId(userId).forEach(trainingProgrammeRepository::delete);
				shouldGenerate = true;
				log.info("Profile updated for user {}, deleted existing programs and regenerating", userId);
			} else if ("AI-COACH".equals(requestType)) {
				trainingProgrammeRepository.findByUserId(userId).forEach(trainingProgrammeRepository::delete);
				shouldGenerate = true;
				log.info("AI-COACH request for user {}, deleted existing programs and regenerating", userId);
			} else {
				log.info("User {} already has training programs, skipping generation", userId);
			}
			if (shouldGenerate) {
				AiTrainingProgramDTO result = invokeTrainingProgramAPIv2(requestDTO);

				if (result.isSuccess() && result.getData() != null) {
					for (TrainingProgramme tp : result.getData()) {
						tp.setAnalytics(
								TrainingProgrammeAnalytics.builder().startedCount(0L).completedCount(0L).cancelledCount(0L).build());
						tp.setContentAccessLevel(1L);
						tp.setContentAccessTypes(List.of("STLPLUS"));

						TrainingProgramme savedProgramme = trainingProgrammeRepository.save(tp);
						saved.add(savedProgramme);

						if (savedProgramme.getId() != null && (requestDTO.getTrainerId() != null
								|| (requestDTO.getFitnessGoal() != null && !requestDTO.getFitnessGoal().isEmpty())
								|| (requestDTO.getWorkoutPerWeek() != null && !requestDTO.getWorkoutPerWeek().isEmpty())
								|| (requestDTO.getAutoconfigFilter() != null && !requestDTO.getAutoconfigFilter().isEmpty())
								|| (requestDTO.getWorkoutTypeFilter() != null && !requestDTO.getWorkoutTypeFilter().isEmpty()))) {

							TrainingProgrammeUserFilter userFilter = TrainingProgrammeUserFilter.builder()
									.trainingProgrammeId(savedProgramme.getId()).trainerId(requestDTO.getTrainerId())
									.fitnessGoal(requestDTO.getFitnessGoal()).workoutPerWeek(requestDTO.getWorkoutPerWeek())
									.autoconfigFilter(requestDTO.getAutoconfigFilter())
									.workoutTypeFilter(requestDTO.getWorkoutTypeFilter()).build();

							trainingProgrammeUserFilterRepository.save(userFilter);
						}

						log.debug("Saved training program {} for user {}", savedProgramme.getId(), userId);
					}
					log.info("Successfully generated and saved {} training programs for user {}", saved.size(), userId);
					if ("AI-COACH".equals(requestDTO.getType()) && !saved.isEmpty()) {
						try {
							trainingProgrammeUtil.sendNotificationForAITrainingProgrammegeneration();
							String language = AuthUtil.getUserPrincipal().getLanguage();
							scheduleTrainingPlanReminder(userId, language);
							inactivityNotificationHelper.scheduleInactivityNotification(userId, language);
							log.info("Notifications triggered for AI-COACH flow, userId={}", userId);
						} catch (Exception e) {
							log.error("Failed to trigger notifications for AI-COACH flow for user {}. This is non-blocking.", userId,
									e);
						}
					}
				} else {
					log.warn("Training program generation failed or returned no data for user {}", userId);
				}
			}
			log.info("PROGRAMME-AI NOTIFICATION Flow completed userId={}", userId);
		} catch (Exception e) {
			log.error("Exception during add/update of training programmes for user {}", userId, e);
			throw new RuntimeException("Error processing training programmes: " + e.getMessage(), e);
		} finally {
			if (lock.isHeldByCurrentThread()) {
				lock.unlock();
			}
		}

		return saved;
	}

	private AiTrainingProgramDTO invokeTrainingProgramAPIv2(RecommendationTrainingRequestDTO requestDTO) {
		try {
			AiTrainingProgramUserDTO userDto = new AiTrainingProgramUserDTO();

			userDto.setUserId(AuthUtil.getUserPrincipal().getUserId());
			userDto.setPreferredLanguage(StringUtils.isNotBlank(requestDTO.getLanguage()) ? requestDTO.getLanguage()
					: AuthUtil.getUserPrincipal().getLanguage());

			if ("AI-COACH".equals(requestDTO.getType())) {
				userDto.setType(requestDTO.getType());
			}

			if (StringUtils.isNotBlank(requestDTO.getFitnessLevel())) {
				userDto.setFitnessLevel(requestDTO.getFitnessLevel());
			}
			if (StringUtils.isNotBlank(requestDTO.getWorkoutDuration())) {
				userDto.setWorkoutDuration(requestDTO.getWorkoutDuration());
			}
			if (StringUtils.isNotBlank(requestDTO.getEquipmentSubcatId())) {
				userDto.setEquipmentSubcatId(requestDTO.getEquipmentSubcatId());
			}
			if (StringUtils.isNotBlank(requestDTO.getEquipmentCatId())) {
				userDto.setEquipmentCatId(requestDTO.getEquipmentCatId());
			}
			if (StringUtils.isNotBlank(requestDTO.getGender())) {
				userDto.setGender(requestDTO.getGender());
			}
			if (StringUtils.isNotBlank(requestDTO.getSupportedCategoryUser())) {
				userDto.setSupportedCategoryUser(requestDTO.getSupportedCategoryUser());
			}
			if (StringUtils.isNotBlank(requestDTO.getFitnessGoal())) {
				userDto.setFitnessGoal(requestDTO.getFitnessGoal());
			}
			if (StringUtils.isNotBlank(requestDTO.getWorkoutPerWeek())) {
				userDto.setWorkoutPerWeek(requestDTO.getWorkoutPerWeek());
			}
			if (requestDTO.getTrainerId() != null) {
				userDto.setTrainerId(requestDTO.getTrainerId());
			}
			if (StringUtils.isNotBlank(requestDTO.getAutoconfigFilter())) {
				userDto.setAutoconfigFilter(requestDTO.getAutoconfigFilter());
			}
			if (StringUtils.isNotBlank(requestDTO.getWorkoutTypeFilter())) {
				userDto.setWorkoutTypeFilter(requestDTO.getWorkoutTypeFilter());
			}

			String token = AuthUtil.getUserPrincipal().getJwtToken();

			HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_JSON);
			headers.setBearerAuth(token);
			headers.setAccept(List.of(MediaType.APPLICATION_JSON));

			HttpEntity<AiTrainingProgramUserDTO> request = new HttpEntity<>(userDto, headers);

			log.info("Sending request to AI API: {}", userDto);

			ResponseEntity<AiTrainingProgramDTO> response = restTemplate.exchange(TRAINING_PROGRAM_API_v2, HttpMethod.POST,
					request, new ParameterizedTypeReference<AiTrainingProgramDTO>() {});
			if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
				return response.getBody();
			} else {
				log.error("❌ API call failed: status={} body={}", response.getStatusCode(), response.getBody());
				return new AiTrainingProgramDTO();
			}
		} catch (Exception e) {
			log.error("❌ Error while invoking Training Program API", e);
			return new AiTrainingProgramDTO();
		}
	}

	@Override
	public List<TrainingProgramme> addTrainingProgramReplace(String type, Long requestedUserId) {
		if (requestedUserId == null) {
			throw new IllegalArgumentException("userId must be provided in request body");
		}

		User user = userRepository.findById(requestedUserId).orElseThrow(() -> {
			throw new ResourceNotFoundException("User not found with id:" + requestedUserId);
		});

		UserPrincipal userPayload = UserPrincipal.builder().userId(user.getId()).userName(user.getName())
				.email(user.getEmail()).language(AuthUtil.getUserPrincipal().getLanguage())
				.countryCode(AuthUtil.getUserPrincipal().getCountryCode()).authenticated(false).isAdminUser(false)
				.timeZone(null).build();

		final String internalToken;

		try {
			internalToken = jwtUtil.createInternalToken(userPayload);
		} catch (com.fasterxml.jackson.core.JsonProcessingException e) {
			log.error("Failed to create internal token for user {}", requestedUserId, e);
			throw new RuntimeException("Failed to create internal token", e);
		}

		AuthUtil.setSecurityContext(internalToken);

		String lockName = "STL-AI-TRAININGPROGRAM-GENERATION-" + requestedUserId;
		RLock lock = redisClient.getFairLock(lockName);
		List<TrainingProgramme> saved = new ArrayList<>();

		try {
			boolean hasExisting = trainingProgrammeRepository.checkAvailAiTrainingProgram(requestedUserId).isPresent();

			String language = AuthUtil.getUserPrincipal().getLanguage();
			if (!hasExisting) {
				AiTrainingProgramDTO result = invokeTrainingProgramAPIReplace(internalToken, language, requestedUserId);
				if (result.isSuccess()) {
					for (TrainingProgramme tp : result.getData()) {
						tp.setAnalytics(
								TrainingProgrammeAnalytics.builder().startedCount(0L).completedCount(0L).cancelledCount(0L).build());
						tp.setContentAccessLevel(1L);
						tp.setContentAccessTypes(List.of("STLPLUS"));
						saved.add(trainingProgrammeRepository.save(tp));
					}
				}
			}
		} catch (Exception e) {
			log.error("Exception during add/update of training programmes for user {}", requestedUserId, e);
			throw new RuntimeException("Error processing training programmes", e);
		} finally {
			if (lock.isHeldByCurrentThread()) {
				lock.unlock();
			}
		}
		return saved;
	}

	@Override
	public MobileResponseData<List<TrainingProgramme>> invokeTrainingProgramAPI(String internalToken, String type,
			Boolean isNotification) {
		String token = internalToken;
		try {
			RecommendationTrainingRequestDTO recommendationTrainingRequestDTO = new RecommendationTrainingRequestDTO();
			recommendationTrainingRequestDTO.setType(type);

			HttpHeaders headers = new HttpHeaders();
			headers.add("Content-Type", "application/json");
			headers.add("Authorization", "Bearer " + token);
			headers.add("Accept", MediaType.APPLICATION_JSON_VALUE);

			HttpEntity<RecommendationTrainingRequestDTO> request = new HttpEntity<>(recommendationTrainingRequestDTO,
					headers);

			ResponseEntity<MobileResponseData<List<TrainingProgramme>>> response = restTemplate.exchange(
					TRAINING_PROGRAM_API_ADD, HttpMethod.POST, request,
					new ParameterizedTypeReference<MobileResponseData<List<TrainingProgramme>>>() {});

			if (response.getStatusCode().is2xxSuccessful()) {
				MobileResponseData<List<TrainingProgramme>> responseBody = response.getBody();

				if (isNotification && responseBody != null && responseBody.getData() != null
						&& !responseBody.getData().isEmpty()) {
					trainingProgrammeUtil.sendNotificationForAITrainingProgrammegeneration();
					log.info("Response contains {} items", responseBody.getData().size());
				}
				return responseBody;
			} else {
				log.error("API CALL FAILED: {}\n{}", response.getStatusCode(), response.getBody());
				throw new RuntimeException("Something went wrong while fetching training program");
			}
		} catch (Exception e) {
			log.error("Error while invoking Training Program API", e);
			throw e;
		}
	}

	private AiTrainingProgramDTO invokeTrainingProgramAPIReplace(String internalToken, String language, Long userId) {
		try {
			AiTrainingProgramUserDTO userDto = new AiTrainingProgramUserDTO();
			userDto.setUserId(userId);
			userDto.setPreferredLanguage(language);

			HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_JSON);
			headers.setBearerAuth(internalToken);
			headers.setAccept(List.of(MediaType.APPLICATION_JSON));

			HttpEntity<AiTrainingProgramUserDTO> request = new HttpEntity<>(userDto, headers);

			ResponseEntity<AiTrainingProgramDTO> response = restTemplate.exchange(TRAINING_PROGRAM_API, HttpMethod.POST,
					request, new ParameterizedTypeReference<>() {});

			if (response.getStatusCode().is2xxSuccessful()) {
				return response.getBody();
			} else {
				log.error("API CALL FAILED: {}\n{}", response.getStatusCode(), response.getBody());
				throw new RuntimeException("Something went wrong while fetching training program");
			}
		} catch (Exception e) {
			log.error("Error while invoking Training Program API", e);
			throw e;
		}
	}

	private void scheduleTrainingPlanReminder(Long userId, String language) {
		String authToken = AuthUtil.getAuthToken();
		CompletableFuture.runAsync(() -> {
			try {
				AuthUtil.setSecurityContext(authToken);
				reminderHelper.cancelReminder(userId);
				log.info("Cancelled existing training plan reminder for userId={}", userId);
				reminderHelper.scheduleTrainingPlanReminder(userId, language);
				log.info("Successfully scheduled new training plan reminder for userId={}", userId);
			} catch (Exception ex) {
				log.error("Failed to schedule training plan reminder asynchronously for userId={}", userId, ex);
			}
		});
	}

}
