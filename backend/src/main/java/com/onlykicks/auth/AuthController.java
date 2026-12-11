package com.onlykicks.auth;

import com.onlykicks.auth.AuthDtos.EmailRequest;
import com.onlykicks.auth.AuthDtos.LoginRequest;
import com.onlykicks.auth.AuthDtos.LoginResponse;
import com.onlykicks.auth.AuthDtos.MessageResponse;
import com.onlykicks.auth.AuthDtos.RegisterRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return new MessageResponse("Check your inbox to activate your account.");
    }

    @GetMapping("/activate")
    public MessageResponse activate(@RequestParam(required = false) String token) {
        authService.activate(token);
        return new MessageResponse("Account activated.");
    }

    @PostMapping("/resend-activation")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MessageResponse resendActivation(@Valid @RequestBody EmailRequest request) {
        authService.resendActivation(request.email());
        return new MessageResponse("If the account isn't active yet, we sent a new link.");
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.email(), request.password());
    }
}
