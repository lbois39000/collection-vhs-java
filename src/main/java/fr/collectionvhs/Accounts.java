package fr.collectionvhs;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Service;
import org.springframework.ui.Model;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Service
class Accounts implements UserDetailsService {
    private final JdbcClient db;
    private final PasswordEncoder passwords;

    Accounts(JdbcClient db, PasswordEncoder passwords) {
        this.db = db;
        this.passwords = passwords;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        String username = normalize(email);
        return db.sql("SELECT password_hash, locked_until FROM account WHERE email = ?")
            .param(username)
            .query((row, index) -> {
                Timestamp lockedUntil = row.getTimestamp("locked_until");
                return User.withUsername(username)
                    .password(row.getString("password_hash")).roles("MEMBER")
                    .accountLocked(lockedUntil != null && lockedUntil.toInstant().isAfter(Instant.now()))
                    .build();
            }).optional()
            .orElseThrow(() -> new UsernameNotFoundException("Compte introuvable"));
    }

    void register(String name, String email, String password) {
        db.sql("INSERT INTO account (email, display_name, password_hash) VALUES (?, ?, ?)")
            .params(normalize(email), name.strip(), passwords.encode(password)).update();
    }

    @EventListener
    @Transactional
    public void recordFailure(AuthenticationFailureBadCredentialsEvent event) {
        Instant now = Instant.now();
        db.sql("""
            UPDATE account SET
                failed_attempts = CASE WHEN locked_until IS NOT NULL THEN 1 ELSE failed_attempts + 1 END,
                locked_until = NULL
            WHERE email = ? AND (locked_until IS NULL OR locked_until <= ?)
            """).params(normalize(event.getAuthentication().getName()), Timestamp.from(now)).update();
        db.sql("""
            UPDATE account SET locked_until = ?
            WHERE email = ? AND failed_attempts >= 5
              AND (locked_until IS NULL OR locked_until <= ?)
            """).params(Timestamp.from(now.plus(Duration.ofMinutes(15))),
                normalize(event.getAuthentication().getName()), Timestamp.from(now)).update();
    }

    @EventListener
    void recordSuccess(AuthenticationSuccessEvent event) {
        if (event.getAuthentication() instanceof UsernamePasswordAuthenticationToken) {
            db.sql("""
                UPDATE account SET failed_attempts = 0, locked_until = NULL
                WHERE email = ? AND (locked_until IS NULL OR locked_until <= ?)
                """).params(normalize(event.getAuthentication().getName()), Timestamp.from(Instant.now())).update();
        }
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}

@Controller
class AccountPages {
    private final Accounts accounts;

    AccountPages(Accounts accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/Account/Login")
    String login() {
        return "login";
    }

    @GetMapping("/Account/Register")
    String register(Model model) {
        model.addAttribute("registration", new Registration("", "", "", ""));
        return "register";
    }

    @PostMapping("/Account/Register")
    String register(@Valid @ModelAttribute Registration registration, BindingResult errors) {
        if (!errors.hasErrors() && !registration.password().equals(registration.confirmation())) {
            errors.rejectValue("confirmation", "passwordMismatch", "Les mots de passe doivent être identiques.");
        }
        if (errors.hasErrors()) {
            return "register";
        }

        try {
            accounts.register(registration.name(), registration.email(), registration.password());
        } catch (DuplicateKeyException duplicate) {
            errors.rejectValue("email", "duplicateEmail", "Cette adresse est déjà utilisée.");
            return "register";
        }
        return "redirect:/Account/Login?registered";
    }

    record Registration(
        @NotBlank(message = "Indique ton nom.") @Size(max = 100) String name,
        @NotBlank(message = "Indique ton adresse e-mail.") @Email(message = "Indique une adresse e-mail valide.")
        @Size(max = 254) String email,
        @NotBlank(message = "Indique un mot de passe.")
        @Pattern(regexp = "(?s)(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[^a-zA-Z0-9\\s])[\\x20-\\x7E]{12,72}",
            message = "Utilise de 12 à 72 caractères, avec une minuscule, une majuscule, un chiffre et un symbole.")
        String password,
        @NotBlank(message = "Confirme le mot de passe.") String confirmation
    ) {}
}
