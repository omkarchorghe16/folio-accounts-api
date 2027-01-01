package com.foliopro.accounts.admin.check;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Remembers when each check of the Admin page last ran. The web app runs a check itself (a call to one of the services) and
 * reports the result here: this service can save that another one did not answer, which that one could not.
 */
@Service
public class AdminCheckService {
    private final AdminCheckRunRepository runs;
    private final Clock clock;

    public AdminCheckService(AdminCheckRunRepository runs, Clock clock) {
        this.runs = runs;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AdminCheckResponse> listChecks() {
        Map<String, AdminCheckRun> saved = runs.findAll().stream()
                .collect(Collectors.toMap(AdminCheckRun::getCheckName, Function.identity()));
        return Arrays.stream(AdminCheck.values()).map(check -> toResponse(check, saved.get(check.name()))).toList();
    }

    @Transactional
    public AdminCheckResponse saveRun(AdminCheck check, boolean passed) {
        return toResponse(check, runs.save(new AdminCheckRun(check, clock.instant(), passed)));
    }

    private static AdminCheckResponse toResponse(AdminCheck check, AdminCheckRun run) {
        if (run == null) {
            return new AdminCheckResponse(check, null, null);
        }
        return new AdminCheckResponse(check, run.getLastRunAt(), run.isLastRunOk());
    }
}
