package com.onlykicks.sneaker;

import com.onlykicks.common.ApiException;
import com.onlykicks.common.CursorPage;
import com.onlykicks.common.Sql;
import com.onlykicks.sneaker.SneakerDtos.CreatedResponse;
import com.onlykicks.sneaker.SneakerDtos.SneakerCard;
import com.onlykicks.sneaker.SneakerDtos.SneakerDetail;
import com.onlykicks.sneaker.SneakerDtos.SneakerRequest;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SneakerController {

    private final SneakerQueries queries;
    private final SneakerService sneakerService;

    public SneakerController(SneakerQueries queries, SneakerService sneakerService) {
        this.queries = queries;
        this.sneakerService = sneakerService;
    }

    @GetMapping("/api/sneakers")
    public CursorPage<SneakerCard> search(@RequestParam(required = false) String q,
                                          @RequestParam(required = false) Long brandId,
                                          @RequestParam(required = false) Integer size,
                                          @RequestParam(defaultValue = "false") boolean inStock,
                                          @RequestParam(defaultValue = "newest") String sort,
                                          @RequestParam(required = false) String cursor,
                                          @RequestParam(defaultValue = "12") int limit) {
        if (size != null && (size < 33 || size > 47)) {
            throw ApiException.badRequest("Sizes go from EU 33 to EU 47.");
        }
        if (q != null && q.length() > 100) {
            throw ApiException.badRequest("Search text is too long.");
        }
        var filter = new SneakerQueries.Filter(q, brandId, size, inStock, sort);
        return queries.search(filter, cursor, Sql.clampLimit(limit, 60));
    }

    @GetMapping("/api/sneakers/{id}")
    public SneakerDetail detail(@PathVariable long id) {
        return queries.detail(id);
    }

    @PostMapping("/api/admin/sneakers")
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedResponse create(@RequestBody SneakerRequest request) {
        return new CreatedResponse(sneakerService.create(request));
    }

    @PutMapping("/api/admin/sneakers/{id}")
    public SneakerDetail update(@PathVariable long id, @RequestBody SneakerRequest request) {
        try {
            return sneakerService.update(id, request);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw sneakerService.conflict(id);
        }
    }

    @DeleteMapping("/api/admin/sneakers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        sneakerService.delete(id);
    }
}
