package in.th.transitops.utils;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.Arrays;
import java.util.Locale;

public class ResourceSpecs{

    public static <T> Specification<T> search(
            String search,
            String... fields
    ) {
        return (root, query, cb) -> {

            if (search == null || search.isBlank()) {
                return cb.conjunction();
            }

            String keyword = "%" + search.toLowerCase(Locale.ROOT) + "%";

            Predicate[] predicates = Arrays.stream(fields)
                    .map(field -> cb.like(
                            cb.lower(root.get(field).as(String.class)),
                            keyword
                    ))
                    .toArray(Predicate[]::new);

            return cb.or(predicates);
        };
    }

    public static <T, Y> Specification<T> equals(
            String field,
            Y value
    ) {
        return (root, query, cb) -> {

            if (value == null) {
                return cb.conjunction();
            }

            return cb.equal(root.get(field), value);
        };
    }

    public static <T> Specification<T> present(String field){
        return (root, query, cb)-> cb.isNotEmpty(root.get(field));
    }
}
