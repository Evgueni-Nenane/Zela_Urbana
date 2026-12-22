package mz.co.zelaurbana.controller;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import mz.co.zelaurbana.dto.*;
import mz.co.zelaurbana.entity.Recover;
import mz.co.zelaurbana.service.RecoverService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import mz.co.zelaurbana.config.security.SessionTokenResolver;
import mz.co.zelaurbana.entity.Session;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.AuthService;
import mz.co.zelaurbana.service.UserService;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final RecoverService recoverService;

    public AuthController(AuthService authService, UserService userService, RecoverService recoverService) {
        this.authService = authService;
        this.userService = userService;
        this.recoverService = recoverService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody(required = false) LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        if (request == null || isBlank(request.email()) || isBlank(request.password())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", 400, "msg", "E-mail e senha são obrigatórios"));
        }

        try {
            Session session = authService.login(request.email(), request.password());
            writeSessionCookie(httpRequest, httpResponse, session);

            return ResponseEntity.ok(new LoginResponse(
                    session.getToken(),
                    session.getStartTime().toString(),
                    session.getExpirationTime().toString(),
                    UserResponse.from(session.getUser())));
        } catch (DisabledException exception) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("code", 403, "msg", exception.getMessage()));
        } catch (BadCredentialsException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("code", 401, "msg", exception.getMessage()));
        }
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody(required = false) RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        if (request == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", 400, "msg", "Dados de registo obrigatórios"));
        }

        userService.registerCitizen(request);
        Session session = authService.login(request.email(), request.password());
        writeSessionCookie(httpRequest, httpResponse, session);

        return ResponseEntity.status(HttpStatus.CREATED).body(new LoginResponse(
                session.getToken(),
                session.getStartTime().toString(),
                session.getExpirationTime().toString(),
                UserResponse.from(session.getUser())));
    }

    @PostMapping("/recover")
    public ResponseEntity<?> recoverAccess(@RequestBody RecoverRequest request) throws Exception {
        if (request == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", 400, "msg", "Email é obrigatório"));
        }
        String email = recoverService.recoverAcess(request.email());

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(RecoverResponse.from(email));
    }

    @PostMapping("/recover/verify")
    public ResponseEntity<?> recoverAccessVerify(@RequestBody RecoverVerifyRequest request) throws Exception {
        if (request == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", 400, "msg", "E-mail e o código são obrigatórios"));
        }

        Recover valid = recoverService.validateCode(request.email(), request.code());

        if (valid == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", 400, "msg", "Código de recuperação inválido"));
        }

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(RecoverVerifyResponse.from(request.email(), request.code()));
    }

    @PostMapping("/recover/reset-password")
    public ResponseEntity<?> changePassword(@RequestBody RecoverPasswordRequest request) throws Exception {
        if (request == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", 400, "msg", "E-mail, o código e a nova password são obrigatórios"));
        }

        Recover valid = recoverService.validateCode(request.email(), request.code());

        if (valid == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("code", 400, "msg", "Código de recuperação inválido"));
        }

        User user = userService.getUserByEmail(request.email());
        userService.changePassword(user.getUserId(), new ChangePasswordRequest(request.newPassword()));

        return ResponseEntity.ok(Map.of("code", 200, "msg", "Password alterada"));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request, HttpServletResponse response) {
        authService.logout(SessionTokenResolver.resolve(request));
        clearSessionCookie(request, response);
        SecurityContextHolder.clearContext();

        return ResponseEntity.ok(Map.of("code", 200, "msg", "Sessão encerrada"));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal User user) {
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(UserResponse.from(user));
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<SessionInfoResponse>> sessions(@AuthenticationPrincipal User user,
            HttpServletRequest request) {

        String currentToken = SessionTokenResolver.resolve(request);
        List<SessionInfoResponse> sessions = authService.activeSessions(user).stream()
                .map(session -> new SessionInfoResponse(
                        session.getSessionID(),
                        session.getStartTime().toString(),
                        session.getExpirationTime().toString(),
                        session.getToken().equals(currentToken)))
                .toList();

        return ResponseEntity.ok(sessions);
    }

    private static void writeSessionCookie(HttpServletRequest request, HttpServletResponse response, Session session) {
        long maxAgeSeconds = Math.max(0,
                Duration.between(LocalDateTime.now(), session.getExpirationTime()).toSeconds());

        ResponseCookie cookie = ResponseCookie.from(SessionTokenResolver.COOKIE_NAME, session.getToken())
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Strict")
                .path("/")
                .maxAge(Duration.ofSeconds(maxAgeSeconds))
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private static void clearSessionCookie(HttpServletRequest request, HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(SessionTokenResolver.COOKIE_NAME, "")
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Strict")
                .path("/")
                .maxAge(Duration.ZERO)
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
