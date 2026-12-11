package com.onlykicks.user;

import com.onlykicks.common.ApiException;
import com.onlykicks.common.CursorPage;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AdminUserSearch userSearch;

    public AdminUserController(AdminUserSearch userSearch) {
        this.userSearch = userSearch;
    }

    @GetMapping
    public CursorPage<AdminUserSearch.UserRow> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer joinedWithinDays,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit) {
        Boolean active = null;
        if (status != null && !status.isBlank()) {
            active = switch (status) {
                case "ACTIVE" -> true;
                case "PENDING" -> false;
                default -> throw ApiException.badRequest("Unknown status.");
            };
        }
        if (joinedWithinDays != null && joinedWithinDays <= 0) {
            throw ApiException.badRequest("joinedWithinDays must be positive.");
        }
        if (q != null && q.length() > 100) {
            throw ApiException.badRequest("Search text is too long.");
        }
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return userSearch.search(new AdminUserSearch.Filter(q, role, active, joinedWithinDays), cursor, safeLimit);
    }
}
