package com.mortgagetracker.entry;

import com.mortgagetracker.auth.Permissions;
import com.mortgagetracker.entry.EntryDtos.EntryRequest;
import com.mortgagetracker.entry.EntryDtos.EntryResponse;
import com.mortgagetracker.entry.EntryDtos.ImportResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@RestController
@RequestMapping("/api/entries")
public class EntryController {

    private final EntryService service;

    public EntryController(EntryService service) {
        this.service = service;
    }

    // Notes are private: everyone with entries:read sees the payments, but only notes:read reveals the note.
    // That decides what data comes back, not whether the call is allowed, so it's a check in code rather
    // than @PreAuthorize. It's applied when building the response, never by changing the managed entity.

    @GetMapping
    public List<EntryResponse> list(Authentication auth) {
        boolean includeNotes = Permissions.has(auth, Permissions.NOTES_READ);
        return service.list().stream().map(e -> EntryResponse.of(e, includeNotes)).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EntryResponse create(@Valid @RequestBody EntryRequest req, Authentication auth) {
        // auth.getName() is the token's sub claim: the logged-in username.
        return EntryResponse.of(service.create(req, auth.getName()), Permissions.has(auth, Permissions.NOTES_READ));
    }

    @PutMapping("/{id}")
    public EntryResponse update(@PathVariable long id, @Valid @RequestBody EntryRequest req, Authentication auth) {
        return EntryResponse.of(service.update(id, req), Permissions.has(auth, Permissions.NOTES_READ));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        service.delete(id);
    }

    @PostMapping("/import")
    public ImportResult importXlsx(@RequestParam("file") MultipartFile file, @AuthenticationPrincipal Jwt jwt) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The file is empty");
        }
        try (InputStream in = file.getInputStream()) {
            // With a JWT resource server, the principal is the decoded token itself.
            return service.importXlsx(in, jwt.getSubject());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the uploaded file");
        }
    }
}
