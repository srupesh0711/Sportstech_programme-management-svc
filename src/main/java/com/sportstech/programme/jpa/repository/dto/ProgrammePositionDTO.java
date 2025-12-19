package com.sportstech.programme.jpa.repository.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ProgrammePositionDTO {

	private Long programmeId;

	private Integer weekNo;

	private Integer dayNo;

}
