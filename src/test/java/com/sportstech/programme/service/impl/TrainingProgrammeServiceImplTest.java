package com.sportstech.programme.service.impl;

import com.sportstech.config.response.MobileResponseData;
import com.sportstech.model.common.Translation;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.programme.service.TrainingProgrammeService;
import com.sportstech.programme.service.util.TrainingProgrammeUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrainingProgrammeServiceImplTest {

	@Mock
	private RestTemplate restTemplate;

	@Mock
	private TrainingProgrammeUtil trainingProgrammeUtil;

	@InjectMocks
	private TrainingProgrammeServiceImpl trainingProgrammeService;

	private String internalToken;

	private String type;

	private MobileResponseData<List<TrainingProgramme>> mockResponseData;

	private List<TrainingProgramme> trainingProgrammeList;

	@BeforeEach
	void setUp() {
		internalToken = "test-token-123";
		type = "STRENGTH";
		ReflectionTestUtils.setField(trainingProgrammeService, "TRAINING_PROGRAM_API_ADD",
				"http://program-mgmt.platform/api/mobile/programme/add");

		TrainingProgramme programme1 = TrainingProgramme.builder().id(1L).published(true).level("BEGINNER")
				.supportedLanguage("en").totalNumberOfWeeks(8L).status("ACTIVE").type("STRENGTH").userId(100L)
				.fitnessGoal("MUSCLE_GAIN").workoutPerWeek("3-4").discontinued(false)
				.titleTranslations(Arrays.asList(createTranslation("en", "Strength Training Program 1")))
				.descriptionTranslations(Arrays.asList(createTranslation("en", "A comprehensive strength training program")))
				.build();

		TrainingProgramme programme2 = TrainingProgramme.builder().id(2L).published(true).level("INTERMEDIATE")
				.supportedLanguage("en").totalNumberOfWeeks(12L).status("ACTIVE").type("STRENGTH").userId(100L)
				.fitnessGoal("MUSCLE_GAIN").workoutPerWeek("4-5").discontinued(false)
				.titleTranslations(Arrays.asList(createTranslation("en", "Advanced Strength Program")))
				.descriptionTranslations(Arrays.asList(createTranslation("en", "An advanced strength building program")))
				.build();

		trainingProgrammeList = Arrays.asList(programme1, programme2);

		mockResponseData = new MobileResponseData<>();
		mockResponseData.setData(trainingProgrammeList);
	}

	private Translation createTranslation(String language, String text) {
		Translation translation = new Translation();
		translation.setLanguage(language);
		translation.setText(text);
		return translation;
	}

	@Test
	void invokeTrainingProgramAPI() {
		ResponseEntity<MobileResponseData<List<TrainingProgramme>>> responseEntity = new ResponseEntity<>(mockResponseData,
				HttpStatus.OK);

		when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class),
				any(ParameterizedTypeReference.class))).thenReturn(responseEntity);

		MobileResponseData<List<TrainingProgramme>> result = trainingProgrammeService
				.invokeTrainingProgramAPI(internalToken, type, true);

		assertNotNull(result);
		assertNotNull(result.getData());
		assertEquals(2, result.getData().size());
		assertEquals(1L, result.getData().get(0).getId());
		assertEquals("BEGINNER", result.getData().get(0).getLevel());
		assertEquals("STRENGTH", result.getData().get(0).getType());

		verify(trainingProgrammeUtil, times(1)).sendNotificationForAITrainingProgrammegeneration();
		verify(restTemplate, times(1)).exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class),
				any(ParameterizedTypeReference.class));

	}

}
