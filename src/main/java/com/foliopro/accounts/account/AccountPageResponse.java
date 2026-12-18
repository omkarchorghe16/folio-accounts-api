package com.foliopro.accounts.account;

import java.util.List;

public record AccountPageResponse(List<AccountSummaryResponse> accounts, int page, int size, long total) {
}
