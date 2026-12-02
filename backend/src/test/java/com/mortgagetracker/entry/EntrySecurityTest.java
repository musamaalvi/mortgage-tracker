package com.mortgagetracker.entry;

import com.mortgagetracker.auth.TokenService;
import com.mortgagetracker.config.JwtConfig;
import com.mortgagetracker.config.SecurityConfig;
import com.mortgagetracker.mortgage.Mortgage;
import com.mortgagetracker.mortgage.MortgageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The real security chain, token handling and EntryService (with its @PreAuthorize checks) in front of mocked
 * repositories: what reaches the API, and what each role gets back. No database is needed.
 */
@WebMvcTest(EntryController.class)
@Import({SecurityConfig.class, JwtConfig.class, TokenService.class, EntryService.class})
@TestPropertySource(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LXNpZ25pbmcta2V5LTAxMjM0NTY3ODk=",
        "app.jwt.issuer=mortgage-tracker",
        "app.jwt.ttl=1h",
        "app.users[0].username=owner", "app.users[0].password=pw", "app.users[0].role=OWNER",
        "app.users[1].username=editor", "app.users[1].password=pw", "app.users[1].role=EDITOR",
        "app.users[2].username=viewer", "app.users[2].password=pw", "app.users[2].role=VIEWER",
})
class EntrySecurityTest {

    private static final String VALID_ENTRY = """
            {"date":"2026-01-01","totalPayment":100,"rent":40,"equity":60,"type":"REGULAR","note":"paid late"}""";

    @Autowired MockMvc mvc;
    @Autowired TokenService tokenService;
    @Autowired JwtEncoder jwtEncoder;

    @MockitoBean EntryRepository repository;
    @MockitoBean MortgageService mortgageService;

    @BeforeEach
    void data() {
        Mortgage mortgage = new Mortgage();
        Entry entry = new Entry(mortgage, "owner");
        entry.setDate(LocalDate.of(2026, 1, 1));
        entry.setTotalPayment(new BigDecimal("100"));
        entry.setRent(new BigDecimal("40"));
        entry.setEquity(new BigDecimal("60"));
        entry.setType(EntryType.REGULAR);
        entry.setNote("bonus overpayment");
        ReflectionTestUtils.setField(entry, "id", 1L); // normally assigned by the database
        when(mortgageService.find()).thenReturn(Optional.of(mortgage));
        when(mortgageService.require()).thenReturn(mortgage);
        when(repository.findByMortgageOrderByDateAscIdAsc(mortgage)).thenReturn(List.of(entry));
        when(repository.save(any(Entry.class))).thenAnswer(inv -> {
            Entry saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 2L);
            return saved;
        });
    }

    /** A real token, exactly as login would issue it for a user with this role. */
    private String tokenFor(String username, String role) {
        var auth = UsernamePasswordAuthenticationToken.authenticated(username, null,
                AuthorityUtils.createAuthorityList("ROLE_" + role));
        return "Bearer " + tokenService.issue(auth).value();
    }

    // --- authentication: is there a valid token? (401) ---------------------------------------------------

    @Test
    void noTokenIs401() throws Exception {
        mvc.perform(get("/api/entries"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void tamperedTokenIs401() throws Exception {
        String token = tokenFor("viewer", "VIEWER");
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");
        mvc.perform(get("/api/entries").header("Authorization", tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenIs401() throws Exception {
        Instant past = Instant.now().minusSeconds(7200);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("mortgage-tracker").subject("owner")
                .issuedAt(past).expiresAt(past.plusSeconds(60))
                .claim("roles", List.of("OWNER"))
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        mvc.perform(get("/api/entries").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    // --- authorization: is this user allowed? (403) ----------------------------------------------------------

    @Test
    void viewerCanListButSeesNoNotes() throws Exception {
        mvc.perform(get("/api/entries").header("Authorization", tokenFor("viewer", "VIEWER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].note").value(nullValue()))
                .andExpect(jsonPath("$[0].createdBy").value("owner"));
    }

    @Test
    void editorSeesNotes() throws Exception {
        mvc.perform(get("/api/entries").header("Authorization", tokenFor("editor", "EDITOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].note").value("bonus overpayment"));
    }

    @Test
    void viewerCannotCreate() throws Exception {
        mvc.perform(post("/api/entries").header("Authorization", tokenFor("viewer", "VIEWER"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_ENTRY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("You don't have permission to do this"));
    }

    @Test
    void editorCreatesAndIsRecordedAsAuthor() throws Exception {
        mvc.perform(post("/api/entries").header("Authorization", tokenFor("editor", "EDITOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_ENTRY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdBy").value("editor"))
                .andExpect(jsonPath("$.note").value("paid late"));
    }

    @Test
    void editorCannotImportBecauseOfTheUrlRule() throws Exception {
        var file = new MockMultipartFile("file", "payments.xlsx", "application/octet-stream", new byte[]{1});
        mvc.perform(multipart("/api/entries/import").file(file).header("Authorization", tokenFor("editor", "EDITOR")))
                .andExpect(status().isForbidden());
    }

    /**
     * @PreAuthorize sits on EntryService, so it only runs once the controller calls the service. Request-body
     * validation happens before that, so a viewer sending an invalid body gets 400, not 403.
     */
    @Test
    void invalidBodyIsRejectedBeforeThePermissionCheck() throws Exception {
        mvc.perform(post("/api/entries").header("Authorization", tokenFor("viewer", "VIEWER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}
