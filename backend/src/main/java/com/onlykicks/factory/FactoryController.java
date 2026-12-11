package com.onlykicks.factory;

import com.onlykicks.common.ApiException;
import com.onlykicks.common.CursorPage;
import com.onlykicks.common.Sql;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/factories")
public class FactoryController {

    private final FactoryService factoryService;

    public FactoryController(FactoryService factoryService) {
        this.factoryService = factoryService;
    }

    @GetMapping
    public CursorPage<FactoryDto> search(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) String country,
                                         @RequestParam(required = false) String city,
                                         @RequestParam(required = false) String cursor,
                                         @RequestParam(defaultValue = "20") int limit) {
        return factoryService.search(q, country, city, cursor, Sql.clampLimit(limit, 100));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FactoryDto create(@RequestBody FactoryService.FactoryRequest request) {
        return factoryService.create(request);
    }

    @PutMapping("/{id}")
    public FactoryDto update(@PathVariable long id, @RequestBody FactoryService.FactoryRequest request) {
        try {
            return factoryService.update(id, request);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new ApiException(HttpStatus.CONFLICT, "Someone else changed this factory in the meantime.",
                    factoryService.get(id));
        }
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        factoryService.delete(id);
    }
}
