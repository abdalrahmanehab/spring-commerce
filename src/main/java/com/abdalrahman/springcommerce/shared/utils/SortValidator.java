package com.abdalrahman.springcommerce.shared.utils;

import com.abdalrahman.springcommerce.shared.errors.exceptions.InvalidSortPropertyException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Set;

public final class SortValidator {
    public static final Set<String> DEFAULT_ALLOWED_FIELDS = Set.of("id", "createdAt");

    private SortValidator() {
        throw new AssertionError("Utility class , Can not be instantiated!");
    }

    public static void validate(Pageable pageable) {
        validate(pageable, DEFAULT_ALLOWED_FIELDS);
    }

    public static void validate(Pageable pageable , Set<String> allowedFields){
        List<Sort.Order> list = pageable.getSort().stream()
                .toList();

        for(Sort.Order sort : list){
            if(!allowedFields.contains(sort.getProperty())){
                throw new InvalidSortPropertyException(
                        "Sorting by " + sort.getProperty() + " is not allowed. Allowed: " + allowedFields
                );
            }
        }
    }
}
