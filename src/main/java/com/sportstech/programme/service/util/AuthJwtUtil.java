package com.sportstech.programme.service.util;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.function.Function;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportstech.config.dto.UserPrincipal;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;

@Service
public class AuthJwtUtil {

	@Autowired
	private ObjectMapper mapper;

	@Value("${jwt.secret.key.ext}")
	private String SECRET_KEY;

	@Value("${jwt.secret.key}")
	private String INT_SECRET_KEY;

	@Value("${jwt.validatity.days}")
	private Long jwtValidityDays;

	public String extractUserData(String token) {
		return extractClaim(token, Claims::getSubject);
	}

	public Date extractExpiration(String token) {
		return extractClaim(token, Claims::getExpiration);
	}

	public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
		final Claims claims = extractAllClaims(token);
		return claimsResolver.apply(claims);
	}

	private Claims extractAllClaims(String token) {
		return Jwts.parser().setSigningKey(SECRET_KEY).parseClaimsJws(token).getBody();
	}

	public String extractNodeToken(String token) {
		final Claims claims = Jwts.parser().setSigningKey(SECRET_KEY.getBytes()).parseClaimsJws(token).getBody();
		return claims.getSubject();
	}

	private Boolean isTokenExpired(String token) {
		return extractExpiration(token).before(new Date());
	}

	public String createToken(UserPrincipal userData) throws JsonProcessingException {
		Date expiration = Date.from(Instant.now().plus(jwtValidityDays, ChronoUnit.DAYS));
		String jsonString = mapper.writeValueAsString(userData);
		return Jwts.builder().setSubject(jsonString).setIssuedAt(new Date()).setExpiration(expiration)
				.signWith(SignatureAlgorithm.HS256, SECRET_KEY).compact();
	}

	public String createInternalToken(UserPrincipal userData) throws JsonProcessingException {
		String jsonString = mapper.writeValueAsString(userData);
		return Jwts.builder().setSubject(jsonString).signWith(SignatureAlgorithm.HS256, INT_SECRET_KEY).compact();
	}

	public Boolean validateToken(String token, UserDetails userDetails) {
		final String username = extractUserData(token);
		return (username.equals(userDetails.getUsername()) && !isTokenExpired(token));
	}

}
