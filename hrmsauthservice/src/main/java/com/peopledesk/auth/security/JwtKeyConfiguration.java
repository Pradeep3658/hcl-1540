package com.peopledesk.auth.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

@Configuration
public class JwtKeyConfiguration {
    @Bean
    JWKSource<SecurityContext> jwkSource(
            @Value("${security.jwt.key-id}") String keyId,
            @Value("${security.jwt.private-key-pem}") String privatePem,
            @Value("${security.jwt.public-key-pem}") String publicPem
    ) throws Exception {
        KeyFactory keyFactory = KeyFactory.getInstance("RSA");
        PrivateKey privateKey = keyFactory.generatePrivate(new PKCS8EncodedKeySpec(decodePem(privatePem)));
        PublicKey publicKey = keyFactory.generatePublic(new X509EncodedKeySpec(decodePem(publicPem)));
        if (((java.security.interfaces.RSAKey) publicKey).getModulus().bitLength() < 3072) {
            throw new IllegalStateException("JWT signing keys must be RSA 3072-bit or stronger");
        }
        verifyPair(privateKey, publicKey);
        RSAKey rsaJwk = new RSAKey.Builder((java.security.interfaces.RSAPublicKey) publicKey)
                .privateKey((java.security.interfaces.RSAPrivateKey) privateKey)
                .keyID(keyId)
                .algorithm(JWSAlgorithm.RS256)
                .build();
        return new ImmutableJWKSet<>(new JWKSet(rsaJwk));
    }

    @Bean
    JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource,
                          @Value("${security.issuer-uri}") String issuer) {
        NimbusJwtDecoder decoder = (NimbusJwtDecoder) OAuth2AuthorizationServerConfiguration.jwtDecoder(jwkSource);
        OAuth2TokenValidator<Jwt> issuerValidator = JwtValidators.createDefaultWithIssuer(issuer);
        OAuth2TokenValidator<Jwt> audienceValidator = token -> token.getAudience().contains("hrms-api")
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Required audience is missing", null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(issuerValidator, audienceValidator));
        return decoder;
    }

    @Bean
    AuthorizationServerSettings authorizationServerSettings(@Value("${security.issuer-uri}") String issuer) {
        if (!issuer.startsWith("https://") && !issuer.startsWith("http://localhost")) {
            throw new IllegalStateException("JWT_ISSUER_URI must use HTTPS outside local development");
        }
        return AuthorizationServerSettings.builder().issuer(issuer).build();
    }

    private static byte[] decodePem(String pem) {
        String body = pem.replace("\\n", "\n").replaceAll("-----BEGIN [A-Z ]+-----", "")
                .replaceAll("-----END [A-Z ]+-----", "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(body.getBytes(StandardCharsets.US_ASCII));
    }

    private static void verifyPair(PrivateKey privateKey, PublicKey publicKey) throws Exception {
        byte[] challenge = "PeopleDesk JWT key-pair validation".getBytes(StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(challenge);
        byte[] signature = signer.sign();
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(publicKey);
        verifier.update(challenge);
        if (!verifier.verify(signature)) {
            throw new IllegalStateException("JWT signing key pair does not match");
        }
    }
}
