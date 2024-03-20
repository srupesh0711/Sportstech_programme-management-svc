package com.sportstech.programme.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.rest.webmvc.ResourceNotFoundException;
import org.springframework.stereotype.Service;

import com.sportstech.config.request.filter.SptRsqlArgs;
import com.sportstech.config.util.RestUtil;
import com.sportstech.model.programme.TrainingProgramme;
import com.sportstech.model.programme.TrainingProgrammeAnalytics;
import com.sportstech.model.programme.data.UserTrainingProgrammeData;
import com.sportstech.programme.controller.dto.TrainingProgrammeListAnalyticsDTO;
import com.sportstech.programme.controller.dto.UpdateMultipleDTO;
import com.sportstech.programme.jpa.repository.TrainingProgrammeRepository;
import com.sportstech.programme.jpa.repository.data.UserTrainingProgrammeDataRepository;
import com.sportstech.programme.service.TrainingProgrammeService;

@Service
public class TrainingProgrammeServiceImpl implements TrainingProgrammeService {

	@Autowired
	private TrainingProgrammeRepository trainingProgrammeRepository;

	@Autowired
	private UserTrainingProgrammeDataRepository userTrainingProgrammeDataRepository;

	@Value("${equipment.svc.url}")
	private String categoryServiceUrl;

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

}
