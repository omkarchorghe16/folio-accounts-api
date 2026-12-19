package com.foliopro.accounts.session;

import java.util.List;

public record ActivityPageResponse(List<ActivityResponse> activity, int page, int size, long total) {
}
