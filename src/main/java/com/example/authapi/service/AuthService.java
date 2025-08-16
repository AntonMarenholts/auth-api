package com.example.authapi.service;

import com.example.authapi.dto.AuthRequest;
import com.example.authapi.dto.AuthResponse;
import com.example.authapi.dto.ProcessRequest;
import com.example.authapi.dto.ProcessResponse;
import com.example.authapi.model.ProcessingLog;
import com.example.authapi.model.User;
import com.example.authapi.repository.ProcessingLogRepository;
import com.example.authapi.repository.UserRepository;
import com.example.authapi.security.jwt.JwtUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final ProcessingLogRepository logRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final AuthenticationManager authenticationManager;
    private final RestTemplate restTemplate;

    @Value("${app.internal.token}")
    private String internalToken;

    public void register(AuthRequest request) {
        var user = new User(request.getEmail(), passwordEncoder.encode(request.getPassword()));
        userRepository.save(user);
    }

    public AuthResponse login(AuthRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
        );
        var user = userRepository.findByEmail(request.getEmail()).orElseThrow();
        var jwtToken = jwtUtils.generateToken(user);
        return new AuthResponse(jwtToken);
    }

    public ProcessResponse process(ProcessRequest request, UserDetails userDetails) {
        // 1. Prepare request to Service B
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Internal-Token", internalToken);
        HttpEntity<ProcessRequest> entity = new HttpEntity<>(request, headers);

        // 2. Call Service B
        ResponseEntity<ProcessResponse> responseFromServiceB = restTemplate.exchange(
                "http://data-api:8081/api/transform",
                HttpMethod.POST,
                entity,
                ProcessResponse.class
        );

        String resultText = responseFromServiceB.getBody() != null ? responseFromServiceB.getBody().getResult() : "";

        // 3. Save log to Postgres
        User currentUser = (User) userDetails;
        ProcessingLog log = new ProcessingLog(currentUser.getId(), request.getText(), resultText);
        logRepository.save(log);

        // 4. Return result to the client
        return new ProcessResponse(resultText);
    }
}
