package com.sportstech.programme.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Builder
@Data
public class AiTrainingProgramUserDTO {

    private Long userId;

    private String preferredLanguage;

    private String type;

    private String fitnessLevel;

    private String workoutDuration;

    private String equipmentSubcatId;

    private String equipmentCatId;

    private String gender;

    private String supportedCategoryUser;

    private String fitnessGoal;

    private String workoutPerWeek;
    
    private Long trainerId;

    private String autoconfigFilter;

    private String workoutTypeFilter;
}
