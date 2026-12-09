package fr.collectionvhs;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.util.UrlUtils;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RegexRequestMatcher;

@Configuration
class SecurityConfiguration {
    @Bean
    SecurityFilterChain applicationSecurity(HttpSecurity http,
        @Value("${vhs.remember-key}") String rememberKey) throws Exception {
        var api = new AntPathRequestMatcher("/api/**");
        var unauthorized = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
        var loginPage = new LoginUrlAuthenticationEntryPoint("/Account/Login");
        loginPage.setFavorRelativeUris(true);
        var requestCache = new HttpSessionRequestCache();
        requestCache.setRequestMatcher(new RegexRequestMatcher("/Page[1-9][0-9]*(?:\\?.*)?", "GET"));

        var success = new SavedRequestAwareAuthenticationSuccessHandler();
        success.setRequestCache(requestCache);
        success.setDefaultTargetUrl("/Page1");
        var defaultRedirect = new DefaultRedirectStrategy();
        success.setRedirectStrategy((request, response, url) -> {
            if (!UrlUtils.isAbsoluteUrl(url)) {
                defaultRedirect.sendRedirect(request, response, url);
                return;
            }

            // Saved requests include the proxy-facing origin. Keep the browser on its current origin.
            var target = URI.create(url);
            var path = target.getRawPath();
            if (path == null || !path.startsWith("/") || path.startsWith("//") || path.indexOf('\\') >= 0) {
                defaultRedirect.sendRedirect(request, response, "/Page1");
                return;
            }

            var query = target.getRawQuery();
            response.sendRedirect(response.encodeRedirectURL(query == null ? path : path + "?" + query));
        });

        return http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/Account/Login", "/Account/Register", "/css/**", "/favicon.ico", "/health", "/error").permitAll()
                .anyRequest().authenticated())
            .requestCache(cache -> cache.requestCache(requestCache))
            .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) ->
                (api.matches(request) ? unauthorized : loginPage).commence(request, response, exception)))
            .formLogin(login -> login.loginPage("/Account/Login")
                .usernameParameter("email").successHandler(success).permitAll())
            .rememberMe(remember -> remember.key(rememberKey).rememberMeParameter("remember"))
            .logout(logout -> logout.logoutUrl("/Account/Logout").logoutSuccessUrl("/"))
            .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
