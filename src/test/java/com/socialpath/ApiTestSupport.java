package com.socialpath;

import com.socialpath.config.MailInbox;
import com.socialpath.config.SecurityConfig;
import com.socialpath.dto.response.PublicationPresentable;
import com.socialpath.entity.User;
import com.socialpath.entity.UserSession;
import com.socialpath.exception.RestExceptionHandler;
import com.socialpath.media.AvatarImageProcessor;
import com.socialpath.repository.UserThemeRepository;
import com.socialpath.security.AuthCookie;
import com.socialpath.security.BlockedAccessHandler;
import com.socialpath.security.CredentialsCheck;
import com.socialpath.security.JwtAuthenticationEntryPoint;
import com.socialpath.security.JwtTokenFilter;
import com.socialpath.security.JwtTokenProvider;
import com.socialpath.security.SecurityUser;
import com.socialpath.service.CommentsService;
import com.socialpath.service.CountryService;
import com.socialpath.service.DecisionService;
import com.socialpath.service.EmailVerificationService;
import com.socialpath.service.FileStorageService;
import com.socialpath.service.GroupService;
import com.socialpath.service.HandleAvatarService;
import com.socialpath.service.NotificationService;
import com.socialpath.service.PhoneVerificationService;
import com.socialpath.service.ProfileService;
import com.socialpath.service.RegistrationService;
import com.socialpath.service.ReactionService;
import com.socialpath.service.ReportService;
import com.socialpath.service.SearchService;
import com.socialpath.service.SessionService;
import com.socialpath.service.ThemeService;
import com.socialpath.service.UserService;
import com.socialpath.sms.DemoSmsGateway;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.annotation.AnnotatedBeanDefinitionReader;
import org.springframework.context.annotation.ClassPathBeanDefinitionScanner;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * What the API tests share: requests pass the real security chain, as a
 * client's do; only the services and the database behind them are mocked.
 */
abstract class ApiTestSupport {

    private static final String SECRET = "test-secret-key-0123456789abcdef0123456789abcdef";

    protected UserService userService;
    protected SessionService sessionService;
    protected CommentsService commentsService;
    protected SearchService searchService;
    protected GroupService groupService;
    protected ReactionService reactions;
    protected ReportService reports;
    protected DecisionService decisions;
    protected NotificationService notifications;
    protected UserDetailsService users;
    protected PhoneVerificationService phoneVerification;
    protected EmailVerificationService emailVerification;
    protected HandleAvatarService avatars;
    protected CountryService countryService;
    protected UserThemeRepository themes;
    protected AvatarImageProcessor images;
    protected JwtTokenProvider tokens;
    protected GenericWebApplicationContext context;
    protected MockMvc mvc;
    protected User anna;
    protected UserSession session;

    @EnableWebMvc
    static class WebConfig {
    }

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        sessionService = mock(SessionService.class);
        commentsService = mock(CommentsService.class);
        searchService = mock(SearchService.class);
        groupService = mock(GroupService.class);
        reactions = mock(ReactionService.class);
        when(reactions.addTo(any(), any())).thenAnswer(call -> call.getArgument(0));
        reports = mock(ReportService.class);
        decisions = mock(DecisionService.class);
        notifications = mock(NotificationService.class);
        phoneVerification = mock(PhoneVerificationService.class);
        emailVerification = mock(EmailVerificationService.class);
        avatars = mock(HandleAvatarService.class);
        countryService = mock(CountryService.class);
        themes = mock(UserThemeRepository.class);
        images = mock(AvatarImageProcessor.class);
        when(themes.save(any())).thenAnswer(call -> call.getArgument(0));
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        users = mock(UserDetailsService.class);
        tokens = new JwtTokenProvider(users, SECRET, "token");

        anna = user("anna");
        LocalDateTime now = LocalDateTime.now();
        session = new UserSession("anna", "127.0.0.1", null, null, now, now.plusDays(7));
        when(passwordEncoder.matches("right", "hash")).thenReturn(true);
        when(users.loadUserByUsername("anna")).thenReturn(SecurityUser.fromUser(anna));
        when(sessionService.open("anna", "127.0.0.1", "SocialPathDesktop/1.0")).thenReturn(session);
        when(sessionService.findActive(session.getId(), "anna")).thenReturn(Optional.of(session));

        context = new GenericWebApplicationContext(new MockServletContext());
        context.registerBean(UserService.class, () -> userService);
        context.registerBean(SessionService.class, () -> sessionService);
        context.registerBean(CommentsService.class, () -> commentsService);
        context.registerBean(PhoneVerificationService.class, () -> phoneVerification);
        context.registerBean(EmailVerificationService.class, () -> emailVerification);
        context.registerBean(HandleAvatarService.class, () -> avatars);
        context.registerBean(CountryService.class, () -> countryService);
        context.registerBean(UserThemeRepository.class, () -> themes);
        context.registerBean(AvatarImageProcessor.class, () -> images);
        context.registerBean(FileStorageService.class, () -> mock(FileStorageService.class));
        context.registerBean(DemoSmsGateway.class, () -> new DemoSmsGateway(true));
        context.registerBean(MailInbox.class, () -> new MailInbox(null));
        context.registerBean(LocalValidatorFactoryBean.class);
        context.registerBean(ReactionService.class, () -> reactions);
        context.registerBean(ReportService.class, () -> reports);
        context.registerBean(DecisionService.class, () -> decisions);
        context.registerBean(NotificationService.class, () -> notifications);
        context.registerBean(GroupService.class, () -> groupService);
        context.registerBean(SearchService.class, () -> searchService);
        context.registerBean(PasswordEncoder.class, () -> passwordEncoder);
        context.registerBean(JwtTokenProvider.class, () -> tokens);
        context.registerBean(AuthCookie.class, () -> new AuthCookie(tokens, "token"));
        new AnnotatedBeanDefinitionReader(context).register(WebConfig.class, SecurityConfig.class, JwtTokenFilter.class,
                JwtAuthenticationEntryPoint.class, CredentialsCheck.class, RestExceptionHandler.class,
                BlockedAccessHandler.class,
                RegistrationService.class, ProfileService.class, ThemeService.class);
        new ClassPathBeanDefinitionScanner(context).scan("com.socialpath.web.rest.api");
        context.refresh();
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    @AfterEach
    void close() {
        context.close();
    }

    protected User user(String login) {
        User user = new User();
        user.setLogin(login);
        user.setPassword("hash");
        user.setFirstName("Anna");
        user.setLastName("Smith");
        user.setEmail("anna@example.com");
        when(userService.findByLogin(login)).thenReturn(user);
        return user;
    }

    protected static MockHttpServletRequestBuilder login(String body) {
        return post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body)
                .header(HttpHeaders.USER_AGENT, "SocialPathDesktop/1.0");
    }

    protected static String credentials(String login, String password) {
        return "{\"login\":\"" + login + "\",\"password\":\"" + password + "\"}";
    }

    protected <B extends AbstractMockHttpServletRequestBuilder<B>> B signedIn(B request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.createToken(session));
    }

    protected static PublicationPresentable publication(long id, List<PublicationPresentable> replies) {
        return new PublicationPresentable(id, "anna", "Anna Smith", null, "Text " + id,
                LocalDateTime.of(2026, 1, 2, 3, 4), List.of(), false, null, replies, 3, 3, null);
    }
}
