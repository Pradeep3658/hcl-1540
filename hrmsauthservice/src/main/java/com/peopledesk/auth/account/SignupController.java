package com.peopledesk.auth.account;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class SignupController {
    private final SignupService signup;
    private final SignupRateLimit limits;
    private final boolean enabled;

    public SignupController(SignupService signup, SignupRateLimit limits,
                            @Value("${SIGNUP_ENABLED:true}") boolean enabled) {
        this.signup = signup;
        this.limits = limits;
        this.enabled = enabled;
    }

    @PostMapping(path = "/api/signup", consumes = "application/json")
    public ResponseEntity<Void> register(@Valid @RequestBody SignupRequest input, HttpServletRequest request) {
        if (!enabled) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Registration is temporarily unavailable");
        if (!limits.reserve(request.getRemoteAddr())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).cacheControl(CacheControl.noStore())
                    .header("Retry-After", "900").build();
        }
        signup.register(input.fullName(), input.email(), input.password(), input.confirmPassword());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).build();
    }

    public record SignupRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Size(max = 190) @Email String email,
            @NotBlank @Size(max = 72) String password,
            @NotBlank @Size(max = 72) String confirmPassword
    ) {
        public SignupRequest {
            if (email != null) email = email.strip();
        }
    }
}
