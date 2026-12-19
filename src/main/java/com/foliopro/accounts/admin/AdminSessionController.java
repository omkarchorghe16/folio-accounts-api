package com.foliopro.accounts.admin;

import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.ActivityPageResponse;
import com.foliopro.accounts.session.ActivityRecorder;
import com.foliopro.accounts.session.ClientInfo;
import com.foliopro.accounts.session.SessionResponse;
import com.foliopro.accounts.session.SessionService;
import com.foliopro.accounts.session.UserSession;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@Validated
@Tag(name = "Admin activity", description = "Everyone's sign-ins and activity. Needs an admin token.")
public class AdminSessionController {
    private static final String ADMIN_ENDED = "ADMIN";

    private final SessionService sessionService;
    private final ActivityRecorder activityRecorder;

    public AdminSessionController(SessionService sessionService, ActivityRecorder activityRecorder) {
        this.sessionService = sessionService;
        this.activityRecorder = activityRecorder;
    }

    @GetMapping("/activity")
    @Operation(summary = "List sign-in activity, newest first",
            description = "Of one account with accountId, else of everyone, including failed sign-ins of unknown emails.")
    public ActivityPageResponse listActivity(@RequestParam(required = false) Long accountId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return activityRecorder.listActivity(accountId, page, size);
    }

    @GetMapping("/sessions")
    @Operation(summary = "List the active sign-ins of everyone", description = "The 200 most recently active.")
    public List<SessionResponse> listSessions() {
        return sessionService.listAllSessions();
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "End any sign-in", description = "404 for an id that is not an active sign-in.")
    public void endSession(@PathVariable String sessionId, HttpServletRequest http) {
        UserSession ended = sessionService.endSessionById(sessionId, null, ADMIN_ENDED);
        activityRecorder.record(ended.getAccountId(), ended.getId(), ActivityEvent.SESSION_ENDED,
                "Ended by an admin", ClientInfo.from(http));
    }
}
