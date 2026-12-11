package in.th.transitops.utils;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class ResourceSpecs {

    public static Criteria hasCompany(long companyId) {
        return Criteria.where("companyId").is(companyId);
    }

    public static Criteria search(String search, String... fields) {
        if (search == null || search.isBlank() || fields.length == 0) {
            return null;
        }
        String regex = Pattern.quote(search.trim());
        Criteria[] ors = new Criteria[fields.length];
        for (int i = 0; i < fields.length; i++) {
            ors[i] = Criteria.where(fields[i]).regex(regex, "i");
        }
        return new Criteria().orOperator(ors);
    }

    public static Criteria equalsIfPresent(String field, Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String s && s.isBlank()) {
            return null;
        }
        return Criteria.where(field).is(value);
    }

    public static Query buildQuery(Criteria... criteriaList) {
        List<Criteria> valid = new ArrayList<>();
        for (Criteria c : criteriaList) {
            if (c != null) {
                valid.add(c);
            }
        }
        if (valid.isEmpty()) {
            return new Query();
        }
        if (valid.size() == 1) {
            return new Query(valid.get(0));
        }
        return new Query(new Criteria().andOperator(valid.toArray(Criteria[]::new)));
    }

    public static <T> Page<T> findPage(
            MongoTemplate mongoTemplate,
            Query query,
            Pageable pageable,
            Class<T> entityClass
    ) {
        long total = mongoTemplate.count(Query.of(query).limit(-1).skip(-1), entityClass);
        Query pagedQuery = Query.of(query).with(pageable);
        List<T> content = mongoTemplate.find(pagedQuery, entityClass);
        return new PageImpl<>(content, pageable, total);
    }
}
