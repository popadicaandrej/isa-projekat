package com.onlykicks.auth;

import com.onlykicks.auth.AuthDtos.LoginResponse;
import com.onlykicks.auth.AuthDtos.RegisterRequest;
import com.onlykicks.auth.AuthDtos.UserInfo;
import com.onlykicks.common.AfterCommit;
import com.onlykicks.common.ApiException;
import com.onlykicks.config.AppProperties;
import com.onlykicks.mail.MailOutbox;
import com.onlykicks.security.JwtService;
import com.onlykicks.storage.StorageService;
import com.onlykicks.user.Role;
import com.onlykicks.user.User;
import com.onlykicks.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Duration ACTIVATION_TTL = Duration.ofHours(24);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final StorageService storage;
    private final MailOutbox mailOutbox;
    private final JdbcTemplate jdbc;
    private final String frontendUrl;
    // Hes za poredjenje kad korisnik ne postoji, da odgovor traje isto i ne otkriva koji emailovi postoje
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
                       StorageService storage, MailOutbox mailOutbox, JdbcTemplate jdbc, AppProperties props) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.storage = storage;
        this.mailOutbox = mailOutbox;
        this.jdbc = jdbc;
        this.frontendUrl = props.frontendUrl();
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Transactional
    public void register(RegisterRequest request) {
        Instant now = Instant.now();
        String email = normalizeEmail(request.email());
        checkCardNotExpired(request.card().expiry());

        users.findByEmail(email).ifPresent(existing -> {
            if (existing.isActive()) {
                throw ApiException.conflict("An account with this email already exists.");
            }
            if (!existing.isActivationExpired(now)) {
                throw ApiException.conflict(
                        "This email is already registered. Check your inbox for the activation link or request a new one.");
            }
            // Neaktivan nalog sa isteklim linkom se uklanja, da korisnik ne bi bio trajno blokiran
            String oldImage = existing.getProfileImageKey();
            users.delete(existing);
            users.flush();
            if (oldImage != null) {
                AfterCommit.run(() -> storage.deleteAsync(List.of(oldImage)));
            }
        });

        String tmpImageKey = request.profileImageKey();
        String ext = storage.checkUploadedImage(tmpImageKey);

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setRole(Role.CUSTOMER);
        user.setActive(false);
        user.setCardNumber(request.card().number());
        user.setCardHolder(request.card().holder().trim());
        user.setCardExpiry(request.card().expiry());
        user.setCreatedAt(now);
        user.setActivationToken(newToken());
        user.setActivationExpiresAt(now.plus(ACTIVATION_TTL));
        users.save(user);

        String avatarKey = "avatars/" + user.getId() + "." + ext;
        user.setProfileImageKey(avatarKey);

        queueActivationMail(user);

        // Slika se premesta iz tmp/ tek kad je korisnik sigurno upisan u bazu
        long userId = user.getId();
        AfterCommit.run(() -> moveAvatar(userId, tmpImageKey, avatarKey));
    }

    @Transactional
    public void activate(String token) {
        if (token == null || token.isBlank()) {
            throw ApiException.notFound("This activation link is not valid.");
        }
        User user = users.findByActivationToken(token)
                .orElseThrow(() -> ApiException.notFound("This activation link is not valid."));
        if (user.isActivationExpired(Instant.now())) {
            throw new ApiException(HttpStatus.GONE, "This activation link has expired. Request a new one.");
        }
        user.setActive(true);
        user.setActivationToken(null);
        user.setActivationExpiresAt(null);
    }

    // Isti odgovor bez obzira na to da li nalog postoji, da se ne bi moglo proveriti koji emailovi su registrovani
    @Transactional
    public void resendActivation(String email) {
        users.findByEmail(normalizeEmail(email))
                .filter(user -> !user.isActive())
                .ifPresent(user -> {
                    user.setActivationToken(newToken());
                    user.setActivationExpiresAt(Instant.now().plus(ACTIVATION_TTL));
                    queueActivationMail(user);
                });
    }

    @Transactional(readOnly = true)
    public LoginResponse login(String email, String password) {
        User user = users.findByEmail(normalizeEmail(email)).orElse(null);
        if (user == null) {
            passwordEncoder.matches(password, dummyHash);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        if (!user.isActive()) {
            throw ApiException.forbidden("Your account isn't activated yet. Check your inbox for the activation link.");
        }
        String token = jwtService.createToken(user.getId(), user.getRole());
        UserInfo info = new UserInfo(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(),
                user.getRole().name(), storage.publicUrl(user.getProfileImageKey()));
        return new LoginResponse(token, info);
    }

    private void queueActivationMail(User user) {
        String link = frontendUrl + "/activate.html?token=" + user.getActivationToken();
        String body = """
                Hi %s,

                thanks for signing up for OnlyKicks. Activate your account by opening this link:

                %s

                The link is valid for 24 hours.
                """.formatted(user.getFirstName(), link);
        mailOutbox.enqueue(user.getEmail(), "Activate your OnlyKicks account", body);
    }

    private void moveAvatar(long userId, String tmpKey, String avatarKey) {
        try {
            storage.move(tmpKey, avatarKey);
        } catch (RuntimeException e) {
            // Nalog je vec napravljen; bez slike je bolje nego sa linkom ka nepostojecem fajlu
            log.warn("Could not move avatar for user {}: {}", userId, e.getMessage());
            jdbc.update("UPDATE users SET profile_image_key = NULL WHERE id = ?", userId);
        }
    }

    private static void checkCardNotExpired(String expiry) {
        int month = Integer.parseInt(expiry.substring(0, 2));
        int year = 2000 + Integer.parseInt(expiry.substring(3, 5));
        if (YearMonth.of(year, month).isBefore(YearMonth.now())) {
            throw ApiException.badRequest("This card has expired.");
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
