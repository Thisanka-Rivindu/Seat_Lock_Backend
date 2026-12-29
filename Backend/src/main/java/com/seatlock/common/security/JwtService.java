package com.seatlock.common.security;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

/** Creates and checks login tokens. A token holds only the user ID and its times. */
@Component
public class JwtService {

	public static final Duration LIFETIME = Duration.ofHours(8);

	private static final int MIN_SECRET_BYTES = 32;

	private final Clock clock;

	private final NimbusJwtEncoder encoder;

	private final NimbusJwtDecoder decoder;

	JwtService(@Value("${app.jwt.secret}") String secret, Clock clock) {
		byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
		if (secretBytes.length < MIN_SECRET_BYTES) {
			throw new IllegalStateException(
					"Set the environment variable JWT_SECRET to a random value of at least 32 characters, then start again.");
		}
		SecretKey key = new SecretKeySpec(secretBytes, "HmacSHA256");
		JwtTimestampValidator timeCheck = new JwtTimestampValidator(Duration.ZERO);
		timeCheck.setClock(clock);

		this.clock = clock;
		this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
		this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
		this.decoder.setJwtValidator(timeCheck);
	}

	public String createToken(long userId) {
		Instant now = clock.instant();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.subject(Long.toString(userId))
				.issuedAt(now)
				.expiresAt(now.plus(LIFETIME))
				.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	/** Empty if the token was changed, was signed with another secret, or has expired. */
	Optional<Long> readUserId(String token) {
		try {
			return Optional.of(Long.valueOf(decoder.decode(token).getSubject()));
		}
		catch (JwtException | NumberFormatException ex) {
			return Optional.empty();
		}
	}

}
